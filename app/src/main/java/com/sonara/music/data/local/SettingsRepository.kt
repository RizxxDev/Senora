package com.sonara.music.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    LIGHT("Light Clean"),
    SYSTEM("Ikuti Sistem")
}

@Serializable
enum class AppFontStyle(val label: String) {
    SANS("Plus Jakarta Sans"),
    DM_SANS("DM Sans"),
    SERIF("Playfair Display"),
    MONO("JetBrains Mono"),
    SYSTEM("Sistem")
}

@Serializable
enum class SurfaceStyle(val label: String) {
    GLASS("Kaca (Liquid Glass)"),
    FLAT("Datar")
}

@Serializable
enum class ColorSource(val label: String) {
    COVER("Dinamis Sampul"),
    CUSTOM("Kustom"),
    NEUTRAL("Netral")
}

@Serializable
enum class PlayerBackgroundStyle(val label: String) {
    DYNAMIC_MESH("Dynamic Mesh"),
    FULL_COVER("Sampul Penuh"),
    BLURRED_COVER("Buram Sampul"),
    GRADIENT("Gradien"),
    AMOLED_SOLID("Hitam Pekat")
}

@Serializable
enum class PlayerSliderStyle(val label: String) {
    SQUIGGLY("Berkelok"),
    WAVY("Bergelombang"),
    IOS_PILL("iOS Pill"),
    SLIM("Ramping"),
    DEFAULT("Bawaan")
}

@Serializable
enum class LyricsAlignment(val label: String) {
    LEFT("Kiri"),
    CENTER("Tengah"),
    RIGHT("Kanan")
}

@Serializable
enum class LibraryGridSize(val label: String, val columns: Int) {
    LARGE("Besar (2)", 2),
    SMALL("Kecil (3)", 3)
}

