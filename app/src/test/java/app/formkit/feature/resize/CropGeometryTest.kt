package app.formkit.feature.resize

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.geometry.Size
import app.formkit.core.imaging.PixelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CropGeometryTest {

    private val box = Size(400f, 300f)

    @Test
    fun `a tall photo's crop slides up and down`() {
        val top = CropGeometry.of(box, PixelSize(300, 600), PixelSize(200, 200), 0.5f, 0f)
        assertEquals(Orientation.Vertical, top.moves)
        assertEquals(0f, top.frame.top, 0.01f)
        assertEquals(150f, top.travel, 0.01f)
        assertEquals(125f, top.frame.left, 0.01f)
        assertEquals(300f, CropGeometry.of(box, PixelSize(300, 600), PixelSize(200, 200), 0.5f, 1f).frame.bottom, 0.01f)
    }

    @Test
    fun `a wide photo's crop slides sideways`() {
        val right = CropGeometry.of(box, PixelSize(800, 300), PixelSize(200, 230), 1f, 0.5f)
        assertEquals(Orientation.Horizontal, right.moves)
        assertEquals(400f, right.frame.right, 0.01f)
    }

    @Test
    fun `nothing moves when the shapes match`() {
        assertNull(CropGeometry.of(box, PixelSize(400, 460), PixelSize(200, 230), 0.5f, 0.5f).moves)
    }
}
