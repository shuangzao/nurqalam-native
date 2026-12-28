package my.id.nurqalam.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nurqalam_settings")

/** DataStore: status aset offline & pengaturan ringan. */
object SettingsStore {
    private val ASSETS_COMPLETE = booleanPreferencesKey("assets_complete")

    suspend fun assetsComplete(ctx: Context): Boolean =
        ctx.dataStore.data.map { it[ASSETS_COMPLETE] ?: false }.first()

    suspend fun setAssetsComplete(ctx: Context, v: Boolean) {
        ctx.dataStore.edit { it[ASSETS_COMPLETE] = v }
    }
}
