package app.formkit.feature.recent

import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.formkit.R
import app.formkit.core.history.ExportRecord
import app.formkit.core.imaging.PixelSize
import app.formkit.core.ui.components.Art
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.EmptyState
import app.formkit.core.ui.components.NativeAdCard
import app.formkit.core.ui.components.PressCard
import app.formkit.core.ui.components.SegmentedChoice
import app.formkit.core.ui.formatSize
import app.formkit.core.ui.openFile
import app.formkit.core.ui.shareFile
import app.formkit.core.ui.theme.Spacing
import app.formkit.feature.home.SCREEN_WIDTH
import app.formkit.feature.home.SearchField
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.util.Calendar

enum class FileFilter(val label: Int) { All(R.string.files_filter_all), Images(R.string.files_filter_images), Pdfs(R.string.files_filter_pdfs) }

val ExportRecord.isPdf: Boolean get() = mimeType == "application/pdf"

/** The heading a file saved at [millis] goes under, seen from [now]. */
internal fun dayGroup(millis: Long, now: Long): Int {
    val midnight = Calendar.getInstance().apply {
        timeInMillis = now
        listOf(Calendar.HOUR_OF_DAY, Calendar.MINUTE, Calendar.SECOND, Calendar.MILLISECOND).forEach { set(it, 0) }
    }
    if (millis >= midnight.timeInMillis) return R.string.files_today
    midnight.add(Calendar.DAY_OF_YEAR, -1)
    if (millis >= midnight.timeInMillis) return R.string.files_yesterday
    midnight.add(Calendar.DAY_OF_YEAR, -5)
    return if (millis >= midnight.timeInMillis) R.string.files_week else R.string.files_earlier
}

internal fun List<ExportRecord>.matching(query: String, filter: FileFilter): List<ExportRecord> = filter { record ->
    record.displayName.contains(query.trim(), ignoreCase = true) &&
        when (filter) {
            FileFilter.All -> true
            FileFilter.Images -> !record.isPdf
            FileFilter.Pdfs -> record.isPdf
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentFilesScreen(
    onBrowseTools: () -> Unit,
    onRecheck: (ExportRecord) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecentFilesViewModel = hiltViewModel(),
) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    val showPreviews by viewModel.showPreviews.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = when (event) {
                RecentFilesEvent.Deleted -> R.string.recent_deleted
                RecentFilesEvent.CouldNotDelete -> R.string.recent_removed_from_list
                RecentFilesEvent.RemovedFromList -> R.string.files_remove_done
            }
            snackbarHostState.showSnackbar(resources.getString(message))
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = { BackTopBar(title = stringResource(R.string.recent_title), onBack = null) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        val current = records
        when {
            current == null -> Box(Modifier.fillMaxSize().padding(innerPadding))

            current.isEmpty() -> EmptyState(
                illustration = { Art(R.drawable.art_empty, 200.dp) },
                title = stringResource(R.string.recent_empty_title),
                body = stringResource(R.string.recent_empty_body),
                actionLabel = stringResource(R.string.recent_empty_action),
                onAction = onBrowseTools,
                modifier = Modifier.padding(innerPadding),
            )

            else -> FileList(
                current, showPreviews, Modifier.padding(innerPadding),
                onOpen = { record ->
                    if (!context.openFile(Uri.parse(record.uri), record.mimeType)) scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.files_no_app)) }
                },
                onShare = { record ->
                    val shared = context.shareFile(Uri.parse(record.uri), record.mimeType, resources.getString(R.string.recent_share_chooser))
                    if (!shared) scope.launch { snackbarHostState.showSnackbar(resources.getString(R.string.error_no_share_app)) }
                },
                onRecheck = onRecheck,
                onRemove = viewModel::removeFromList,
                onDelete = { pendingDeleteId = it.id },
            )
        }
    }

    val pending = records?.firstOrNull { it.id == pendingDeleteId }
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.recent_delete_title)) },
            text = { Text(stringResource(R.string.recent_delete_body, pending.displayName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(pending)
                        pendingDeleteId = null
                    },
                ) { Text(stringResource(R.string.recent_delete_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.resize_cancel)) }
            },
        )
    }
}

