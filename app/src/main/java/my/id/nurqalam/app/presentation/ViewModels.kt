package my.id.nurqalam.app.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import my.id.nurqalam.app.data.Repository
import my.id.nurqalam.app.domain.PrayerDay
import my.id.nurqalam.app.domain.Surah

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow<UiState<PrayerDay>>(UiState.Loading)
    val state: StateFlow<UiState<PrayerDay>> = _state
    fun load(lat: Double, lon: Double) {
        viewModelScope.launch {
            _state.value = try {
                UiState.Success(withContext(Dispatchers.IO) { repo.prayerDay(lat, lon) })
            } catch (e: Exception) { UiState.Error(e.message ?: "Gagal memuat") }
        }
    }
}

class QuranViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val _state = MutableStateFlow<UiState<List<Surah>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Surah>>> = _state
    fun load() {
        viewModelScope.launch {
            _state.value = try {
                UiState.Success(withContext(Dispatchers.IO) { repo.surahList() })
            } catch (e: Exception) { UiState.Error(e.message ?: "Gagal memuat") }
        }
    }
}

data class AyatHit(val surah: Int, val ayat: Int, val nama: String, val teks: String)
class CariAyatViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<UiState<List<AyatHit>>>(UiState.Success(emptyList()))
    val state: StateFlow<UiState<List<AyatHit>>> = _state
    fun cari(keyword: String) {
        if (keyword.isBlank()) return
        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                UiState.Success(withContext(Dispatchers.IO) {
                    val repo = Repository(getApplication())
                    if (repo.hasOfflineQuran()) {
                        return@withContext repo.searchAyat(keyword).map {
                            AyatHit(it.surah, it.ayat, it.nama, it.teks)
                        }
                    }
                    val url = java.net.URL("https://api.alquran.cloud/v1/search/" +
                        java.net.URLEncoder.encode(keyword, "UTF-8") + "/all/id.indonesian")
                    val raw = (url.openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 15000; readTimeout = 20000
                    }.inputStream.bufferedReader().use { it.readText() }
                    val matches = org.json.JSONObject(raw).getJSONObject("data").getJSONArray("matches")
                    (0 until minOf(matches.length(), 30)).map {
                        val m = matches.getJSONObject(it); val s = m.getJSONObject("surah")
                        AyatHit(s.getInt("number"), m.getInt("numberInSurah"), s.getString("englishName"), m.getString("text"))
                    }
                })
            } catch (e: Exception) { UiState.Error(e.message ?: "Gagal mencari") }
        }
    }
}

data class Asma(val nomor: Int, val arab: String, val latin: String, val arti: String)
class AsmaViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<UiState<List<Asma>>>(UiState.Loading)
    val state: StateFlow<UiState<List<Asma>>> = _state
    fun load() { viewModelScope.launch { _state.value = try {
        UiState.Success(withContext(Dispatchers.IO) {
            // Offline: cache sekali di file, sesudah itu tanpa internet.
            val cache = java.io.File(getApplication<Application>().filesDir,
                "asmaul_husna.json")
            val raw = if (cache.exists() && cache.length() > 1000) {
                cache.readText()
            } else {
                (java.net.URL("https://api.aladhan.com/v1/asmaAlHusna")
                    .openConnection() as java.net.HttpURLConnection)
                    .apply { connectTimeout = 15000; readTimeout = 20000 }
                    .inputStream.bufferedReader().use { it.readText() }
                    .also { cache.writeText(it) }
            }
            val arr = org.json.JSONObject(raw).getJSONArray("data")
            (0 until arr.length()).map { val o = arr.getJSONObject(it)
                Asma(o.getInt("number"), o.getString("name"), o.getString("transliteration"), o.getJSONObject("en").getString("meaning")) }
        })
    } catch (e: Exception) { UiState.Error("Belum bisa dimuat. Periksa koneksi sekali untuk unduh, sesudah itu offline.") } } }
}
data class HariHijri(val hijri: String, val gregorian: String, val subuh: String, val maghrib: String)
class KalenderViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow<UiState<List<HariHijri>>>(UiState.Loading)
    val state: StateFlow<UiState<List<HariHijri>>> = _state
    fun load() { viewModelScope.launch { _state.value = try {
        UiState.Success(withContext(Dispatchers.IO) {
            val cal = java.util.Calendar.getInstance()
            val url = "https://api.aladhan.com/v1/calendar/${cal.get(java.util.Calendar.YEAR)}/${cal.get(java.util.Calendar.MONTH) + 1}?latitude=-6.85&longitude=107.92&method=20"
            val raw = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
                .apply { connectTimeout = 15000; readTimeout = 20000 }.inputStream.bufferedReader().use { it.readText() }
            val arr = org.json.JSONObject(raw).getJSONArray("data")
            (0 until arr.length()).map { val o = arr.getJSONObject(it); val h = o.getJSONObject("date").getJSONObject("hijri")
                HariHijri("${h.getString("day")} ${h.getJSONObject("month").getString("en")} ${h.getString("year")} H",
                    o.getJSONObject("date").getString("readable"),
                    o.getJSONObject("timings").getString("Fajr").take(5),
                    o.getJSONObject("timings").getString("Maghrib").take(5)) }
        })
    } catch (e: Exception) { UiState.Error(e.message ?: "Gagal") } } }
}
