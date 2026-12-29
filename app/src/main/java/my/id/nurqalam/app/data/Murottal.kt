package my.id.nurqalam.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.R
import my.id.nurqalam.app.presentation.MainActivity
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Katalog murottal MP3/Opus utuh per surah, 3 versi full 114 surah.
 * Sumber file: dataset Quranic-Recitation-Data (Apache-2.0) — halaman
 * islamdownload untuk anak/Fatih hanya pilihan sebagian dan 30 juz
 * berupa indeks qari, jadi versi full diambil dari dataset berlisensi
 * terbuka ini. Streaming langsung tanpa cache otomatis; unduhan
 * offline hanya eksplisit lewat [MurottalDownloadWorker].
 * R2 belum dipakai: konektor Cloudflare tidak punya scope workers-r2.
 */
data class MurottalVersion(
    val slug: String, val label: String, val qari: String, val folder: String
)

object Murottal {
    val versions = listOf(
        MurottalVersion("anak", "Anak", "Muhammad Siddiq Al-Minshawi (Kids)",
            "Muhammad Siddiq Al Minshawi (Kids)"),
        MurottalVersion("fatih", "Remaja", "Fatih Seferagic",
            "Fatih Seferagic (Murattal)"),
        MurottalVersion("30juz", "30 Juz", "Mishary Rashid Al-Afasy",
            "Mishari Rashid Al Afasy (Murattal)")
    )

    fun version(slug: String): MurottalVersion =
        versions.firstOrNull { it.slug == slug } ?: versions[2]

    fun selected(ctx: Context): MurottalVersion {
        val slug = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            .getString("murottal_version", "30juz") ?: "30juz"
        return version(slug)
    }

    fun select(ctx: Context, slug: String) {
        ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)
            .edit().putString("murottal_version", slug).apply()
    }

    fun streamUrl(v: MurottalVersion, surah: Int): String {
        val nn = "%03d".format(surah)
        val path = "${v.folder}/Full Surah/$nn/$nn.opus"
        val encoded = path.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        return "https://huggingface.co/datasets/zaibihsn/" +
            "Quranic-Recitation-Data/resolve/main/$encoded"
    }

    fun dir(ctx: Context, v: MurottalVersion): File =
        File(ctx.filesDir, "murottal/${v.slug}").apply { mkdirs() }

    fun localFile(ctx: Context, v: MurottalVersion, surah: Int): File =
        File(dir(ctx, v), "%03d.opus".format(surah))

    fun downloadedCount(ctx: Context, v: MurottalVersion): Int =
        (1..114).count { localFile(ctx, v, it).let { f -> f.exists() && f.length() > 10_000 } }

    fun downloadedBytes(ctx: Context, v: MurottalVersion): Long =
        dir(ctx, v).listFiles()?.sumOf { it.length() } ?: 0L

    fun delete(ctx: Context, v: MurottalVersion) {
        dir(ctx, v).listFiles()?.forEach { it.delete() }
        setState(ctx, v.slug, "idle", 0, 0, 0)
    }

    // ── Keadaan unduhan (dibaca UI + notifikasi) ─────────────────────
    fun prefs(ctx: Context) = ctx.getSharedPreferences("murottal_dl", Context.MODE_PRIVATE)

    fun setState(ctx: Context, slug: String, state: String,
                 done: Int, bytes: Long, speed: Long) {
        prefs(ctx).edit()
            .putString("${slug}_state", state)
            .putInt("${slug}_done", done)
            .putLong("${slug}_bytes", bytes)
            .putLong("${slug}_speed", speed)
            .apply()
    }

    fun state(ctx: Context, slug: String): String =
        prefs(ctx).getString("${slug}_state", "idle") ?: "idle"

    fun enqueue(ctx: Context, v: MurottalVersion) {
        prefs(ctx).edit().putBoolean("${v.slug}_pause", false).apply()
        setState(ctx, v.slug, "running", downloadedCount(ctx, v), downloadedBytes(ctx, v), 0)
        val req = OneTimeWorkRequestBuilder<MurottalDownloadWorker>()
            .setInputData(workDataOf("slug" to v.slug))
            .addTag("murottal_${v.slug}")
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "murottal_${v.slug}", ExistingWorkPolicy.KEEP, req)
    }

    fun pause(ctx: Context, v: MurottalVersion) {
        prefs(ctx).edit().putBoolean("${v.slug}_pause", true).apply()
    }

    fun cancel(ctx: Context, v: MurottalVersion) {
        prefs(ctx).edit().putBoolean("${v.slug}_pause", false).apply()
        WorkManager.getInstance(ctx).cancelUniqueWork("murottal_${v.slug}")
        setState(ctx, v.slug, "idle", downloadedCount(ctx, v), downloadedBytes(ctx, v), 0)
    }

    fun isPaused(ctx: Context, slug: String): Boolean =
        prefs(ctx).getBoolean("${slug}_pause", false)
}

