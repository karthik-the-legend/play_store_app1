package app.formkit.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.Tone
import app.formkit.core.ui.theme.pressable

/** A pre-rendered 3D picture. Always decorative: the words beside it say what it means. */
@Composable
fun Art(@DrawableRes art: Int, size: Dp, modifier: Modifier = Modifier) {
    Image(painterResource(art), contentDescription = null, modifier = modifier.size(size))
}

/** The plain sheet everything sits on: surface colour, one hairline, no shadow. */
@Composable
fun SheetCard(modifier: Modifier = Modifier, padded: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = HairlineBorder,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            if (padded) Modifier.padding(Spacing.medium) else Modifier,
            verticalArrangement = if (padded) Arrangement.spacedBy(Spacing.gap) else Arrangement.Top,
            content = content,
        )
    }
}

/** A [SheetCard] that is one big button. */
@Composable
fun PressCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    border: BorderStroke? = HairlineBorder,
    container: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = touch,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = container, contentColor = MaterialTheme.colorScheme.onSurface),
        border = border,
        modifier = modifier.pressable(touch),
        content = content,
    )
}

/** A picture, a title, a line of help and an arrow: how every tool and exam is listed. */
@Composable
fun ArtRow(
    @DrawableRes art: Int,
    title: String,
    body: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    },
) {
    PressCard(onClick, modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 80.dp).padding(start = Spacing.gap, end = Spacing.medium, top = Spacing.small, bottom = Spacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            Art(art, 56.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing()
        }
    }
}

/** A section's name, with an optional link to all of it. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().padding(top = Spacing.small).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel) }
    }
}

/** A state in a word and an icon, never colour alone. */
@Composable
fun StatusBadge(text: String, tone: Tone, @DrawableRes icon: Int?, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = tone.wash, contentColor = tone.ink, modifier = modifier) {
        Row(
            Modifier.sizeIn(minHeight = 28.dp).padding(horizontal = Spacing.small, vertical = Spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall),
        ) {
            if (icon != null) Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}
