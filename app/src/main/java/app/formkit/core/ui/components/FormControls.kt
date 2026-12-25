package app.formkit.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.formkit.R
import app.formkit.core.imaging.OptionsError
import app.formkit.core.imaging.TargetInput
import app.formkit.core.ui.theme.Spacing

/** A titled group of settings on a tool screen. */
@Composable
fun Section(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}

/** A digits-only field with a unit suffix, for KB limits and pixel dimensions. */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suffix: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
) {
    val message = error ?: hint
    val supportingText: (@Composable () -> Unit)? = if (message == null) null else {
        { Text(message) }
    }
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onValueChange(typed.filter(Char::isDigit).take(TargetInput.MAX_DIGITS)) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        supportingText = supportingText,
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = modifier,
    )
}

/** An optional minimum beside a size limit: hidden behind a button until a form needs it. */
@Composable
fun MinimumSize(value: String, onValueChange: (String) -> Unit, errors: Set<OptionsError>) {
    var shown by rememberSaveable { mutableStateOf(value.isNotEmpty()) }
    if (shown) {
        NumberField(
            value = value,
            onValueChange = onValueChange,
            label = stringResource(R.string.resize_minimum_label),
            suffix = stringResource(R.string.unit_kb_suffix),
            error = when {
                OptionsError.MinimumTooSmall in errors -> stringResource(R.string.resize_error_minimum_too_small)
                OptionsError.MinimumAboveMaximum in errors -> stringResource(R.string.resize_error_minimum_above_max)
                else -> null
            },
            hint = stringResource(R.string.resize_minimum_hint),
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = {
                shown = false
                onValueChange("")
            },
        ) { Text(stringResource(R.string.resize_minimum_remove)) }
    } else {
        TextButton(onClick = { shown = true }) { Text(stringResource(R.string.resize_minimum_add)) }
    }
}
