package app.formkit.integrity

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import app.formkit.core.storage.ExportOverLimitException
import app.formkit.core.storage.FileExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.io.File
import java.io.IOException

/** Saving and deleting the way Android 9 and older do it, where the media list and the files are separate things. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LegacyStorageTest {

    /** Forgets a row when asked to delete it and leaves the file alone, as the old media list does for documents. */
    class OldMediaList : ContentProvider() {
        private val rows = LinkedHashMap<Uri, ContentValues>()
        override fun onCreate() = true
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? {
            if (refuse) return null
            return uri.buildUpon().appendPath("${rows.size + 1}").build().also { rows[it] = values!! }
        }
        override fun query(uri: Uri, projection: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor =
            MatrixCursor(projection!!).apply { rows[uri]?.let { row -> addRow(projection.map { row.getAsString(it) }) } }
        override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = if (rows.remove(uri) == null) 0 else 1
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
            ParcelFileDescriptor.open(File(rows[uri]!!.getAsString(MediaStore.MediaColumns.DATA)), ParcelFileDescriptor.MODE_READ_ONLY)

        companion object { var refuse = false }
    }

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val exporter = FileExporter(context, Dispatchers.IO)
    private val now = Build.VERSION.SDK_INT
    private lateinit var folder: File
    private lateinit var source: File

    @Before
    fun setUp() {
        OldMediaList.refuse = false
        Robolectric.buildContentProvider(OldMediaList::class.java).create(ProviderInfo().apply { authority = MediaStore.AUTHORITY; grantUriPermissions = true })
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 28)
        @Suppress("DEPRECATION")
        folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "FormKit")
        source = File(context.cacheDir, "made.pdf").apply { writeText("%PDF-1.4 made here") }
    }

    @After
    fun tearDown() = ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", now)

    @Test
    fun `deleting a saved document deletes the file, not only its row`() = runBlocking {
        val saved = exporter.saveDocument(source, "Aadhaar.pdf", "application/pdf")
        assertTrue(File(folder, "Aadhaar.pdf").exists())
        assertTrue(exporter.delete(saved.uri))
        assertFalse(File(folder, "Aadhaar.pdf").exists())
    }

    @Test
    fun `a file over its limit isn't left on the phone`() = runBlocking {
        try {
            exporter.saveDocument(source, "Big.pdf", "application/pdf", maxBytes = 3)
            throw AssertionError("saved a file over its limit")
        } catch (e: ExportOverLimitException) {
            assertEquals(source.length(), e.sizeBytes)
        }
        assertFalse(File(folder, "Big.pdf").exists())
    }

    @Test
    fun `a save that fails leaves nothing half written`() = runBlocking {
        OldMediaList.refuse = true
        try {
            exporter.saveDocument(source, "Half.pdf", "application/pdf")
            throw AssertionError("said it saved")
        } catch (_: IOException) {
        }
        assertFalse(File(folder, "Half.pdf").exists())
    }

    @Test
    fun `two files of one name both stay`() = runBlocking {
        val names = List(2) { exporter.saveDocument(source, "हिन्दी नाम.pdf", "application/pdf").displayName }
        assertEquals(listOf("हिन्दी नाम.pdf", "हिन्दी नाम (1).pdf"), names)
    }
}
