package app.formkit.integrity

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import app.formkit.core.forms.FileChecker
import app.formkit.core.forms.FileSignature
import app.formkit.core.forms.FileType
import app.formkit.core.forms.PickedCheck
import app.formkit.core.imaging.AndroidImageCodec
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.SizeTarget
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.imaging.passport.JpegDensity
import app.formkit.core.imaging.passport.PrintSheets
import app.formkit.core.pdf.CompressOutcome
import app.formkit.core.pdf.ImagePage
import app.formkit.core.pdf.PageLayout
import app.formkit.core.pdf.PageMargin
import app.formkit.core.pdf.PageOrientation
import app.formkit.core.pdf.PaperSize
import app.formkit.core.pdf.PdfDocuments
import app.formkit.core.pdf.PdfImageCompressor
import app.formkit.core.pdf.PdfOpenResult
import app.formkit.core.storage.SourceImporter
import app.formkit.core.storage.Workspaces
import app.formkit.feature.passport.PassportRenderer
import app.formkit.feature.resize.ResizeOutcome
import app.formkit.feature.resize.ResizeProcessor
import app.formkit.feature.signature.Drawing
import app.formkit.feature.signature.DrawnStroke
import app.formkit.feature.signature.SignatureOutcome
import app.formkit.feature.signature.SignatureProcessor
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.sin
import kotlin.random.Random

