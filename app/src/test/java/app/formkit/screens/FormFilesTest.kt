package app.formkit.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FileKind
import app.formkit.core.forms.FormCheck
import app.formkit.core.forms.allowing
import app.formkit.core.imaging.AndroidImageCodec
import app.formkit.core.imaging.OptionsValidation
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.SizeTarget
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.imaging.passport.Placement
import app.formkit.feature.passport.PassportRenderer
import app.formkit.feature.resize.ResizeOptions
import app.formkit.feature.resize.ResizeOutcome
import app.formkit.feature.resize.ResizeProcessor
import app.formkit.feature.signature.Drawing
import app.formkit.feature.signature.DrawnStroke
import app.formkit.feature.signature.SignatureOptions
import app.formkit.feature.signature.SignatureOutcome
import app.formkit.feature.signature.SignatureProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.sin
import kotlin.random.Random

/** Makes the real files each form asks for, with Android's own JPEG encoder, and holds them to the form's rules. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class FormFilesTest {

    @get:Rule val folder = TemporaryFolder()

    private val codec = AndroidImageCodec()
    private val resizer = ResizeProcessor(SourceImageDecoder(), codec, Dispatchers.Default)

    private fun check(id: String, file: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val rules = ExamForm.fileById(id)!!
        val size = PixelSize(bounds.outWidth, bounds.outHeight)
        val result = FormCheck.of(rules, file.length(), size, bounds.outMimeType == "image/jpeg")
        assertTrue("$id: ${file.length()} bytes, $size, $result", result.passes)
        // Nothing was added to make up the size: the file ends where the picture does.
        val bytes = file.readBytes()
        assertEquals(id, listOf(0xFF, 0xD9), bytes.takeLast(2).map { it.toInt() and 0xFF })
        assertEquals(size.width, BitmapFactory.decodeFile(file.path).width)
    }

    /** Red, then green, then blue from top to bottom. */
    private fun stripes(): File = folder.newFile().also { file ->
        val bitmap = Bitmap.createBitmap(300, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        listOf(Color.RED, Color.GREEN, Color.BLUE).forEachIndexed { i, color ->
            canvas.drawRect(0f, i * 300f, 300f, (i + 1) * 300f, Paint().apply { this.color = color })
        }
        file.writeBytes(codec.encode(bitmap, app.formkit.core.imaging.OutputFormat.Png, 100))
    }

    /** A picture with the fine detail a camera leaves everywhere, which is what gives a photo its size. */
    private fun photo(): File = folder.newFile().also { file ->
        val grain = Random(1)
        val pixels = IntArray(900 * 1200) { i ->
            val light = 120 + 60 * (i / 900) / 1200 + grain.nextInt(-14, 15)
            Color.rgb(light + 20, light, light - 20)
        }
        file.writeBytes(codec.encode(Bitmap.createBitmap(pixels, 900, 1200, Bitmap.Config.ARGB_8888), app.formkit.core.imaging.OutputFormat.Jpeg, 95))
    }

    @Test
    fun `a drawn signature meets every form's rules`() = runBlocking {
        // Three lines of joined loops, the way UPSC wants them signed.
        val drawing = Drawing(
            listOf(0.2f, 0.5f, 0.8f).map { row ->
                DrawnStroke(0.012f, (0..160).flatMap { i ->
                    val t = i / 160f
                    listOf(0.08f + 0.8f * t + 0.03f * sin(t * 90f), row + 0.1f * sin(t * 90f + 1.3f))
                })
            },
        )
        val processor = SignatureProcessor(SourceImageDecoder(), codec, Dispatchers.Default)
        for (rules in ExamForm.entries.flatMap { it.files }.filter { it.kind == FileKind.Signature }) {
            val target = (SignatureOptions.forForm(rules).validate() as OptionsValidation.Valid).target.allowing(rules)
            val done = processor.exportDrawing(drawing, target, File(folder.root, "s.jpg")).let { it as? SignatureOutcome.Done ?: error("${rules.id}: $it") }
            check(rules.id, done.file)
        }
    }

    @Test
    fun `a photo resized for each form meets its rules`() = runBlocking {
        val source = photo()
        for (rules in ExamForm.entries.flatMap { it.files }.filter { it.kind != FileKind.Signature }) {
            val target = (ResizeOptions.forForm(rules).validate() as OptionsValidation.Valid).target.allowing(rules)
            val done = resizer.resize(source, target, File(folder.root, "r.jpg")).let { it as? ResizeOutcome.Done ?: error("${rules.id}: $it") }
            check(rules.id, done.file)
        }
    }

    @Test
    fun `a size that can't be reached honestly is said so, not made up`() = runBlocking {
        val target = SizeTarget(maxBytes = 200_000, minBytes = 100_000, exactSize = PixelSize(200, 230))
        val outcome = resizer.resize(stripes(), target, File(folder.root, "f.jpg"))
        assertTrue("$outcome", outcome !is ResizeOutcome.Done)
    }

    @Test
    fun `the crop keeps the part that was chosen`() = runBlocking {
        val source = stripes()
        val target = SizeTarget(maxBytes = 50_000, exactSize = PixelSize(200, 200))
        for ((y, channel) in listOf(0f to 16, 0.5f to 8, 1f to 0)) {
            val done = resizer.resize(source, target, File(folder.root, "c.jpg"), cropY = y) as ResizeOutcome.Done
            val middle = BitmapFactory.decodeFile(done.file.path).getPixel(100, 100)
            assertTrue("at $y: ${Integer.toHexString(middle)}", (middle shr channel) and 0xFF > 240)
        }
    }

    @Test
    fun `the name and date strip goes under the photo and nowhere else`() {
        val frame = PixelSize(200, 230)
        val cutout = Bitmap.createBitmap(200, 230, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        val renderer = PassportRenderer(codec)
        val placement = Placement.cover(frame, frame)
        val plain = renderer.render(cutout, placement, frame, Color.WHITE)
        val labelled = renderer.render(cutout, placement, frame, Color.WHITE, listOf("A Very Long Name That Would Never Fit Otherwise", "25/12/2026"))

        assertEquals(Color.BLUE, plain.getPixel(2, 228))
        assertEquals(Color.WHITE, labelled.getPixel(2, 228))
        assertEquals(Color.BLUE, labelled.getPixel(100, 150))
        val dark = (0 until 200).filter { x -> (185 until 230).any { y -> Color.red(labelled.getPixel(x, y)) < 80 } }
        assertTrue("text should fit inside the photo: $dark", dark.isNotEmpty() && dark.first() >= 6 && dark.last() <= 193)
    }
}
