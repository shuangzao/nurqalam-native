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

    fun check(activity: Activity, manual: Boolean) {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    val c = URL(VERSION_URL).openConnection() as HttpURLConnection
                    c.connectTimeout = 10000; c.readTimeout = 10000
                    c.inputStream.bufferedReader().use { it.readText() }
                }
                val o = JSONObject(raw)
                val code = o.getInt("versionCode")
                if (code > BuildConfig.VERSION_CODE) {
                    NoorSheet(
                        activity,
                        "Pembaruan ${o.optString("versionName")}",
                        o.optString("notes", "Versi baru NurQalam tersedia.")
                    ).primary("Unduh & Pasang") {
                        download(activity, o.getString("apkUrl"))
                    }.tonal("Nanti").show()
                } else if (manual) Toast.makeText(
                    activity, "Sudah versi terbaru (${BuildConfig.VERSION_NAME})",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                if (manual) Toast.makeText(
                    activity, "Gagal cek pembaruan: ${e.message}", Toast.LENGTH_LONG
                ).show()
            }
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
