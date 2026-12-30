package app.formkit.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.formkit.core.ui.theme.Motion
import app.formkit.core.ui.theme.Spacing

/** Two to four choices in one row. The thumb stretches toward the new one, then pulls itself together. */
@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val index = options.indexOf(selected).coerceAtLeast(0)
    // The edge facing the new choice leaves first, so the thumb is long while it travels.
    val seen = remember { intArrayOf(index, index) }
    if (index != seen[1]) {
        seen[0] = seen[1]
        seen[1] = index
    }
    val forward = seen[1] >= seen[0]
    val quick = spring<Float>(dampingRatio = 0.72f, stiffness = 700f)
    val slow = spring<Float>(dampingRatio = 0.72f, stiffness = 260f)
    val start by animateFloatAsState(index.toFloat(), if (forward) slow else quick, label = "thumb start")
    val end by animateFloatAsState(index + 1f, if (forward) quick else slow, label = "thumb end")

    val colors = MaterialTheme.colorScheme
    val thumb = if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.12f)
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerHighest)
            .padding(4.dp)
            .drawBehind {
                val cell = size.width / options.size
                val left = start.coerceIn(0f, options.size - 0.5f) * cell
                val right = end.coerceIn(0.5f, options.size.toFloat()) * cell
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - right else left
                drawRoundRect(thumb, Offset(x, 0f), Size(right - left, size.height), CornerRadius(12.dp.toPx()))
            }
            .selectableGroup(),
    ) {
        options.forEach { option ->
            val chosen = option == selected
            val ink by animateColorAsState(
                when {
                    !enabled -> colors.onSurface.copy(alpha = 0.38f)
                    chosen -> colors.onPrimary
                    else -> colors.onSurface
                },
                label = "choice ink",
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(chosen, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(horizontal = Spacing.extraSmall, vertical = Spacing.extraSmall),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = ink,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** One of several choices that wrap over lines. Its corners round off as it's chosen. */
@Composable
fun ChoiceChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    val corner by animateDpAsState(if (selected) 16.dp else 8.dp, Motion.bouncy(), label = "chip corner")
    FilterChip(selected = selected, onClick = onClick, label = label, shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)))
}
