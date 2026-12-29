package my.id.nurqalam.app.data

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.presentation.components.NoorButton
import my.id.nurqalam.app.presentation.components.NoorButtonStyle
import my.id.nurqalam.app.presentation.components.NoorDownloadStatus
import my.id.nurqalam.app.presentation.components.NoorSheet
import my.id.nurqalam.app.presentation.components.formatBytes
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Updater {
    private const val VERSION_URL =
        "https://raw.githubusercontent.com/shuangzao/nurqalam-releases/main/version.json"

    private var lastAutoCheckMs = 0L
    private var sheetShowing = false
    private var sheetRef: NoorSheet? = null

    fun check(activity: Activity, manual: Boolean) {
        // Cek otomatis di-throttle 60 detik (dipanggil dari onCreate +
        // onResume); cek manual selalu jalan. Popup tidak boleh dobel.
        val now = android.os.SystemClock.uptimeMillis()
        if (!manual && now - lastAutoCheckMs < 60_000) return
        // sheetShowing bisa nyangkut true bila activity recreate /
        // sheet gagal tampil: popup update hilang selamanya dalam
        // proses ini. Verifikasi sheet benar-benar masih tampil.
        if (sheetShowing && sheetRef?.isShowing != true) {
            sheetShowing = false; sheetRef = null
        }
        if (sheetShowing) return
        lastAutoCheckMs = now
        CoroutineScope(Dispatchers.Main).launch {
            var lastError: Exception? = null
            // Retry: kegagalan jaringan sesaat tidak boleh membuat
            // popup update hilang selamanya (cek lama sekali + senyap).
            for (attempt in 1..3) {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        // Cache-busting: CDN raw.githubusercontent bisa
                        // menyajikan version.json lama beberapa menit.
                        val url = "$VERSION_URL?t=${System.currentTimeMillis()}"
                        val c = URL(url).openConnection() as HttpURLConnection
                        c.connectTimeout = 10000; c.readTimeout = 10000
                        c.useCaches = false
                        c.setRequestProperty("Cache-Control", "no-cache")
                        check(c.responseCode in 200..299) {
                            "Server menjawab ${c.responseCode}"
                        }
                        c.inputStream.bufferedReader().use { it.readText() }
                    }
                    val o = JSONObject(raw)
                    val code = o.getInt("versionCode")
                    if (code > BuildConfig.VERSION_CODE) {
                        // "Nanti" untuk versi ini: jangan nag tiap resume,
                        // tampilkan lagi setelah 12 jam / versi lebih baru.
                        val prefs = activity.getSharedPreferences(
                            "nurqalam", Activity.MODE_PRIVATE)
                        val dismissedCode = prefs.getInt("update_dismissed_code", 0)
                        val dismissedAt = prefs.getLong("update_dismissed_at", 0L)
                        val snoozed = !manual && dismissedCode >= code &&
                            System.currentTimeMillis() - dismissedAt < 12 * 3600_000L
                        if (!snoozed && !activity.isFinishing && !sheetShowing) {
                            sheetShowing = true
                            try {
                            sheetRef = NoorSheet(
                                activity,
                                "Pembaruan ${o.optString("versionName")}",
                                o.optString("notes", "Versi baru NurQalam tersedia.")
                            ).primary("Unduh & Pasang") {
                                sheetShowing = false
                                download(activity, o.getString("apkUrl"))
                            }.tonal("Nanti") {
                                sheetShowing = false
                                prefs.edit()
                                    .putInt("update_dismissed_code", code)
                                    .putLong("update_dismissed_at",
                                        System.currentTimeMillis())
                                    .apply()
                            }.onDismiss {
                                sheetShowing = false; sheetRef = null
                            }.show()
                            } catch (e: Exception) {
                                sheetShowing = false; sheetRef = null
                                runCatching {
                                    io.sentry.Sentry.captureException(e)
                                }
                                if (manual) Toast.makeText(
                                    activity,
                                    "Gagal menampilkan pembaruan: ${e.message}",
                                    Toast.LENGTH_LONG).show()
                            }
                        }
                    } else if (manual) Toast.makeText(
                        activity, "Sudah versi terbaru (${BuildConfig.VERSION_NAME})",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < 3)
                        kotlinx.coroutines.delay(attempt * 4000L)
                }
            }
            // Gagal total tidak senyap: catat ke Sentry, dan reset
            // throttle supaya resume berikutnya mencoba lagi.
            lastAutoCheckMs = 0L
            runCatching {
                io.sentry.Sentry.captureException(
                    lastError ?: Exception("cek pembaruan gagal"))
            }
            if (manual) Toast.makeText(
                activity, "Gagal cek pembaruan: ${lastError?.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun download(activity: Activity, apkUrl: String) {
        if (Build.VERSION.SDK_INT >= 26 &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(activity, "Izinkan install dari NurQalam dulu", Toast.LENGTH_LONG).show()
            activity.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${activity.packageName}")
                )
            )
            return
        }
        // Status jelas & tidak hilang: persen + MB bergerak real,
        // selesai/gagal tetap tampil sampai user menutup/memilih.
        val status = NoorDownloadStatus(activity)
        status.reset("Menghubungi server pembaruan…")
        lateinit var sheet: NoorSheet
        lateinit var btnPasang: NoorButton
        lateinit var btnUlangi: NoorButton
        lateinit var btnTutup: NoorButton
        var apkFile: File? = null
        var running = false

        fun pasang() {
            val file = apkFile ?: return
            try {
                val uri = FileProvider.getUriForFile(
                    activity, "my.id.nurqalam.app.fileprovider", file
                )
                activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_ACTIVITY_NEW_TASK
                    )
                })
            } catch (e: Exception) {
                status.failure("Gagal membuka pemasang: ${e.message}\n" +
                    "Tekan Pasang Sekarang untuk mencoba lagi.")
            }
        }

        fun mulai() {
            if (running) return
            running = true
            sheet.cancelable(false)
            btnPasang.visibility = View.GONE
            btnUlangi.visibility = View.GONE
            btnTutup.visibility = View.GONE
            status.reset("Menghubungi server pembaruan…")
            var lastPct = -1; var lastAt = 0L
            CoroutineScope(Dispatchers.Main).launch {
                try {
                    val file = withContext(Dispatchers.IO) {
                        val dir = File(activity.cacheDir, "updates").apply { mkdirs() }
                        val out = File(dir, "nurqalam.apk")
                        val tmp = File(dir, "nurqalam.apk.tmp")
                        val c = URL(apkUrl).openConnection() as HttpURLConnection
                        c.connectTimeout = 15000; c.readTimeout = 30000
                        c.setRequestProperty("User-Agent", "NurQalam/1.0")
                        check(c.responseCode in 200..299) {
                            "Server menjawab ${c.responseCode}"
                        }
                        val total = c.contentLengthLong
                        var done = 0L
                        c.inputStream.use { input ->
                            tmp.outputStream().use { output ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = input.read(buf); if (n < 0) break
                                    output.write(buf, 0, n); done += n
                                    val pct = if (total > 0)
                                        (done * 100 / total).toInt() else -1
                                    val now = System.currentTimeMillis()
                                    if (pct != lastPct || now - lastAt > 250 ||
                                        done == total
                                    ) {
                                        lastPct = pct; lastAt = now
                                        val d = done; val t = total
                                        activity.runOnUiThread {
                                            status.showBytes(d, t,
                                                "Mengunduh pembaruan NurQalam…")
                                        }
                                    }
                                }
                            }
                        }
                        check(done > 1_000_000) {
                            "Unduhan tidak lengkap ($done byte)"
                        }
                        check(total <= 0 || done == total) {
                            "Unduhan terputus: $done dari $total byte"
                        }
                        if (out.exists()) out.delete()
                        check(tmp.renameTo(out)) { "Gagal menyimpan pembaruan" }
                        out
                    }
                    apkFile = file
                    running = false
                    sheet.cancelable(true)
                    status.success(
                        "${formatBytes(file.length())} terunduh",
                        "Selesai. Pembaruan siap dipasang."
                    )
                    btnPasang.visibility = View.VISIBLE
                    btnTutup.visibility = View.VISIBLE
                    // Buka pemasang otomatis; sheet tetap ada di belakang
                    // bila pemasangan dibatalkan.
                    btnPasang.postDelayed({ pasang() }, 700)
                } catch (e: Exception) {
                    running = false
                    sheet.cancelable(true)
                    status.failure(
                        "Gagal mengunduh: ${e.message ?: "koneksi terputus"}\n" +
                            "Periksa koneksi lalu tekan Coba Lagi."
                    )
                    btnUlangi.visibility = View.VISIBLE
                    btnTutup.visibility = View.VISIBLE
                }
            }
        }

        btnPasang = NoorButton(activity, "Pasang Sekarang") { pasang() }
        btnUlangi = NoorButton(activity, "Coba Lagi") { mulai() }
        btnTutup = NoorButton(activity, "Tutup", NoorButtonStyle.TONAL) {
            sheet.dismiss()
        }
        btnPasang.visibility = View.GONE
        btnUlangi.visibility = View.GONE
        btnTutup.visibility = View.GONE
        sheet = NoorSheet(activity, "Mengunduh pembaruan…", null)
            .add(status).add(btnPasang).add(btnUlangi).add(btnTutup)
            .cancelable(false).show()
        mulai()
    }
}
