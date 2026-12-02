package com.sonara.music.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sonara.music.domain.model.AudioQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sonaraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonara_settings"
)

@Serializable
enum class AppThemeMode(val label: String) {
    AMOLED("AMOLED Black"),
    SOFT_DARK("Soft Dark"),
    MATERIAL_YOU("Material You"),
    LIGHT("Light Clean")
}

@Serializable
enum class AppFontStyle(val label: String) {
    SANS("Modern Sans"),
    SERIF("Editorial Serif"),
    MONO("Hi-Fi Mono")
}

@Serializable
data class SonaraSettings(
    val themeMode: AppThemeMode = AppThemeMode.AMOLED,
    val fontStyle: AppFontStyle = AppFontStyle.SANS,
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val autoCacheMaxMb: Int = 2048,
    val localMinDurationSec: Int = 30,
    val folderFilterMode: String = FolderFilterMode.BLACKLIST.name,
    val folderRules: Set<String> = LocalScanConfig.DEFAULT_BLACKLIST_FOLDERS,
    val crossfadeSeconds: Int = 3,
    val autoplayEnabled: Boolean = true,
    val translationTargetLang: String = "id",
    val showRomanization: Boolean = true,
    val showTranslation: Boolean = true,
    val recentSearches: List<String> = emptyList()
) {
    fun toLocalScanConfig(): LocalScanConfig = LocalScanConfig(
        minDurationMs = localMinDurationSec * 1000L,
        filterMode = runCatching { FolderFilterMode.valueOf(folderFilterMode) }
            .getOrDefault(FolderFilterMode.BLACKLIST),
        folders = folderRules
    )
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val AUTO_CACHE_MAX_MB = intPreferencesKey("auto_cache_max_mb")
        val LOCAL_MIN_DURATION_SEC = intPreferencesKey("local_min_duration_sec")
        val FOLDER_FILTER_MODE = stringPreferencesKey("folder_filter_mode")
        val FOLDER_RULES = stringSetPreferencesKey("folder_rules")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val AUTOPLAY_ENABLED = booleanPreferencesKey("autoplay_enabled")
        val TRANSLATION_LANG = stringPreferencesKey("translation_lang")
        val SHOW_ROMANIZATION = booleanPreferencesKey("show_romanization")
        val SHOW_TRANSLATION = booleanPreferencesKey("show_translation")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val settingsFlow: Flow<SonaraSettings> = context.sonaraDataStore.data.map { prefs ->
        SonaraSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.AMOLED,
            fontStyle = prefs[Keys.FONT_STYLE]
                ?.let { runCatching { AppFontStyle.valueOf(it) }.getOrNull() }
                ?: AppFontStyle.SANS,
            audioQuality = prefs[Keys.AUDIO_QUALITY]
                ?.let { runCatching { AudioQuality.valueOf(it) }.getOrNull() }
                ?: AudioQuality.HIGH,
            autoCacheMaxMb = prefs[Keys.AUTO_CACHE_MAX_MB] ?: 2048,
            localMinDurationSec = prefs[Keys.LOCAL_MIN_DURATION_SEC] ?: 30,
            folderFilterMode = prefs[Keys.FOLDER_FILTER_MODE] ?: FolderFilterMode.BLACKLIST.name,
            folderRules = prefs[Keys.FOLDER_RULES] ?: LocalScanConfig.DEFAULT_BLACKLIST_FOLDERS,
            crossfadeSeconds = prefs[Keys.CROSSFADE_SECONDS] ?: 3,
            autoplayEnabled = prefs[Keys.AUTOPLAY_ENABLED] ?: true,
            translationTargetLang = prefs[Keys.TRANSLATION_LANG] ?: "id",
            showRomanization = prefs[Keys.SHOW_ROMANIZATION] ?: true,
            showTranslation = prefs[Keys.SHOW_TRANSLATION] ?: true,
            recentSearches = prefs[Keys.RECENT_SEARCHES]
                ?.split("|~|")
                ?.filter { it.isNotBlank() }
                ?: emptyList()
        )
    }

    suspend fun getSnapshot(): SonaraSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.sonaraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFontStyle(style: AppFontStyle) {
        context.sonaraDataStore.edit { it[Keys.FONT_STYLE] = style.name }
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.sonaraDataStore.edit { it[Keys.AUDIO_QUALITY] = quality.name }
    }

    suspend fun setAutoCacheMaxMb(mb: Int) {
        context.sonaraDataStore.edit { it[Keys.AUTO_CACHE_MAX_MB] = mb.coerceIn(256, 10240) }
    }

    suspend fun setLocalMinDurationSec(sec: Int) {
        context.sonaraDataStore.edit { it[Keys.LOCAL_MIN_DURATION_SEC] = sec.coerceIn(0, 300) }
    }

    suspend fun setFolderFilterMode(mode: FolderFilterMode) {
        context.sonaraDataStore.edit { it[Keys.FOLDER_FILTER_MODE] = mode.name }
    }

    suspend fun updateFolderRules(rules: Set<String>) {
        context.sonaraDataStore.edit { it[Keys.FOLDER_RULES] = rules }
    }

    suspend fun setCrossfadeSeconds(sec: Int) {
        context.sonaraDataStore.edit { it[Keys.CROSSFADE_SECONDS] = sec.coerceIn(0, 12) }
    }

    suspend fun setAutoplayEnabled(enabled: Boolean) {
        context.sonaraDataStore.edit { it[Keys.AUTOPLAY_ENABLED] = enabled }
    }

    suspend fun setShowRomanization(show: Boolean) {
        context.sonaraDataStore.edit { it[Keys.SHOW_ROMANIZATION] = show }
    }

    suspend fun setShowTranslation(show: Boolean) {
        context.sonaraDataStore.edit { it[Keys.SHOW_TRANSLATION] = show }
    }

    suspend fun setTranslationLang(lang: String) {
        context.sonaraDataStore.edit { it[Keys.TRANSLATION_LANG] = lang }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        context.sonaraDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("|~|")
                ?.filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(clean) + current).take(10)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("|~|")
        }
    }

    suspend fun restoreFromBackup(settings: SonaraSettings) {
        context.sonaraDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.FONT_STYLE] = settings.fontStyle.name
            prefs[Keys.AUDIO_QUALITY] = settings.audioQuality.name
            prefs[Keys.AUTO_CACHE_MAX_MB] = settings.autoCacheMaxMb
            prefs[Keys.LOCAL_MIN_DURATION_SEC] = settings.localMinDurationSec
            prefs[Keys.FOLDER_FILTER_MODE] = settings.folderFilterMode
            prefs[Keys.FOLDER_RULES] = settings.folderRules
            prefs[Keys.CROSSFADE_SECONDS] = settings.crossfadeSeconds
            prefs[Keys.AUTOPLAY_ENABLED] = settings.autoplayEnabled
            prefs[Keys.TRANSLATION_LANG] = settings.translationTargetLang
            prefs[Keys.SHOW_ROMANIZATION] = settings.showRomanization
            prefs[Keys.SHOW_TRANSLATION] = settings.showTranslation
        }
    }
}
