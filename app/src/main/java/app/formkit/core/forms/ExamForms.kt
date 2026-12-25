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
        get() = size ?: if (kind == FileKind.Photo) PixelSize(35, 45) else PixelSize(3, 1)
}

/** Where the numbers came from, which the screen says out loud. */
enum class RulesSource { OfficialNotice, ExamGuides }

/**
 * The upload rules of a well-known form.
 *
 * Rules change between years, and a wrong number here costs someone their application. So each one
 * records its source, the screen always says to compare with the notice, and every number stays
 * editable in the tool. How each was checked is in DECISIONS.md, "Exam forms".
 */
enum class ExamForm(
    val id: String,
    @StringRes val title: Int,
    @StringRes val covers: Int,
    val source: RulesSource,
    /** The notice the numbers are from. */
    @StringRes val basis: Int,
    /** The form takes a photo with the camera while applying: no file to prepare for that part. */
    val livePhoto: Boolean,
    val files: List<FormFile>,
) {
    Ibps(
        "ibps", R.string.form_ibps, R.string.form_ibps_covers, RulesSource.OfficialNotice, R.string.form_ibps_basis, livePhoto = true,
        bankFiles("ibps"),
    ),
    Sbi(
        "sbi", R.string.form_sbi, R.string.form_sbi_covers, RulesSource.OfficialNotice, R.string.form_sbi_basis, livePhoto = true,
        bankFiles("sbi"),
    ),
    Ssc(
        "ssc", R.string.form_ssc, R.string.form_ssc_covers, RulesSource.ExamGuides, R.string.form_ssc_basis, livePhoto = true,
        listOf(FormFile("ssc/signature", FileKind.Signature, 10, 20, null, R.string.form_tip_signature)),
    ),
    Railway(
        "rrb", R.string.form_rrb, R.string.form_rrb_covers, RulesSource.ExamGuides, R.string.form_rrb_basis, livePhoto = true,
        listOf(FormFile("rrb/signature", FileKind.Signature, 30, 49, PixelSize(280, 160), R.string.form_tip_signature, PixelSize(140, 60), null)),
    ),
    Upsc(
        "upsc", R.string.form_upsc, R.string.form_upsc_covers, RulesSource.ExamGuides, R.string.form_upsc_basis, livePhoto = true,
        listOf(
            FormFile("upsc/photo", FileKind.Photo, 20, 200, PixelSize(600, 600), R.string.form_tip_photo_upsc, PixelSize(350, 350), PixelSize(1000, 1000)),
            FormFile("upsc/signature", FileKind.Signature, 20, 100, PixelSize(450, 450), R.string.form_tip_signature_upsc, PixelSize(350, 350), PixelSize(500, 500)),
        ),
    ),
    Neet(
        "neet", R.string.form_neet, R.string.form_neet_covers, RulesSource.ExamGuides, R.string.form_neet_basis, livePhoto = false,
        listOf(
            FormFile("neet/photo", FileKind.Photo, 10, 200, PixelSize(413, 531), R.string.form_tip_photo_neet, null, null),
            FormFile("neet/signature", FileKind.Signature, 10, 100, null, R.string.form_tip_signature),
        ),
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
