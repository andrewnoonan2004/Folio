package com.droid.folio.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.droid.folio.ui.theme.PageTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

enum class ReaderFontFamily(val label: String) {
    SERIF("Serif"),
    SANS_SERIF("Sans"),
    MONOSPACE("Mono"),
}

enum class ReadingLayoutMode(val label: String) {
    CONTINUOUS_SCROLL("Scroll"),
    PAGINATED("Page"),
    TWO_PAGE_SPREAD("Spread"),
}

enum class LibraryViewMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
}

data class ReaderSettings(
    val pageTheme: PageTheme = PageTheme.PAPER,
    val useDynamicWallpaperAccent: Boolean = true,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val horizontalMarginDp: Float = 28f,
    val textJustified: Boolean = false,
    val readingLayoutMode: ReadingLayoutMode = ReadingLayoutMode.CONTINUOUS_SCROLL,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.GRID,
    val tocPaneWidthDp: Float = 300f,
)

interface PreferencesRepository {
    val settings: Flow<ReaderSettings>
    suspend fun updateSettings(transform: (ReaderSettings) -> ReaderSettings)
}

private val Context.folioDataStore: DataStore<Preferences> by preferencesDataStore(name = "folio_reader_prefs")

/**
 * DataStore-backed preferences repository for typography, page color themes, and layout choices.
 */
class DataStorePreferencesRepository(
    context: Context,
) : PreferencesRepository {

    private val dataStore = context.folioDataStore

    private object Keys {
        val pageTheme = stringPreferencesKey("page_theme")
        val useDynamicAccent = booleanPreferencesKey("use_dynamic_accent")
        val fontFamily = stringPreferencesKey("font_family")
        val fontSizeSp = floatPreferencesKey("font_size_sp")
        val lineHeightMultiplier = floatPreferencesKey("line_height_multiplier")
        val horizontalMarginDp = floatPreferencesKey("horizontal_margin_dp")
        val textJustified = booleanPreferencesKey("text_justified")
        val readingLayoutMode = stringPreferencesKey("reading_layout_mode")
        val libraryViewMode = stringPreferencesKey("library_view_mode")
        val tocPaneWidthDp = floatPreferencesKey("toc_pane_width_dp")
    }

    override val settings: Flow<ReaderSettings> = dataStore.data.map { prefs ->
        ReaderSettings(
            pageTheme = prefs[Keys.pageTheme]?.let { runCatching { PageTheme.valueOf(it) }.getOrNull() }
                ?: PageTheme.PAPER,
            useDynamicWallpaperAccent = prefs[Keys.useDynamicAccent] ?: true,
            fontFamily = prefs[Keys.fontFamily]?.let { runCatching { ReaderFontFamily.valueOf(it) }.getOrNull() }
                ?: ReaderFontFamily.SERIF,
            fontSizeSp = (prefs[Keys.fontSizeSp] ?: 18f).coerceIn(14f, 30f),
            lineHeightMultiplier = (prefs[Keys.lineHeightMultiplier] ?: 1.55f).coerceIn(1.2f, 2.0f),
            horizontalMarginDp = (prefs[Keys.horizontalMarginDp] ?: 28f).coerceIn(16f, 72f),
            textJustified = prefs[Keys.textJustified] ?: false,
            readingLayoutMode = prefs[Keys.readingLayoutMode]?.let {
                runCatching { ReadingLayoutMode.valueOf(it) }.getOrNull()
            } ?: ReadingLayoutMode.CONTINUOUS_SCROLL,
            libraryViewMode = prefs[Keys.libraryViewMode]?.let {
                runCatching { LibraryViewMode.valueOf(it) }.getOrNull()
            } ?: LibraryViewMode.GRID,
            tocPaneWidthDp = (prefs[Keys.tocPaneWidthDp] ?: 300f).coerceIn(260f, 440f),
        )
    }

    override suspend fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        dataStore.edit { prefs ->
            val current = ReaderSettings(
                pageTheme = prefs[Keys.pageTheme]?.let { runCatching { PageTheme.valueOf(it) }.getOrNull() }
                    ?: PageTheme.PAPER,
                useDynamicWallpaperAccent = prefs[Keys.useDynamicAccent] ?: true,
                fontFamily = prefs[Keys.fontFamily]?.let { runCatching { ReaderFontFamily.valueOf(it) }.getOrNull() }
                    ?: ReaderFontFamily.SERIF,
                fontSizeSp = prefs[Keys.fontSizeSp] ?: 18f,
                lineHeightMultiplier = prefs[Keys.lineHeightMultiplier] ?: 1.55f,
                horizontalMarginDp = prefs[Keys.horizontalMarginDp] ?: 28f,
                textJustified = prefs[Keys.textJustified] ?: false,
                readingLayoutMode = prefs[Keys.readingLayoutMode]?.let {
                    runCatching { ReadingLayoutMode.valueOf(it) }.getOrNull()
                } ?: ReadingLayoutMode.CONTINUOUS_SCROLL,
                libraryViewMode = prefs[Keys.libraryViewMode]?.let {
                    runCatching { LibraryViewMode.valueOf(it) }.getOrNull()
                } ?: LibraryViewMode.GRID,
                tocPaneWidthDp = prefs[Keys.tocPaneWidthDp] ?: 300f,
            )
            val updated = transform(current)
            prefs[Keys.pageTheme] = updated.pageTheme.name
            prefs[Keys.useDynamicAccent] = updated.useDynamicWallpaperAccent
            prefs[Keys.fontFamily] = updated.fontFamily.name
            prefs[Keys.fontSizeSp] = updated.fontSizeSp.coerceIn(14f, 30f)
            prefs[Keys.lineHeightMultiplier] = updated.lineHeightMultiplier.coerceIn(1.2f, 2.0f)
            prefs[Keys.horizontalMarginDp] = updated.horizontalMarginDp.coerceIn(16f, 72f)
            prefs[Keys.textJustified] = updated.textJustified
            prefs[Keys.readingLayoutMode] = updated.readingLayoutMode.name
            prefs[Keys.libraryViewMode] = updated.libraryViewMode.name
            prefs[Keys.tocPaneWidthDp] = updated.tocPaneWidthDp.coerceIn(260f, 440f)
        }
    }
}

/**
 * In-memory implementation for JVM unit and UI tests.
 */
class InMemoryPreferencesRepository(
    initial: ReaderSettings = ReaderSettings(),
) : PreferencesRepository {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<ReaderSettings> = state
    override suspend fun updateSettings(transform: (ReaderSettings) -> ReaderSettings) {
        state.value = transform(state.value)
    }
}
