package com.droid.folio.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Curated reading surface modes spanning bright daylight, warm paper/sepia, botanical sage,
 * dim dusk, dark night/AMOLED, and full wallpaper-tinted dynamic surfaces.
 */
enum class PageTheme(
    val displayName: String,
    val shortLabel: String,
    val isDark: Boolean?,
) {
    WHITE("Plain White", "White", false),
    PAPER("Warm Paper", "Paper", false),
    SEPIA("Classic Sepia", "Sepia", false),
    SAGE("Soft Sage", "Sage", false),
    DUSK("Evening Dusk", "Dusk", true),
    NIGHT("Deep Night", "Night", true),
    AMOLED("AMOLED Black", "AMOLED", true),
    DYNAMIC("Wallpaper Dynamic", "Dynamic", null),
}

@Immutable
data class PagePalette(
    val theme: PageTheme,
    val background: Color,
    val surfaceElevated: Color,
    val onBackground: Color,
    val onBackgroundMuted: Color,
    val divider: Color,
    val selectionTint: Color,
    val isDark: Boolean,
)

val LocalPagePalette = staticCompositionLocalOf {
    PagePalette(
        theme = PageTheme.PAPER,
        background = Color(0xFFFAF8F2),
        surfaceElevated = Color(0xFFF2EFE5),
        onBackground = Color(0xFF24211D),
        onBackgroundMuted = Color(0xFF665F56),
        divider = Color(0xFFE3DDD0),
        selectionTint = Color(0x446E5A47),
        isDark = false,
    )
}

fun resolvePagePalette(
    pageTheme: PageTheme,
    colorScheme: ColorScheme,
    systemDarkTheme: Boolean,
): PagePalette = when (pageTheme) {
    PageTheme.WHITE -> PagePalette(
        theme = pageTheme,
        background = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFF5F5F7),
        onBackground = Color(0xFF1B1B1F),
        onBackgroundMuted = Color(0xFF5C5C66),
        divider = Color(0xFFE5E5EA),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.55f),
        isDark = false,
    )
    PageTheme.PAPER -> PagePalette(
        theme = pageTheme,
        background = Color(0xFFFAF8F2),
        surfaceElevated = Color(0xFFF1EDE2),
        onBackground = Color(0xFF24211D),
        onBackgroundMuted = Color(0xFF665F56),
        divider = Color(0xFFE2DCD0),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.55f),
        isDark = false,
    )
    PageTheme.SEPIA -> PagePalette(
        theme = pageTheme,
        background = Color(0xFFF4ECD8),
        surfaceElevated = Color(0xFFEBE0C6),
        onBackground = Color(0xFF3B2E22),
        onBackgroundMuted = Color(0xFF705C49),
        divider = Color(0xFFD9CBB0),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.50f),
        isDark = false,
    )
    PageTheme.SAGE -> PagePalette(
        theme = pageTheme,
        background = Color(0xFFEDF3EC),
        surfaceElevated = Color(0xFFE1EAE0),
        onBackground = Color(0xFF202C22),
        onBackgroundMuted = Color(0xFF516354),
        divider = Color(0xFFCFDCCF),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.50f),
        isDark = false,
    )
    PageTheme.DUSK -> PagePalette(
        theme = pageTheme,
        background = Color(0xFF232730),
        surfaceElevated = Color(0xFF2C313C),
        onBackground = Color(0xFFD8DCE6),
        onBackgroundMuted = Color(0xFF99A1B3),
        divider = Color(0xFF39404F),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.45f),
        isDark = true,
    )
    PageTheme.NIGHT -> PagePalette(
        theme = pageTheme,
        background = Color(0xFF151518),
        surfaceElevated = Color(0xFF1E1F24),
        onBackground = Color(0xFFE0DED7),
        onBackgroundMuted = Color(0xFF9A9890),
        divider = Color(0xFF2C2D34),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.45f),
        isDark = true,
    )
    PageTheme.AMOLED -> PagePalette(
        theme = pageTheme,
        background = Color(0xFF000000),
        surfaceElevated = Color(0xFF101013),
        onBackground = Color(0xFFD0D0D0),
        onBackgroundMuted = Color(0xFF8A8A8A),
        divider = Color(0xFF242429),
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.45f),
        isDark = true,
    )
    PageTheme.DYNAMIC -> PagePalette(
        theme = pageTheme,
        background = colorScheme.surfaceContainerLowest,
        surfaceElevated = colorScheme.surfaceContainerLow,
        onBackground = colorScheme.onSurface,
        onBackgroundMuted = colorScheme.onSurfaceVariant,
        divider = colorScheme.outlineVariant,
        selectionTint = colorScheme.primaryContainer.copy(alpha = 0.55f),
        isDark = systemDarkTheme,
    )
}
