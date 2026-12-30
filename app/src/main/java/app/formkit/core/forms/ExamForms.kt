package app.formkit.core.forms

import androidx.annotation.StringRes
import app.formkit.R
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.SizeTarget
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
    /** What the notice insists on that no file check can see. */
    val must: List<Look> = emptyList(),
    /** The same, for what it only recommends. */
    val should: List<Look> = emptyList(),
    @StringRes val note: Int? = null,
    /** The file name the notice asks for, without its ending. */
    val named: String? = null,
) {
    /**
     * How large [size] may be made when its best file is still under [minKb]: up to the notice's own
     * maximum, or freely when the notice only prefers a size or gives just a minimum.
     */
    val growTo: PixelSize?
        get() = if (sizeIsPreferred || maxSize == null) size?.scaledBy(4.0) else maxSize

    /** The shape to draw before a file exists. */
    val shape: PixelSize
        get() = size ?: when (kind) {
            FileKind.Photo -> PixelSize(35, 45)
            FileKind.Impressions -> PixelSize(4, 3)
            else -> PixelSize(3, 1)
        }
}

/** A certificate a form wants, as a PDF. */
data class FormDocuments(
    /** Stable, like [FormFile.id]. Extra ones the user adds end in "#2", "#3" and so on. */
    val id: String,
    @StringRes val title: Int,
    /** Null when the notice gives only a maximum. */
    val minKb: Int?,
    val maxKb: Int,
    /** False for certificates only some people are asked for. Those never count towards progress. */
    val required: Boolean,
    @StringRes val note: Int?,
    /** The start of its name in a ZIP. */
    val fileName: String,
    val a4: Boolean = false,
    val must: List<Look> = listOf(Look.Readable),
) {
    /** Another certificate under the same rule, such as one for a category or a disability. */
    fun extra(number: Int): FormDocuments =
        copy(id = "$id#$number", title = R.string.form_documents_extra, required = false, note = null, fileName = "certificate-$number", must = listOf(Look.Readable))
}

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
    /** The form takes a photo with the camera while applying: no file to prepare for that part. */
    val livePhoto: Boolean,
    val files: List<FormFile>,
    val documents: List<FormDocuments> = emptyList(),
) {
    Ibps(
        "ibps", R.string.form_ibps, R.string.form_ibps_covers, livePhoto = true,
        bankFiles("ibps"),
        listOf(FormDocuments("ibps/documents", R.string.form_class_10, null, 500, required = true, R.string.note_ibps_documents, "class-10-certificate", a4 = true)),
    ),
    Sbi(
        "sbi", R.string.form_sbi, R.string.form_sbi_covers, livePhoto = true,
        bankFiles("sbi"),
    ),
    Ssc(
        "ssc", R.string.form_ssc, R.string.form_ssc_covers, livePhoto = true,
        // "About 6.0 cm x 2.0 cm", with no pixels: 600x200 is that shape, sharp enough to read.
        listOf(FormFile("ssc/signature", FileKind.Signature, 10, 20, PixelSize(600, 200), R.string.form_tip_signature_ssc, null, null, must = listOf(Look.SixByTwo, Look.NotBlurredTiny))),
    ),
    Railway(
        "rrb", R.string.form_rrb, R.string.form_rrb_covers, livePhoto = true,
        // 35 x 20 mm, NTPC's box, at twice the 100 DPI it asks for. Station Master's box is 50 mm wide, so it fits there too.
        listOf(FormFile("rrb/signature", FileKind.Signature, 30, 49, PixelSize(280, 160), R.string.form_tip_signature_rrb, PixelSize(140, 60), null, must = listOf(Look.BlackInkWhitePaper, Look.JoinedHand, Look.WholeSignature))),
        listOf(
            FormDocuments(
                "rrb/documents", R.string.form_scst, null, 400, required = false, R.string.note_rrb_documents, "certificate",
                must = listOf(Look.Readable, Look.ValidCertificate),
            ),
        ),
    ),
    Upsc(
        "upsc", R.string.form_upsc, R.string.form_upsc_covers, livePhoto = true,
        listOf(
            FormFile("upsc/photo", FileKind.Photo, 20, 200, PixelSize(600, 600), R.string.form_tip_photo_upsc, null, null, must = listOf(Look.PlainWhite, Look.FaceThreeQuarters, Look.EarsStraight, Look.NoShadowGlare), note = R.string.note_upsc_photo, named = "photo"),
            FormFile("upsc/signature", FileKind.Signature, 20, 100, PixelSize(450, 450), R.string.form_tip_signature_upsc, PixelSize(350, 350), PixelSize(500, 500), must = listOf(Look.ThreeSignatures, Look.BlackInkNoLines, Look.NotTurned), named = "signature"),
        ),
    ),
    Neet(
        "neet", R.string.form_neet, R.string.form_neet_covers, livePhoto = true,
        listOf(
            FormFile("neet/photo", FileKind.Photo, 10, 200, PixelSize(413, 531), R.string.form_tip_photo_neet, null, null, must = listOf(Look.White, Look.FaceEighty, Look.AfterJanuary)),
            FormFile("neet/signature", FileKind.Signature, 10, 100, null, R.string.form_tip_signature_neet, must = listOf(Look.Clear)),
            // The bulletin says 10-200 KB in one place and 50-300 KB in another. This range fits both.
            FormFile("neet/impressions", FileKind.Impressions, 50, 200, null, R.string.form_tip_impressions, must = listOf(Look.BothHands, Look.Clear), note = R.string.note_neet_impressions),
        ),
        listOf(
            FormDocuments("neet/documents", R.string.form_class_10, 50, 300, required = true, R.string.note_neet_documents, "class-10-certificate"),
            FormDocuments("neet/marksheet", R.string.form_marksheet, 50, 300, required = true, R.string.note_neet_marksheet, "marksheet"),
        ),
    ),
    ;

    /** Everything every applicant has to upload. A certificate only some need isn't counted. */
    val needed: List<String> get() = files.map { it.id } + documents.filter { it.required }.map { it.id }

    companion object {
        /** When every number here was read from its notice. [ExamNotice.confirmed] says when each was last confirmed. */
        const val CHECKED = "2026-12-25"

        fun documentsById(id: String?): FormDocuments? {
            val known = entries.firstNotNullOfOrNull { form -> form.documents.firstOrNull { it.id == id?.substringBefore('#') } } ?: return null
            if (id == null || '#' !in id) return known
            return id.substringAfter('#').toIntOrNull()?.let(known::extra)
        }

        fun byId(id: String?): ExamForm? = entries.firstOrNull { it.id == id }

        fun fileById(id: String?): FormFile? = if (id == null) null else entries.firstNotNullOfOrNull { form -> form.files.firstOrNull { it.id == id } }

        fun ofFile(fileId: String): ExamForm? = entries.firstOrNull { form -> form.files.any { it.id == fileId } || form.documents.any { it.id == fileId.substringBefore('#') } }
    }
}

