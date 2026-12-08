package com.droid.folio.ui.theme

import androidx.compose.material3.lightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageThemeTest {

    @Test
    fun allEightPageThemes_resolveDistinctPalettesWithExpectedPolarity() {
        val scheme = lightColorScheme()
        assertEquals(8, PageTheme.entries.size)

        val white = resolvePagePalette(PageTheme.WHITE, scheme, systemDarkTheme = false)
        val sepia = resolvePagePalette(PageTheme.SEPIA, scheme, systemDarkTheme = false)
        val night = resolvePagePalette(PageTheme.NIGHT, scheme, systemDarkTheme = false)
        val amoled = resolvePagePalette(PageTheme.AMOLED, scheme, systemDarkTheme = false)
        val dynamicLight = resolvePagePalette(PageTheme.DYNAMIC, scheme, systemDarkTheme = false)
        val dynamicDark = resolvePagePalette(PageTheme.DYNAMIC, scheme, systemDarkTheme = true)

        assertFalse(white.isDark)
        assertFalse(sepia.isDark)
        assertTrue(night.isDark)
        assertTrue(amoled.isDark)
        assertFalse(dynamicLight.isDark)
        assertTrue(dynamicDark.isDark)
        assertNotEquals(white.background, sepia.background)
        assertNotEquals(sepia.background, night.background)
        assertEquals(scheme.surfaceContainerLowest, dynamicLight.background)
    }
}
