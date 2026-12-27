package app.formkit.core.forms

import androidx.annotation.StringRes
import app.formkit.R
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.TargetInput

enum class FileKind(@StringRes val title: Int) {
    Photo(R.string.form_file_photo),
    Signature(R.string.form_file_signature),
    Thumb(R.string.form_file_thumb),
    Declaration(R.string.form_file_declaration),
    Impressions(R.string.form_file_impressions),
}

/** One file a form asks for. Always JPEG: every form here refuses anything else. */
data class FormFile(
    /** Stable: it's saved with Recent files, so never rename one. */
    val id: String,
    val kind: FileKind,
    val minKb: Int,
    val maxKb: Int,
    /** What FormKit makes. Null leaves the picture's own size, for forms that name none. */
    val size: PixelSize?,
    @StringRes val tip: Int,
    /** What the form accepts. Both null when it states no pixel size; a null [maxSize] alone means "at least". */
    val minSize: PixelSize? = size,
    val maxSize: PixelSize? = size,
    /** The notice says "preferred", so another size is a risk rather than a refusal. */
    val sizeIsPreferred: Boolean = false,
) {
    /** The shape to draw before a file exists. */
    val shape: PixelSize
        get() = size ?: when (kind) {
            FileKind.Photo -> PixelSize(35, 45)
            FileKind.Impressions -> PixelSize(4, 3)
            else -> PixelSize(3, 1)
        }
}

/** Certificates a form also wants, as PDFs. FormKit only shrinks these, so there's nothing to tick off. */
data class FormDocuments(
    @StringRes val title: Int,
    /** Null when the notice gives only a maximum. */
    val minKb: Int?,
    val maxKb: Int,
)

/**
 * The upload rules of a well-known form.
 *
 * Rules change between years, and a wrong number here costs someone their application. So each one
 * records its notice, the screen always says to compare with your own, and every number stays
 * editable in the tool. How each was checked is in DECISIONS.md, "Exam forms". The website's copy is
 * docs/site/rules.json; SiteRulesTest fails when the two disagree.
 */
enum class ExamForm(
    val id: String,
    @StringRes val title: Int,
    @StringRes val covers: Int,
    /** The notice the numbers are from. */
    @StringRes val basis: Int,
    /** The form takes a photo with the camera while applying: no file to prepare for that part. */
    val livePhoto: Boolean,
    val files: List<FormFile>,
    val documents: FormDocuments? = null,
) {
    Ibps(
        "ibps", R.string.form_ibps, R.string.form_ibps_covers, R.string.form_ibps_basis, livePhoto = true,
        bankFiles("ibps"),
        FormDocuments(R.string.form_documents_ibps, minKb = null, maxKb = 500),
    ),
    Sbi(
        "sbi", R.string.form_sbi, R.string.form_sbi_covers, R.string.form_sbi_basis, livePhoto = true,
        bankFiles("sbi"),
    ),
    Ssc(
        "ssc", R.string.form_ssc, R.string.form_ssc_covers, R.string.form_ssc_basis, livePhoto = true,
        // "About 6.0 cm x 2.0 cm", with no pixels: 600x200 is that shape, sharp enough to read.
        listOf(FormFile("ssc/signature", FileKind.Signature, 10, 20, PixelSize(600, 200), R.string.form_tip_signature_ssc, null, null)),
    ),
    Railway(
        "rrb", R.string.form_rrb, R.string.form_rrb_covers, R.string.form_rrb_basis, livePhoto = true,
        // 35 x 20 mm, NTPC's box, at twice the 100 DPI it asks for. Station Master's box is 50 mm wide, so it fits there too.
        listOf(FormFile("rrb/signature", FileKind.Signature, 30, 49, PixelSize(280, 160), R.string.form_tip_signature_rrb, PixelSize(140, 60), null)),
        FormDocuments(R.string.form_documents_rrb, minKb = null, maxKb = 400),
    ),
    Upsc(
        "upsc", R.string.form_upsc, R.string.form_upsc_covers, R.string.form_upsc_basis, livePhoto = true,
        listOf(
            FormFile("upsc/photo", FileKind.Photo, 20, 200, PixelSize(600, 600), R.string.form_tip_photo_upsc, null, null),
            FormFile("upsc/signature", FileKind.Signature, 20, 100, PixelSize(450, 450), R.string.form_tip_signature_upsc, PixelSize(350, 350), PixelSize(500, 500)),
        ),
    ),
    Neet(
        "neet", R.string.form_neet, R.string.form_neet_covers, R.string.form_neet_basis, livePhoto = true,
        listOf(
            FormFile("neet/photo", FileKind.Photo, 10, 200, PixelSize(413, 531), R.string.form_tip_photo_neet, null, null),
            FormFile("neet/signature", FileKind.Signature, 10, 100, null, R.string.form_tip_signature_neet),
            // The bulletin says 10-200 KB in one place and 50-300 KB in another. This range fits both.
            FormFile("neet/impressions", FileKind.Impressions, 50, 200, null, R.string.form_tip_impressions),
        ),
        FormDocuments(R.string.form_documents_neet, minKb = 50, maxKb = 300),
    ),
    ;

    companion object {
        fun byId(id: String?): ExamForm? = entries.firstOrNull { it.id == id }

        fun fileById(id: String?): FormFile? = if (id == null) null else entries.firstNotNullOfOrNull { form -> form.files.firstOrNull { it.id == id } }

        fun ofFile(fileId: String): ExamForm? = entries.firstOrNull { form -> form.files.any { it.id == fileId } }
    }
}

