package app.formkit.core.forms

import android.net.Uri
import app.formkit.core.di.IoDispatcher
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.pdf.PdfDocuments
import app.formkit.core.pdf.PdfOpenResult
import app.formkit.core.storage.SourceImporter
import app.formkit.core.storage.Workspaces
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import javax.inject.Inject

enum class FileType(val label: String) { Jpeg("JPG"), Png("PNG"), Webp("WebP"), Heic("HEIC"), Gif("GIF"), Pdf("PDF"), Other("?") }

/** What a file really is, read from its bytes. Its name is never trusted. */
data class FileFacts(
    val sizeBytes: Long,
    val type: FileType,
    /** As it looks on screen. Null for a PDF. */
    val size: PixelSize? = null,
    val pages: Int? = null,
    val name: String? = null,
    /** Turned by a hidden note rather than in its pixels, which some websites ignore. */
    val sideways: Boolean = false,
    /** Whether every page of a PDF is A4. Null for a picture. */
    val a4: Boolean? = null,
)

/** What was found in a file the user asked to have checked. */
sealed interface PickedCheck {
    data object Reading : PickedCheck
    /** Damaged, cut short, or not a picture or PDF at all. */
    data object Unreadable : PickedCheck
    /** A PDF with a password, which upload pages can't open either. */
    data object Locked : PickedCheck
    /** [source] is the picked file, so a tool can fix that same one. */
    data class Read(val facts: FileFacts, val source: String? = null) : PickedCheck
}

/** Opens a picked file and measures it. Works on a private copy that's deleted straight away. */
class FileChecker @Inject constructor(
    private val importer: SourceImporter,
    private val decoder: SourceImageDecoder,
    private val pdfs: PdfDocuments,
    private val workspaces: Workspaces,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun check(uri: Uri): PickedCheck {
        val workspace = workspaces.create("check")
        return try {
            withContext(ioDispatcher) {
                val imported = importer.import(uri, workspace)
                val file = imported.file
                val facts = FileFacts(imported.sizeBytes, FileSignature.typeOf(file), name = imported.displayName)
                when (facts.type) {
                    FileType.Pdf -> when (val opened = pdfs.open(file, null, File(workspace, "unlocked"))) {
                        is PdfOpenResult.Opened -> if (opened.wasProtected) PickedCheck.Locked else PickedCheck.Read(facts.copy(pages = opened.pageCount, a4 = opened.allA4), uri.toString())
                        PdfOpenResult.NeedsPassword, PdfOpenResult.WrongPassword, PdfOpenResult.CertificateProtected -> PickedCheck.Locked
                        PdfOpenResult.Unreadable -> PickedCheck.Unreadable
                    }
                    FileType.Other -> PickedCheck.Unreadable
                    else -> {
                        // A half-copied photo still has a good header, so the pixels are decoded too.
                        val decoded = decoder.decode(file, maxLongEdge = 512)
                        decoded.bitmap.recycle()
                        if (!FileSignature.isWhole(file, facts.type)) {
                            PickedCheck.Unreadable
                        } else {
                            val turn = runCatching { ExifInterface(file).rotationDegrees }.getOrDefault(0)
                            PickedCheck.Read(facts.copy(size = decoded.originalSize, sideways = turn != 0), uri.toString())
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            PickedCheck.Unreadable
        } catch (_: OutOfMemoryError) {
            PickedCheck.Unreadable
        } finally {
            withContext(NonCancellable) { workspaces.delete(workspace.path) }
        }
    }
}

/** Tells file types apart by their first bytes. */
object FileSignature {
    fun typeOf(file: File): FileType {
        val head = file.inputStream().use { input -> ByteArray(1024).let { it.copyOf(input.read(it).coerceAtLeast(0)) } }
        val text = String(head, Charsets.ISO_8859_1)
        return when {
            text.startsWith("\u00FF\u00D8\u00FF") -> FileType.Jpeg
            text.startsWith("\u0089PNG") -> FileType.Png
            text.startsWith("GIF8") -> FileType.Gif
            text.startsWith("RIFF") && text.startsWith("WEBP", 8) -> FileType.Webp
            text.startsWith("ftyp", 4) && listOf("hei", "hev", "mif", "msf").any { text.startsWith(it, 8) } -> FileType.Heic
            "%PDF-" in text -> FileType.Pdf
            else -> FileType.Other
        }
    }

    /** Whether a picture is all there. Android opens the top half of a cut-short one without a word. */
    fun isWhole(file: File, type: FileType): Boolean = when (type) {
        FileType.Jpeg -> jpegIsWhole(file)
        FileType.Png -> pngIsWhole(file)
        // The header says how long the rest is.
        FileType.Webp -> RandomAccessFile(file, "r").use { it.seek(4); (Integer.reverseBytes(it.readInt()).toLong() and 0xFFFFFFFFL) + 8 <= it.length() }
        else -> true
    }

    /** Steps from chunk to chunk until the one that ends the picture. */
    private fun pngIsWhole(file: File): Boolean = RandomAccessFile(file, "r").use { png ->
        var at = 8L
        while (at + 12 <= png.length()) {
            png.seek(at)
            val length = png.readInt().toLong() and 0xFFFFFFFFL
            val name = png.readInt()
            at += length + 12
            if (name == PNG_END) return at <= png.length()
        }
        return false
    }

    /** "IEND" */
    private const val PNG_END = 0x49454E44

    /**
     * Whether a JPEG reaches its end marker. Steps over the header first, because a phone photo carries
     * a thumbnail in there with an end marker of its own.
     */
    fun jpegIsWhole(file: File): Boolean {
        val bytes = file.readBytes()
        fun at(i: Int) = bytes[i].toInt() and 0xFF
        var i = 2
        while (i + 4 <= bytes.size && at(i) == 0xFF) {
            val marker = at(i + 1)
            if (marker == 0xFF) { i++; continue }
            if (marker == 0xDA) break
            i += 2 + ((at(i + 2) shl 8) or at(i + 3))
        }
        for (end in bytes.size - 2 downTo i) if (at(end) == 0xFF && at(end + 1) == 0xD9) return true
        return false
    }
}