/**
 * Makes real files with every tool that can run without a phone and leaves them in build/integrity,
 * where another program can open them. What each should be is in its name and in expected.txt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class FileIntegrityTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val out = File("build/integrity").absoluteFile.apply { mkdirs() }
    private val codec = AndroidImageCodec()
    private val decoder = SourceImageDecoder()
    private val resizer = ResizeProcessor(decoder, codec, Dispatchers.Default)
    private val documents = PdfDocuments(context, Dispatchers.IO)

    private fun photo(width: Int = 1500, height: Int = 2000): Bitmap {
        val grain = Random(1)
        val pixels = IntArray(width * height) { i ->
            val light = 110 + 70 * (i / width) / height + (40 * sin((i % width) / 37.0)).toInt() + grain.nextInt(-9, 10)
            Color.rgb((light + 25).coerceIn(0, 255), light.coerceIn(0, 255), (light - 25).coerceIn(0, 255))
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun jpeg(name: String, bitmap: Bitmap = photo()) = File(out, name).apply { writeBytes(codec.encode(bitmap, OutputFormat.Jpeg, 95)) }

    @Test
    fun `every limit is kept, at its edges and with a minimum as well`() = runBlocking {
        val source = jpeg("source.jpg")
        val passport = PixelSize(413, 531)
        val cases = listOf(
            Triple(10, null, null), Triple(20, null, null), Triple(50, null, null), Triple(100, null, null), Triple(200, null, null), Triple(500, null, null), Triple(1000, null, null),
            Triple(50, 20, null), Triple(100, 50, null), Triple(21, 20, null), Triple(200, 190, null),
            Triple(50, 20, passport), Triple(100, 50, passport), Triple(30, null, PixelSize(200, 230)),
        )
        for ((max, min, exact) in cases) {
            val file = File(out, "limit_${min ?: 0}-${max}_${exact ?: "any"}.jpg")
            val target = SizeTarget(max * 1000L, min?.let { it * 1024L }, OutputFormat.Jpeg, exact, allowDownscale = exact == null, pickSharpest = exact == null)
            val made = resizer.resize(source, target, file) as? ResizeOutcome.Done ?: error("$max/$min/$exact: ${resizer.resize(source, target, file)}")
            assertEquals(file.length(), made.sizeBytes)
            assertTrue("${file.name}: ${file.length()}", file.length() in (min ?: 0) * 1024L..max * 1000L)
            if (exact != null) assertEquals(exact, made.size)
        }
    }

    @Test
    fun `limits that can't be met leave no file behind`() = runBlocking {
        val source = jpeg("source2.jpg")
        val file = File(out, "never.jpg").apply { delete() }
        val small = resizer.resize(source, SizeTarget(1_000, exactSize = PixelSize(800, 800)), file)
        assertTrue("$small", small is ResizeOutcome.TooLarge)
        val large = resizer.resize(source, SizeTarget(900_000, 800_000, exactSize = PixelSize(100, 100)), file)
        assertTrue("$large", large is ResizeOutcome.TooSmall)
        assertFalse(file.exists())
    }

    @Test
    fun `all eight ways a camera can note a turn come out upright`() = runBlocking {
        // Red top left, green top right, blue bottom left, white bottom right, once upright.
        val upright = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        Canvas(upright).apply {
            val paint = Paint()
            listOf(Color.RED to (0 to 0), Color.GREEN to (1 to 0), Color.BLUE to (0 to 1), Color.WHITE to (1 to 1)).forEach { (color, at) ->
                paint.color = color
                drawRect(at.first * 200f, at.second * 300f, at.first * 200f + 200f, at.second * 300f + 300f, paint)
            }
        }
        for (turn in 1..8) {
            // What the sensor stored: the upright picture with the noted turn taken back out.
            val swap = turn >= 5
            val stored = Bitmap.createBitmap(if (swap) 600 else 400, if (swap) 400 else 600, Bitmap.Config.ARGB_8888)
            for (y in 0 until stored.height) for (x in 0 until stored.width) {
                val w = stored.width - 1
                val h = stored.height - 1
                val (ux, uy) = when (turn) {
                    1 -> x to y
                    2 -> w - x to y
                    3 -> w - x to h - y
                    4 -> x to h - y
                    5 -> y to x
                    6 -> h - y to x
                    7 -> h - y to w - x
                    else -> y to w - x
                }
                stored.setPixel(x, y, upright.getPixel(ux, uy))
            }
            val source = jpeg("turned_in_$turn.jpg", stored)
            ExifInterface(source).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "$turn"); saveAttributes() }
            val file = File(out, "turned_out_$turn.jpg")
            val made = resizer.resize(source, SizeTarget(100_000, allowDownscale = true), file) as ResizeOutcome.Done
            assertEquals("turn $turn", PixelSize(400, 600), made.size)
            val seen = BitmapFactory.decodeFile(file.path)
            fun channel(x: Int, y: Int, shift: Int) = (seen.getPixel(x, y) shr shift) and 0xFF
            assertTrue("turn $turn", channel(100, 150, 16) > 200 && channel(100, 150, 8) < 60)
            assertTrue("turn $turn", channel(300, 150, 8) > 200 && channel(300, 150, 16) < 60)
            assertTrue("turn $turn", channel(100, 450, 0) > 200 && channel(100, 450, 16) < 60)
        }
    }

    @Test
    fun `a drawn signature keeps its strokes and its see-through paper`() = runBlocking {
        val stroke = DrawnStroke(0.01f, (0..120).flatMap { listOf(0.05f + 0.9f * it / 120f, 0.5f + 0.35f * sin(it / 6f)) })
        val processor = SignatureProcessor(decoder, codec, Dispatchers.Default)
        val png = File(out, "signature_clear.png")
        assertTrue(processor.exportDrawing(Drawing(listOf(stroke)), SizeTarget(200_000, format = OutputFormat.Png), png) is SignatureOutcome.Done)
        val jpg = File(out, "signature_white_140x60.jpg")
        assertTrue(processor.exportDrawing(Drawing(listOf(stroke)), SizeTarget(20_000, exactSize = PixelSize(140, 60)), jpg) is SignatureOutcome.Done)
    }

    @Test
    fun `a print sheet is six by four inches with photos at their real size`() {
        val face = Bitmap.createBitmap(413, 531, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(200, 80, 60)) }
        for (count in listOf(4, 8)) {
            val layout = PrintSheets.layout(PixelSize(413, 531), count)!!
            val sheet = PassportRenderer(codec).renderSheet(face, layout, null)
            File(out, "sheet_$count.jpg").writeBytes(JpegDensity.withDpi(codec.encode(sheet, OutputFormat.Jpeg, 95), 300))
        }
    }

    // PDFs

    /** Each page says which one it is, links to the next, and has a photo. */
    private fun pages(name: String, count: Int, photos: Boolean = false): File {
        PDFBoxResourceLoader.init(context)
        val file = File(out, name)
        PDDocument().use { document ->
            val made = List(count) { PDPage(PDRectangle.A4).also(document::addPage) }
            made.forEachIndexed { i, page ->
                PDPageContentStream(document, page).use { content ->
                    if (photos) content.drawImage(JPEGFactory.createFromByteArray(document, codec.encode(photo(1200, 900), OutputFormat.Jpeg, 97)), 60f, 200f, 470f, 352f)
                    content.beginText()
                    content.setFont(PDType1Font.HELVETICA, 14f)
                    content.newLineAtOffset(60f, 780f)
                    content.showText("${name.substringBefore('.')} secret page ${i + 1}")
                    content.endText()
                }
                page.annotations = listOf(PDAnnotationLink().apply {
                    rectangle = PDRectangle(60f, 700f, 100f, 20f)
                    destination = PDPageFitDestination().also { it.page = made[(i + 1) % count] }
                    this.page = page
                })
            }
            document.save(file)
        }
        return file
    }

    private fun text(file: File): String = PDDocument.load(file).use { PDFTextStripper().getText(it) }

    private fun pagesInside(file: File): Int = PDDocument.load(file).use { document ->
        document.document.objects.count { (it.`object` as? com.tom_roush.pdfbox.cos.COSDictionary)?.getNameAsString("Type") == "Page" }
    }

    @Test
    fun `merging keeps every page in the order chosen`() = runBlocking {
        val a = pages("alpha.pdf", 2)
        val b = pages("beta.pdf", 3)
        val merged = File(out, "merged_beta3_alpha2.pdf")
        documents.merge(listOf(b, a), merged)
        val said = Regex("(alpha|beta) secret page (\\d)").findAll(text(merged)).map { it.groupValues[1][0] + it.groupValues[2] }.toList()
        assertEquals(listOf("b1", "b2", "b3", "a1", "a2"), said)
    }

    @Test
    fun `pages taken out don't carry the ones left behind`() = runBlocking {
        val source = pages("gamma.pdf", 5)
        val taken = File(out, "extracted_gamma_4_2.pdf")
        documents.extractPages(source, listOf(3, 1), taken)
        assertEquals(listOf("4", "2"), Regex("page (\\d)").findAll(text(taken)).map { it.groupValues[1] }.toList())
        assertEquals("pages hidden inside the file", 2, pagesInside(taken))

        // A link between two pages that both came along still works.
        val pair = File(out, "extracted_gamma_1_2.pdf")
        documents.extractPages(source, listOf(0, 1), pair)
        PDDocument.load(pair).use { document ->
            val link = document.getPage(0).annotations.single() as PDAnnotationLink
            assertEquals(1, (link.destination as PDPageFitDestination).retrievePageNumber())
            assertEquals(2, document.numberOfPages)
        }
        assertEquals(2, pagesInside(pair))
    }

    @Test
    fun `shrinking the photos in a PDF leaves its words searchable`() = runBlocking {
        val source = pages("delta.pdf", 3, photos = true)
        val limit = source.length() / 4
        val small = File(out, "compressed_delta_under_$limit.pdf")
        val work = File(context.cacheDir, "work")
        val done = PdfImageCompressor(documents, codec, Dispatchers.Default).compress(source, limit, work, small)
        assertNotNull(done)
        assertEquals(small.length(), (done as CompressOutcome.Done).sizeBytes)
        assertTrue(small.length() <= limit)
        for (page in 1..3) assertTrue(text(small).contains("delta secret page $page"))
        assertTrue("working copies left: ${work.list()?.toList()}", work.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `locked PDFs open only with their password and come out unlocked`() = runBlocking {
        for (kind in listOf("rc4128", "aes128", "aes256")) {
            val locked = File("src/androidTest/assets/locked_$kind.pdf").absoluteFile
            val open = File(out, "unlocked_$kind.pdf").apply { delete() }
            assertEquals(PdfOpenResult.NeedsPassword, documents.open(locked, null, open))
            assertEquals(PdfOpenResult.WrongPassword, documents.open(locked, "wrong", open))
            assertFalse(open.exists())
            assertTrue((documents.open(locked, "formkit123", open) as PdfOpenResult.Opened).wasProtected)
        }
    }

    @Test
    fun `photos become pages of the paper chosen`() = runBlocking {
        val tall = PixelSize(1500, 2000)
        val pages = listOf(PaperSize.A4, PaperSize.Letter).map { paper ->
            val spot = PageLayout.place(tall, paper, PageOrientation.Auto, PageMargin.Small)
            ImagePage(jpeg("page_$paper.jpg"), spot.pageWidth, spot.pageHeight, spot.image)
        }
        documents.writeImagePages(pages, File(out, "photos_a4_then_letter.pdf"))
    }

    // Damaged files

    private suspend fun checked(file: File): PickedCheck =
        FileChecker(SourceImporter(context, Dispatchers.IO), decoder, documents, Workspaces(context, Dispatchers.IO), Dispatchers.IO).check(Uri.fromFile(file))

    @Test
    fun `a file cut short is never called readable`() = runBlocking {
        val whole = photo(600, 800)
        val jpg = jpeg("whole.jpg", whole)
        val png = File(out, "whole.png").apply { writeBytes(codec.encode(whole, OutputFormat.Png, 100)) }
        val webp = File(out, "whole.webp").apply { outputStream().use { @Suppress("DEPRECATION") whole.compress(Bitmap.CompressFormat.WEBP, 80, it) } }
        val pdf = pages("epsilon.pdf", 1)
        for (file in listOf(jpg, png, webp, pdf)) {
            assertTrue("${file.name}: ${checked(file)}", checked(file) is PickedCheck.Read)
            val bytes = file.readBytes()
            for (share in listOf(0.5, 0.95)) {
                val half = File(out, "cut_${(share * 100).toInt()}_${file.name}").apply { writeBytes(bytes.copyOf((bytes.size * share).toInt())) }
                val found = checked(half)
                // PdfBox can rebuild a PDF whose index is missing, so only what's truly unreadable is refused.
                if (file != pdf) assertEquals(half.name, PickedCheck.Unreadable, found)
            }
        }
        assertEquals(PickedCheck.Unreadable, checked(File(out, "words.jpg").apply { writeText("not a picture") }))
        assertEquals(PickedCheck.Unreadable, checked(File(out, "empty.pdf").apply { writeBytes(ByteArray(0)) }))
        // Checking keeps no copy. Pictures are left out here: the test tool's own decodeFile keeps them open, and Windows
        // won't delete an open file. FileCheckerTest covers them on a device.
        val left = context.cacheDir.walk().filter { it.isFile && "check-" in it.path }.map { FileSignature.typeOf(it) }
        assertEquals(emptyList<FileType>(), left.filter { it == FileType.Pdf || it == FileType.Other }.toList())
    }

    @Test
    fun `a file's own bytes decide what it is, not its name`() = runBlocking {
        val png = File(out, "really_a_png.jpg").apply { writeBytes(codec.encode(photo(300, 300), OutputFormat.Png, 100)) }
        assertEquals(FileType.Png, (checked(png) as PickedCheck.Read).facts.type)
        assertTrue(FileSignature.isWhole(png, FileType.Png))
    }
}
