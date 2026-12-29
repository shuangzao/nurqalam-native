package my.id.nurqalam.app.data

import android.content.Context
import my.id.nurqalam.app.domain.Ayat
import my.id.nurqalam.app.domain.PrayerDay
import my.id.nurqalam.app.domain.Surah
import org.json.JSONArray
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

    private fun prayerKey(lat: Double, lon: Double): String {
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        return "prayer_${date}_${"%.2f".format(lat)}_${"%.2f".format(lon)}"
    }

    private fun parsePrayerDay(raw: String): PrayerDay {
        val data = JSONObject(raw).getJSONObject("data")
        val t = data.getJSONObject("timings")
        val hijri = data.getJSONObject("date").getJSONObject("hijri")
        val names = listOf(
            "Imsak" to "Imsak", "Fajr" to "Subuh", "Sunrise" to "Syuruq",
            "Dhuhr" to "Dzuhur", "Asr" to "Ashar", "Maghrib" to "Maghrib",
            "Isha" to "Isya"
        )
        return PrayerDay(
            hijri = "${hijri.getString("day")} " +
                "${hijri.getJSONObject("month").getString("en")} " +
                "${hijri.getString("year")} H",
            gregorian = data.getJSONObject("date").getString("readable"),
            times = names.map { (k, label) -> label to t.getString(k).take(5) }
        )
    }

    /** Jadwal hari ini dari cache lokal saja — instan, tanpa jaringan. */
    fun cachedPrayerDay(lat: Double, lon: Double): PrayerDay? =
        prefs.getString(prayerKey(lat, lon), null)
            ?.let { runCatching { parsePrayerDay(it) }.getOrNull() }

    /** Umur cache jadwal (ms); Long.MAX_VALUE bila belum ada. */
    fun prayerCacheAgeMs(lat: Double, lon: Double): Long {
        val at = prefs.getLong(prayerKey(lat, lon) + "_at", 0L)
        return if (at <= 0L) Long.MAX_VALUE
            else (System.currentTimeMillis() - at).coerceAtLeast(0L)
    }

    /**
     * Cache-first: bila cache hari ini ada dan tidak dipaksa refresh,
     * langsung kembali tanpa fetch. Refresh jaringan hanya saat
     * [forceRefresh] (background, berkala) atau cache kosong.
     */
    fun prayerDay(lat: Double, lon: Double, forceRefresh: Boolean = false): PrayerDay {
        val key = prayerKey(lat, lon)
        if (!forceRefresh) cachedPrayerDay(lat, lon)?.let { return it }
        val date = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        val raw = try {
            val body = PrayerApi.service.timings(date, lat, lon).execute().body()
                ?: throw IllegalStateException("Respons kosong")
            body.toString().also {
                prefs.edit().putString(key, it)
                    .putLong(key + "_at", System.currentTimeMillis()).apply()
            }
        } catch (e: Exception) {
            prefs.getString(key, null) ?: throw e
        }
        return parsePrayerDay(raw)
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
        // Cache parse 3,8 MB: buka surah berikutnya instan, tidak
        // parse ulang tiap klik (penyebab lag parah).
        val stamp = quranFile.length() to quranFile.lastModified()
        cachedQuran?.let { if (cachedStamp == stamp) return it }
        return synchronized(parseLock) {
            cachedQuran?.takeIf { cachedStamp == stamp }
                ?: JSONObject(quranFile.readText()).also {
                    cachedQuran = it; cachedStamp = stamp
                    cachedSurahs = null; cachedAyat.clear(); cachedSearchIndex = null
                }
        }
    }

    private fun parseSurah(o: JSONObject) = Surah(
        o.getInt("nomor"), o.getString("nama"), o.getString("namaLatin"),
        o.getInt("jumlahAyat"), o.getString("arti"), o.getString("tempatTurun"),
        o.optString("deskripsi")
    )

    // ── Hadits offline: diunduh sekali seperti konten Qur'an ────────────
    private val haditsFile get() = java.io.File(assetsDir, "hadits.json")
    fun hasOfflineHadith(): Boolean =
        haditsFile.exists() && haditsFile.length() > 50_000

    data class HadithItem(
        val kitab: String, val nomor: Int, val arab: String, val arti: String
    )

    /**
     * Unduh hadits 9 kitab (300 pertama tiap kitab, Arab + terjemahan
     * Indonesia) dari API hadits publik, simpan di folder app-private.
     * Sesudah itu 100% offline. Progres per kitab dilaporkan ke UI.
     */
    fun downloadHadith(onProgress: (percent: Int, label: String) -> Unit) {
        if (hasOfflineHadith()) { onProgress(100, "Hadits sudah terunduh"); return }
        // Satu file dari repo aset (host sama dengan konten Qur'an yang
        // terbukti jalan) — API hadits lama mati/SSL handshake gagal.
        val tmp = java.io.File(assetsDir, "hadits.json.tmp")
        try {
            val c = URL(
                "https://raw.githubusercontent.com/shuangzao/nurqalam-assets/main/hadits.json"
            ).openConnection() as HttpURLConnection
            c.connectTimeout = 20000; c.readTimeout = 60000
            c.setRequestProperty("User-Agent", "NurQalam/1.0")
            check(c.responseCode in 200..299) { "server" }
            val total = c.contentLengthLong
            var done = 0L
            onProgress(0, "Mengunduh hadits 9 kitab…")
            c.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        output.write(buf, 0, n); done += n
                        if (total > 0) onProgress(
                            (done * 100 / total).toInt().coerceIn(0, 99),
                            "Mengunduh hadits 9 kitab…"
                        )
                    }
                }
            }
            check(done > 1_000_000) { "tidak lengkap" }
            check(total <= 0 || done == total) { "terputus" }
            val count = JSONObject(tmp.readText())
                .optJSONArray("hadits")?.length() ?: 0
            check(count > 500) { "tidak lengkap" }
            if (haditsFile.exists()) haditsFile.delete()
            check(tmp.renameTo(haditsFile)) { "simpan" }
            onProgress(100, "$count hadits tersimpan offline")
        } catch (e: Exception) {
            tmp.delete()
            // Pesan manusia, bukan error mentah (SSL/socket) ke user.
            throw IllegalStateException(
                "Unduhan hadits gagal. Periksa koneksi internet, lalu coba lagi."
            )
        }
    }

    fun hadithList(): List<HadithItem> {
        cachedHadith?.let { return it }
        if (!hasOfflineHadith()) downloadHadith { _, _ -> }
        return synchronized(parseLock) {
            cachedHadith ?: run {
                val arr = JSONObject(haditsFile.readText()).getJSONArray("hadits")
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    HadithItem(o.getString("kitab"), o.getInt("nomor"),
                        o.optString("arab"), o.optString("arti"))
                }.also {
                    cachedHadith = it
                    cachedHadithIndex = it.map { h ->
                        "${h.arti} ${h.kitab} ${h.nomor}".lowercase()
                    }
                }
            }
        }
    }

    fun hadithIndex(): List<String> {
        hadithList()
        return cachedHadithIndex ?: emptyList()
    }

    /** Prewarm parse/index data besar yang sudah offline; tidak mengunduh. */
    fun prewarmData() {
        runCatching { if (hasOfflineQuran()) { surahList(); searchIndex() } }
        runCatching { if (hasOfflineHadith()) hadithList() }
    }

    data class AyatHitData(
        val surah: Int, val ayat: Int, val nama: String, val teks: String,
        val cari: String = ""
    )

    private fun searchIndex(): List<AyatHitData> {
        cachedSearchIndex?.let { return it }
        return synchronized(parseLock) {
            cachedSearchIndex ?: run {
                val arr = quranJson().getJSONArray("surah")
                val out = ArrayList<AyatHitData>(6236)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val nomor = o.getInt("nomor")
                    val nama = o.getString("namaLatin")
                    val ayat = o.getJSONArray("ayat")
                    for (j in 0 until ayat.length()) {
                        val a = ayat.getJSONArray(j)
                        out += AyatHitData(nomor, a.getInt(0), nama, a.getString(3),
                            (nama + " " + a.getString(2) + " " + a.getString(3)).lowercase())
                    }
                }
                out.also { cachedSearchIndex = it }
            }
        }
    }

    /** Cari ayat offline dari index memori, hasil dibatasi 50. */
    fun searchAyat(keyword: String): List<AyatHitData> {
        val q = keyword.trim().lowercase()
        if (q.length < 2) return emptyList()
        val out = ArrayList<AyatHitData>(50)
        for (hit in searchIndex()) {
            if (hit.cari.contains(q)) {
                out += hit
                if (out.size >= 50) break
            }
        }
        return out
    }

    fun surahList(): List<Surah> {
        cachedSurahs?.let { return it }
        val arr = quranJson().getJSONArray("surah")
        return (0 until arr.length()).map { parseSurah(arr.getJSONObject(it)) }
            .also { cachedSurahs = it }
    }

    /** Satu ayat untuk preview bookmark, dari cache JSON. */
    fun ayatSatu(surahNomor: Int, ayatNomor: Int): Ayat? = runCatching {
        ayatList(surahNomor).second.firstOrNull { it.nomor == ayatNomor }
    }.getOrNull()

    fun ayatList(nomor: Int): Pair<Surah, List<Ayat>> {
        synchronized(parseLock) { cachedAyat[nomor]?.let { return it } }
        val arr = quranJson().getJSONArray("surah")
        val o = (0 until arr.length()).map { arr.getJSONObject(it) }
            .first { it.getInt("nomor") == nomor }
        val ayatArr = o.getJSONArray("ayat")
        val ayat = (0 until ayatArr.length()).map {
            val a = ayatArr.getJSONArray(it)
            Ayat(a.getInt(0), a.getString(1), a.getString(2), a.getString(3),
                a.optString(4))
        }
        return (parseSurah(o) to ayat).also {
            synchronized(parseLock) {
                cachedAyat[nomor] = it
                while (cachedAyat.size > 4) {
                    val first = cachedAyat.keys.firstOrNull() ?: break
                    if (first == nomor) break
                    cachedAyat.remove(first)
                }
            }
        }
    }

    /**
     * Tafsir Kemenag per ayat (equran.id), diunduh sekali per surah
     * lalu cache offline di folder app-private.
     */
    fun tafsirAyat(surahNomor: Int, ayatNomor: Int): String {
        cachedTafsir["$surahNomor:$ayatNomor"]?.let { return it }
        val file = java.io.File(assetsDir, "tafsir_$surahNomor.json")
        val raw = if (file.exists() && file.length() > 200) file.readText()
            else get("https://equran.id/api/v2/tafsir/$surahNomor")
                .also { file.writeText(it) }
        val arr = JSONObject(raw).getJSONObject("data")
            .getJSONArray("tafsir")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optInt("ayat") == ayatNomor) {
                return o.optString("teks").also {
                    cachedTafsir["$surahNomor:$ayatNomor"] = it
                }
            }
        }
        return ""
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
    fun downloadAllAssets(shouldStop: () -> Boolean = { false }, onProgress: (percent: Float, detail: String, label: String) -> Unit) {
        if (!hasOfflineQuran()) {
            downloadContent { done, total ->
                val pct = if (total > 0) done * 100f / total else 0f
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
        onProgress(done * 100f / 6236, "$done dari 6.236 ayat",
            "Menyiapkan audio murottal…")
        for (i in 0 until surahs.length()) {
            val surah = surahs.getJSONObject(i)
            val nomor = surah.getInt("nomor")
            val ayatArr = surah.getJSONArray("ayat")
            for (j in 0 until ayatArr.length()) {
                if (shouldStop()) throw java.util.concurrent.CancellationException(
                    "Unduhan dihentikan pengguna")
                global++
                val ayat = ayatArr.getJSONArray(j).getInt(0)
                if (cachedAyahAudio(nomor, ayat) != null) continue
                val url = "https://cdn.islamic.network/quran/audio/64/ar.alafasy/$global.mp3"
                val ok = runCatching { downloadAyahAudio(nomor, ayat, url) }.isSuccess
                if (ok) done++ else gagal++
                if ((done + gagal) % 5 == 0 || done >= 6236) {
                    onProgress(done * 100f / 6236, "$done dari 6.236 ayat",
                        "Audio ${surah.getString("namaLatin")} ayat $ayat" +
                            if (gagal > 0) " • $gagal gagal, akan diulang" else "")
                }
            }
        }
        check(audioCount() >= 6236) {
            "${6236 - audioCount()} audio belum terunduh. " +
                "Tekan Unduh lagi untuk melanjutkan, yang sudah ada tidak diulang."
        }
        onProgress(100f, "6.236 dari 6.236 ayat", "Selesai")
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

    // ── Audio adzan pilihan (Opus, unduh yang dipakai saja) ─────────────
    data class AdhanItem(
        val id: String, val nama: String, val subuh: Boolean, val kb: Int
    ) {
        val url: String
            get() = "https://raw.githubusercontent.com/shuangzao/" +
                "nurqalam-assets/main/adzan/$id.opus"
    }

    companion object {
        @Volatile private var cachedQuran: JSONObject? = null
        @Volatile private var cachedStamp: Pair<Long, Long>? = null
        @Volatile private var cachedSurahs: List<Surah>? = null
        @Volatile private var cachedHadith: List<HadithItem>? = null
        @Volatile private var cachedHadithIndex: List<String>? = null
        @Volatile private var cachedSearchIndex: List<AyatHitData>? = null
        private val parseLock = Any()
        private val cachedAyat = LinkedHashMap<Int, Pair<Surah, List<Ayat>>>()
        private val cachedTafsir = java.util.concurrent.ConcurrentHashMap<String, String>()
        val ADHAN_CATALOG = listOf(
            AdhanItem("makkah", "Makkah — Masjidil Haram", false, 698),
            AdhanItem("mesir", "Mesir", false, 695),
            AdhanItem("malaysia", "Malaysia", false, 774),
            AdhanItem("misyari-rasyid", "Misyari Rasyid Al-Afasi", false, 1039),
            AdhanItem("turki", "Turki", false, 824),
            AdhanItem("al-luhaidan", "Muhammad Al-Luhaidan", false, 402),
            AdhanItem("abdul-basith", "Abdul Basith", false, 903),
            AdhanItem("ahmad-nafees", "Ahmad Nafees", false, 749),
            AdhanItem("trans-tv", "Trans TV", false, 420),
            AdhanItem("subuh-umum", "Subuh — Umum", true, 749),
            AdhanItem("subuh-abu-hazim", "Subuh — Abu Hazim Madinah", true, 677),
            AdhanItem("subuh-madinah", "Subuh — Madinah", true, 819)
        )
    }

    private fun adhanDir() = java.io.File(assetsDir, "adzan").apply { mkdirs() }
    fun adhanFile(slot: String): java.io.File? =
        adhanDir().listFiles { f -> f.name.startsWith("$slot.") }
            ?.firstOrNull { it.length() > 10_000 }
    fun adhanSelectedId(slot: String): String? = strGet("adzan_$slot")
    fun adhanSelectedName(slot: String): String =
        strGet("adzan_${slot}_nama") ?: "Belum dipilih"

    /**
     * Unduh adzan terpilih saja (Opus). Sukses = file lama slot ini
     * dihapus, hanya satu file per slot yang tersimpan.
     */
    fun downloadAdhan(
        slot: String, item: AdhanItem,
        onProgress: (percent: Int) -> Unit
    ) {
        val tmp = java.io.File(adhanDir(), "$slot.tmp")
        val c = URL(item.url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        c.setRequestProperty("User-Agent", "NurQalam/1.0")
        check(c.responseCode in 200..299) { "Server menjawab ${c.responseCode}" }
        val total = c.contentLengthLong
        var done = 0L
        c.inputStream.use { input ->
            tmp.outputStream().use { output ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    output.write(buf, 0, n); done += n
                    if (total > 0) onProgress((done * 100 / total).toInt())
                }
            }
        }
        check(tmp.length() > 10_000) { "File adzan tidak lengkap" }
        adhanDir().listFiles { f -> f.name.startsWith("$slot.") }
            ?.forEach { if (it != tmp) it.delete() }
        val dest = java.io.File(adhanDir(), "$slot.opus")
        check(tmp.renameTo(dest)) { "Gagal menyimpan adzan" }
        strSet("adzan_$slot", item.id)
        strSet("adzan_${slot}_nama", item.nama)
        onProgress(100)
    }

    /** Simpan file pilihan sendiri (SAF), hapus file lama slot ini. */
    fun saveCustomAdhan(slot: String, uri: android.net.Uri, nama: String) {
        val tmp = java.io.File(adhanDir(), "$slot.tmp")
        val input = ctx.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("File tidak bisa dibaca")
        input.use { ins -> tmp.outputStream().use { ins.copyTo(it) } }
        check(tmp.length() > 10_000) { "File terlalu kecil/bukan audio" }
        adhanDir().listFiles { f -> f.name.startsWith("$slot.") }
            ?.forEach { if (it != tmp) it.delete() }
        val ext = nama.substringAfterLast('.', "mp3").lowercase()
            .filter { it.isLetterOrDigit() }.ifBlank { "mp3" }
        val dest = java.io.File(adhanDir(), "$slot.$ext")
        check(tmp.renameTo(dest)) { "Gagal menyimpan file" }
        strSet("adzan_$slot", "custom")
        strSet("adzan_${slot}_nama", nama)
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
    fun removeBookmark(key: String) { db.dao().delete(key) }

    /**
     * Uji coba Ramadhan hanya untuk tes, default MATI: sistem otomatis
     * kalender. Key v2 agar default lama (aktif) tidak terbawa.
     */
    fun ramadhanTrial(): Boolean = prefs.getBoolean("ramadhan_trial_v2", false)
    fun setRamadhanTrial(v: Boolean) =
        prefs.edit().putBoolean("ramadhan_trial_v2", v).apply()
    /** Fitur Ramadhan tampil: bulan puasa atau mode uji coba tes. */
    fun ramadhanVisible(): Boolean =
        my.id.nurqalam.app.domain.RamadhanLock.isVisible(ramadhanTrial())
    /** Lock hiburan: hanya Ramadhan sungguhan. */
    fun ramadhanLockActive(): Boolean =
        my.id.nurqalam.app.domain.RamadhanLock.isActive()

    fun boolGet(key: String, def: Boolean) = prefs.getBoolean(key, def)
    fun boolSet(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()

    // ── Pengaturan: konten offline & data ────────────────────────────────
    fun quranSize(): Long = if (quranFile.exists()) quranFile.length() else 0
    fun audioCacheBytes(): Long =
        java.io.File(assetsDir, "audio").listFiles()
            ?.sumOf { it.length() } ?: 0
    fun clearAudioCache(): Int {
        val files = java.io.File(assetsDir, "audio").listFiles() ?: return 0
        var n = 0; files.forEach { if (it.delete()) n++ }; return n
    }
    fun clearPrayerCache() {
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("prayer_") }.forEach { e.remove(it) }
        e.apply()
    }
    /** Reset catatan ibadah (tracker), pengaturan & bookmark tetap. */
    fun resetTrackers() {
        val prefixes = listOf(
            "puasa_", "tarawih_", "amal_", "sholat_", "mutabaah_",
            "jurnal_", "dzikir_", "qadha_", "sedekah_", "khatam_",
            "ayat_hari_ini", "last_read"
        )
        val e = prefs.edit()
        prefs.all.keys.filter { k -> prefixes.any { k.startsWith(it) } }
            .forEach { e.remove(it) }
        e.apply()
    }

    fun trackerGet(key: String): Boolean = prefs.getBoolean(key, false)
    fun trackerSet(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()
    fun intGet(key: String, def: Int = 0) = prefs.getInt(key, def)
    fun intSet(key: String, v: Int) = prefs.edit().putInt(key, v).apply()
    fun strGet(key: String): String? = prefs.getString(key, null)
    fun strSet(key: String, v: String) = prefs.edit().putString(key, v).apply()
}
