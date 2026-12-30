package app.formkit.feature.resize

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.formkit.core.imaging.PixelSize
import kotlin.math.abs
import kotlin.math.min

/** Where the crop sits on a photo shown to fit inside a box, in the box's pixels. */
internal class CropGeometry(val photo: Rect, val frame: Rect) {
    val moves: Orientation? = when {
        photo.width - frame.width > 1f -> Orientation.Horizontal
        photo.height - frame.height > 1f -> Orientation.Vertical
        else -> null
    }

    /** How far the frame can travel. */
    val travel: Float get() = if (moves == Orientation.Horizontal) photo.width - frame.width else photo.height - frame.height

    companion object {
        /** Whether fitting [photo] to [target]'s shape leaves anything to choose. */
        fun needsCrop(photo: PixelSize, target: PixelSize): Boolean = of(Size(NOMINAL_BOX, NOMINAL_BOX), photo, target, 0f, 0f).moves != null

        private const val NOMINAL_BOX = 1000f

        fun of(box: Size, photo: PixelSize, target: PixelSize, x: Float, y: Float): CropGeometry {
            val scale = min(box.width / photo.width, box.height / photo.height)
            val shown = Size(photo.width * scale, photo.height * scale)
            val photoRect = Rect(Offset((box.width - shown.width) / 2, (box.height - shown.height) / 2), shown)
            val ratio = target.aspectRatio.toFloat()
            val kept = if (shown.width / shown.height > ratio) Size(shown.height * ratio, shown.height) else Size(shown.width, shown.width / ratio)
            val corner = photoRect.topLeft + Offset((shown.width - kept.width) * x, (shown.height - kept.height) * y)
            return CropGeometry(photoRect, Rect(corner, kept))
        }
    }
}

/**
 * Dims what an exact size will cut off the photo underneath, and lets the bright part be dragged.
 * Cropping from the centre, the usual way, takes the top off heads in tall photos.
 */
@Composable
internal fun CropFrame(
    photo: PixelSize,
    target: PixelSize,
    x: Float,
    y: Float,
    onMove: (x: Float, y: Float) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val geometry = if (box == IntSize.Zero) null else CropGeometry.of(Size(box.width.toFloat(), box.height.toFloat()), photo, target, x, y)
    val axis = geometry?.moves
    val position = if (axis == Orientation.Horizontal) x else y
    val latest by rememberUpdatedState(position)
    val move: (Float) -> Unit = { value ->
        val next = value.coerceIn(0f, 1f)
        if (axis == Orientation.Horizontal) onMove(next, y) else onMove(x, next)
    }
    val drag = rememberDraggableState { delta -> geometry?.takeIf { it.travel > 0f }?.let { move(latest + delta / it.travel) } }

    // Only along the way it can move, so the page still scrolls when swiping the other way.
    val interactive = if (axis == null) Modifier else Modifier
        .draggable(drag, axis)
        .semantics {
            this.contentDescription = contentDescription
            progressBarRangeInfo = ProgressBarRangeInfo(position, 0f..1f)
            setProgress { wanted -> (abs(wanted - position) > 0.001f).also { if (it) move(wanted) } }
        }
    Canvas(modifier.onSizeChanged { box = it }.then(interactive)) {
        val current = geometry ?: return@Canvas
        if (current.moves == null) return@Canvas
        val shade = Color.Black.copy(alpha = 0.6f)
        val outer = current.photo
        val kept = current.frame
        if (current.moves == Orientation.Horizontal) {
            drawRect(shade, outer.topLeft, Size(kept.left - outer.left, outer.height))
            drawRect(shade, Offset(kept.right, outer.top), Size(outer.right - kept.right, outer.height))
        } else {
            drawRect(shade, outer.topLeft, Size(outer.width, kept.top - outer.top))
            drawRect(shade, Offset(outer.left, kept.bottom), Size(outer.width, outer.bottom - kept.bottom))
        }
        drawRect(Color.White, kept.topLeft, kept.size, style = Stroke(2.dp.toPx()))
    }
}
