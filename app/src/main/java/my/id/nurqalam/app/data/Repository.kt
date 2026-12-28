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

class Repository(ctx: Context) {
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
            get("https://api.aladhan.com/v1/timings/$date?latitude=$lat&longitude=$lon&method=20").also {
                prefs.edit().putString(key, it).apply()
            }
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

    fun surahList(): List<Surah> {
        val raw = try {
            get("https://equran.id/api/v2/surat").also { prefs.edit().putString("surah_list", it).apply() }
        } catch (e: Exception) {
            prefs.getString("surah_list", null) ?: throw e
        }
        val arr = JSONObject(raw).getJSONArray("data")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Surah(o.getInt("nomor"), o.getString("nama"), o.getString("namaLatin"),
                o.getInt("jumlahAyat"), o.getString("arti"), o.getString("tempatTurun"))
        }
    }

    fun ayatList(nomor: Int): Pair<Surah, List<Ayat>> {
        val key = "surah_$nomor"
        val raw = try {
            get("https://equran.id/api/v2/surat/$nomor").also { prefs.edit().putString(key, it).apply() }
        } catch (e: Exception) {
            prefs.getString(key, null) ?: throw e
        }
        val o = JSONObject(raw).getJSONObject("data")
        val surah = Surah(o.getInt("nomor"), o.getString("nama"), o.getString("namaLatin"),
            o.getInt("jumlahAyat"), o.getString("arti"), o.getString("tempatTurun"),
            o.optString("deskripsi").replace(Regex("<[^>]+>"), ""))
        val arr = o.getJSONArray("ayat")
        val ayat = (0 until arr.length()).map {
            val a = arr.getJSONObject(it)
            Ayat(a.getInt("nomorAyat"), a.getString("teksArab"), a.getString("teksLatin"),
                a.getString("teksIndonesia"),
                a.optJSONObject("audio")?.optString("05") ?: "")
        }
        return surah to ayat
    }

    fun trackerGet(key: String): Boolean = prefs.getBoolean(key, false)
    fun trackerSet(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()
    fun intGet(key: String, def: Int = 0) = prefs.getInt(key, def)
    fun intSet(key: String, v: Int) = prefs.edit().putInt(key, v).apply()
    fun strGet(key: String): String? = prefs.getString(key, null)
    fun strSet(key: String, v: String) = prefs.edit().putString(key, v).apply()
}
