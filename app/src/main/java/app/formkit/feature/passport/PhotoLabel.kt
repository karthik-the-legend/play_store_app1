package app.formkit.feature.passport

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.min

/**
 * The name and date some forms want printed on the photo: black on a white strip along the bottom.
 * The editor's preview and the finished file both draw it here, so they can't disagree.
 */
object PhotoLabel {

    /** How much of the photo's height each line takes. */
    private const val LINE_HEIGHT = 0.085f
    private const val PADDING = 0.02f
    private const val TEXT_TO_LINE = 0.8f
    private const val SIDE_MARGIN = 0.04f

    /** How much of the photo's height is left above the strip when it has [lineCount] lines. */
    fun shareAbove(lineCount: Int): Float = if (lineCount == 0) 1f else 1f - LINE_HEIGHT * lineCount - PADDING * 2

    fun draw(canvas: Canvas, width: Float, height: Float, lines: List<String>) {
        if (lines.isEmpty()) return
        val line = height * LINE_HEIGHT
        val top = height * shareAbove(lines.size)
        canvas.drawRect(0f, top, width, height, Paint().apply { color = Color.WHITE })

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val room = width * (1 - SIDE_MARGIN * 2)
        lines.forEachIndexed { index, value ->
            text.textSize = line * TEXT_TO_LINE
            // A long name shrinks to fit rather than running off the edge.
            text.textSize *= min(1f, room / text.measureText(value))
            val middle = top + height * PADDING + line * (index + 0.5f)
            canvas.drawText(value, width / 2, middle - (text.ascent() + text.descent()) / 2, text)
        }
    }
}
