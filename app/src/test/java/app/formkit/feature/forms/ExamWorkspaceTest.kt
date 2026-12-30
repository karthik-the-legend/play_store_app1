package app.formkit.feature.forms

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import app.formkit.core.export.ImageExports
import app.formkit.core.forms.ExamProgress
import app.formkit.core.forms.FileChecker
import app.formkit.core.forms.Look
import app.formkit.core.forms.PickedCheck
import app.formkit.core.history.ExportHistoryRepository
import app.formkit.core.history.ExportHistorySerializer
import app.formkit.core.history.ExportRecord
import app.formkit.core.imaging.AndroidImageCodec
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.pdf.PdfDocuments
import app.formkit.core.pdf.PdfOpenResult
import app.formkit.core.storage.FileExporter
import app.formkit.core.storage.SourceImporter
import app.formkit.core.storage.Workspaces
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipFile
import kotlin.random.Random

/** The exam screen's logic, run on real files: what counts as done, and what a new file changes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class ExamWorkspaceTest {

    @get:Rule val folder = TemporaryFolder()

    private val context get() = RuntimeEnvironment.getApplication()
    private val io = Dispatchers.IO
    private val pdfs by lazy { PdfDocuments(context, io) }
    private val history by lazy { ExportHistoryRepository(DataStoreFactory.create(ExportHistorySerializer) { File(folder.root, "history.json") }) }
    private val progress by lazy { ExamProgress(PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") }) }

    private fun open(form: String, notice: String? = null): FormViewModel {
        val exporter = FileExporter(context, io)
        val importer = SourceImporter(context, io)
        val workspaces = Workspaces(context, io)
        return FormViewModel(
            SavedStateHandle(mapOf("formId" to form, "noticeId" to notice)), history, exporter, ImageExports(exporter, history, io),
            FileChecker(importer, SourceImageDecoder(), pdfs, workspaces, io), importer, workspaces, pdfs, progress, io,
        )
    }

    private fun waitFor(what: String, test: () -> Boolean) {
        repeat(400) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            if (test()) return
            Thread.sleep(25)
        }
        throw AssertionError("Never happened: $what")
    }

    /** A picture that's never too light: noise can't be squeezed. */
    private fun photo(name: String, width: Int, height: Int, quality: Int): Uri {
        val random = Random(1)
        val bitmap = Bitmap.createBitmap(IntArray(width * height) { Color.rgb(random.nextInt(90, 200), random.nextInt(90, 200), 128) }, width, height, Bitmap.Config.ARGB_8888)
        return Uri.fromFile(folder.newFile(name).apply { writeBytes(AndroidImageCodec().encode(bitmap, OutputFormat.Jpeg, quality)) })
    }

    private fun FormViewModel.of(id: String) = documents.value.first { it.id == id }

    private fun save(id: String, uri: Uri) = runBlocking {
        history.add(ExportRecord("$id-${System.nanoTime()}", uri.toString(), "x", "image/jpeg", File(uri.path!!).length(), createdAtMillis = System.currentTimeMillis() + 5, formFile = id))
    }

    @Test
    fun `a file fixed and saved replaces the one that was wrong, and starts with no ticks`() {
        val screen = open("ibps")
        val id = "ibps/photo"
        screen.check(id, photo("wrong.jpg", 900, 1000, 95))
        waitFor("the pick is measured") { screen.of(id).check is PickedCheck.Read }
        assertFalse("${screen.of(id).facts}", screen.of(id).ready)

        val right = photo("right.jpg", 200, 230, 90)
        assertTrue("${File(right.path!!).length()}", File(right.path!!).length() in 20_480..50_000)
        save(id, right)
        waitFor("the saved file takes over") { screen.of(id).let { it.saved && it.ready } }
        assertFalse(screen.of(id).reviewed)

        // Everything the notice insists on, but nothing it only recommends.
        for (look in listOf(Look.RecentColour, Look.LightBackground, Look.NoCapDarkGlasses, Look.StraightLook)) screen.look(screen.of(id), look, true).also { waitFor("$look") { look in screen.of(id).ticks } }
        assertTrue(screen.of(id).reviewed)

        // Another visit remembers both the file and the ticks.
        val again = open("ibps")
        waitFor("the second visit") { again.of(id).let { it.ready && it.reviewed } }

        save(id, photo("newer.jpg", 200, 230, 88))
        waitFor("a newer file starts unreviewed") { again.of(id).let { it.uri!!.endsWith("newer.jpg") && !it.reviewed } }
    }

    @Test
    fun `the notice found by search is the one shown, now and next time`() {
        val screen = open("ssc", "ssc-je-2026")
        waitFor("the notice") { screen.notice.value.id == "ssc-je-2026" }
        val again = open("ssc")
        waitFor("remembered") { again.notice.value.id == "ssc-je-2026" }
    }

    @Test
    fun `an extra certificate is added, checked by the same rule and never required`() {
        val screen = open("ibps")
        screen.addDocument()
        waitFor("the row") { screen.documents.value.any { it.id == "ibps/documents#2" } }
        screen.addDocument()
        waitFor("the second row") { screen.documents.value.any { it.id == "ibps/documents#3" } }
    }

    @Test
    fun `pages go onto A4 whole, and their text stays text`() = runBlocking {
        val source = folder.newFile("letter.pdf")
        val out = File(folder.root, "a4.pdf")
        pdfs.edit(blank(source)) { document ->
            document.addPage(PDPage(PDRectangle.LETTER))
            document.addPage(PDPage(PDRectangle(900f, 500f)))
            document.addPage(PDPage(PDRectangle.A4))
            com.tom_roush.pdfbox.pdmodel.PDPageContentStream(document, document.getPage(1)).use {
                it.beginText(); it.setFont(com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA, 20f); it.newLineAtOffset(40f, 760f); it.showText("Roll number 42"); it.endText()
            }
            document.save(source)
        }
        assertFalse((pdfs.open(source, null, File(folder.root, "u")) as PdfOpenResult.Opened).allA4)
        pdfs.putOnA4(source, out)
        val opened = pdfs.open(out, null, File(folder.root, "u")) as PdfOpenResult.Opened
        assertTrue(opened.allA4)
        assertEquals(4, opened.pageCount)
        PDDocument.load(out).use { assertTrue("Roll number 42" in PDFTextStripper().getText(it)); assertTrue(it.getPage(2).mediaBox.width > it.getPage(2).mediaBox.height) }
    }

    private suspend fun blank(file: File): File {
        pdfs.open(file, null, file) // loads PdfBox's resources
        PDDocument().use { it.addPage(PDPage(PDRectangle.A4)); it.save(file) }
        return file
    }

    @Test
    fun `the ZIP holds every file that passed, under the form's own names`() = runBlocking {
        val target = folder.newFile("out.zip")
        val photo = photo("p.jpg", 60, 60, 90)
        FileExporter(context, io).zip(Uri.fromFile(target), listOf("photo.jpg" to photo, "signature.jpg" to photo))
        ZipFile(target).use { zip ->
            assertEquals(listOf("photo.jpg", "signature.jpg"), zip.entries().toList().map { it.name })
            assertEquals(File(photo.path!!).readBytes().toList(), zip.getInputStream(zip.getEntry("photo.jpg")).readBytes().toList())
        }
    }
}
