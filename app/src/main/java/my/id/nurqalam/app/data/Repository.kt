package my.id.nurqalam.app.data

import android.content.Context
import my.id.nurqalam.app.domain.Ayat
import my.id.nurqalam.app.domain.PrayerDay
import my.id.nurqalam.app.domain.Surah
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Repository @javax.inject.Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val ctx: Context
) {
    private val prefs = ctx.getSharedPreferences("nurqalam", Context.MODE_PRIVATE)

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "NurQalam/1.0")
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    fun prayerDay(lat: Double, lon: Double): PrayerDay {
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        val key = "prayer_${date}_${"%.2f".format(lat)}_${"%.2f".format(lon)}"
        val raw = try {
            // Retrofit (ekosistem Kotlin) untuk API jadwal sholat Aladhan
            val body = PrayerApi.service.timings(date, lat, lon).execute().body()
                ?: throw IllegalStateException("Respons kosong")
            body.toString().also { prefs.edit().putString(key, it).apply() }
        } catch (e: Exception) {
            prefs.getString(key, null) ?: throw e
        }
        val data = JSONObject(raw).getJSONObject("data")
        val t = data.getJSONObject("timings")
        val hijri = data.getJSONObject("date").getJSONObject("hijri")
        val names = listOf(
            "Imsak" to "Imsak", "Fajr" to "Subuh", "Sunrise" to "Syuruq", "Dhuhr" to "Dzuhur",
            "Asr" to "Ashar", "Maghrib" to "Maghrib", "Isha" to "Isya"
        )
        return PrayerDay(
            hijri = "${hijri.getString("day")} ${hijri.getJSONObject("month").getString("en")} ${hijri.getString("year")} H",
            gregorian = data.getJSONObject("date").getString("readable"),
            times = names.map { (k, label) -> label to t.getString(k).take(5) }
        )
    }

    // ── Qur'an 100% offline ──────────────────────────────────────────────
    // Data lengkap diunduh SEKALI dari repo aset khusus, sesudah itu
    // tidak pernah hit server lagi untuk konten Qur'an.
    // Folder khusus app-private (internal storage): tidak terbaca file manager.
    private val assetsDir get() = java.io.File(ctx.filesDir, "assets_private")
        .apply { mkdirs() }
    private val quranFile get() = java.io.File(assetsDir, "quran.json")
    fun hasOfflineQuran(): Boolean = quranFile.exists() && quranFile.length() > 1_000_000

    /**
     * Unduh konten teks Al-Qur'an dengan progres byte REAL
     * (done, total) untuk UI. Verifikasi ukuran sebelum disimpan;
     * gagal = exception, file lama tidak dirusak.
     */
    fun downloadContent(onProgress: (done: Long, total: Long) -> Unit) {
        if (hasOfflineQuran()) {
            val size = quranFile.length(); onProgress(size, size); return
        }
        val tmp = java.io.File(assetsDir, "quran.json.tmp")
        val c = URL(
            "https://raw.githubusercontent.com/shuangzao/nurqalam-assets/main/quran.json"
        ).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", "NurQalam/1.0")
        check(c.responseCode in 200..299) { "Server menjawab ${c.responseCode}" }
        val total = c.contentLengthLong
        var done = 0L
        onProgress(0, total)
        c.inputStream.use { input ->
            tmp.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    output.write(buf, 0, n); done += n
                    onProgress(done, total)
                }
            }
        }
        check(done > 1_000_000) { "Unduhan data Qur'an tidak lengkap ($done byte)" }
        check(total <= 0 || done == total) {
            "Unduhan terputus: $done dari $total byte"
        }
        if (quranFile.exists()) quranFile.delete()
        check(tmp.renameTo(quranFile)) { "Gagal menyimpan data Qur'an" }
        onProgress(done, if (total > 0) total else done)
    }

    private fun quranJson(): JSONObject {
        if (!hasOfflineQuran()) downloadContent { _, _ -> }
        return JSONObject(quranFile.readText())
    }

    private fun parseSurah(o: JSONObject) = Surah(
        o.getInt("nomor"), o.getString("nama"), o.getString("namaLatin"),
        o.getInt("jumlahAyat"), o.getString("arti"), o.getString("tempatTurun"),
        o.optString("deskripsi")
    )

    fun surahList(): List<Surah> {
        val arr = quranJson().getJSONArray("surah")
        return (0 until arr.length()).map { parseSurah(arr.getJSONObject(it)) }
    }

    fun ayatList(nomor: Int): Pair<Surah, List<Ayat>> {
        val arr = quranJson().getJSONArray("surah")
        val o = (0 until arr.length()).map { arr.getJSONObject(it) }
            .first { it.getInt("nomor") == nomor }
        val ayatArr = o.getJSONArray("ayat")
        val ayat = (0 until ayatArr.length()).map {
            val a = ayatArr.getJSONArray(it)
            Ayat(a.getInt(0), a.getString(1), a.getString(2), a.getString(3),
                a.optString(4))
        }
        return parseSurah(o) to ayat
    }

    /** File audio ayat di cache lokal; null bila belum pernah diunduh. */
    fun cachedAyahAudio(surah: Int, ayat: Int): java.io.File? {
        val f = java.io.File(assetsDir, "audio/${surah}_$ayat.mp3")
        return if (f.exists() && f.length() > 1000) f else null
    }

    fun audioCount(): Int =
        java.io.File(assetsDir, "audio").listFiles { f -> f.name.endsWith(".mp3") }
            ?.size ?: 0

    fun assetsComplete(): Boolean = hasOfflineQuran() && audioCount() >= 6236

    /**
     * Unduh SEMUA aset sekali: teks Qur'an + murottal per ayat versi kecil
     * 64 kbps. Resumable: yang sudah ada dilewati. Progres dilaporkan
     * sebagai (percent, detail, label) agar UI selalu bergerak & jelas.
     * Gagal sebagian = exception (tidak diklaim selesai).
     */
    fun downloadAllAssets(onProgress: (percent: Int, detail: String, label: String) -> Unit) {
        if (!hasOfflineQuran()) {
            downloadContent { done, total ->
                val pct = if (total > 0) (done * 100 / total).toInt() else 0
                onProgress(pct,
                    "%.1f dari %.1f MB".format(done / 1048576.0, total / 1048576.0)
                        .replace('.', ','),
                    "Mengunduh teks Al-Qur'an 114 surah…")
            }
        }
        val json = quranJson()
        val surahs = json.getJSONArray("surah")
        var global = 0
        var done = audioCount()
        var gagal = 0
        onProgress(done * 100 / 6236, "$done dari 6.236 ayat",
            "Menyiapkan audio murottal…")
        for (i in 0 until surahs.length()) {
            val surah = surahs.getJSONObject(i)
            val nomor = surah.getInt("nomor")
            val ayatArr = surah.getJSONArray("ayat")
            for (j in 0 until ayatArr.length()) {
                global++
                val ayat = ayatArr.getJSONArray(j).getInt(0)
                if (cachedAyahAudio(nomor, ayat) != null) continue
                val url = "https://cdn.islamic.network/quran/audio/64/ar.alafasy/$global.mp3"
                val ok = runCatching { downloadAyahAudio(nomor, ayat, url) }.isSuccess
                if (ok) done++ else gagal++
                if ((done + gagal) % 5 == 0 || done >= 6236) {
                    onProgress(done * 100 / 6236, "$done dari 6.236 ayat",
                        "Audio ${surah.getString("namaLatin")} ayat $ayat" +
                            if (gagal > 0) " • $gagal gagal, akan diulang" else "")
                }
            }
        }
        check(audioCount() >= 6236) {
            "${6236 - audioCount()} audio belum terunduh. " +
                "Tekan Unduh lagi untuk melanjutkan, yang sudah ada tidak diulang."
        }
        onProgress(100, "6.236 dari 6.236 ayat", "Selesai")
    }

    /** Unduh audio ayat sekali ke cache, sesudah itu offline. */
    fun downloadAyahAudio(surah: Int, ayat: Int, url: String): java.io.File {
        cachedAyahAudio(surah, ayat)?.let { return it }
        val dir = java.io.File(assetsDir, "audio").apply { mkdirs() }
        val tmp = java.io.File(dir, "${surah}_$ayat.tmp")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", "NurQalam/1.0")
        check(c.responseCode in 200..299) { "Audio server ${c.responseCode}" }
        c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
        check(tmp.length() > 1000) { "Audio ayat tidak lengkap" }
        val dest = java.io.File(dir, "${surah}_$ayat.mp3")
        if (dest.exists()) dest.delete()
        check(tmp.renameTo(dest)) { "Gagal menyimpan audio ayat" }
        return dest
    }

    // Bookmark ayat di Room (migrasi sekali dari SharedPreferences lama)
    private val db by lazy { BookmarkDb.get(ctx) }
    fun bookmarkKeys(): List<String> {
        val lama = prefs.getString("bookmarks", "") ?: ""
        if (lama.isNotBlank()) {
            lama.split(";").filter { it.isNotBlank() }
                .forEach { db.dao().insert(BookmarkEntity(it)) }
            prefs.edit().remove("bookmarks").apply()
        }
        return db.dao().all().map { it.key }
    }
    fun addBookmark(key: String): Boolean {
        if (bookmarkKeys().contains(key)) return false
        db.dao().insert(BookmarkEntity(key)); return true
    }

    /** Mode uji coba Lock Ramadhan, default AKTIF sekarang. */
    fun ramadhanTrial(): Boolean = prefs.getBoolean("ramadhan_trial", true)
    fun setRamadhanTrial(v: Boolean) =
        prefs.edit().putBoolean("ramadhan_trial", v).apply()
    fun ramadhanLockActive(): Boolean =
        my.id.nurqalam.app.domain.RamadhanLock.isActive(ramadhanTrial())

    fun trackerGet(key: String): Boolean = prefs.getBoolean(key, false)
    fun trackerSet(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()
    fun intGet(key: String, def: Int = 0) = prefs.getInt(key, def)
    fun intSet(key: String, v: Int) = prefs.edit().putInt(key, v).apply()
    fun strGet(key: String): String? = prefs.getString(key, null)
    fun strSet(key: String, v: String) = prefs.edit().putString(key, v).apply()
}