@Serializable
data class SonaraSettings(
    val themeMode: AppThemeMode = AppThemeMode.AMOLED,
    val fontStyle: AppFontStyle = AppFontStyle.SANS,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.GLASS,
    val colorSource: ColorSource = ColorSource.COVER,
    val customAccentArgb: Long = 0xFFE879F9L,
    val playerBackgroundStyle: PlayerBackgroundStyle = PlayerBackgroundStyle.DYNAMIC_MESH,
    val sliderStyle: PlayerSliderStyle = PlayerSliderStyle.SQUIGGLY,
    val lyricsBlurInactive: Boolean = true,
    val lyricsIntervalDots: Boolean = true,
    val lyricsAlignment: LyricsAlignment = LyricsAlignment.LEFT,
    val lyricsTextScale: Float = 1.0f,
    val collapseDockOnScroll: Boolean = true,
    val libraryGridSize: LibraryGridSize = LibraryGridSize.LARGE,
    val floatingLyricsEnabled: Boolean = false,
    val alarmsJson: String = "[]",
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
        val SURFACE_STYLE = stringPreferencesKey("surface_style")
        val COLOR_SOURCE = stringPreferencesKey("color_source")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val PLAYER_BG_STYLE = stringPreferencesKey("player_bg_style")
        val SLIDER_STYLE = stringPreferencesKey("slider_style")
        val LYRICS_BLUR_INACTIVE = booleanPreferencesKey("lyrics_blur_inactive")
        val LYRICS_INTERVAL_DOTS = booleanPreferencesKey("lyrics_interval_dots")
        val LYRICS_ALIGNMENT = stringPreferencesKey("lyrics_alignment")
        val LYRICS_TEXT_SCALE = floatPreferencesKey("lyrics_text_scale")
        val COLLAPSE_DOCK_ON_SCROLL = booleanPreferencesKey("collapse_dock_on_scroll")
        val LIBRARY_GRID_SIZE = stringPreferencesKey("library_grid_size")
        val FLOATING_LYRICS_ENABLED = booleanPreferencesKey("floating_lyrics_enabled")
        val ALARMS_JSON = stringPreferencesKey("alarms_json")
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
            surfaceStyle = prefs[Keys.SURFACE_STYLE]
                ?.let { runCatching { SurfaceStyle.valueOf(it) }.getOrNull() }
                ?: SurfaceStyle.GLASS,
            colorSource = prefs[Keys.COLOR_SOURCE]
                ?.let { runCatching { ColorSource.valueOf(it) }.getOrNull() }
                ?: ColorSource.COVER,
            customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: 0xFFE879F9L,
            playerBackgroundStyle = prefs[Keys.PLAYER_BG_STYLE]
                ?.let { runCatching { PlayerBackgroundStyle.valueOf(it) }.getOrNull() }
                ?: PlayerBackgroundStyle.DYNAMIC_MESH,
            sliderStyle = prefs[Keys.SLIDER_STYLE]
                ?.let { runCatching { PlayerSliderStyle.valueOf(it) }.getOrNull() }
                ?: PlayerSliderStyle.SQUIGGLY,
            lyricsBlurInactive = prefs[Keys.LYRICS_BLUR_INACTIVE] ?: true,
            lyricsIntervalDots = prefs[Keys.LYRICS_INTERVAL_DOTS] ?: true,
            lyricsAlignment = prefs[Keys.LYRICS_ALIGNMENT]
                ?.let { runCatching { LyricsAlignment.valueOf(it) }.getOrNull() }
                ?: LyricsAlignment.LEFT,
            lyricsTextScale = (prefs[Keys.LYRICS_TEXT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.35f),
            collapseDockOnScroll = prefs[Keys.COLLAPSE_DOCK_ON_SCROLL] ?: true,
            libraryGridSize = prefs[Keys.LIBRARY_GRID_SIZE]
                ?.let { runCatching { LibraryGridSize.valueOf(it) }.getOrNull() }
                ?: LibraryGridSize.LARGE,
            floatingLyricsEnabled = prefs[Keys.FLOATING_LYRICS_ENABLED] ?: false,
            alarmsJson = prefs[Keys.ALARMS_JSON] ?: "[]",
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

    suspend fun setSurfaceStyle(style: SurfaceStyle) {
        context.sonaraDataStore.edit { it[Keys.SURFACE_STYLE] = style.name }
    }

    suspend fun setColorSource(source: ColorSource) {
        context.sonaraDataStore.edit { it[Keys.COLOR_SOURCE] = source.name }
    }

    suspend fun setCustomAccentArgb(argb: Long) {
        context.sonaraDataStore.edit { it[Keys.CUSTOM_ACCENT_ARGB] = argb }
    }

    suspend fun setPlayerBackgroundStyle(style: PlayerBackgroundStyle) {
        context.sonaraDataStore.edit { it[Keys.PLAYER_BG_STYLE] = style.name }
    }

    suspend fun setSliderStyle(style: PlayerSliderStyle) {
        context.sonaraDataStore.edit { it[Keys.SLIDER_STYLE] = style.name }
    }

    suspend fun setLyricsBlurInactive(enabled: Boolean) {
        context.sonaraDataStore.edit { it[Keys.LYRICS_BLUR_INACTIVE] = enabled }
    }

    suspend fun setLyricsIntervalDots(enabled: Boolean) {
        context.sonaraDataStore.edit { it[Keys.LYRICS_INTERVAL_DOTS] = enabled }
    }

    suspend fun setLyricsAlignment(alignment: LyricsAlignment) {
        context.sonaraDataStore.edit { it[Keys.LYRICS_ALIGNMENT] = alignment.name }
    }

    suspend fun setLyricsTextScale(scale: Float) {
        context.sonaraDataStore.edit { it[Keys.LYRICS_TEXT_SCALE] = scale.coerceIn(0.8f, 1.35f) }
    }

    suspend fun setCollapseDockOnScroll(enabled: Boolean) {
        context.sonaraDataStore.edit { it[Keys.COLLAPSE_DOCK_ON_SCROLL] = enabled }
    }

    suspend fun setLibraryGridSize(size: LibraryGridSize) {
        context.sonaraDataStore.edit { it[Keys.LIBRARY_GRID_SIZE] = size.name }
    }

    suspend fun setFloatingLyricsEnabled(enabled: Boolean) {
        context.sonaraDataStore.edit { it[Keys.FLOATING_LYRICS_ENABLED] = enabled }
    }

    suspend fun setAlarmsJson(jsonStr: String) {
        context.sonaraDataStore.edit { it[Keys.ALARMS_JSON] = jsonStr }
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
            prefs[Keys.SURFACE_STYLE] = settings.surfaceStyle.name
            prefs[Keys.COLOR_SOURCE] = settings.colorSource.name
            prefs[Keys.CUSTOM_ACCENT_ARGB] = settings.customAccentArgb
            prefs[Keys.PLAYER_BG_STYLE] = settings.playerBackgroundStyle.name
            prefs[Keys.SLIDER_STYLE] = settings.sliderStyle.name
            prefs[Keys.LYRICS_BLUR_INACTIVE] = settings.lyricsBlurInactive
            prefs[Keys.LYRICS_INTERVAL_DOTS] = settings.lyricsIntervalDots
            prefs[Keys.LYRICS_ALIGNMENT] = settings.lyricsAlignment.name
            prefs[Keys.LYRICS_TEXT_SCALE] = settings.lyricsTextScale
            prefs[Keys.COLLAPSE_DOCK_ON_SCROLL] = settings.collapseDockOnScroll
            prefs[Keys.LIBRARY_GRID_SIZE] = settings.libraryGridSize.name
            prefs[Keys.FLOATING_LYRICS_ENABLED] = settings.floatingLyricsEnabled
            prefs[Keys.ALARMS_JSON] = settings.alarmsJson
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
