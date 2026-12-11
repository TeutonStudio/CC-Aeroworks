package de.teutonstudio.ccaeroworks.client.display

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DeskDisplayModelsTest {
    // Socket-local -Z is the upper edge when viewed from the operator's seat.
    // These asymmetric digits reproduce issue #51; 0 and 8 cannot expose a Y flip.
    @Test
    fun `42 has upright segments from the operator side`() {
        val four = DeskDisplayModels.segments('4').map { it.x to it.z }.toSet()
        assertEquals(setOf(0.09 to -0.07, 0.09 to 0.07, -0.09 to -0.07, 0.0 to 0.0), four)
        val two = DeskDisplayModels.segments('2').map { it.x to it.z }.toSet()
        assertEquals(setOf(0.0 to -0.14, 0.09 to -0.07, 0.0 to 0.14, -0.09 to 0.07, 0.0 to 0.0), two)
    }

    @Test
    fun `normal and advanced displays share the same glyph geometry`() {
        for (character in "0123456789- ") {
            val normal = DeskDisplayModels.segments(character, false).map { it.x to it.z }
            val advanced = DeskDisplayModels.segments(character, true).map { it.x to it.z }
            assertEquals(normal, advanced, "glyph $character")
        }
    }
}
