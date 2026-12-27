package app.formkit.feature.forms

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FileKind
import app.formkit.core.forms.FormDocuments
import app.formkit.core.forms.FormFile
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.FormBox
import app.formkit.core.ui.components.FormChecklist
import app.formkit.core.ui.components.NoticeCard
import app.formkit.core.ui.components.formFileRules
import app.formkit.core.ui.theme.Spacing
import app.formkit.feature.home.Tool

@Composable
fun FormRouteScreen(
    onBack: () -> Unit,
    onMake: (FormFile, Tool) -> Unit,
    onCompressPdf: () -> Unit,
    viewModel: FormViewModel = hiltViewModel(),
) {
    val ready by viewModel.ready.collectAsStateWithLifecycle()
    val checks by viewModel.checks.collectAsStateWithLifecycle()
    // Saved, because the app can be closed while the picker is open.
    var checking by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val file = ExamForm.fileById(checking)
        if (uri != null && file != null) viewModel.check(file, uri)
    }
    FormScreen(
        form = viewModel.form,
        ready = ready.mapValues { it.value.uri.toUri() },
        checks = checks,
        onBack = onBack,
        onMake = onMake,
        onCheck = { file ->
            checking = file.id
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onCompressPdf = onCompressPdf,
    )
}

/** Everything one application form wants uploaded, and what's ready so far. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormScreen(
    form: ExamForm,
    ready: Map<String, Uri>,
    checks: Map<String, PickedCheck>,
    onBack: () -> Unit,
    onMake: (FormFile, Tool) -> Unit,
    onCheck: (FormFile) -> Unit,
    onCompressPdf: () -> Unit = {},
) {
    Scaffold(topBar = { BackTopBar(stringResource(form.title), onBack) }) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.medium)
                    .padding(bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                Column(Modifier.padding(horizontal = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                    val count = form.files.size
                    val done = form.files.count { it.id in ready }
                    Text(
                        text = if (done == count) {
                            stringResource(R.string.form_all_ready)
                        } else {
                            pluralStringResource(R.plurals.form_files_to_upload, count, count)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = if (done in 1 until count) stringResource(R.string.form_progress, done, count) else stringResource(form.covers),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // One sheet with a box per file, like the paper form, rather than a stack of cards.
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column {
                        form.files.forEachIndexed { index, file ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            FormFileRow(file, ready[file.id], checks[file.id], onMake, onCheck)
                        }
                        form.documents?.let {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DocumentsRow(it, onCompressPdf)
                        }
                    }
                }

                if (form.livePhoto) {
                    val uploadsPhoto = form.files.any { it.kind == FileKind.Photo }
                    NoticeCard(
                        stringResource(if (uploadsPhoto) R.string.form_live_also_title else R.string.form_live_only_title),
                        stringResource(if (uploadsPhoto) R.string.form_live_also_body else R.string.form_live_only_body),
                    )
                }
                Column(Modifier.padding(horizontal = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                    Text(
                        stringResource(R.string.form_source_official, stringResource(form.basis)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.form_source_check),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormFileRow(
    file: FormFile,
    made: Uri?,
    check: PickedCheck?,
    onMake: (FormFile, Tool) -> Unit,
    onCheck: (FormFile) -> Unit,
) {
    val tool = when (file.kind) {
        FileKind.Photo -> Tool.PassportPhoto
        FileKind.Signature -> Tool.Signature
        FileKind.Thumb, FileKind.Declaration, FileKind.Impressions -> Tool.ResizeKb
    }
    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Box(Modifier.width(BOX_COLUMN), contentAlignment = Alignment.TopCenter) { FormBox(file, made, long = BOX_COLUMN) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                Text(
                    stringResource(file.kind.title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(formFileRules(file), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(stringResource(file.tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when (check) {
            null -> Unit
            PickedCheck.Reading -> CircularProgressIndicator()
            PickedCheck.Unreadable -> Text(
                stringResource(R.string.resize_problem_unreadable_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            is PickedCheck.Read -> Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                FormChecklist(file, check.sizeBytes, check.size, check.isJpeg, Modifier.fillMaxWidth().padding(Spacing.medium))
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val label = stringResource(if (made == null) R.string.form_make else R.string.form_make_again)
            if (made == null) {
                Button(onClick = { onMake(file, tool) }, shape = MaterialTheme.shapes.small) { Text(label) }
            } else {
                FilledTonalButton(onClick = { onMake(file, tool) }, shape = MaterialTheme.shapes.small) { Text(label) }
            }
            if (tool == Tool.PassportPhoto) {
                TextButton(onClick = { onMake(file, Tool.ResizeKb) }) { Text(stringResource(R.string.form_only_resize)) }
            }
            TextButton(onClick = { onCheck(file) }) { Text(stringResource(R.string.form_check_file)) }
        }
    }
}

@Composable
private fun DocumentsRow(documents: FormDocuments, onCompressPdf: () -> Unit) {
    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        Text(
            stringResource(R.string.form_documents_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            if (documents.minKb == null) {
                stringResource(R.string.form_documents_up_to, documents.maxKb)
            } else {
                stringResource(R.string.form_documents_range, documents.minKb, documents.maxKb)
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(documents.title), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onCompressPdf) { Text(stringResource(R.string.tool_compress_pdf_title)) }
    }
}

private val BOX_COLUMN = 72.dp
