package stden.money.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    companion object {
        val SERVER_URL_KEY = stringPreferencesKey("server_url")
        val API_KEY = stringPreferencesKey("api_key")
        const val DEFAULT_URL = "https://money.hara.center/"
        private val LEGACY_PLACEHOLDER_URLS = setOf(
            "https://api.money-project.ru/api/",
            "https://api.money-project.ru/api"
        )
    }

    val settings: Flow<Pair<String, String>> = context.dataStore.data
        .map { preferences ->
            val stored = preferences[SERVER_URL_KEY]
            val url = if (stored == null || stored in LEGACY_PLACEHOLDER_URLS) {
                DEFAULT_URL
            } else {
                stored
            }
            val key = preferences[API_KEY] ?: ""
            url to key
        }
        .distinctUntilChanged()

    val serverUrl: Flow<String> = settings.map { it.first }.distinctUntilChanged()

    val apiKey: Flow<String> = settings.map { it.second }.distinctUntilChanged()

    suspend fun saveSettings(url: String, key: String) {
        context.dataStore.edit { preferences ->
            preferences[SERVER_URL_KEY] = url
            preferences[API_KEY] = key
        }
    }
}
