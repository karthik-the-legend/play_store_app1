package app.formkit.core.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FormCheck
import app.formkit.core.forms.FormFile
import app.formkit.core.forms.Verdict
import app.formkit.core.imaging.PixelSize
import app.formkit.core.ui.formatSize
import app.formkit.core.ui.theme.Spacing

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

/** The form's rules ticked off one by one against a real file, so nobody finds out on the upload page. */
@Composable
fun FormChecklist(
    file: FormFile,
    sizeBytes: Long,
    size: PixelSize,
    isJpeg: Boolean,
    modifier: Modifier = Modifier,
    padded: Boolean = false,
    showTitle: Boolean = true,
) {
    val check = FormCheck.of(file, sizeBytes, size, isJpeg)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        if (showTitle) {
            val form = ExamForm.ofFile(file.id)?.let { stringResource(it.title) }.orEmpty()
            Text(
                text = stringResource(
                    when {
                        check.fails -> R.string.form_check_fails
                        check.passes -> R.string.form_check_passes
                        else -> R.string.form_check_close
                    },
                    form,
                    stringResource(file.kind.title).lowercase(),
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        CheckRow(
            check.sizeKb,
            formatSize(sizeBytes),
            stringResource(
                if (check.sizeKb == Verdict.Close) R.string.form_check_size_close else R.string.form_check_needs,
                stringResource(R.string.form_rule_kb, file.minKb, file.maxKb),
            ),
        )
        val pixelRule = formPixelRule(file)
        if (check.dimensions != null && pixelRule != null) {
            CheckRow(
                check.dimensions,
                stringResource(R.string.form_rule_px, size.toString()),
                stringResource(if (file.sizeIsPreferred) R.string.form_check_prefers else R.string.form_check_needs, pixelRule),
            )
        }
        CheckRow(
            check.format,
            stringResource(if (isJpeg) R.string.form_check_jpg else R.string.form_check_not_jpg),
            stringResource(R.string.form_check_needs, stringResource(R.string.form_check_jpg)),
        )
        if (padded) {
            Text(
                stringResource(R.string.form_check_padded, file.minKb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CheckRow(verdict: Verdict, found: String, rule: String) {
    val passed = verdict == Verdict.Pass
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(if (passed) R.drawable.ic_check_circle else R.drawable.ic_warning),
            contentDescription = stringResource(verdictLabel(verdict)),
            tint = when (verdict) {
                Verdict.Pass -> MaterialTheme.colorScheme.primary
                Verdict.Close -> MaterialTheme.colorScheme.onSurfaceVariant
                Verdict.Fail -> MaterialTheme.colorScheme.error
            },
            modifier = Modifier.size(20.dp),
        )
        Text(
            found,
            style = MaterialTheme.typography.labelLarge,
            color = if (verdict == Verdict.Fail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        Text(rule, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@StringRes
private fun verdictLabel(verdict: Verdict): Int = when (verdict) {
    Verdict.Pass -> R.string.cd_check_pass
    Verdict.Close -> R.string.cd_check_close
    Verdict.Fail -> R.string.cd_check_fail
}

/** [FormChecklist] in a card, for a tool's result screen. Shows nothing when the file isn't for a form. */
@Composable
fun FormChecklistCard(file: FormFile?, sizeBytes: Long, size: PixelSize, isJpeg: Boolean, padded: Boolean) {
    if (file == null) {
        if (padded) {
            Text(
                stringResource(R.string.result_padded),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        FormChecklist(file, sizeBytes, size, isJpeg, Modifier.padding(Spacing.medium), padded)
    }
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
