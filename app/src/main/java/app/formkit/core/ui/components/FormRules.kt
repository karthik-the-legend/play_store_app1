package app.formkit.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FileFacts
import app.formkit.core.forms.FileType
import app.formkit.core.forms.FormCheck
import app.formkit.core.forms.FormFile
import app.formkit.core.forms.Look
import app.formkit.core.forms.Verdict
import app.formkit.core.imaging.PixelSize
import app.formkit.core.ui.formatSize
import app.formkit.core.ui.theme.MeasureStyle
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.tones
import java.io.File

/** "20–50 KB · 200×230 px · JPG" */
@Composable
fun formFileRules(file: FormFile): String {
    val size = stringResource(R.string.form_rule_kb, file.minKb, file.maxKb)
    val pixels = formPixelRule(file)
    return if (pixels == null) stringResource(R.string.form_rules_two, size) else stringResource(R.string.form_rules_three, size, pixels)
}

@Composable
private fun formPixelRule(file: FormFile): String? {
    val min = file.minSize
    val max = file.maxSize
    return when {
        min == null -> null
        max == null -> stringResource(R.string.form_rule_px_at_least, min.toString())
        min == max -> stringResource(R.string.form_rule_px, min.toString())
        min.width == min.height && max.width == max.height -> stringResource(R.string.form_rule_px_square, min.width, max.width)
        else -> stringResource(R.string.form_rule_px_range, min.toString(), max.toString())
    }
}

/** What a form asks of one file: a picture's rules, or its certificates'. */
@Composable
fun requirementOf(id: String): String {
    ExamForm.fileById(id)?.let { return formFileRules(it) }
    val documents = ExamForm.documentsById(id) ?: return ""
    val min = documents.minKb
    return if (min == null) stringResource(R.string.form_documents_up_to, documents.maxKb) else stringResource(R.string.form_documents_range, min, documents.maxKb)
}

/** "Signature", "Class 10 certificate" or "Extra certificate 2". */
@Composable
fun documentTitle(id: String): String {
    ExamForm.fileById(id)?.let { return stringResource(it.kind.title) }
    val number = id.substringAfter('#', "").toIntOrNull()
    if (number != null) return stringResource(R.string.form_documents_extra_n, number)
    return stringResource(ExamForm.documentsById(id)?.title ?: R.string.form_documents_extra)
}

/** "IBPS · Signature" */
@Composable
fun documentName(id: String): String {
    val form = ExamForm.ofFile(id)?.let { stringResource(it.title) }.orEmpty()
    return stringResource(R.string.check_for, form, documentTitle(id))
}

/** [judgeName] is for a file about to be uploaded as it is. In an exam's own list FormKit does the naming. */
fun checkOf(id: String, facts: FileFacts, judgeName: Boolean = false): FormCheck? {
    ExamForm.fileById(id)?.let { return FormCheck.of(it, facts.sizeBytes, facts.size ?: PixelSize(1, 1), facts.type == FileType.Jpeg, facts.sideways, facts.name.takeIf { judgeName }) }
    return ExamForm.documentsById(id)?.let { FormCheck.of(it, facts.sizeBytes, facts.type == FileType.Pdf, facts.a4) }
}

