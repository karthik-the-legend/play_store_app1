package app.formkit.core.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import app.formkit.core.forms.FileSignature
import app.formkit.core.forms.FileType
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Opens a finished picture again from disk and holds it to what was meant to be made: its size in
 * bytes, real format, pixels, that it's whole and upright, and that it shows the picture it was made
 * from. A tool only says "done" about a file that passed this.
 */
object FinishedImage {
    fun check(file: File, size: PixelSize, format: OutputFormat, maxBytes: Long, minBytes: Long = 0, meant: Bitmap? = null) {
        val written = file.length()
        check(written in max(1, minBytes)..maxBytes) { "Wrote $written bytes, outside $minBytes to $maxBytes" }
        val type = FileSignature.typeOf(file)
        check(type == if (format == OutputFormat.Jpeg) FileType.Jpeg else FileType.Png) { "Wrote a $type instead of a $format" }
        if (format == OutputFormat.Jpeg) {
            check(FileSignature.jpegIsWhole(file)) { "The JPEG has no end" }
            check(ExifInterface(file).rotationDegrees == 0) { "The picture still needs turning" }
        }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        check(options.outWidth == size.width && options.outHeight == size.height) { "Wrote ${options.outWidth}x${options.outHeight}, not $size" }

        // The header can be right while the picture isn't, so the pixels are decoded too.
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (size.longEdge / options.inSampleSize > LOOK_LONG_EDGE) options.inSampleSize *= 2
        val decoded = checkNotNull(BitmapFactory.decodeFile(file.path, options)) { "The finished picture doesn't open" }
        try {
            if (meant != null) {
                val apart = difference(decoded, meant)
                check(apart < MAX_DIFFERENCE) { "The finished picture is $apart away from what was drawn" }
            }
        } finally {
            decoded.recycle()
        }
    }

    /** How far apart two pictures of the same shape are, 0 to 255: the mean over a coarse grid of their brightness on white. */
    internal fun difference(a: Bitmap, b: Bitmap): Double {
        val first = grid(a)
        val second = grid(b)
        return first.indices.sumOf { abs(first[it] - second[it]) } / first.size
    }

    private fun grid(bitmap: Bitmap): DoubleArray {
        val sums = DoubleArray(CELLS * CELLS)
        val counts = IntArray(CELLS * CELLS)
        val row = IntArray(bitmap.width)
        // A big picture is sampled: every pixel of a few hundred rows says plenty.
        val step = max(1, bitmap.height / SAMPLED_ROWS)
        for (y in 0 until bitmap.height step step) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            val line = y * CELLS / bitmap.height * CELLS
            for (x in row.indices) {
                val color = row[x]
                val alpha = color ushr 24
                val luma = (((color shr 16) and 0xFF) * 77 + ((color shr 8) and 0xFF) * 150 + (color and 0xFF) * 29) / 256.0
                val cell = line + x * CELLS / bitmap.width
                sums[cell] += 255 - (255 - luma) * alpha / 255
                counts[cell]++
            }
        }
        // A picture under CELLS pixels wide or tall leaves some cells empty in both.
        return DoubleArray(sums.size) { if (counts[it] == 0) 0.0 else sums[it] / counts[it] }
    }

    private const val LOOK_LONG_EDGE = 1024
    private const val CELLS = 32
    private const val SAMPLED_ROWS = 512
    private const val MAX_DIFFERENCE = 20.0
}
