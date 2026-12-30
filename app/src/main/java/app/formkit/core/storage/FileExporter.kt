package app.formkit.core.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import app.formkit.core.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

class ExportedFile(val uri: Uri, val displayName: String, val sizeBytes: Long)

/** The file on disk came out bigger than the limit. Never expected; checked anyway. */
class ExportOverLimitException(val sizeBytes: Long, val maxBytes: Long) :
    IOException("Saved file is $sizeBytes bytes, over the $maxBytes byte limit")

@Singleton
class FileExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    private val resolver get() = context.contentResolver

    /**
     * Copies [source] into Pictures/FormKit (or a [subfolder] of it) and reads the size back from
     * what actually landed on disk. If that's over [maxBytes], the file is deleted and an error is
     * thrown, so the app can never hand over a file that breaks the limit the user asked for.
     */
    suspend fun saveImage(
        source: File,
        displayName: String,
        mimeType: String,
        maxBytes: Long?,
        subfolder: String? = null,
    ): ExportedFile = save(source, displayName, mimeType, maxBytes, Destination.Pictures, subfolder)

    /**
     * Copies [source] (a PDF, say) into Documents/FormKit, checking the size on disk against
     * [maxBytes] the same way.
     */
    suspend fun saveDocument(source: File, displayName: String, mimeType: String, maxBytes: Long? = null): ExportedFile =
        save(source, displayName, mimeType, maxBytes, Destination.Documents, subfolder = null)

    /**
     * Writes saved [files] into one ZIP at [target], a place the user picked. Each is read back from the phone, so
     * a file deleted since is an error rather than missing without a word.
     */
    suspend fun zip(target: Uri, files: List<Pair<String, Uri>>) = withContext(ioDispatcher) {
        try {
            val output = resolver.openOutputStream(target, "w") ?: throw IOException("No output stream for $target")
            ZipOutputStream(output.buffered()).use { zip ->
                for ((name, uri) in files) {
                    zip.putNextEntry(ZipEntry(name))
                    (resolver.openInputStream(uri) ?: throw IOException("Couldn't read $uri")).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        } catch (e: Throwable) {
            // Half a ZIP looks like a whole one in a file list.
            runCatching { DocumentsContract.deleteDocument(resolver, target) }
            throw e
        }
    }

    /** A content URI other apps can read, for sharing a file that hasn't been saved. */
    fun shareableUri(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    suspend fun exists(uri: Uri): Boolean = withContext(ioDispatcher) {
        try {
            resolver.openFileDescriptor(uri, "r")?.use { true } ?: false
        } catch (_: FileNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /**
     * Returns false if the file couldn't be deleted, for example when it was created by an
     * earlier install of the app and Android no longer counts it as ours.
     */
    suspend fun delete(uri: Uri): Boolean = withContext(ioDispatcher) {
        try {
            remove(uri)
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * On Android 9 and older the phone's media list only forgets a document when it's asked to delete it,
     * and leaves the file where it is, so the file itself has to go too.
     */
    @Suppress("DEPRECATION")
    private fun remove(uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return resolver.delete(uri, null, null) > 0
        val path = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        val listed = resolver.delete(uri, null, null) > 0
        val file = path?.let(::File)?.takeIf(::isOurs) ?: return listed
        file.delete()
        return !file.exists()
    }

    /** Whether [file] is in one of the two folders FormKit saves into. */
    private fun isOurs(file: File): Boolean = Destination.entries.any {
        @Suppress("DEPRECATION")
        file.canonicalFile.startsWith(File(Environment.getExternalStoragePublicDirectory(it.publicDirectory), FOLDER).canonicalFile)
    }

    private enum class Destination(val publicDirectory: String) {
        Pictures(Environment.DIRECTORY_PICTURES),
        Documents(Environment.DIRECTORY_DOCUMENTS),
    }

    private suspend fun save(
        source: File,
        displayName: String,
        mimeType: String,
        maxBytes: Long?,
        destination: Destination,
        subfolder: String?,
    ): ExportedFile = withContext(ioDispatcher) {
        val folder = listOfNotNull(FOLDER, subfolder?.let(::safeFolderName)).joinToString("/")
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            insertScoped(source, displayName, mimeType, destination, folder)
        } else {
            insertLegacy(source, displayName, mimeType, destination, folder)
        }
        try {
            val onDisk = sizeOnDisk(uri)
            if (maxBytes != null && onDisk > maxBytes) throw ExportOverLimitException(onDisk, maxBytes)
            ExportedFile(uri, queryDisplayName(uri) ?: displayName, onDisk)
        } catch (e: Throwable) {
            runCatching { remove(uri) }
            throw e
        }
    }

    private fun insertScoped(source: File, displayName: String, mimeType: String, destination: Destination, folder: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${destination.publicDirectory}/$folder")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = when (destination) {
            Destination.Pictures -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            Destination.Documents -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore refused the new file")
        try {
            val output = resolver.openOutputStream(uri, "w") ?: throw IOException("No output stream for $uri")
            output.use { out -> source.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            return uri
        } catch (e: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    @Suppress("DEPRECATION") // DATA and the public directories are the only way on Android 9 and older.
    private fun insertLegacy(source: File, displayName: String, mimeType: String, destination: Destination, folder: String): Uri {
        val directory = File(Environment.getExternalStoragePublicDirectory(destination.publicDirectory), folder)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Couldn't create $directory")
        val target = uniqueFile(directory, displayName)
        try {
            source.copyTo(target)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DATA, target.absolutePath)
                put(MediaStore.MediaColumns.DISPLAY_NAME, target.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.SIZE, target.length())
            }
            val collection = when (destination) {
                Destination.Pictures -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                Destination.Documents -> MediaStore.Files.getContentUri("external")
            }
            return resolver.insert(collection, values) ?: throw IOException("MediaStore refused ${target.name}")
        } catch (e: Throwable) {
            // A full phone stops the copy part way, and half a file looks like a whole one in a file list.
            target.delete()
            throw e
        }
    }

    private fun uniqueFile(directory: File, displayName: String): File {
        val base = displayName.substringBeforeLast('.')
        val extension = displayName.substringAfterLast('.', "")
        var candidate = File(directory, displayName)
        var counter = 1
        while (candidate.exists()) {
            candidate = File(directory, "$base ($counter)${if (extension.isEmpty()) "" else ".$extension"}")
            counter++
        }
        return candidate
    }

    private fun sizeOnDisk(uri: Uri): Long =
        resolver.openFileDescriptor(uri, "r")?.use { it.statSize }
            ?: throw IOException("Couldn't read back $uri")

    private fun queryDisplayName(uri: Uri): String? =
        resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

    companion object {
        const val FOLDER = "FormKit"
        private const val MAX_FOLDER_NAME = 60

        /** A folder name every file system accepts: no separators or reserved characters. */
        fun safeFolderName(name: String): String {
            val cleaned = name
                .map { if (it.isISOControl() || it in "\\/:*?\"<>|") '_' else it }
                .joinToString("")
                .trim()
                .trim('.')
                .takeWhole(MAX_FOLDER_NAME)
                .trim()
            return cleaned.ifEmpty { "Pages" }
        }
    }
}
