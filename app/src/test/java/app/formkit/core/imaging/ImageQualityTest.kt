package app.formkit.core.imaging

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import app.formkit.core.imaging.passport.ForegroundMask
import app.formkit.core.imaging.passport.Placement
import app.formkit.core.imaging.signature.SignatureCleaner
import app.formkit.feature.passport.PassportRenderer
import app.formkit.feature.resize.ResizeOutcome
import app.formkit.feature.resize.ResizeProcessor
import app.formkit.feature.signature.SignatureOutcome
import app.formkit.feature.signature.SignatureProcessor
import app.formkit.feature.signature.CropRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * The picture tools against the photos people really have: huge, sideways, faint, broken, mislabelled, and right at a
 * limit. Every finished file is opened again with Android's own decoder and measured there.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class ImageQualityTest {

    @get:Rule val folder = TemporaryFolder()

    private val codec = AndroidImageCodec()
    private val decoder = SourceImageDecoder()
    private val resizer = ResizeProcessor(decoder, codec, Dispatchers.Default)
    private val signatures = SignatureProcessor(decoder, codec, Dispatchers.Default)

    private fun resize(source: File, target: SizeTarget, name: String = "out.${target.format.extension}"): ResizeOutcome =
        runBlocking { resizer.resize(source, target, File(folder.root, name)) }

    private fun done(outcome: ResizeOutcome): Pair<ResizeOutcome.Done, Bitmap> {
        assertTrue("$outcome", outcome is ResizeOutcome.Done)
        outcome as ResizeOutcome.Done
        assertEquals("size read back", outcome.file.length(), outcome.sizeBytes)
        val bitmap = BitmapFactory.decodeFile(outcome.file.path)
        assertEquals("pixels read back", outcome.size, PixelSize(bitmap.width, bitmap.height))
        return outcome to bitmap
    }

    private fun save(bitmap: Bitmap, name: String, format: OutputFormat = OutputFormat.Jpeg, quality: Int = 94) =
        File(folder.root, name).also { it.writeBytes(codec.encode(bitmap, format, quality)) }

    /** Soft colour with fine texture over it, so encoders have real work to do. */
    private fun scene(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val row = IntArray(width)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val wave = (24 * sin(x * 0.09) * sin(y * 0.07) + 14 * sin(x * 0.9 + y * 0.5)).toInt()
                row[x] = Color.rgb((150 + wave + 60 * x / width).coerceIn(0, 255), (120 + wave).coerceIn(0, 255), (90 + wave + 80 * y / height).coerceIn(0, 255))
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1)
        }
        bitmap.setHasAlpha(false)
        return bitmap
    }

    private fun near(expected: Int, actual: Int, by: Int = 14) =
        abs(Color.red(expected) - Color.red(actual)) <= by && abs(Color.green(expected) - Color.green(actual)) <= by && abs(Color.blue(expected) - Color.blue(actual)) <= by

    @Test
    fun `a 13 MP photo keeps every pixel when only its file size is limited`() {
        val big = scene(4160, 3120)
        val file = save(big, "big.jpg", quality = 90)
        big.recycle()

        val (result, bitmap) = done(resize(file, SizeTarget(maxBytes = 6_000_000)))

        assertEquals(PixelSize(4160, 3120), result.size)
        bitmap.recycle()
    }

    @Test
    fun `a photo over the memory limit is halved, not refused`() {
        val file = save(scene(6200, 3100), "huge.jpg", quality = 70)

        val decoded = decoder.decode(file)

        assertEquals(PixelSize(6200, 3100), decoded.originalSize)
        assertEquals(3100, decoded.bitmap.width)
        decoded.bitmap.recycle()
    }

    @Test
    fun `every camera rotation comes out upright, with nothing left to turn`() {
        // Upright: red, green / blue, white, taller than wide.
        val corners = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.WHITE)
        val upright = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888)
        Canvas(upright).apply {
            corners.forEachIndexed { i, color -> drawRect(150f * (i % 2), 200f * (i / 2), 150f * (i % 2 + 1), 200f * (i / 2 + 1), Paint().apply { this.color = color }) }
        }
        for (turn in 1..8) {
            // What the camera would have stored for this tag: the upright picture with the tag's turn undone.
            val matrix = android.graphics.Matrix().apply {
                when (turn) {
                    2 -> postScale(-1f, 1f)
                    3 -> postRotate(180f)
                    4 -> postScale(1f, -1f)
                    5 -> { postRotate(90f); postScale(-1f, 1f) }
                    6 -> postRotate(-90f)
                    7 -> { postRotate(90f); postScale(1f, -1f) }
                    8 -> postRotate(90f)
                }
            }
            val stored = Bitmap.createBitmap(upright, 0, 0, 300, 400, matrix, false)
            val file = save(stored, "turn$turn.jpg")
            ExifInterface(file).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "$turn"); saveAttributes() }

            val (result, bitmap) = done(resize(file, SizeTarget(maxBytes = 60_000, exactSize = PixelSize(150, 200)), "up$turn.jpg"))

            corners.forEachIndexed { i, color ->
                val seen = bitmap.getPixel(37 + 75 * (i % 2), 50 + 100 * (i / 2))
                assertTrue("tag $turn, corner $i is ${Integer.toHexString(seen)}", near(color, seen))
            }
            assertEquals("tag $turn", 0, ExifInterface(result.file).rotationDegrees)
        }
    }

    @Test
    fun `portrait and landscape photos are cropped, never squashed`() {
        for ((width, height) in listOf(900 to 1600, 1600 to 900)) {
            val photo = scene(width, height)
            Canvas(photo).drawCircle(width / 2f, height / 2f, 200f, Paint().apply { color = Color.BLACK })
            val (_, bitmap) = done(resize(save(photo, "p$width.jpg"), SizeTarget(maxBytes = 100_000, exactSize = PixelSize(400, 400))))
            fun dark(x: Int, y: Int) = Color.green(bitmap.getPixel(x, y)) < 60
            val across = (0 until 400).count { dark(it, 200) }
            val down = (0 until 400).count { dark(200, it) }
            assertTrue("$width x $height: circle is $across by $down", abs(across - down) <= 2)
        }
    }

    @Test
    fun `limits hold to the byte`() {
        val file = save(scene(900, 1200), "p.jpg")
        val target = SizeTarget(maxBytes = 50_000, exactSize = PixelSize(300, 400))
        val at = done(resize(file, target)).first.sizeBytes
        for (limit in listOf(at - 1, at, at + 1)) {
            val (result, _) = done(resize(file, target.copy(maxBytes = limit)))
            assertTrue("${result.sizeBytes} for a limit of $limit", result.sizeBytes <= limit)
            if (limit >= at) assertEquals("the same file still fits its own size", at, result.sizeBytes)
        }
        val (between, _) = done(resize(file, target.copy(minBytes = at - 2_000, maxBytes = at)))
        assertTrue(between.sizeBytes in at - 2_000..at)
    }

    @Test
    fun `what can't be done is said, not faked`() {
        val file = save(scene(900, 1200), "p.jpg")
        val tooLarge = resize(file, SizeTarget(maxBytes = 1_500, exactSize = PixelSize(900, 1200)))
        assertTrue("$tooLarge", tooLarge is ResizeOutcome.TooLarge && tooLarge.smallestBytes > 1_500)
        val tooSmall = resize(file, SizeTarget(maxBytes = 500_000, minBytes = 300_000, exactSize = PixelSize(60, 80)))
        assertTrue("$tooSmall", tooSmall is ResizeOutcome.TooSmall && tooSmall.largestBytes < 300_000)
        val png = resize(file, SizeTarget(maxBytes = 20_000, format = OutputFormat.Png, exactSize = PixelSize(900, 1200)))
        assertTrue("$png", png is ResizeOutcome.TooLarge)
    }

    @Test
    fun `transparency survives as PNG and becomes white as JPG`() {
        val mark = Bitmap.createBitmap(600, 200, Bitmap.Config.ARGB_8888)
        // Red hides under the clear pixels, as some editors leave it.
        mark.eraseColor(0x00FF0000)
        Canvas(mark).drawLine(60f, 150f, 540f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF101050.toInt(); strokeWidth = 14f })
        val file = save(mark, "mark.png", OutputFormat.Png)

        val (_, png) = done(resize(file, SizeTarget(maxBytes = 100_000, format = OutputFormat.Png, exactSize = PixelSize(300, 100))))
        assertEquals("clear stays clear", 0, png.getPixel(5, 5) ushr 24)
        assertEquals("ink stays solid", 255, png.getPixel(150, 50) ushr 24)
        for (y in 0 until 100) for (x in 0 until 300) {
            val pixel = png.getPixel(x, y)
            if (pixel ushr 24 > 40) assertTrue("a red fringe at $x,$y: ${Integer.toHexString(pixel)}", Color.red(pixel) < 60)
        }
        val (_, jpg) = done(resize(file, SizeTarget(maxBytes = 100_000, exactSize = PixelSize(300, 100))))
        assertTrue("white behind it", near(Color.WHITE, jpg.getPixel(5, 5), 4))
    }

    @Test
    fun `a faint photo isn't washed out or stretched`() {
        val faint = Bitmap.createBitmap(800, 800, Bitmap.Config.ARGB_8888)
        Canvas(faint).apply {
            drawColor(Color.rgb(140, 140, 140))
            drawRect(200f, 200f, 600f, 600f, Paint().apply { color = Color.rgb(152, 150, 148) })
        }
        val (_, bitmap) = done(resize(save(faint, "faint.jpg"), SizeTarget(maxBytes = 30_000, exactSize = PixelSize(200, 200))))
        assertTrue(near(Color.rgb(140, 140, 140), bitmap.getPixel(20, 20), 3))
        assertTrue(near(Color.rgb(152, 150, 148), bitmap.getPixel(100, 100), 3))
    }

    @Test
    fun `broken files are refused and a wrong extension doesn't matter`() {
        for ((name, bytes) in listOf("empty.jpg" to ByteArray(0), "junk.jpg" to ByteArray(4000) { (it * 31).toByte() }, "text.png" to "not a picture".toByteArray())) {
            val file = File(folder.root, name).apply { writeBytes(bytes) }
            assertThrows(name, UnsupportedImageException::class.java) { decoder.decode(file) }
        }
        val png = save(scene(300, 300), "really-a-png.jpg", OutputFormat.Png)
        val (result, _) = done(resize(png, SizeTarget(maxBytes = 50_000, exactSize = PixelSize(100, 100))))
        FinishedImage.check(result.file, PixelSize(100, 100), OutputFormat.Jpeg, 50_000)
    }

    @Test
    fun `wide colour photos are converted, not relabelled`() {
        val wide = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888, false, ColorSpace.get(ColorSpace.Named.DISPLAY_P3))
        Canvas(wide).drawColor(Color.rgb(200, 90, 60))
        val file = save(wide, "p3.jpg", quality = 98)

        val (_, bitmap) = done(resize(file, SizeTarget(maxBytes = 50_000, exactSize = PixelSize(100, 100))))

        assertTrue("came out as ${Integer.toHexString(bitmap.getPixel(50, 50))}", near(Color.rgb(200, 90, 60), bitmap.getPixel(50, 50), 5))
        assertEquals(ColorSpace.get(ColorSpace.Named.SRGB), bitmap.colorSpace)
    }

    @Test
    fun `a finished file that isn't what was meant is never handed over`() {
        val picture = scene(300, 400)
        val size = PixelSize(300, 400)
        val good = save(picture, "good.jpg")
        FinishedImage.check(good, size, OutputFormat.Jpeg, good.length(), good.length(), picture)

        fun refused(why: String, block: () -> Unit) = assertThrows(why, IllegalStateException::class.java, block)
        refused("one byte over") { FinishedImage.check(good, size, OutputFormat.Jpeg, good.length() - 1) }
        refused("one byte under") { FinishedImage.check(good, size, OutputFormat.Jpeg, 1_000_000, good.length() + 1) }
        refused("wrong pixels") { FinishedImage.check(good, PixelSize(400, 300), OutputFormat.Jpeg, 1_000_000) }
        refused("wrong format") { FinishedImage.check(good, size, OutputFormat.Png, 1_000_000) }
        val half = File(folder.root, "half.jpg").apply { writeBytes(good.readBytes().let { it.copyOf(it.size / 2) }) }
        refused("cut short") { FinishedImage.check(half, size, OutputFormat.Jpeg, 1_000_000) }
        val black = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        refused("another picture") { FinishedImage.check(good, size, OutputFormat.Jpeg, 1_000_000, 0, black) }
        val turned = save(picture, "turned.jpg")
        ExifInterface(turned).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
        refused("needs turning") { FinishedImage.check(turned, size, OutputFormat.Jpeg, 1_000_000) }
    }

    @Test
    fun `signatures in light ink, on dark paper and in small photos come out whole`() {
        class Case(val name: String, val width: Int, val paper: Int, val ink: Int, val pen: Float)
        val cases = listOf(
            Case("blue pen", 1600, Color.rgb(235, 232, 225), Color.rgb(35, 45, 130), 6f),
            Case("light blue", 1600, Color.rgb(235, 232, 225), Color.rgb(130, 160, 215), 6f),
            Case("pencil", 1600, Color.rgb(238, 238, 236), Color.rgb(165, 165, 168), 5f),
            Case("dark paper", 1600, Color.rgb(112, 96, 74), Color.rgb(28, 26, 40), 6f),
            Case("small photo", 320, Color.rgb(235, 232, 225), Color.rgb(35, 45, 130), 2.5f),
        )
        for (case in cases) {
            val height = case.width / 2
            val paper = Bitmap.createBitmap(case.width, height, Bitmap.Config.ARGB_8888)
            val points = (0..200).map { t -> case.width * (0.15f + 0.7f * t / 200f) to height * (0.5f + 0.25f * sin(t * 0.16f)) }
            Canvas(paper).apply {
                drawColor(case.paper)
                val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = case.ink; strokeWidth = case.pen; strokeCap = Paint.Cap.ROUND }
                points.zipWithNext { a, b -> drawLine(a.first, a.second, b.first, b.second, pen) }
            }
            val work = runBlocking { signatures.loadPhoto(save(paper, "${case.name}.jpg", quality = 92)) }
            val mask = SignatureCleaner.clean(work.reading, 0.5f)
            val kept = points.count { (x, y) -> mask.at(x.toInt(), y.toInt()) >= 128 } / points.size.toDouble()
            assertTrue("${case.name}: $kept of the signature kept", kept > 0.97)

            val output = File(folder.root, "${case.name}-out.jpg")
            val target = SizeTarget(maxBytes = 20_000, exactSize = PixelSize(140, 60))
            val ink = SignatureCleaner.findInkBounds(mask)!!
            val crop = CropRect(ink.left / mask.width.toFloat(), ink.top / mask.height.toFloat(), ink.right / mask.width.toFloat(), ink.bottom / mask.height.toFloat())
            val outcome = runBlocking { signatures.exportPhoto(work, 0.5f, crop, target, output) }
            assertTrue("${case.name}: $outcome", outcome is SignatureOutcome.Done)
            val small = BitmapFactory.decodeFile(output.path)
            assertEquals(PixelSize(140, 60), PixelSize(small.width, small.height))
            val darkest = (0 until 60).minOf { y -> (0 until 140).minOf { x -> Color.green(small.getPixel(x, y)) } }
            assertTrue("${case.name}: the darkest pixel is $darkest", darkest < 130)
        }
    }

    @Test
    fun `a zoomed in passport photo is made from the original, not the editor's copy`() {
        // Fine stripes the full-size photo holds and a half-size copy can't.
        val original = Bitmap.createBitmap(3200, 2400, Bitmap.Config.ARGB_8888)
        val row = IntArray(3200) { if ((it + 1) / 2 % 2 == 0) Color.rgb(60, 50, 40) else Color.rgb(200, 180, 160) }
        for (y in 0 until 2400) original.setPixels(row, 0, 3200, 0, y, 3200, 1)
        original.setHasAlpha(false)
        val copy = codec.scale(original, PixelSize(1600, 1200))
        val size = PixelSize(1600, 1200)
        val mask = ForegroundMask.solid(1600, 1200)
        val renderer = PassportRenderer(codec)
        val frame = PixelSize(600, 600)
        val zoomed = Placement(800f, 600f, 300f)

        val detailed = renderer.detailed(original, size, mask, zoomed, frame)!!
        val before = renderer.render(renderer.cutout(copy, mask), zoomed, frame, Color.WHITE)
        val after = renderer.render(detailed.cutout, detailed.placement, frame, Color.WHITE)

        fun contrast(bitmap: Bitmap): Int { val greens = (100 until 500).map { Color.green(bitmap.getPixel(it, 300)) }; return greens.max() - greens.min() }
        assertTrue("stripes ${contrast(before)} before, ${contrast(after)} after", contrast(after) > contrast(before) * 1.2 && contrast(after) > 100)
        // The same part of the photo, in the same place.
        assertTrue(FinishedImage.difference(before, after) < 6)
        assertNull("a full view needs no more than the copy has", renderer.detailed(original, size, mask, Placement(800f, 600f, 1200f), frame))
        assertNotNull(detailed)
    }
}
