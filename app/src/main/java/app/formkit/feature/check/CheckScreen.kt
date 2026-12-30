package app.formkit.feature.check

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.PickedCheck
import app.formkit.core.ui.components.Art
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.BottomActionBar
import app.formkit.core.ui.components.CheckYourself
import app.formkit.core.ui.components.documentTitle
import app.formkit.core.ui.components.ChoiceChip
import app.formkit.core.ui.components.FormChecklist
import app.formkit.core.ui.components.PrimaryButton
import app.formkit.core.ui.components.SecondaryButton
import app.formkit.core.ui.components.Section
import app.formkit.core.ui.components.SheetCard
import app.formkit.core.ui.components.checkOf
import app.formkit.core.ui.components.requirementOf
import app.formkit.core.ui.theme.Spacing
import app.formkit.feature.home.Tool

/** Any kind of file a form might ask for. Not the photo picker, which hides PDFs and real names. */
val CHECKABLE = arrayOf("image/*", "application/pdf")

@Composable
fun CheckRouteScreen(onBack: () -> Unit, onFix: (Tool, String, String) -> Unit, viewModel: CheckViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) viewModel.pick(uri) }
    CheckScreen(state, onBack, viewModel::chooseForm, viewModel::chooseDocument, { picker.launch(CHECKABLE) }, onFix)
}

/** Holds a file someone already has against one exam's rules, and takes it to the right tool if it misses any. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CheckScreen(
    state: CheckState,
    onBack: () -> Unit,
    onForm: (ExamForm) -> Unit,
    onDocument: (String) -> Unit,
    onPick: () -> Unit,
    onFix: (Tool, String, String) -> Unit,
) {
    val document = state.document
    val read = state.check as? PickedCheck.Read
    val check = if (document != null && read != null) checkOf(document, read.facts, judgeName = true) else null
    val fix = if (document != null && read != null && check?.copy(name = null)?.passes == false) Tool.toFix(document, read.facts) else null
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.check_title), onBack) },
        bottomBar = {
            BottomActionBar {
                val source = read?.source
                if (fix != null && document != null && source != null) {
                    PrimaryButton(stringResource(R.string.check_fix), { onFix(fix, document, source) }, Modifier.fillMaxWidth())
                    SecondaryButton(stringResource(R.string.check_choose_other), onPick, Modifier.fillMaxWidth())
                } else {
                    PrimaryButton(
                        stringResource(if (state.check == null) R.string.check_choose else R.string.check_choose_other), onPick,
                        Modifier.fillMaxWidth(), enabled = document != null && state.check != PickedCheck.Reading,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium, vertical = Spacing.small),
                verticalArrangement = Arrangement.spacedBy(Spacing.large),
            ) {
                Section(stringResource(R.string.check_pick_exam)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        ExamForm.entries.forEach { form ->
                            ChoiceChip(selected = form == state.form, onClick = { onForm(form) }, label = { Text(stringResource(form.title)) })
                        }
                    }
                }
                val form = state.form
                if (form != null && document != null) {
                    Section(stringResource(R.string.check_pick_document)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                            documentsOf(form).forEach { id ->
                                                                ChoiceChip(selected = id == document, onClick = { onDocument(id) }, label = { Text(documentTitle(id)) })
                            }
                        }
                    }
                    if (read == null) {
                        SheetCard {
                            Text(stringResource(R.string.check_requirement), style = MaterialTheme.typography.titleSmall)
                            Text(requirementOf(document), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                when (val found = state.check) {
                    null -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Art(R.drawable.art_checklist, 144.dp)
                        Text(stringResource(R.string.check_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PickedCheck.Reading -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.check_reading), style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    PickedCheck.Unreadable, PickedCheck.Locked -> FileTrouble(locked = found == PickedCheck.Locked)
                    is PickedCheck.Read -> if (document != null) {
                        SheetCard {
                            found.facts.name?.let {
                                Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            }
                            FormChecklist(document, found.facts, judgeName = true)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            CheckYourself(document)
                        }
                    }
                }
            }
        }
    }
}

/** A file that couldn't be measured at all, and what to do about it. */
@Composable
fun FileTrouble(locked: Boolean) {
    androidx.compose.material3.Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
            Text(stringResource(if (locked) R.string.check_locked else R.string.check_unreadable), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(if (locked) R.string.check_locked_body else R.string.check_unreadable_body), style = MaterialTheme.typography.bodySmall)
        }
    }
}
