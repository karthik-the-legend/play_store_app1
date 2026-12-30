package app.formkit.feature.resize

import app.formkit.core.ui.theme.tones
import kotlin.math.abs
import app.formkit.core.ui.components.BeforeAfter
import app.formkit.core.forms.FileType
import app.formkit.core.forms.FileFacts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.forms.FormFile
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.ExportActionsBar
import app.formkit.core.ui.components.FormChecklistCard
import app.formkit.core.ui.components.ProOfferCard
import app.formkit.core.ui.components.ResultShownEffect
import app.formkit.core.ui.components.ResultSize
import app.formkit.core.ui.components.UnderLimit
import app.formkit.core.ui.components.ZoomableResult
import app.formkit.core.ui.formatSize
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.popsIn
import coil3.compose.AsyncImage
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResizeResultScreen(
    source: SourceImage,
    result: ResizeResult,
    formFile: FormFile?,
    isSaving: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDoAnother: () -> Unit,
) {
    ResultShownEffect(resultKey = result.path)
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.resize_result_title), onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            ExportActionsBar(
                isSaved = result.savedUri != null,
                isSaving = isSaving,
                onSave = onSave,
                onShare = onShare,
                onDoAnother = onDoAnother,
                onEdit = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.medium, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            ResultHeadline(source.sizeBytes, result)
            FormChecklistCard(formFile?.id, FileFacts(result.sizeBytes, if (result.format == OutputFormat.Jpeg) FileType.Jpeg else FileType.Png, result.size), File(result.path), result.enlarged)
            // Only pictures of the same shape can lie on top of each other; a cropped one is shown beside its original.
            val ratio = source.width.toFloat() / source.height
            val sameShape = abs(ratio - result.width.toFloat() / result.height) < ratio * 0.01f
            if (sameShape) BeforeAfter(File(source.path), File(result.path), ratio.coerceAtLeast(0.75f))
            if (!sameShape) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                PreviewTile(
                    label = stringResource(R.string.resize_result_before),
                    image = File(source.path),
                    contentDescription = stringResource(R.string.cd_original_photo),
                    size = formatSize(source.sizeBytes),
                    dimensions = source.size.toString(),
                    modifier = Modifier.weight(1f),
                )
                PreviewTile(
                    label = stringResource(R.string.resize_result_after),
                    image = File(result.path),
                    contentDescription = stringResource(R.string.cd_resized_photo),
                    size = formatSize(result.sizeBytes),
                    dimensions = result.size.toString(),
                    modifier = Modifier.weight(1f).popsIn(0.85f, delayMillis = 120),
                )
            }
            ResultStats(source, result)
            if (result.cropped) {
                Text(
                    text = stringResource(R.string.resize_result_cropped, result.size.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ProOfferCard()
        }
    }
}

@Composable
private fun ResultHeadline(originalBytes: Long, result: ResizeResult) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.tones.success.wash,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.popsIn(0.92f).fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            UnderLimit(stringResource(R.string.resize_result_under_limit, formatSize(result.maxBytes)))
            ResultSize(from = originalBytes, to = result.sizeBytes)
            Text(
                text = result.quality?.let { stringResource(R.string.resize_result_jpeg_quality, it) }
                    ?: stringResource(R.string.format_png),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun PreviewTile(
    label: String,
    image: File,
    contentDescription: String,
    size: String,
    dimensions: String,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ZoomableResult(
                image,
                contentDescription,
                Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                AsyncImage(model = image, contentDescription = contentDescription, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
            Column {
                Text(size, style = MaterialTheme.typography.titleMedium)
                Text(dimensions, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ResultStats(source: SourceImage, result: ResizeResult) {
    val reduction = if (result.sizeBytes < source.sizeBytes) {
        stringResource(R.string.resize_stat_smaller, ((source.sizeBytes - result.sizeBytes) * 100 / source.sizeBytes).toInt())
    } else {
        stringResource(R.string.resize_stat_not_smaller)
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            StatRow(
                stringResource(R.string.resize_stat_size),
                stringResource(R.string.resize_stat_change, formatSize(source.sizeBytes), formatSize(result.sizeBytes)),
            )
            StatRow(
                stringResource(R.string.resize_stat_dimensions),
                stringResource(R.string.resize_stat_change, source.size.toString(), result.size.toString()),
            )
            StatRow(stringResource(R.string.resize_stat_reduction), reduction)
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.5f),
        )
    }
}