/** Lets a tool grow past a form's own pixel size if it must, but never past a size the user typed. */
fun SizeTarget.allowing(file: FormFile?): SizeTarget =
    if (file?.size != null && exactSize == file.size) copy(growTo = file.growTo) else this

/** The name the notice insists on, such as "photo.jpg", or null when any name will do. */
fun FormFile?.saveName(format: OutputFormat): String? = this?.named?.takeIf { format == OutputFormat.Jpeg }?.let { "$it.${format.extension}" }

/** Banks copy each other's rules word for word. */
private fun bankFiles(prefix: String) = listOf(
    FormFile("$prefix/photo", FileKind.Photo, 20, 50, PixelSize(200, 230), R.string.form_tip_photo, sizeIsPreferred = true, must = listOf(Look.RecentColour, Look.LightBackground, Look.NoCapDarkGlasses, Look.StraightLook), should = listOf(Look.WhiteBest, Look.NoShadowRedEye)),
    FormFile("$prefix/signature", FileKind.Signature, 10, 20, PixelSize(140, 60), R.string.form_tip_signature, sizeIsPreferred = true, must = listOf(Look.BlackInkWhitePaper, Look.NotCapitals, Look.Clear)),
    FormFile("$prefix/thumb", FileKind.Thumb, 20, 50, PixelSize(240, 240), R.string.form_tip_thumb, sizeIsPreferred = true, must = listOf(Look.LeftThumb, Look.ThumbInk, Look.Clear), note = R.string.note_no_thumb),
    FormFile("$prefix/declaration", FileKind.Declaration, 50, 100, PixelSize(800, 400), R.string.form_tip_declaration, sizeIsPreferred = true, must = listOf(Look.OwnHandEnglish, Look.NoticeWords, Look.BlackInkWhitePaper, Look.NotCapitals), note = R.string.note_declaration_text),
)

enum class Verdict { Pass, Close, Fail }

/**
 * How a finished or picked file measures up to what a form asks for. A size the notice only prefers is
 * reported as [Verdict.Close] and never counts as a failure: it isn't a rule.
 */
data class FormCheck(
    val sizeKb: Verdict,
    val dimensions: Verdict?,
    val format: Verdict,
    /** Close when only a hidden note turns the picture the right way up. */
    val upright: Verdict = Verdict.Pass,
    /** Null unless the notice asks for A4 pages. */
    val pages: Verdict? = null,
    /** Null unless the notice names the file and its name is known. A new name puts it right, so a wrong one is Close. */
    val name: Verdict? = null,
) {
    /** Every rule is met. */
    val passes: Boolean get() = !fails && sizeKb == Verdict.Pass && upright == Verdict.Pass && name != Verdict.Close
    val fails: Boolean get() = issues > 0
    val issues: Int get() = listOfNotNull(sizeKb, dimensions, format, pages).count { it == Verdict.Fail }

    companion object {
        fun of(rules: FormFile, sizeBytes: Long, size: PixelSize, isJpeg: Boolean, sideways: Boolean = false, name: String? = null) = FormCheck(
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
            upright = if (sideways) Verdict.Close else Verdict.Pass,
            name = if (rules.named == null || name == null) null else if (name.substringBeforeLast('.').equals(rules.named, ignoreCase = true)) Verdict.Pass else Verdict.Close,
        )

        /** [a4] is null when the pages weren't measured. */
        fun of(rules: FormDocuments, sizeBytes: Long, isPdf: Boolean, a4: Boolean? = null) = FormCheck(
            sizeKb = sizeVerdict(sizeBytes, rules.minKb ?: 0, rules.maxKb),
            dimensions = null,
            format = if (isPdf) Verdict.Pass else Verdict.Fail,
            pages = if (!rules.a4 || a4 == null) null else if (a4) Verdict.Pass else Verdict.Fail,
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
