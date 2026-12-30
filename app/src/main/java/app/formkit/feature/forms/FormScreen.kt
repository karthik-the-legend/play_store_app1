package app.formkit.feature.forms

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.ExamNotice
import app.formkit.core.forms.FileKind
import app.formkit.core.forms.Look
import app.formkit.core.forms.PickedCheck
import app.formkit.core.forms.Verdict
import app.formkit.core.ui.components.Art
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.Bullet
import app.formkit.core.ui.components.FormBox
import app.formkit.core.ui.components.FormChecklist
import app.formkit.core.ui.components.PrimaryButton
import app.formkit.core.ui.components.SecondaryButton
import app.formkit.core.ui.components.SheetCard
import app.formkit.core.ui.components.StatusBadge
import app.formkit.core.ui.components.checkOf
import app.formkit.core.ui.components.documentTitle
import app.formkit.core.ui.components.lookText
import app.formkit.core.ui.components.looksOf
import app.formkit.core.ui.components.rememberStorageAwareSave
import app.formkit.core.ui.components.requirementOf
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.tones
import app.formkit.feature.check.CHECKABLE
import app.formkit.feature.check.FileTrouble
import app.formkit.feature.home.Tool
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FormRouteScreen(
    onBack: () -> Unit,
    onMake: (String, Tool) -> Unit,
    onFix: (Tool, String, String) -> Unit,
    viewModel: FormViewModel = hiltViewModel(),
) {
    val documents by viewModel.documents.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val event by viewModel.event.collectAsStateWithLifecycle()
    val messages = remember { SnackbarHostState() }
    // Saved, because the app can be closed while the picker is open.
    var checking by rememberSaveable { mutableStateOf<String?>(null) }
    var keeping by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = checking
        if (uri != null && id != null) viewModel.check(id, uri)
    }
    val zipPlace = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) viewModel.zip(uri) }
    val keep = rememberStorageAwareSave(messages) { keeping?.let(viewModel::keep) }
    val message = when (val news = event) {
        null -> null
        is FormEvent.Zipped -> stringResource(R.string.form_zip_done, news.files)
        FormEvent.ZipFailed -> stringResource(R.string.form_zip_failed)
        FormEvent.KeepFailed -> stringResource(R.string.form_keep_failed)
    }
    LaunchedEffect(event) {
        if (message != null) {
            messages.showSnackbar(message)
            viewModel.eventShown()
        }
    }
    FormScreen(
        form = viewModel.form,
        notice = notice,
        documents = documents,
        messages = messages,
        actions = FormActions(
            onBack = onBack,
            onNotice = viewModel::choose,
            onMake = onMake,
            onCheck = { id ->
                checking = id
                picker.launch(CHECKABLE)
            },
            onFix = onFix,
            onLook = viewModel::look,
            onKeep = { id ->
                keeping = id
                keep()
            },
            onAddDocument = viewModel::addDocument,
            onZip = { zipPlace.launch("${notice.id}-files.zip") },
        ),
    )
}

/** Everything the exam screen can ask for. */
class FormActions(
    val onBack: () -> Unit = {},
    val onNotice: (ExamNotice) -> Unit = {},
    val onMake: (String, Tool) -> Unit = { _, _ -> },
    val onCheck: (String) -> Unit = {},
    val onFix: (Tool, String, String) -> Unit = { _, _, _ -> },
    val onLook: (DocumentState, Look, Boolean) -> Unit = { _, _, _ -> },
    val onKeep: (String) -> Unit = {},
    val onAddDocument: () -> Unit = {},
    val onZip: () -> Unit = {},
)

/** Where one document has got to. Said in words and an icon on its row. */
private enum class Status(val label: Int, @DrawableRes val icon: Int?) {
    Pending(R.string.status_pending, null),
    Checking(R.string.status_checking, null),
    Fix(R.string.status_fix, R.drawable.ic_warning),
    Review(R.string.status_review, R.drawable.ic_warning),
    Passed(R.string.status_passed, R.drawable.ic_check_circle),
    Saved(R.string.status_saved, R.drawable.ic_check_circle),
    Live(R.string.status_live, R.drawable.ic_camera),
}

