package com.example.rickandmortymvvm.presentation.character.mapper

import com.example.rickandmortymvvm.support.characterFixture
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifies display formatting stays outside domain values.
 *
 * @author Stefan Bayne
 * @since 2026-10-24
 */
class CharacterUiMapperTest {
    @Test
    fun `display labels do not change domain values`() {
        val character = characterFixture()
        val ui = character.toUiModel()
        assertEquals(character.id, ui.id)
        assertEquals(character.name, ui.name)
        assertEquals(character.image, ui.imageUrl)
        assertEquals("Unknown", ui.gender)
        assertEquals("Unknown", ui.status)
        assertEquals("Alien", ui.species)
        assertEquals("unknown", character.status)
    }
}
