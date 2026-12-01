package app.formkit

import android.graphics.Bitmap
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.formkit.core.imaging.AndroidImageCodec
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.imaging.scan.PageCorners
import app.formkit.core.imaging.scan.ScanFilter
import app.formkit.core.pdf.CompressOutcome
import app.formkit.core.pdf.PaperSize
import app.formkit.core.pdf.PdfCompressor
import app.formkit.core.pdf.PdfDocuments
import app.formkit.core.pdf.PdfImageCompressor
import app.formkit.core.pdf.PdfRasterizer
import app.formkit.feature.scan.ScanPage
import app.formkit.feature.scan.ScanPageProcessor
import app.formkit.feature.scan.ScanPdfWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Not a regular test: runs Scan to PDF on a real photo and Compress PDF on a real PDF at several
 * limits, and keeps each result's first page drawn at 150 DPI, so clarity can be compared off the
 * device. Does nothing unless given files already on the device:
 *
 * ```
 * adb push page.jpg /data/local/tmp/formkit-scan.jpg
 * adb push document.pdf /data/local/tmp/formkit-doc.pdf
 * gradlew :app:connectedDebugAndroidTest \
 *   -Pandroid.testInstrumentationRunnerArguments.class=app.formkit.PdfClarityCheck \
 *   -Pandroid.testInstrumentationRunnerArguments.formkitScan=/data/local/tmp/formkit-scan.jpg \
 *   -Pandroid.testInstrumentationRunnerArguments.formkitPdf=/data/local/tmp/formkit-doc.pdf
 * ```
 *
 * Results go to `/sdcard/Android/data/app.formkit/files/clarity-pdf/`. Real files stay out of the repository.
 */
@RunWith(AndroidJUnit4::class)
class PdfClarityCheck {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val codec = AndroidImageCodec()
    private val decoder = SourceImageDecoder()
    private val documents = PdfDocuments(context, Dispatchers.IO)
    private val compressor = PdfCompressor(documents, codec, PdfImageCompressor(documents, codec, Dispatchers.Default), Dispatchers.Default)
    private val processor = ScanPageProcessor(decoder, codec, Dispatchers.Default)
    private val writer = ScanPdfWriter(processor, decoder, codec, compressor, documents, Dispatchers.IO)

    @Test
    fun keepResultsAtSeveralLimits() = runBlocking<Unit> {
        val arguments = InstrumentationRegistry.getArguments()
        val out = File(context.getExternalFilesDir(null), "clarity-pdf").apply {
            deleteRecursively()
            mkdirs()
        }
        val work = File(context.cacheDir, "clarity-pdf").apply { mkdirs() }

        arguments.getString(SCAN_ARGUMENT)?.let { path ->
            val photo = File(path)
            val found = processor.findPage(photo)
            val decoded = decoder.decode(photo, maxLongEdge = 8000).bitmap
            val page = ScanPage(
                id = "check",
                photoPath = photo.path,
                photoWidth = decoded.width,
                photoHeight = decoded.height,
                corners = found?.corners ?: PageCorners.WholePhoto,
                foundCorners = found?.corners,
                filter = ScanFilter.Enhanced,
            )
            decoded.recycle()
            // The page itself, straightened, as the reference.
            save(File(out, "scan-reference.png"), processor.render(photo, page.corners, page.filter, PdfCompressor.MAX_RENDER_EDGE))
            for (kb in listOf<Long?>(null, 500, 200, 100, 50)) {
                val name = "scan-${kb ?: "none"}"
                val pdf = File(out, "$name.pdf")
                val outcome = writer.write(listOf(page), PaperSize.A4, kb?.times(1024), File(work, name), pdf)
                report(name, outcome, pdf, out)
            }
        }

        arguments.getString(PDF_ARGUMENT)?.let { path ->
            val source = File(path)
            PdfRasterizer(source).use { save(File(out, "doc-reference.png"), it.render(0, VIEW_DPI, VIEW_LONG_EDGE)) }
            for (kb in listOf(500L, 200L, 100L, 50L)) {
                val name = "doc-$kb"
                val pdf = File(out, "$name.pdf")
                val outcome = compressor.compress(source, kb * 1024, File(work, name), pdf)
                report(name, outcome, pdf, out)
            }
        }
        work.deleteRecursively()
    }

    private fun report(name: String, outcome: CompressOutcome, pdf: File, out: File) {
        Log.i(TAG, "$name: $outcome")
        if (outcome is CompressOutcome.Done) {
            PdfRasterizer(pdf).use { save(File(out, "$name.png"), it.render(0, VIEW_DPI, VIEW_LONG_EDGE)) }
        }
    }

    private fun save(file: File, bitmap: Bitmap) {
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private companion object {
        const val TAG = "PdfClarityCheck"
        const val SCAN_ARGUMENT = "formkitScan"
        const val PDF_ARGUMENT = "formkitPdf"
        /** About what a phone shows when you zoom in to read a line. */
        const val VIEW_DPI = 150f
        const val VIEW_LONG_EDGE = 1800
    }
}