private fun statusOf(document: DocumentState): Status = when {
    document.check == null -> Status.Pending
    document.check == PickedCheck.Reading -> Status.Checking
    !document.ready -> Status.Fix
    // "Saved" waits for the review: a saved file nobody has looked at isn't done.
    !document.reviewed -> Status.Review
    document.saved -> Status.Saved
    else -> Status.Passed
}

/** True for a document everyone applying has to upload. */
private fun isRequired(id: String): Boolean = ExamForm.fileById(id) != null || ExamForm.documentsById(id)?.required == true

/** Everything one exam wants uploaded: which notice, what it asks, how far each file has got, and where the rules come from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormScreen(
    form: ExamForm,
    notice: ExamNotice,
    documents: List<DocumentState>,
    actions: FormActions = FormActions(),
    messages: SnackbarHostState = remember { SnackbarHostState() },
) {
    // The first file still to do is open; the rest are one line each.
    var open by rememberSaveable { mutableStateOf<String?>(documents.firstOrNull { it.check == null }?.id) }
    Scaffold(topBar = { BackTopBar(stringResource(form.title), actions.onBack) }, snackbarHost = { SnackbarHost(messages) }) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.medium)
                    .padding(bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                Progress(documents)
                Notices(form, notice, actions.onNotice)

                // One sheet with a row per document, like the paper form, rather than a stack of cards.
                SheetCard(padded = false) {
                    documents.forEachIndexed { index, document ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DocumentRow(document, notice, open == document.id, { open = if (open == document.id) null else document.id }, actions)
                    }
                    if (form.livePhoto) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        LiveRow(form, open == LIVE) { open = if (open == LIVE) null else LIVE }
                    }
                    if (form.documents.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        TextButton(actions.onAddDocument, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.form_add_document)) }
                    }
                }

                val ready = documents.count { it.ready }
                if (ready > 1) {
                    SecondaryButton(stringResource(R.string.form_zip, ready), actions.onZip, Modifier.fillMaxWidth())
                    Text(stringResource(R.string.form_zip_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                SheetCard {
                    Text(stringResource(R.string.form_review_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.check_yourself_body), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.form_source_check), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** How many files are prepared. What needs eyes, and what the form takes live, is counted apart. */
@Composable
private fun Progress(documents: List<DocumentState>) {
    val needed = documents.filter { isRequired(it.id) }
    val done = needed.count { it.ready }
    val ready = documents.filter { it.ready }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(
            stringResource(if (needed.size == 1) R.string.form_prepared_one else R.string.form_prepared, done, needed.size),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        LinearProgressIndicator(progress = { done.toFloat() / needed.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.tones.success.ink, drawStopIndicator = {})
        val quiet = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            if (ready.isEmpty()) stringResource(R.string.form_review_none) else stringResource(R.string.form_reviewed, ready.count { it.reviewed }, ready.size),
            style = MaterialTheme.typography.bodyMedium, color = quiet,
        )
        Text(stringResource(R.string.form_live_aside), style = MaterialTheme.typography.bodyMedium, color = quiet)
    }
}

