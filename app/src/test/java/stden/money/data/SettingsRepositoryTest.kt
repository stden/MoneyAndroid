package stden.money.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        runBlocking {
            resetDataStoreSingleton()
            context = RuntimeEnvironment.getApplication()
            context.dataStore.edit { it.clear() }
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            context.dataStore.edit { it.clear() }
            resetDataStoreSingleton()
        }
    }

    companion object {
        fun resetDataStoreSingleton() {
            val ktClass = Class.forName("stden.money.data.SettingsRepositoryKt")
            for (field in ktClass.declaredFields) {
                field.isAccessible = true
                val delegate = field.get(null) ?: continue
                for (df in delegate.javaClass.declaredFields) {
                    if (df.name == "INSTANCE") {
                        df.isAccessible = true
                        df.set(delegate, null)
                    }
                }
            }
        }
    }

    @Test
    fun testDefaultUrlAndKeysNotNull() {
        assertEquals("https://money.hara.center/", SettingsRepository.DEFAULT_URL)
        assertNotNull(SettingsRepository.SERVER_URL_KEY)
        assertNotNull(SettingsRepository.API_KEY)
    }

    @Test
    fun testDefaultFlowValuesLegacyPlaceholderUpgradeAndSaveSettings() = runBlocking {
        val repository = SettingsRepository(context)

        assertEquals(SettingsRepository.DEFAULT_URL, repository.serverUrl.first())
        assertEquals("", repository.apiKey.first())

        // Legacy placeholder URL automatically resolves to https://money.hara.center/
        repository.saveSettings(
            url = "https://api.money-project.ru/api/",
            key = "legacy-key"
        )
        assertEquals("https://money.hara.center/", repository.serverUrl.first())

        repository.saveSettings(
            url = "https://custom.money.example/api/",
            key = "super-secret-token-999"
        )

        assertEquals("https://custom.money.example/api/", repository.serverUrl.first())
        assertEquals("super-secret-token-999", repository.apiKey.first())
    }
}
