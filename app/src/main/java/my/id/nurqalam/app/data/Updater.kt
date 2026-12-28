package my.id.nurqalam.app.data

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.BuildConfig
import my.id.nurqalam.app.presentation.components.NoorProgress
import my.id.nurqalam.app.presentation.components.NoorSheet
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
                } else if (manual) Toast.makeText(activity, "Sudah versi terbaru (${BuildConfig.VERSION_NAME})", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                if (manual) Toast.makeText(activity, "Gagal cek pembaruan: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun download(activity: Activity, apkUrl: String) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(activity, "Izinkan install dari NurQalam dulu", Toast.LENGTH_LONG).show()
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")))
            return
        }
        val progressBar = NoorProgress(activity, max = 100)
        val dialog = NoorSheet(activity, "Mengunduh pembaruan…", "0%")
            .add(progressBar).cancelable(false).show()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val dir = File(activity.cacheDir, "updates").apply { mkdirs() }
                    val out = File(dir, "nurqalam.apk")
                    val c = URL(apkUrl).openConnection() as HttpURLConnection
                    c.connectTimeout = 15000; c.readTimeout = 30000
                    val total = c.contentLengthLong
                    c.inputStream.use { input ->
                        out.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024); var done = 0L
                            while (true) {
                                val n = input.read(buf); if (n < 0) break
                                output.write(buf, 0, n); done += n
                                if (total > 0) withContext(Dispatchers.Main) {
                                    progressBar.progress = (done * 100 / total).toInt()
                                }
                            }
                        }
                    }
                    out
                }
                dialog.dismiss()
                val uri = FileProvider.getUriForFile(activity, "my.id.nurqalam.app.fileprovider", file)
                activity.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (e: Exception) {
                dialog.dismiss()
                Toast.makeText(activity, "Unduh gagal: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