/** Which recruitment these rules are for, when they were confirmed, and the notice itself. */
@Composable
private fun Notices(form: ExamForm, chosen: ExamNotice, onChoose: (ExamNotice) -> Unit) {
    val browser = LocalUriHandler.current
    val notices = ExamNotice.of(form)
    SheetCard {
        Text(stringResource(R.string.form_notice_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Column(Modifier.selectableGroup()) {
            notices.forEach { notice ->
                Row(
                    Modifier.fillMaxWidth().selectable(notice == chosen, role = Role.RadioButton) { onChoose(notice) }.heightIn(min = 56.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
                ) {
                    RadioButton(selected = notice == chosen, onClick = null)
                    Column(Modifier.weight(1f)) {
                        Text(notice.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            listOfNotNull(notice.number, stringResource(R.string.form_published, dateText(notice.date))).joinToString(", "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        val confirmed = chosen.confirmed
        Notice(
            if (confirmed != null) R.drawable.ic_check_circle else R.drawable.ic_warning,
            if (confirmed != null) stringResource(R.string.form_notice_confirmed, dateText(confirmed)) else stringResource(R.string.form_notice_unconfirmed, dateText(ExamForm.CHECKED)),
        )
        if (isOld(chosen)) Notice(R.drawable.ic_warning, stringResource(R.string.form_notice_old))
        // Does nothing on a phone without a browser, rather than crash.
        SecondaryButton(stringResource(R.string.form_source_open), { runCatching { browser.openUri(chosen.url) } }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Notice(@DrawableRes icon: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        val tones = MaterialTheme.tones
        Icon(painterResource(icon), contentDescription = null, tint = if (icon == R.drawable.ic_warning) tones.warning.ink else tones.success.ink, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun parse(date: String): Date? = runCatching { SimpleDateFormat(if (date.length > 7) "yyyy-MM-dd" else "yyyy-MM", Locale.US).parse(date) }.getOrNull()

private fun dateText(date: String): String = parse(date)?.let {
    if (date.length > 7) DateFormat.getDateInstance(DateFormat.MEDIUM).format(it) else SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(it)
} ?: date

private fun isOld(notice: ExamNotice): Boolean = System.currentTimeMillis() - (parse(notice.date)?.time ?: 0) > YEAR_MILLIS

/** The line that's always there: what it is, its rule, and its status. Tapping it opens the rest. */
@Composable
private fun RowHeader(title: String, rule: String, status: Status, open: Boolean, onOpen: () -> Unit, picture: @Composable () -> Unit) {
    val turn by animateFloatAsState(if (open) 90f else 0f, label = "chevron")
    val tones = MaterialTheme.tones
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(if (open) R.string.cd_collapse else R.string.cd_expand), onClick = onOpen)
            .heightIn(min = 80.dp)
            .padding(Spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
    ) {
        Box(Modifier.width(BOX_COLUMN), contentAlignment = Alignment.Center) { picture() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(rule, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            StatusBadge(
                stringResource(status.label),
                when (status) {
                    Status.Fix -> tones.error
                    Status.Review -> tones.warning
                    Status.Passed, Status.Saved -> tones.success
                    Status.Live -> tones.scan
                    Status.Checking -> tones.photo
                    Status.Pending -> tones.files
                },
                status.icon,
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.rotate(turn))
    }
}

@Composable
private fun DocumentRow(document: DocumentState, notice: ExamNotice, open: Boolean, onOpen: () -> Unit, actions: FormActions) {
    val id = document.id
    val file = ExamForm.fileById(id)
    val rule = requirementOf(id) + if (isRequired(id)) "" else ". " + stringResource(R.string.status_if_asked)
    val shown = document.uri?.takeIf { file != null && document.facts != null }?.toUri()
    Column {
        RowHeader(documentTitle(id), rule, statusOf(document), open, onOpen) {
            if (file != null) FormBox(file, shown, long = BOX_COLUMN) else Art(R.drawable.art_certificate, 56.dp)
        }
        AnimatedVisibility(open) {
            Column(
                Modifier.fillMaxWidth().padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.gap),
            ) {
                DocumentNotes(id, notice)
                when (val check = document.check) {
                    null -> FromNotice(id)
                    PickedCheck.Reading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    PickedCheck.Unreadable, PickedCheck.Locked -> FileTrouble(locked = check == PickedCheck.Locked)
                    is PickedCheck.Read -> {
                        FormChecklist(id, check.facts)
                        if (document.ready) ReviewByEye(document, actions.onLook)
                    }
                }
                DocumentActions(document, actions)
            }
        }
    }
}

/** The notice's own remarks about this document, such as a file name or two sizes that disagree. */
@Composable
private fun DocumentNotes(id: String, notice: ExamNotice) {
    val file = ExamForm.fileById(id)
    val notes = listOfNotNull(
        file?.note ?: ExamForm.documentsById(id)?.note,
        R.string.note_ssc_two_sizes.takeIf { notice.twoSignatureSizes && file?.kind == FileKind.Signature },
    ).map { stringResource(it) } + listOfNotNull(file?.named?.let { stringResource(R.string.form_file_name, "$it.jpg") })
    notes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun FromNotice(id: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
        Text(stringResource(R.string.form_from_notice), style = MaterialTheme.typography.titleSmall)
        looksOf(id).forEach { (look, must) -> Bullet(lookText(look, must), MaterialTheme.typography.bodyMedium) }
    }
}

/** The things a file check can't see, ticked off by the person and remembered for this file. */
@Composable
private fun ReviewByEye(document: DocumentState, onLook: (DocumentState, Look, Boolean) -> Unit) {
    Column {
        Text(stringResource(R.string.form_look_title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.form_look_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        looksOf(document.id).forEach { (look, must) ->
            val seen = look in document.ticks
            Row(
                Modifier.fillMaxWidth().toggleable(seen, role = Role.Checkbox) { onLook(document, look, it) }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.gap),
            ) {
                Checkbox(checked = seen, onCheckedChange = null)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(look.text), style = MaterialTheme.typography.bodyMedium)
                    if (!must) Text(stringResource(R.string.form_recommended), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** One main button, for the step that comes next, and the other ways below it. */
@Composable
private fun DocumentActions(document: DocumentState, actions: FormActions) {
    val id = document.id
    val file = ExamForm.fileById(id)
    val facts = document.facts
    val source = document.uri
    val fix = if (facts != null && !document.ready) Tool.toFix(id, facts) else null
    val onlyPages = facts != null && facts.a4 == false && fix == null && checkOf(id, facts)?.pages == Verdict.Fail
    val prepare = stringResource(if (document.check == null) R.string.form_make else R.string.form_make_again)
    val make = { actions.onMake(id, if (file != null) Tool.toMake(file) else Tool.ScanToPdf) }
    when {
        fix != null && source != null -> PrimaryButton(stringResource(R.string.check_fix), { actions.onFix(fix, id, source) }, Modifier.fillMaxWidth())
        onlyPages -> PrimaryButton(stringResource(R.string.form_a4), { actions.onKeep(id) }, Modifier.fillMaxWidth())
        document.ready && !document.saved -> PrimaryButton(stringResource(R.string.form_keep), { actions.onKeep(id) }, Modifier.fillMaxWidth())
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        if (document.check == null) PrimaryButton(prepare, make, Modifier.weight(1f)) else SecondaryButton(prepare, make, Modifier.weight(1f))
        SecondaryButton(stringResource(R.string.form_check_file), { actions.onCheck(id) }, Modifier.weight(1f))
    }
    if (file?.kind == FileKind.Photo) {
        TextButton(onClick = { actions.onMake(id, Tool.ResizeKb) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.form_only_resize)) }
    }
    if (file == null) {
        TextButton(onClick = { actions.onMake(id, Tool.CompressPdf) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.tool_compress_pdf_title)) }
    }
}

@Composable
private fun LiveRow(form: ExamForm, open: Boolean, onOpen: () -> Unit) {
    val uploadsPhoto = form.files.any { it.kind == FileKind.Photo }
    Column {
        RowHeader(stringResource(R.string.form_live_title), stringResource(R.string.form_live_rule), Status.Live, open, onOpen) { Art(R.drawable.art_camera, 56.dp) }
        AnimatedVisibility(open) {
            Text(
                stringResource(if (uploadsPhoto) R.string.form_live_also_body else R.string.form_live_only_body),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.medium),
            )
        }
    }
}

private const val LIVE = "live"
private const val YEAR_MILLIS = 366L * 24 * 60 * 60 * 1000
private val BOX_COLUMN = 60.dp
