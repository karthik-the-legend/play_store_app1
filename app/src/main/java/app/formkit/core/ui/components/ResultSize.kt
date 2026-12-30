package app.formkit.core.ui.components

import app.formkit.core.ui.theme.tones
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.ui.formatSize
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.popsIn
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * The finished size, counting down from [from] the first time it's seen. Screen readers only ever get
 * the real one.
 */
@Composable
fun ResultSize(from: Long, to: Long) {
    var counted by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (counted || from <= to || to <= 0) 1f else 0f) }
    LaunchedEffect(Unit) {
        counted = true
        progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
    }
    val final = formatSize(to)
    Text(
        // By ratio, not by difference: megabytes would otherwise fill the whole count and the KB flash past.
        text = if (progress.value >= 1f) final else formatSize(countdown(from, to, progress.value)),
        style = MaterialTheme.typography.displayMedium,
        modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(final) },
    )
}

internal fun countdown(from: Long, to: Long, progress: Float): Long =
    (from * (to.toDouble() / from).pow(progress.toDouble())).roundToLong().coerceIn(to, from)

/** "Under your 50 KB limit", with a tick that springs in. */
@Composable
fun UnderLimit(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, tint = MaterialTheme.tones.success.ink, modifier = Modifier.popsIn(from = 0f, delayMillis = 350).size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}
