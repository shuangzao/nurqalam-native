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
 * Katalog murottal utuh per surah.
 * Anak: persis halaman IslamDownload 125665, Muhammad Thaha al-Junaid,
 * hanya 61 file nyata (60 surah utuh + Ayat Kursi), bukan 114.
 * Remaja: Fatih Seferagic MP3 Archive.org. 30 Juz: Mishary MP3
 * Islamic Network CDN. Semua MP3 + HTTP Range teruji; Hugging Face
 * Opus hanya fallback terakhir karena lambat/timeout di HP.
 * R2 belum: connector Cloudflare 403 insufficient_scope workers-r2.
 */
data class MurottalVersion(
    val slug: String, val label: String, val qari: String, val folder: String
) {
    val total: Int get() = if (slug == "anak") 61 else 114
}

object Murottal {
    val versions = listOf(
        MurottalVersion("anak", "Anak", "Muhammad Thaha al-Junaid",
            "Muhammad Siddiq Al Minshawi (Kids)"),
        MurottalVersion("fatih", "Remaja", "Fatih Seferagic",
            "Fatih Seferagic (Murattal)"),
        MurottalVersion("30juz", "30 Juz", "Mishary Rashid Al-Afasy",
            "Mishari Rashid Al Afasy (Murattal)")
    )

    private val kidsFiles = mapOf(
1 to "001_Al-Fatihah.mp3",
2 to "002_Al-Baqarah-255_ayat_Kursi.mp3",
12 to "012_Yusuf.mp3",
46 to "046_Al-Ahqaf.mp3",
47 to "047_Muhammad.mp3",
48 to "048_Al-Fath.mp3",
49 to "049_Al-Hujurat.mp3",
50 to "050_Qaf.mp3",
51 to "051_Az-Zariyat.mp3",
52 to "052_At-Tur.mp3",
53 to "053_An-Najm.mp3",
54 to "054_Al-Qamar.mp3",
55 to "055_Ar-Rahman.mp3",
56 to "056_Al-Waqiah.mp3",
57 to "057_Al-Hadid.mp3",
67 to "067_AlMulk.mp3",
68 to "068_Al-Qalam.mp3",
69 to "069_Al-Haqqah.mp3",
70 to "070_Al-Maarij.mp3",
71 to "071_Nuh.mp3",
72 to "072_Al-Jin.mp3",
73 to "073_Al-Muzammil.mp3",
74 to "074_Al-Muddatstsir.mp3",
75 to "075_Al-Qiyamah.mp3",
76 to "076_Al-Insan.mp3",
77 to "077_Al-Mursalat.mp3",
78 to "078_An-Naba.mp3",
79 to "079_An-Naziat.mp3",
80 to "080_Abasa.mp3",
81 to "081_At-Takwir.mp3",
82 to "082_Al-Infitar.mp3",
83 to "083_Al-Mutaffifin.mp3",
84 to "084_Al-Insyiqaq.mp3",
85 to "085_Al-Buruj.mp3",
86 to "086_At-Tariq.mp3",
87 to "087_Al-Ala.mp3",
88 to "088_Al-Ghasiyah.mp3",
89 to "089_Al-Fajr.mp3",
90 to "090_Al-Balad.mp3",
91 to "091_As-ySyams.mp3",
92 to "092_Al-Lail.mp3",
93 to "093_Adh-Dhuha.mp3",
94 to "094_Al-Insyirah.mp3",
95 to "095_At-Tin.mp3",
97 to "097_Al-Qadr.mp3",
98 to "098_Al-Bayyinah.mp3",
99 to "099_Az-Zalzalah.mp3",
100 to "100_Al-Adiyat.mp3",
101 to "101_Al-Qariah.mp3",
102 to "102_At-Takatsur.mp3",
103 to "103_Al-Ashr.mp3",
104 to "104_Al-Humazah.mp3",
105 to "105_Al-Fil.mp3",
107 to "107_Al-Maun.mp3",
108 to "108_Al-Kautsar.mp3",
109 to "109_Al-Kafirun.mp3",
110 to "110_An-Nasr.mp3",
111 to "111_Al-Lahab.mp3",
112 to "112_Al-Ikhlas.mp3",
113 to "113_Al-Falaq.mp3",
114 to "114_An-Nas.mp3"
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

    fun available(v: MurottalVersion, surah: Int): Boolean =
        if (v.slug == "anak") kidsFiles.containsKey(surah) else surah in 1..114

    fun availableSurahs(v: MurottalVersion): List<Int> =
        if (v.slug == "anak") kidsFiles.keys.sorted() else (1..114).toList()

    fun nextAvailable(v: MurottalVersion, surah: Int, delta: Int): Int {
        val list = availableSurahs(v)
        val idx = list.indexOf(surah)
        if (idx < 0) return list.firstOrNull { if (delta > 0) it > surah else it < surah }
            ?: if (delta > 0) list.first() else list.last()
        return list[(idx + delta).mod(list.size)]
    }

    /** Sumber utama MP3 yang teruji Range 206. Null bila tidak tersedia. */
    fun streamUrl(v: MurottalVersion, surah: Int): String? {
        val nn = "%03d".format(surah)
        return when (v.slug) {
            "anak" -> kidsFiles[surah]?.let {
                "https://islamdownload.net/r/123862/v2/$it"
            }
            "fatih" -> "https://archive.org/download/fatih-seferagicQuran/$nn.mp3"
            else -> "https://cdn.islamic.network/quran/audio-surah/128/ar.alafasy/$surah.mp3"
        }
    }

    /** Fallback terakhir Opus dataset; lambat, hanya bila MP3 gagal. */
    fun fallbackUrl(v: MurottalVersion, surah: Int): String? {
        if (!available(v, surah)) return null
        val nn = "%03d".format(surah)
        val path = "${v.folder}/Full Surah/$nn/$nn.opus"
        val encoded = path.split("/").joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        return "https://huggingface.co/datasets/zaibihsn/" +
            "Quranic-Recitation-Data/resolve/main/$encoded"
    }

    fun streamUrls(v: MurottalVersion, surah: Int): List<String> =
        listOfNotNull(streamUrl(v, surah), fallbackUrl(v, surah)).distinct()

    fun dir(ctx: Context, v: MurottalVersion): File =
        File(ctx.filesDir, "murottal/${v.slug}").apply { mkdirs() }

    fun localFile(ctx: Context, v: MurottalVersion, surah: Int): File =
        File(dir(ctx, v), "%03d.mp3".format(surah))

    fun downloadedCount(ctx: Context, v: MurottalVersion): Int =
        availableSurahs(v).count { localFile(ctx, v, it).let { f -> f.exists() && f.length() > 10_000 } }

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

    fun enqueueSurah(ctx: Context, v: MurottalVersion, surah: Int) {
        if (!available(v, surah)) return
        prefs(ctx).edit().putInt("${v.slug}_${surah}_pct", 0).apply()
        val req = OneTimeWorkRequestBuilder<MurottalDownloadWorker>()
            .setInputData(workDataOf("slug" to v.slug, "surah" to surah))
            .addTag("murottal_${v.slug}_$surah").build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "murottal_${v.slug}_$surah", ExistingWorkPolicy.KEEP, req)
    }