/** Aksi Pause/Lanjut/Batal dari notifikasi unduhan. */
class MurottalDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slug = intent.getStringExtra("slug") ?: return
        val v = Murottal.version(slug)
        when (intent.action) {
            "my.id.nurqalam.DL_PAUSE" -> Murottal.pause(context, v)
            "my.id.nurqalam.DL_RESUME" -> Murottal.enqueue(context, v)
            "my.id.nurqalam.DL_CANCEL" -> Murottal.cancel(context, v)
        }
    }
}

/**
 * Unduhan murottal full per versi: WorkManager foreground, notifikasi
 * gaya Chrome (nama, persen, ukuran, kecepatan, sisa waktu,
 * Pause/Lanjut/Batal), resume nyata via Range dari file .part.
 */
class MurottalDownloadWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {

    private val nm = ctx.getSystemService(NotificationManager::class.java)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val slug = inputData.getString("slug") ?: return@withContext Result.failure()
        val v = Murottal.version(slug)
        val ctx = applicationContext
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL, "Unduhan NurQalam", NotificationManager.IMPORTANCE_LOW))
        setForeground(foregroundInfo(v, 0, 0, 0, paused = false))
        var totalBytes = Murottal.downloadedBytes(ctx, v)
        try {
            for (surah in 1..114) {
                if (isStopped) {
                    Murottal.setState(ctx, slug, "idle",
                        Murottal.downloadedCount(ctx, v), totalBytes, 0)
                    return@withContext Result.success()
                }
                while (Murottal.isPaused(ctx, slug)) {
                    Murottal.setState(ctx, slug, "paused",
                        Murottal.downloadedCount(ctx, v), totalBytes, 0)
                    setForeground(foregroundInfo(v,
                        Murottal.downloadedCount(ctx, v), totalBytes, 0, paused = true))
                    delay(800)
                    if (isStopped) return@withContext Result.success()
                }
                Murottal.setState(ctx, slug, "running",
                    Murottal.downloadedCount(ctx, v), totalBytes, 0)
                val dest = Murottal.localFile(ctx, v, surah)
                if (dest.exists() && dest.length() > 10_000) continue
                val part = File(dest.parentFile, dest.name + ".part")
                var startAt = if (part.exists()) part.length() else 0L
                var attempt = 0
                while (true) {
                    try {
                        val conn = URL(Murottal.streamUrl(v, surah))
                            .openConnection() as HttpURLConnection
                        conn.connectTimeout = 20_000; conn.readTimeout = 30_000
                        if (startAt > 0) conn.setRequestProperty("Range", "bytes=$startAt-")
                        conn.connect()
                        if (conn.responseCode == 200 && startAt > 0) {
                            startAt = 0; part.delete()
                        }
                        val t0 = System.currentTimeMillis()
                        var got = 0L
                        conn.inputStream.use { input ->
                            FileOutputStream(part, startAt > 0).use { out ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    if (isStopped) return@withContext Result.success()
                                    if (Murottal.isPaused(ctx, slug)) break
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    out.write(buf, 0, n); got += n
                                    val elapsed = (System.currentTimeMillis() - t0)
                                        .coerceAtLeast(1)
                                    val speed = got * 1000 / elapsed
                                    val done = Murottal.downloadedCount(ctx, v)
                                    Murottal.setState(ctx, slug, "running", done,
                                        totalBytes + got, speed)
                                    setForeground(foregroundInfo(v, done,
                                        totalBytes + got, speed, paused = false))
                                }
                            }
                        }
                        if (Murottal.isPaused(ctx, slug)) {
                            totalBytes = Murottal.downloadedBytes(ctx, v)
                            break
                        }
                        part.renameTo(dest)
                        totalBytes = Murottal.downloadedBytes(ctx, v)
                        break
                    } catch (e: Exception) {
                        attempt++
                        if (attempt >= 3) throw e
                        delay(1500L * attempt)
                        startAt = if (part.exists()) part.length() else 0L
                    }
                }
            }
            val done = Murottal.downloadedCount(ctx, v)
            val complete = done >= 114
            Murottal.setState(ctx, slug, if (complete) "done" else "paused",
                done, totalBytes, 0)
            if (complete) notifyDone(v, totalBytes)
            Result.success()
        } catch (e: Exception) {
            Murottal.setState(ctx, slug, "failed",
                Murottal.downloadedCount(ctx, v), totalBytes, 0)
            notifyFailed(v)
            Result.failure()
        }
    }

    private fun actionIntent(action: String, slug: String, code: Int): PendingIntent {
        val intent = Intent(applicationContext, MurottalDownloadReceiver::class.java)
            .setAction(action).putExtra("slug", slug)
        return PendingIntent.getBroadcast(applicationContext, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun foregroundInfo(v: MurottalVersion, done: Int, bytes: Long,
                               speed: Long, paused: Boolean): ForegroundInfo {
        val pct = done * 100 / 114
        val eta = if (speed > 0 && done in 1..113) {
            val avg = bytes / done.coerceAtLeast(1)
            val remainSec = avg * (114 - done) / speed
            " • sisa ~${remainSec / 60} mnt"
        } else ""
        val text = if (paused) "Dijeda • $done/114 surah • ${mb(bytes)}"
            else "$pct% • $done/114 surah • ${mb(bytes)}" +
                (if (speed > 0) " • ${mb(speed)}/dtk$eta" else "")
        val open = PendingIntent.getActivity(applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_lucide_download)
            .setContentTitle("Murottal ${v.label} — ${v.qari}")
            .setContentText(text)
            .setSubText("NurQalam")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(114, done, false)
            .addAction(R.drawable.ic_lucide_pause,
                if (paused) "Lanjut" else "Pause",
                actionIntent(
                    if (paused) "my.id.nurqalam.DL_RESUME" else "my.id.nurqalam.DL_PAUSE",
                    v.slug, 11))
            .addAction(R.drawable.ic_lucide_x, "Batal",
                actionIntent("my.id.nurqalam.DL_CANCEL", v.slug, 12))
            .build()
        return if (Build.VERSION.SDK_INT >= 34)
            ForegroundInfo(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(NOTIF_ID, notif)
    }

    private fun notifyDone(v: MurottalVersion, bytes: Long) {
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_lucide_check)
            .setContentTitle("Murottal ${v.label} selesai")
            .setContentText("114 surah • ${mb(bytes)} • siap offline")
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID + 1, notif)
    }

    private fun notifyFailed(v: MurottalVersion) {
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_lucide_download)
            .setContentTitle("Unduhan murottal ${v.label} gagal")
            .setContentText("Ketuk Lanjut di aplikasi untuk meneruskan dari posisi terakhir.")
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID + 1, notif)
    }

    private fun mb(bytes: Long): String =
        if (bytes >= 1024 * 1024) "%.1f MB".format(bytes / 1048576.0)
        else "%.0f KB".format(bytes / 1024.0)

    companion object {
        private const val CHANNEL = "unduhan_nurqalam"
        private const val NOTIF_ID = 88
    }
}