/** Banks copy each other's rules word for word. */
private fun bankFiles(prefix: String) = listOf(
    FormFile("$prefix/photo", FileKind.Photo, 20, 50, PixelSize(200, 230), R.string.form_tip_photo, sizeIsPreferred = true),
    FormFile("$prefix/signature", FileKind.Signature, 10, 20, PixelSize(140, 60), R.string.form_tip_signature, sizeIsPreferred = true),
    FormFile("$prefix/thumb", FileKind.Thumb, 20, 50, PixelSize(240, 240), R.string.form_tip_thumb, sizeIsPreferred = true),
    FormFile("$prefix/declaration", FileKind.Declaration, 50, 100, PixelSize(800, 400), R.string.form_tip_declaration, sizeIsPreferred = true),
)

enum class Verdict { Pass, Close, Fail }

/** How a finished or picked file measures up to what a form asks for. */
data class FormCheck(val sizeKb: Verdict, val dimensions: Verdict?, val format: Verdict) {
    val passes: Boolean get() = listOfNotNull(sizeKb, dimensions, format).all { it == Verdict.Pass }
    val fails: Boolean get() = listOfNotNull(sizeKb, dimensions, format).any { it == Verdict.Fail }

    companion object {
        fun of(rules: FormFile, sizeBytes: Long, size: PixelSize, isJpeg: Boolean) = FormCheck(
            sizeKb = sizeVerdict(sizeBytes, rules.minKb, rules.maxKb),
            dimensions = rules.minSize?.let { min ->
                val max = rules.maxSize
                val fits = size.width >= min.width && size.height >= min.height &&
                    (max == null || (size.width <= max.width && size.height <= max.height))
                when {
                    fits -> Verdict.Pass
                    rules.sizeIsPreferred -> Verdict.Close
                    else -> Verdict.Fail
                }
            },
            format = if (isJpeg) Verdict.Pass else Verdict.Fail,
        )

        /** Sites count a KB as 1000 or 1024 bytes. Pass suits both, Fail suits neither, Close depends on the site. */
        fun sizeVerdict(bytes: Long, minKb: Int, maxKb: Int): Verdict {
            val small = TargetInput.BYTES_PER_KB
            val big = TargetInput.BYTES_PER_KB_BINARY
            return when {
                bytes in minKb * big..maxKb * small -> Verdict.Pass
                bytes in minKb * small..maxKb * big -> Verdict.Close
                else -> Verdict.Fail
            }
        }
    }
}
