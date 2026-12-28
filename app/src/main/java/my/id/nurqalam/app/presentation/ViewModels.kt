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
