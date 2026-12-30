package app.formkit.feature

import app.formkit.core.imaging.passport.BrushMode
import app.formkit.core.imaging.passport.BrushStroke
import app.formkit.core.imaging.passport.MaskEdits
import app.formkit.feature.passport.colorOf
import app.formkit.feature.passport.hexOf
import app.formkit.feature.signature.Drawing
import app.formkit.feature.signature.DrawnStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoTest {

    private val a = DrawnStroke(0.01f, listOf(0f, 0f))
    private val b = DrawnStroke(0.01f, listOf(1f, 1f))

    @Test
    fun `a signature goes back and forward one stroke at a time`() {
        val both = Drawing() + a + b
        assertEquals(listOf(a), both.undo().strokes)
        assertEquals(listOf(a, b), both.undo().undo().redo().redo().strokes)
        assertFalse("drawing again ends redo", (both.undo() + a).canRedo)
    }

    @Test
    fun `clearing a signature by mistake can be undone`() {
        val cleared = (Drawing() + a + b).clear()
        assertTrue(cleared.isEmpty && cleared.canUndo)
        assertEquals(listOf(a, b), cleared.undo().strokes)
        assertFalse(Drawing().canUndo)
    }

    @Test
    fun `touch-ups redo in the order they were made, even after undoing all`() {
        val one = BrushStroke(BrushMode.Erase, 0.1f, listOf(0f, 0f))
        val two = one.copy(radius = 0.2f)
        val edits = MaskEdits() + one + two
        assertEquals(listOf(one, two), edits.undoAll().redo().redo().strokes)
        assertEquals(listOf(one, two), edits.undo().redo().strokes)
        assertFalse(edits.redo().canRedo)
    }

    @Test
    fun `a colour code reads back as the same colour`() {
        val blue = 0xFFD8E7F5.toInt()
        assertEquals("D8E7F5", hexOf(blue))
        assertEquals(blue, colorOf("D8E7F5"))
        assertNull(colorOf("D8E"))
    }
}