    fun surahPct(ctx: Context, v: MurottalVersion, surah: Int): Int =
        prefs(ctx).getInt("${v.slug}_${surah}_pct", -1)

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
        val onlySurah = inputData.getInt("surah", 0)
        val v = Murottal.version(slug)
        val ctx = applicationContext
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL, "Unduhan NurQalam", NotificationManager.IMPORTANCE_LOW))
        setForeground(foregroundInfo(v, 0, 0, 0, paused = false))
        var totalBytes = Murottal.downloadedBytes(ctx, v)
        try {
            for (surah in if (onlySurah > 0) listOf(onlySurah) else Murottal.availableSurahs(v)) {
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
                        val conn = URL(Murottal.streamUrl(v, surah) ?: throw IllegalStateException("tidak tersedia"))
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
                                    val totalLen = conn.contentLengthLong + startAt
                                    if (onlySurah > 0 && totalLen > 0) {
                                        Murottal.prefs(ctx).edit().putInt(
                                            "${slug}_${surah}_pct",
                                            ((startAt + got) * 100 / totalLen).toInt()
                                                .coerceIn(0, 99)).apply()
                                    }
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
                        Murottal.prefs(ctx).edit()
                            .putInt("${slug}_${surah}_pct", 100).apply()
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
            val complete = done >= v.total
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
        val pct = done * 100 / v.total
        val eta = if (speed > 0 && done in 1 until v.total) {
            val avg = bytes / done.coerceAtLeast(1)
            val remainSec = avg * (v.total - done) / speed
            " • sisa ~${remainSec / 60} mnt"
        } else ""
        val text = if (paused) "Dijeda • $done/${v.total} surah • ${mb(bytes)}"
            else "$pct% • $done/${v.total} surah • ${mb(bytes)}" +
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
            .setProgress(v.total, done, false)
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
            .setContentText("${v.total} file • ${mb(bytes)} • siap offline")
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
