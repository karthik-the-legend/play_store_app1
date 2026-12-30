package app.formkit.feature.home

import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FileFacts
import app.formkit.core.forms.FileKind
import app.formkit.core.forms.FileType
import app.formkit.core.forms.FormFile
import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.annotation.StringRes
import app.formkit.R

/**
 * [Keep] because this enum is a navigation argument: Navigation looks it up by its fully qualified
 * name at runtime, so R8 renaming it breaks every tool in a release build.
 */
@Keep
enum class Tool(
    @StringRes val title: Int,
    @StringRes val description: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val art: Int,
    val category: Category,
    /** Extra words people type when they want this tool. */
    val searchWords: String,
) {
    ResizeKb(R.string.tool_resize_title, R.string.tool_resize_desc, R.drawable.ic_tool_resize, R.drawable.art_filesize, Category.Photo, "resize compress photo image picture kb reduce size pixels dimensions crop"),
    PassportPhoto(R.string.tool_passport_title, R.string.tool_passport_desc, R.drawable.ic_tool_passport, R.drawable.art_passport, Category.Photo, "passport photo background white print sheet 35x45"),
    Signature(R.string.tool_signature_title, R.string.tool_signature_desc, R.drawable.ic_tool_signature, R.drawable.art_signature, Category.Signature, "sign signature ink draw transparent"),
    ImagesToPdf(R.string.tool_images_to_pdf_title, R.string.tool_images_to_pdf_desc, R.drawable.ic_tool_images_to_pdf, R.drawable.art_topdf, Category.Pdf, "jpg to pdf photo combine"),
    ScanToPdf(R.string.tool_scan_title, R.string.tool_scan_desc, R.drawable.ic_tool_scan, R.drawable.art_scanner, Category.Pdf, "scan camera document certificate marksheet"),
    CompressPdf(R.string.tool_compress_pdf_title, R.string.tool_compress_pdf_desc, R.drawable.ic_tool_compress_pdf, R.drawable.art_compress, Category.Pdf, "compress pdf reduce shrink kb size"),
    MergePdf(R.string.tool_merge_pdf_title, R.string.tool_merge_pdf_desc, R.drawable.ic_tool_merge_pdf, R.drawable.art_merge, Category.Pdf, "merge join combine pdf"),
    SplitPdf(R.string.tool_split_pdf_title, R.string.tool_split_pdf_desc, R.drawable.ic_tool_split_pdf, R.drawable.art_split, Category.Pdf, "split extract pages pdf"),
    PdfToImages(R.string.tool_pdf_to_images_title, R.string.tool_pdf_to_images_desc, R.drawable.ic_tool_pdf_to_images, R.drawable.art_images, Category.Pdf, "pdf to jpg png image"),
    ;

    enum class Category { Photo, Signature, Pdf }

    companion object {
        /** The four that cover most forms, shown on Home. */
        val popular = listOf(ResizeKb, PassportPhoto, Signature, CompressPdf)

        /** The tool that can put right a file made for [id] (a form's picture or its certificates), or null if none can. */
        fun toFix(id: String, facts: FileFacts): Tool? {
            val picture = ExamForm.fileById(id)
            return when {
                picture != null && facts.type == FileType.Pdf -> PdfToImages
                picture?.kind == FileKind.Signature -> Signature
                picture != null -> ResizeKb
                facts.type != FileType.Pdf -> ImagesToPdf
                facts.sizeBytes > (ExamForm.documentsById(id)?.maxKb ?: 0) * 1000L -> CompressPdf
                else -> null
            }
        }

        /** The tool that makes [file] from scratch. */
        fun toMake(file: FormFile): Tool = when (file.kind) {
            FileKind.Photo -> PassportPhoto
            FileKind.Signature -> Signature
            FileKind.Thumb, FileKind.Declaration, FileKind.Impressions -> ResizeKb
        }
    }
}
