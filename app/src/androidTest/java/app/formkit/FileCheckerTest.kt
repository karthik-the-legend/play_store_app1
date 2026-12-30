package app.formkit

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.formkit.core.forms.FileChecker
import app.formkit.core.forms.FileType
import app.formkit.core.forms.PickedCheck
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.pdf.PdfDocuments
import app.formkit.core.storage.SourceImporter
import app.formkit.core.storage.Workspaces
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Checking a file on a real device: broken pictures are refused, and no copy of any picture is kept. */
@RunWith(AndroidJUnit4::class)
class FileCheckerTest {
    @Test
    fun brokenPicturesAreRefusedAndNoCopyIsKept() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val checker = FileChecker(
            SourceImporter(context, Dispatchers.IO), SourceImageDecoder(), PdfDocuments(context, Dispatchers.IO),
            Workspaces(context, Dispatchers.IO), Dispatchers.IO,
        )
        val before = copies(context.cacheDir)
        val folder = File(context.cacheDir, "checker-test").apply { mkdirs() }
        val picture = Bitmap.createBitmap(IntArray(300 * 400) { it * 2_654_435 or (0xFF shl 24) }, 300, 400, Bitmap.Config.ARGB_8888)
        try {
            for ((format, type) in listOf(Bitmap.CompressFormat.JPEG to FileType.Jpeg, Bitmap.CompressFormat.PNG to FileType.Png)) {
                val whole = File(folder, "whole").apply { outputStream().use { picture.compress(format, 90, it) } }
                assertEquals(type, (checker.check(Uri.fromFile(whole)) as PickedCheck.Read).facts.type)
                val bytes = whole.readBytes()
                val half = File(folder, "half").apply { writeBytes(bytes.copyOf(bytes.size / 2)) }
                assertEquals(PickedCheck.Unreadable, checker.check(Uri.fromFile(half)))
            }
            assertEquals(before, copies(context.cacheDir))
        } finally {
            folder.deleteRecursively()
        }
    }

    private fun copies(cache: File) = cache.list().orEmpty().filter { it.startsWith("check-") }.toSet()
}
