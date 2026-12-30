package app.formkit.core.imaging

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.math.max

class UnsupportedImageException(message: String) : IOException(message)

class DecodedImage(
    val bitmap: Bitmap,
    /** Dimensions of the file as the user sees it (rotation applied), before any downsampling. */
    val originalSize: PixelSize,
)

/**
 * Decodes photos with rotation applied and without running out of memory on 50 MP input.
 *
 * Every pixel comes out as ordinary sRGB. A phone that shoots in a wide colour space (Display P3) tags
 * its photos, and copying those numbers across unconverted would dull every colour. Android converts
 * while decoding from 8.0; Android 7 can't, so a wide-colour photo looks a little flat there.
 *
 * `BitmapFactory` plus `ExifInterface` on every API level keeps one code path. HEIC decodes
 * from Android 9, the version where the platform decoder added it.
 */
class SourceImageDecoder @Inject constructor() {

    /** Reads dimensions without decoding pixels. */
    fun readSize(file: File): PixelSize = orient(readBounds(file), readOrientation(file))

    /**
     * The photo, upright. With [maxLongEdge] it's halved until it fits. Without, it's kept whole up to
     * [MAX_DECODE_PIXELS], which every photo up to 16 MP is, because a file someone saves is made from this.
     */
    fun decode(file: File, maxLongEdge: Int? = null): DecodedImage {
        val bounds = readBounds(file)
        val orientation = readOrientation(file)

        var sampleSize = 1
        if (maxLongEdge != null) {
            while (max(bounds.width, bounds.height) / sampleSize > maxLongEdge) sampleSize *= 2
        } else {
            while (bounds.pixels / (sampleSize.toLong() * sampleSize) > MAX_DECODE_PIXELS) sampleSize *= 2
        }
        while (true) {
            try {
                val decoded = BitmapFactory.decodeFile(file.path, optionsFor(sampleSize))
                    ?: throw UnsupportedImageException("Could not decode ${file.name}")
                return DecodedImage(applyOrientation(decoded, orientation), orient(bounds, orientation))
            } catch (e: OutOfMemoryError) {
                // Half the size is better than no photo at all, but not over and over.
                if (max(bounds.width, bounds.height) / sampleSize <= SMALLEST_RETRY) throw e
                sampleSize *= 2
            }
        }
    }

    private fun optionsFor(sampleSize: Int) = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
    }

    private fun readBounds(file: File): PixelSize {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw UnsupportedImageException("Not a readable image: ${file.name}")
        }
        return PixelSize(options.outWidth, options.outHeight)
    }

    private fun readOrientation(file: File): Orientation = try {
        val exif = ExifInterface(file)
        Orientation(exif.rotationDegrees, exif.isFlipped)
    } catch (_: IOException) {
        Orientation.None
    }

    private fun orient(size: PixelSize, orientation: Orientation): PixelSize =
        if (orientation.degrees % 180 != 0) PixelSize(size.height, size.width) else size

    private fun applyOrientation(bitmap: Bitmap, orientation: Orientation): Bitmap {
        if (orientation == Orientation.None) return bitmap
        val matrix = Matrix().apply {
            // ExifInterface reports flips as a horizontal mirror followed by the rotation.
            if (orientation.flipped) postScale(-1f, 1f)
            postRotate(orientation.degrees.toFloat())
        }
        try {
            val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (oriented !== bitmap) bitmap.recycle()
            return oriented
        } catch (e: OutOfMemoryError) {
            bitmap.recycle()
            throw e
        }
    }

    private data class Orientation(val degrees: Int, val flipped: Boolean) {
        companion object {
            val None = Orientation(0, false)
        }
    }

    companion object {
        /** The longest side the scanner works at. */
        const val MAX_DECODE_LONG_EDGE = 4096

        /** 64 MB of pixels: a 16 MP photo whole, a 50 MP one at half its width. Before Android 8 pixels share the app's small heap. */
        val MAX_DECODE_PIXELS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) 16_800_000L else 12_600_000L
        private const val SMALLEST_RETRY = 1600
    }
}
