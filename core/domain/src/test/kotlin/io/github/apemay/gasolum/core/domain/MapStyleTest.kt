// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MapStyleTest {

    @Test
    fun `automatic uses night before seven and after twenty`() {
        val settings = AppSettings(mapTheme = MapTheme.AUTO)
        assertEquals(MapStyle.DARK, MapStyle.resolve(settings, systemDark = false, hour = 6))
        assertEquals(MapStyle.LIGHT, MapStyle.resolve(settings, systemDark = true, hour = 7))
        assertEquals(MapStyle.LIGHT, MapStyle.resolve(settings, systemDark = true, hour = 19))
        assertEquals(MapStyle.DARK, MapStyle.resolve(settings, systemDark = false, hour = 20))
        assertEquals(MapStyle.DARK, MapStyle.resolve(settings, systemDark = false, hour = 23))
    }

    @Test
    fun `system follows the app theme`() {
        val base = AppSettings(mapTheme = MapTheme.SYSTEM)
        assertEquals(MapStyle.LIGHT, MapStyle.resolve(base, systemDark = false, hour = 22))
        assertEquals(MapStyle.DARK, MapStyle.resolve(base, systemDark = true, hour = 22))
        assertEquals(
            MapStyle.DARK,
            MapStyle.resolve(base.copy(themeMode = ThemeMode.DARK), systemDark = false, hour = 12),
        )
        assertEquals(
            MapStyle.DARK,
            MapStyle.resolve(base.copy(themeMode = ThemeMode.SYSTEM), systemDark = true, hour = 12),
        )
    }

    @Test
    fun `day and night ignore the hour`() {
        assertEquals(MapStyle.LIGHT, MapStyle.resolve(AppSettings(mapTheme = MapTheme.DAY), false, 23))
        assertEquals(MapStyle.DARK, MapStyle.resolve(AppSettings(mapTheme = MapTheme.NIGHT), false, 12))
    }

    @Test
    fun `custom url overrides the appearance`() {
        val settings = AppSettings(
            mapTheme = MapTheme.NIGHT,
            mapStyleUrl = "https://example.org/style.json",
        )
        assertEquals("https://example.org/style.json", MapStyle.resolve(settings, false, 12))
    }
}