@Composable
private fun FileList(
    records: List<ExportRecord>,
    showPreviews: Boolean,
    modifier: Modifier,
    onOpen: (ExportRecord) -> Unit,
    onShare: (ExportRecord) -> Unit,
    onRecheck: (ExportRecord) -> Unit,
    onRemove: (ExportRecord) -> Unit,
    onDelete: (ExportRecord) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FileFilter.All) }
    val now = remember { System.currentTimeMillis() }
    val groups = records.matching(query, filter).groupBy { dayGroup(it.createdAtMillis, now) }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = SCREEN_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            item(key = "search") { SearchField(query, stringResource(R.string.files_search)) { query = it } }
            item(key = "filter") { SegmentedChoice(FileFilter.entries, filter, { filter = it }, { stringResource(it.label) }) }
            if (groups.isEmpty()) {
                item(key = "none") {
                    Text(
                        stringResource(R.string.files_none_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Spacing.large),
                    )
                }
            }
            groups.forEach { (day, files) ->
                item(key = "day $day") {
                    Text(
                        stringResource(day),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.medium).semantics { heading() },
                    )
                }
                items(files, key = { it.id }) { record ->
                    FileRow(record, showPreviews, onClick = { onOpen(record) }) {
                        FileActions(record, { onShare(record) }, { onRecheck(record) }, { onRemove(record) }, { onDelete(record) })
                    }
                }
            }
            // Last in the list, so an ad arriving late never pushes a file the user is reading.
            item(key = "native-ad") { NativeAdCard(Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun FileActions(record: ExportRecord, onShare: () -> Unit, onRecheck: () -> Unit, onRemove: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = onShare) { Icon(painterResource(R.drawable.ic_share), stringResource(R.string.cd_share_file, record.displayName)) }
    Box {
        IconButton(onClick = { open = true }) { Icon(painterResource(R.drawable.ic_more), stringResource(R.string.cd_file_actions, record.displayName)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun action(icon: Int, label: Int, danger: Boolean = false, onClick: () -> Unit) {
                val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    text = { Text(stringResource(label), color = color) },
                    leadingIcon = { Icon(painterResource(icon), contentDescription = null, tint = color) },
                    onClick = {
                        open = false
                        onClick()
                    },
                )
            }
            action(R.drawable.ic_exams, R.string.files_recheck, onClick = onRecheck)
            action(R.drawable.ic_close, R.string.files_remove, onClick = onRemove)
            action(R.drawable.ic_delete, R.string.files_delete, danger = true, onClick = onDelete)
        }
    }
}

/** A saved file in one line: a picture of it (or of its kind, when previews are off), its name, and its size. */
@Composable
fun FileRow(record: ExportRecord, showPreview: Boolean, onClick: () -> Unit, actions: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val size = formatSize(record.sizeBytes)
    val details = if (record.width != null && record.height != null) {
        stringResource(R.string.recent_record_details, size, PixelSize(record.width, record.height).toString())
    } else {
        size
    }
    val saved = remember(record.createdAtMillis) {
        DateUtils.formatDateTime(context, record.createdAtMillis, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH)
    }
    PressCard(onClick, Modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 80.dp).padding(start = Spacing.gap, top = Spacing.small, bottom = Spacing.small, end = Spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            when {
                record.isPdf -> Art(R.drawable.art_pdf, 56.dp)
                !showPreview -> Art(R.drawable.art_photo, 56.dp)
                else -> AsyncImage(
                    model = Uri.parse(record.uri),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.extraSmall).background(MaterialTheme.colorScheme.surfaceContainer),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(record.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(saved, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            actions()
        }
    }
}
