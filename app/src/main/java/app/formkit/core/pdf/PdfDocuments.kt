package app.formkit.core.pdf

import android.content.Context
import app.formkit.core.di.IoDispatcher
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNull
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.util.Matrix
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.IdentityHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

sealed interface PdfOpenResult {
    /** [readable] is a file Android's renderer can open: the original, or an unlocked copy. */
    data class Opened(val pageCount: Int, val readable: File, val wasProtected: Boolean, val allA4: Boolean = false) : PdfOpenResult

    data object NeedsPassword : PdfOpenResult
    data object WrongPassword : PdfOpenResult

    /** Locked to a certificate rather than a password; FormKit can't open these. */
    data object CertificateProtected : PdfOpenResult
    data object Unreadable : PdfOpenResult
}

/** A JPEG to put on its own page, at [image] on a page of the given size in points. */
data class ImagePage(val jpeg: File, val pageWidth: Float, val pageHeight: Float, val image: PointRect)

/**
 * Everything FormKit does with PdfBox: unlocking, merging, extracting pages and writing pages of
 * images. Rendering uses Android's own [android.graphics.pdf.PdfRenderer] (see [PdfRasterizer]).
 * PdfBox buffers in temporary files rather than memory, so large documents don't run out of memory.
 */
@Singleton
class PdfDocuments @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    /**
     * Opens [file] with [password] (none for an unprotected file). A protected file that opens is
     * saved without its protection to [unlockedCopy], because Android's renderer can't take a
     * password on most supported versions.
     */
    suspend fun open(file: File, password: String?, unlockedCopy: File): PdfOpenResult = withContext(ioDispatcher) {
        ensureResourceLoader()
        try {
            PDDocument.load(file, password.orEmpty(), memorySetting()).use { document ->
                val pageCount = document.numberOfPages
                if (pageCount < 1) return@withContext PdfOpenResult.Unreadable
                if (!document.isEncrypted) return@withContext PdfOpenResult.Opened(pageCount, file, wasProtected = false, document.pages.all { isA4(it.cropBox) })
                document.isAllSecurityToBeRemoved = true
                unlockedCopy.parentFile?.mkdirs()
                document.save(unlockedCopy)
                PdfOpenResult.Opened(pageCount, unlockedCopy, wasProtected = true)
            }
        } catch (_: InvalidPasswordException) {
            if (password.isNullOrEmpty()) PdfOpenResult.NeedsPassword else PdfOpenResult.WrongPassword
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            classifyFailure(file)
        } catch (_: LinkageError) {
            // Certificate security needs BouncyCastle, which is left out on purpose.
            classifyFailure(file)
        } catch (_: RuntimeException) {
            classifyFailure(file)
        }
    }

    /** Opens an unprotected [file] for [block] to change and save wherever it likes. */
    suspend fun <R> edit(file: File, block: suspend (PDDocument) -> R): R = withContext(ioDispatcher) {
        ensureResourceLoader()
        PDDocument.load(file, "", memorySetting()).use { block(it) }
    }

    /** Joins [sources] (unprotected files) into [output], in order. */
    suspend fun merge(sources: List<File>, output: File) = withContext(ioDispatcher) {
        require(sources.size >= 2) { "Merging needs at least two documents" }
        ensureResourceLoader()
        output.parentFile?.mkdirs()
        PDFMergerUtility().apply {
            sources.forEach { addSource(it) }
            destinationFileName = output.path
            mergeDocuments(memorySetting())
        }
    }

    /** Copies the pages at [pageIndices] (zero-based, in that order) of [source] into [output]. */
    suspend fun extractPages(source: File, pageIndices: List<Int>, output: File) = withContext(ioDispatcher) {
        require(pageIndices.isNotEmpty()) { "Pick at least one page" }
        ensureResourceLoader()
        output.parentFile?.mkdirs()
        PDDocument.load(source, "", memorySetting()).use { document ->
            PDDocument(memorySetting()).use { extracted ->
                val copies = IdentityHashMap<COSDictionary, COSDictionary>()
                for (index in pageIndices) {
                    ensureActive()
                    val page = document.getPage(index)
                    copies[page.cosObject] = extracted.importPage(page).cosObject
                }
                letGoOfOtherPages(copies)
                // Imported pages still point at the source's resources, so save before it closes.
                extracted.save(output)
            }
        }
    }

    /**
     * Links, forms and article threads on a page point at other pages, and saving follows what they point
     * at. Left alone, a page taken out of a document would carry the pages left behind inside its file.
     * What points at a page that came along is pointed at its copy; what points anywhere else is dropped.
     */
    private fun letGoOfOtherPages(copies: Map<COSDictionary, COSDictionary>) {
        val seen: MutableSet<COSBase> = Collections.newSetFromMap(IdentityHashMap())
        val waiting = ArrayDeque<COSBase>()
        copies.values.forEach { seen += it; waiting += it }
        val mine: Set<COSBase> = Collections.newSetFromMap(IdentityHashMap<COSBase, Boolean>()).apply { addAll(copies.values) }

        /** What should stand where [value] does: itself, a page's copy, or null for nothing. */
        fun follow(value: COSBase?): COSBase? {
            val real = if (value is COSObject) value.getObject() else value
            if (real is COSDictionary && real !in mine) {
                when (real.getCOSName(COSName.TYPE)) {
                    COSName.PAGE -> return copies[real]
                    COSName.PAGES, COSName.CATALOG -> return null
                }
            }
            if ((real is COSDictionary || real is COSArray) && seen.add(real)) waiting += real
            return value
        }

        while (waiting.isNotEmpty()) {
            when (val holder = waiting.removeLast()) {
                is COSDictionary -> for (key in holder.keySet().toList()) {
                    // A copy's own place in the new document.
                    if (key == COSName.PARENT && holder in mine) continue
                    val value = holder.getItem(key)
                    val kept = follow(value)
                    if (kept == null) holder.removeItem(key) else if (kept !== value) holder.setItem(key, kept)
                }
                is COSArray -> for (i in 0 until holder.size()) {
                    val value = holder.get(i)
                    val kept = follow(value)
                    if (kept !== value) holder.set(i, kept ?: COSNull.NULL)
                }
            }
        }
    }

    /**
     * Fits every page of [source] onto A4, the way round it already is, whole and centred. The page's
     * own contents are scaled, so text stays text. Links and stamps on the page move with it.
     */
    suspend fun putOnA4(source: File, output: File) = edit(source) { document ->
        for (page in document.pages) {
            currentCoroutineContext().ensureActive()
            val old = page.cropBox
            if (isA4(old)) continue
            val short = PDRectangle.A4.width
            val long = PDRectangle.A4.height
            val sheet = if (old.width > old.height) PDRectangle(long, short) else PDRectangle(short, long)
            val scale = minOf(sheet.width / old.width, sheet.height / old.height)
            val left = (sheet.width - old.width * scale) / 2 - old.lowerLeftX * scale
            val bottom = (sheet.height - old.height * scale) / 2 - old.lowerLeftY * scale
            PDPageContentStream(document, page, PDPageContentStream.AppendMode.PREPEND, false).use { content ->
                content.transform(Matrix(scale, 0f, 0f, scale, left, bottom))
                content.addRect(old.lowerLeftX, old.lowerLeftY, old.width, old.height)
                content.clip()
            }
            page.annotations.forEach { note ->
                note.rectangle?.let { note.rectangle = PDRectangle(it.lowerLeftX * scale + left, it.lowerLeftY * scale + bottom, it.width * scale, it.height * scale) }
            }
            page.mediaBox = sheet
            page.cropBox = sheet
        }
        output.parentFile?.mkdirs()
        document.save(output)
    }

    /** Scanners round A4 differently, so a couple of millimetres either way still counts. */
    private fun isA4(page: PDRectangle): Boolean =
        abs(minOf(page.width, page.height) - PDRectangle.A4.width) <= A4_SLACK && abs(maxOf(page.width, page.height) - PDRectangle.A4.height) <= A4_SLACK

    /** Writes one image per page. The JPEG bytes go into the PDF as they are, without re-encoding. */
    suspend fun writeImagePages(pages: List<ImagePage>, output: File) = withContext(ioDispatcher) {
        require(pages.isNotEmpty()) { "A PDF needs at least one page" }
        ensureResourceLoader()
        output.parentFile?.mkdirs()
        PDDocument(memorySetting()).use { document ->
            for (page in pages) {
                ensureActive()
                val pdPage = PDPage(PDRectangle(page.pageWidth, page.pageHeight))
                document.addPage(pdPage)
                val image = JPEGFactory.createFromByteArray(document, page.jpeg.readBytes())
                PDPageContentStream(document, pdPage).use { content ->
                    content.drawImage(image, page.image.left, page.image.bottom, page.image.width, page.image.height)
                }
            }
            document.save(output)
        }
    }

    private fun memorySetting(): MemoryUsageSetting =
        MemoryUsageSetting.setupTempFileOnly().setTempDir(File(context.cacheDir, TEMP_DIR).apply { mkdirs() })

    private fun ensureResourceLoader() {
        synchronized(this) {
            if (!PDFBoxResourceLoader.isReady()) PDFBoxResourceLoader.init(context)
        }
    }

    private fun classifyFailure(file: File): PdfOpenResult =
        if (runCatching { containsAscii(file, CERTIFICATE_FILTER) }.getOrDefault(false)) {
            PdfOpenResult.CertificateProtected
        } else {
            PdfOpenResult.Unreadable
        }

    private fun containsAscii(file: File, needle: String): Boolean {
        val pattern = needle.toByteArray(Charsets.US_ASCII)
        file.inputStream().buffered().use { input ->
            var matched = 0
            while (true) {
                val byte = input.read()
                if (byte < 0) return false
                matched = when (byte.toByte()) {
                    pattern[matched] -> matched + 1
                    pattern[0] -> 1
                    else -> 0
                }
                if (matched == pattern.size) return true
            }
        }
    }

    private companion object {
        private const val A4_SLACK = 8f
        const val TEMP_DIR = "pdfbox-temp"
        const val CERTIFICATE_FILTER = "Adobe.PubSec"
    }
}
