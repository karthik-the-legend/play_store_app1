package app.formkit.core.imaging

import java.io.ByteArrayOutputStream
import kotlin.math.min

/**
 * Brings a JPEG up to a form's minimum size without touching the picture.
 *
 * Forms set minimums that small pictures can't reach: a 140×60 signature is about 4 KB at full
 * quality, and bank forms refuse anything under 10 KB. JPEG allows comment blocks that every
 * decoder skips, so the shortfall goes there. The pixels stay exactly the same.
 */
object JpegPadding {

    /** [jpeg] with enough comment bytes to be at least [minBytes], or null if it isn't a JPEG. */
    fun padTo(jpeg: ByteArray, minBytes: Long): ByteArray? {
        if (jpeg.size < 4 || jpeg[0] != MARKER || jpeg[1] != START_OF_IMAGE) return null
        var missing = minBytes - jpeg.size
        if (missing <= 0) return jpeg

        // After the JFIF header when there is one: it has to stay first to be recognised.
        val insertAt = if (jpeg[2] == MARKER && jpeg[3] == JFIF_HEADER && jpeg.size >= 6) {
            val length = ((jpeg[4].toInt() and 0xFF) shl 8) or (jpeg[5].toInt() and 0xFF)
            min(JFIF_LENGTH_AT + length, jpeg.size)
        } else {
            2
        }
        val output = ByteArrayOutputStream(jpeg.size + missing.toInt() + BLOCK_OVERHEAD)
        output.write(jpeg, 0, insertAt)
        while (missing > 0) {
            val payload = (missing - BLOCK_OVERHEAD).coerceIn(0, MAX_PAYLOAD.toLong()).toInt()
            val length = payload + 2
            output.write(MARKER.toInt())
            output.write(COMMENT.toInt())
            output.write(length shr 8)
            output.write(length and 0xFF)
            // Spaces, so a tool that prints the comment shows nothing odd.
            repeat(payload) { output.write(' '.code) }
            missing -= payload + BLOCK_OVERHEAD
        }
        output.write(jpeg, insertAt, jpeg.size - insertAt)
        return output.toByteArray()
    }

    private const val MARKER = 0xFF.toByte()
    private const val START_OF_IMAGE = 0xD8.toByte()
    private const val JFIF_HEADER = 0xE0.toByte()
    private const val COMMENT = 0xFE.toByte()

    /** Where the header's length field starts; the length counts from here. */
    private const val JFIF_LENGTH_AT = 4

    /** Marker and length. */
    private const val BLOCK_OVERHEAD = 4
    private const val MAX_PAYLOAD = 65_533
}
