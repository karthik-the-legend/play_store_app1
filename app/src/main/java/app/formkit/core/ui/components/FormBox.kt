package app.formkit.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.forms.FileKind
import app.formkit.core.forms.FormFile
import coil3.compose.AsyncImage

/**
 * The box on a paper application form where a photo or signature gets stuck, in the true shape the
 * form asks for. Holds a faint drawing of what belongs there until [image] is made, then the file
 * itself. [long] is the length of its longer side.
 */
@Composable
fun FormBox(file: FormFile, image: Any?, long: Dp, modifier: Modifier = Modifier) {
    val shape = file.shape
    val ratio = shape.width.toFloat() / shape.height
    val width = if (ratio >= 1f) long else long * ratio
    val height = if (ratio >= 1f) long / ratio else long
    val corners = RoundedCornerShape(if (long < 56.dp) 3.dp else 4.dp)
    val ink = MaterialTheme.colorScheme.primary
    Box(modifier) {
        Box(
            Modifier
                .size(width, height)
                .clip(corners)
                .background(if (image != null) Color.White else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                .border(1.dp, ink.copy(alpha = if (image != null) 0.9f else 0.45f), corners)
                .drawBehind { if (image == null) drawPlaceholder(file.kind, ink.copy(alpha = 0.55f)) },
        ) {
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 1f),
                )
            }
        }
        if (image != null) {
            Icon(
                painter = painterResource(R.drawable.ic_check_circle),
                contentDescription = null,
                tint = ink,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .size(18.dp)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

private fun DrawScope.drawPlaceholder(kind: FileKind, ink: Color) {
    val w = size.width
    val h = size.height
    val pen = Stroke(width = (size.minDimension * 0.05f).coerceIn(1f, 2.dp.toPx()), cap = StrokeCap.Round)
    when (kind) {
        FileKind.Photo -> {
            drawCircle(ink, radius = w * 0.17f, center = Offset(w / 2, h * 0.42f))
            drawPath(
                Path().apply {
                    moveTo(w * 0.16f, h)
                    cubicTo(w * 0.18f, h * 0.68f, w * 0.82f, h * 0.68f, w * 0.84f, h)
                    close()
                },
                ink,
            )
        }
        FileKind.Signature -> drawPath(
            Path().apply {
                moveTo(w * 0.16f, h * 0.62f)
                cubicTo(w * 0.24f, h * 0.05f, w * 0.38f, h * 0.2f, w * 0.3f, h * 0.68f)
                cubicTo(w * 0.36f, h * 0.35f, w * 0.46f, h * 0.35f, w * 0.46f, h * 0.62f)
                cubicTo(w * 0.52f, h * 0.35f, w * 0.6f, h * 0.35f, w * 0.6f, h * 0.6f)
                cubicTo(w * 0.68f, h * 0.7f, w * 0.76f, h * 0.45f, w * 0.86f, h * 0.5f)
            },
            ink,
            style = pen,
        )
        FileKind.Thumb -> for (ring in 1..3) {
            val rw = w * 0.17f * ring
            val rh = h * 0.22f * ring
            drawOval(ink, Offset((w - rw) / 2, (h - rh) / 2), Size(rw, rh), style = pen)
        }
        FileKind.Impressions -> for (hand in 0..1) for (finger in 0..4) {
            val x = w * (0.06f + hand * 0.46f + finger * 0.087f)
            drawOval(ink, Offset(x, h * if (finger == hand * 4) 0.5f else 0.28f), Size(w * 0.065f, h * 0.24f), style = pen)
        }
        FileKind.Declaration -> for (line in 0..3) {
            val y = h * (0.24f + line * 0.18f)
            drawLine(ink, Offset(w * 0.12f, y), Offset(w * if (line == 3) 0.5f else 0.88f, y), pen.width, StrokeCap.Round)
        }
    }
}
