package app.formkit.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.ui.theme.Spacing
import coil3.compose.AsyncImage
import java.io.File

/** Two pictures of the same shape, one over the other, with a handle to slide between them. */
@Composable
fun BeforeAfter(before: File, after: File, ratio: Float, modifier: Modifier = Modifier) {
    var split by rememberSaveable { mutableFloatStateOf(0.5f) }
    val label = stringResource(R.string.compare_handle)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(split, 0f..1f)
                setProgress { split = it.coerceIn(0f, 1f); true }
            }
            .pointerInput(Unit) { detectTapGestures { split = (it.x / size.width).coerceIn(0f, 1f) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> split = (change.position.x / size.width).coerceIn(0f, 1f) } },
    ) {
        AsyncImage(after, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        AsyncImage(
            before, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().drawWithContent { clipRect(right = size.width * split) { this@drawWithContent.drawContent() } },
        )
        Tag(stringResource(R.string.resize_result_before), Modifier.align(Alignment.TopStart))
        Tag(stringResource(R.string.resize_result_after), Modifier.align(Alignment.TopEnd))
        val x = maxWidth * split
        Box(Modifier.offset(x = x - 1.dp).width(2.dp).fillMaxHeight().background(Color.White))
        Surface(
            shape = CircleShape, color = Color.White, contentColor = Color(0xFF3730A3), shadowElevation = 3.dp,
            modifier = Modifier.align(Alignment.CenterStart).offset(x = x - 22.dp).size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.offset(x = 8.dp).size(18.dp))
                Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.offset(x = (-8).dp).size(18.dp).rotate(180f))
            }
        }
    }
}

@Composable
private fun Tag(text: String, modifier: Modifier) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = Color(0xCC111827), contentColor = Color.White, modifier = modifier.padding(Spacing.small)) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Spacing.small, vertical = Spacing.extraSmall))
    }
}
