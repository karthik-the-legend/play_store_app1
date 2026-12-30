package app.formkit.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.formkit.R
import app.formkit.core.ui.theme.Motion
import app.formkit.core.ui.theme.Spacing

/**
 * Blocks the screen during a long operation. Back and the Cancel button both cancel it. It opens out of
 * the button that started it: the same place, width and colour, growing into a card.
 */
@Composable
fun ProgressDialog(title: String, detail: String?, onCancel: () -> Unit, @DrawableRes art: Int? = null, fraction: Float? = null) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        var open by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { open = true }
        val colors = MaterialTheme.colorScheme
        val color by animateColorAsState(if (open) colors.surfaceContainerHigh else colors.primary, Motion.settle(), label = "progress colour")
        val corner by animateDpAsState(if (open) 24.dp else 16.dp, Motion.settle(), label = "progress corner")
        Box(Modifier.fillMaxSize().padding(Spacing.medium), contentAlignment = Alignment.BottomCenter) {
            Surface(
                shape = RoundedCornerShape(corner),
                color = color,
                contentColor = colors.onSurface,
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                AnimatedVisibility(open, enter = expandVertically(Motion.settle()) + fadeIn(Motion.settle())) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(Spacing.large),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
                    ) {
                        if (art != null) Art(art, 96.dp)
                        // A bar that fills only when the work can be counted, such as pages. Otherwise it just says "busy".
                        if (fraction != null) {
                            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                        if (detail != null) {
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        TextButton(onClick = onCancel) { Text(stringResource(R.string.resize_cancel)) }
                    }
                }
            }
        }
    }
}
