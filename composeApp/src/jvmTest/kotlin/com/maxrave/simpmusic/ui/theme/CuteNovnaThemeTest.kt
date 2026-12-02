package com.maxrave.simpmusic.ui.theme

import com.maxrave.simpmusic.ui.component.sceneBackgroundFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * CuteNovna v1.2.0: los 16 temas existen, cada uno con su escena viva.
 * Si alguien agrega o quita un tema sin su fondo, esto lo caza antes de
 * llegar al teléfono de Remy.
 */
class CuteNovnaThemeTest {
    @Test
    fun allHasSixteenThemes() {
        assertEquals(16, CuteNovnaTheme.ALL.size)
    }

    @Test
    fun themeIdsAreUniqueAndNamesAreNotBlank() {
        val ids = CuteNovnaTheme.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(CuteNovnaTheme.ALL.all { it.name.isNotBlank() })
        assertTrue(CuteNovnaTheme.ALL.all { it.seedHex.isNotBlank() })
    }

    @Test
    fun newThemesExist() {
        assertNotNull(CuteNovnaTheme.fromId("desierto"))
        assertNotNull(CuteNovnaTheme.fromId("aurora"))
        assertNotNull(CuteNovnaTheme.fromId("jardin"))
        assertEquals("Desierto", CuteNovnaTheme.fromId("desierto").name)
        assertEquals("Aurora", CuteNovnaTheme.fromId("aurora").name)
        assertEquals("Jardín", CuteNovnaTheme.fromId("jardin").name)
    }

    @Test
    fun onlyClaroIsLight() {
        val light = CuteNovnaTheme.ALL.filter { !it.isDark }
        assertEquals(listOf("claro"), light.map { it.id })
    }

    @Test
    fun dulceHasRealCandyParticles() {
        assertEquals(ParticleKind.CANDY, CuteNovnaTheme.fromId("dulce").particle)
    }

    @Test
    fun everyThemeHasItsOwnSceneBackground() {
        val backgrounds = CuteNovnaTheme.ALL.map { sceneBackgroundFor(it) }
        assertEquals(16, backgrounds.toSet().size)
    }

    @Test
    fun fromIdFallsBackToChristmasForUnknownIds() {
        assertEquals(CuteNovnaTheme.NAVIDAD, CuteNovnaTheme.fromId("no-existe"))
    }
}
