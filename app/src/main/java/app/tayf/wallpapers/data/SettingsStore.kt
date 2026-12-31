package app.tayf.wallpapers.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class AutoInterval(val label: String, val hours: Long) {
    OFF("إيقاف", 0),
    SIX_HOURS("كل 6 ساعات", 6),
    DAILY("كل يوم", 24),
}

/** Where auto-change picks from: favorites only, or a single category id. */
const val SOURCE_FAVORITES = "favorites"

data class AutoChangeSettings(
    val interval: AutoInterval = AutoInterval.OFF,
    val source: String = SOURCE_FAVORITES,
    val wifiOnly: Boolean = true,
    val preferAmoled: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "tayf_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val interval = stringPreferencesKey("auto_interval")
        val source = stringPreferencesKey("auto_source")
        val wifiOnly = booleanPreferencesKey("auto_wifi_only")
        val amoled = booleanPreferencesKey("auto_prefer_amoled")
    }

    val autoChange: Flow<AutoChangeSettings> = context.dataStore.data.map { p ->
        AutoChangeSettings(
            interval = p[Keys.interval]?.let { v -> AutoInterval.entries.firstOrNull { it.name == v } }
                ?: AutoInterval.OFF,
            source = p[Keys.source] ?: SOURCE_FAVORITES,
            wifiOnly = p[Keys.wifiOnly] ?: true,
            preferAmoled = p[Keys.amoled] ?: false,
        )
    }

    suspend fun current(): AutoChangeSettings = autoChange.first()

    suspend fun update(transform: (AutoChangeSettings) -> AutoChangeSettings) {
        context.dataStore.edit { p ->
            val cur = AutoChangeSettings(
                interval = p[Keys.interval]?.let { v -> AutoInterval.entries.firstOrNull { it.name == v } }
                    ?: AutoInterval.OFF,
                source = p[Keys.source] ?: SOURCE_FAVORITES,
                wifiOnly = p[Keys.wifiOnly] ?: true,
                preferAmoled = p[Keys.amoled] ?: false,
            )
            val next = transform(cur)
            p[Keys.interval] = next.interval.name
            p[Keys.source] = next.source
            p[Keys.wifiOnly] = next.wifiOnly
            p[Keys.amoled] = next.preferAmoled
        }
    }
}

/** Pure selection logic for the auto-change worker (unit-tested). */
object AutoChangePicker {
    fun candidates(
        settings: AutoChangeSettings,
        feed: List<Wallpaper>,
        favorites: List<Wallpaper>,
    ): List<Wallpaper> {
        val pool = if (settings.source == SOURCE_FAVORITES) favorites
        else feed.filter { it.category == settings.source }
        if (!settings.preferAmoled) return pool
        val amoled = pool.filter { it.amoled }
        return amoled.ifEmpty { pool }
    }

    /** Picks a random candidate, avoiding the one applied last time when possible. */
    fun pick(candidates: List<Wallpaper>, lastId: String?, random: kotlin.random.Random): Wallpaper? {
        if (candidates.isEmpty()) return null
        val fresh = candidates.filter { it.id != lastId }.ifEmpty { candidates }
        return fresh[random.nextInt(fresh.size)]
    }
}