/** The headline of a check, in words, an icon and a colour. */
@Composable
fun CheckVerdict(check: FormCheck, modifier: Modifier = Modifier) {
    val tones = MaterialTheme.tones
    val (tone, icon, text) = when {
        check.fails -> Triple(tones.error, R.drawable.ic_warning, pluralStringResource(R.plurals.check_issues, check.issues, check.issues))
        check.passes -> Triple(tones.success, R.drawable.ic_check_circle, stringResource(R.string.check_passed))
        else -> Triple(tones.warning, R.drawable.ic_warning, stringResource(R.string.check_review))
    }
    Surface(shape = MaterialTheme.shapes.extraSmall, color = tone.wash, contentColor = tone.ink, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(Spacing.gap).semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/**
 * The form's rules, one by one, against a real file: what was found, what's required, and which of
 * the two a miss is. Sizes the notice only prefers are labelled so and never counted as issues.
 * [id] is a [FormFile]'s or its form's certificates.
 */
@Composable
fun FormChecklist(id: String, facts: FileFacts, modifier: Modifier = Modifier, enlarged: Boolean = false, judgeName: Boolean = false) {
    val check = checkOf(id, facts, judgeName) ?: return
    val file = ExamForm.fileById(id)
    val documents = ExamForm.documentsById(id)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
        CheckVerdict(check)
        val limits = when {
            file != null -> stringResource(R.string.form_rule_kb, file.minKb, file.maxKb)
            documents?.minKb != null -> stringResource(R.string.form_rule_kb, documents.minKb, documents.maxKb)
            else -> stringResource(R.string.check_up_to, documents?.maxKb ?: 0)
        }
        CheckRow(
            check.sizeKb, stringResource(R.string.check_line_size), formatSize(facts.sizeBytes),
            stringResource(if (check.sizeKb == Verdict.Close) R.string.check_edge else R.string.check_required, limits),
            sizeFix(check.sizeKb, facts, file?.minKb ?: documents?.minKb ?: 0, file?.maxKb ?: documents?.maxKb ?: 0),
        )
        val pixelRule = file?.let { formPixelRule(it) }
        if (check.dimensions != null && pixelRule != null) {
            CheckRow(
                check.dimensions, stringResource(R.string.check_line_pixels), stringResource(R.string.form_rule_px, facts.size.toString()),
                stringResource(if (file.sizeIsPreferred) R.string.check_preferred else R.string.check_required, pixelRule),
                if (file.sizeIsPreferred) stringResource(R.string.fix_preferred) else stringResource(R.string.fix_pixels, file.size.toString()),
            )
        }
        CheckRow(
            check.format, stringResource(R.string.check_line_format), facts.type.label,
            stringResource(R.string.check_required, if (file != null) FileType.Jpeg.label else FileType.Pdf.label),
            stringResource(R.string.fix_format, if (file != null) FileType.Jpeg.label else FileType.Pdf.label),
        )
        check.pages?.let {
            CheckRow(
                it, stringResource(R.string.check_line_pages), if (it == Verdict.Pass) "A4" else stringResource(R.string.check_pages_other),
                stringResource(R.string.check_required, "A4"), stringResource(R.string.fix_page),
            )
        }
        CheckRow(Verdict.Pass, stringResource(R.string.check_line_opens), stringResource(R.string.check_line_opens_yes), null)
        if (facts.sideways) {
            CheckRow(
                Verdict.Close, stringResource(R.string.check_line_turned), stringResource(R.string.check_line_turned_found),
                stringResource(R.string.check_line_turned_need), stringResource(R.string.fix_sideways),
            )
        }
        if (check.name != null && file?.named != null) {
            CheckRow(
                check.name, stringResource(R.string.check_line_name), facts.name.orEmpty(),
                stringResource(R.string.check_required, "${file.named}.jpg"), stringResource(R.string.fix_name, "${file.named}.jpg"),
            )
        }
        if (enlarged && file != null) {
            Text(
                stringResource(R.string.check_enlarged, file.minKb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** How to put a wrong file size right. Never "add data": a file that's too light has to be made better. */
@Composable
private fun sizeFix(verdict: Verdict, facts: FileFacts, minKb: Int, maxKb: Int): String? = when {
    verdict == Verdict.Pass -> null
    verdict == Verdict.Close -> stringResource(R.string.fix_edge)
    facts.sizeBytes > maxKb * 1000L -> stringResource(R.string.fix_too_big, maxKb)
    facts.type == FileType.Pdf -> stringResource(R.string.fix_small_pdf, minKb)
    else -> stringResource(R.string.fix_too_small, minKb)
}

/** [fix] says what to do about it, and shows only when something is wrong. */
@Composable
private fun CheckRow(verdict: Verdict, property: String, found: String, rule: String?, fix: String? = null) {
    val tones = MaterialTheme.tones
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
    ) {
        Icon(
            painter = painterResource(if (verdict == Verdict.Pass) R.drawable.ic_check_circle else R.drawable.ic_warning),
            contentDescription = stringResource(verdictLabel(verdict)),
            tint = when (verdict) {
                Verdict.Pass -> tones.success.ink
                Verdict.Close -> tones.warning.ink
                Verdict.Fail -> tones.error.ink
            },
            modifier = Modifier.padding(top = 2.dp).size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Text(property, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(found, style = MeasureStyle, color = if (verdict == Verdict.Fail) tones.error.ink else MaterialTheme.colorScheme.onSurface)
            }
            if (rule != null) Text(rule, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (fix != null && verdict != Verdict.Pass) Text(fix, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@StringRes
private fun verdictLabel(verdict: Verdict): Int = when (verdict) {
    Verdict.Pass -> R.string.cd_check_pass
    Verdict.Close -> R.string.cd_check_close
    Verdict.Fail -> R.string.cd_check_fail
}

/** What to look for, saying so when the notice only recommends it. */
@Composable
fun lookText(look: Look, must: Boolean): String {
    val text = stringResource(look.text)
    return if (must) text else "$text (${stringResource(R.string.form_recommended).lowercase()})"
}

/** What [id]'s notice asks for that a file check can't see, and whether it insists on it. */
fun looksOf(id: String): List<Pair<Look, Boolean>> {
    val file = ExamForm.fileById(id) ?: return ExamForm.documentsById(id)?.must.orEmpty().map { it to true }
    return file.must.map { it to true } + file.should.map { it to false }
}

/** One line of a list. Text that wraps lines up with itself, not with the dot. */
@Composable
fun Bullet(text: String, style: TextStyle) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text("•", style = style, modifier = Modifier.clearAndSetSemantics {})
        Text(text, style = style)
    }
}

/** What only a person can judge, in the notice's own terms, kept apart from what was measured. */
@Composable
fun CheckYourself(id: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        Text(stringResource(R.string.check_yourself), style = MaterialTheme.typography.titleSmall)
        looksOf(id).forEach { (look, must) -> Bullet(lookText(look, must), MaterialTheme.typography.bodySmall) }
        Text(stringResource(R.string.check_yourself_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Opens "Check your file" on a finished file. Set by the app's navigation; null in previews and tests. */
val LocalCheckFile = staticCompositionLocalOf<((File) -> Unit)?> { null }

/** The check for a tool's result screen. [id] is the exam document it was made for; without one, offers to check it against an exam. */
@Composable
fun FormChecklistCard(id: String?, facts: FileFacts, made: File, enlarged: Boolean = false) {
    if (id != null) {
        SheetCard {
            Text(documentName(id), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FormChecklist(id, facts, enlarged = enlarged)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CheckYourself(id)
        }
        return
    }
    if (enlarged) {
        Text(
            stringResource(R.string.check_enlarged_plain),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    CheckAgainst(made)
}

/** Takes a finished file to "Check your file". */
@Composable
fun CheckAgainst(made: File) {
    val open = LocalCheckFile.current ?: return
    ArtRow(R.drawable.art_checklist, stringResource(R.string.check_against), stringResource(R.string.home_check_body), { open(made) })
}

/** Says which form a tool's settings were filled in for. */
@Composable
fun FormPresetNote(file: FormFile?) {
    val form = file?.let { ExamForm.ofFile(it.id) } ?: return
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small + Spacing.extraSmall)) {
            Text(
                stringResource(R.string.form_preset_title, stringResource(form.title), stringResource(file.kind.title).lowercase()),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(formFileRules(file), style = MaterialTheme.typography.bodySmall)
        }
    }
}

internal val HairlineBorder: BorderStroke
    @Composable get() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
