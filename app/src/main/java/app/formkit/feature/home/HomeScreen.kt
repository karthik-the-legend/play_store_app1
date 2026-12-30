package app.formkit.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FileKind
import app.formkit.core.history.ExportRecord
import app.formkit.core.ui.components.Art
import app.formkit.core.ui.components.ArtRow
import app.formkit.core.ui.components.FormBox
import app.formkit.core.ui.components.PressCard
import app.formkit.core.ui.components.SectionTitle
import app.formkit.core.ui.theme.FormKitTheme
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.growsInto
import app.formkit.core.ui.theme.tones
import app.formkit.feature.recent.FileRow

/** What ties a card to the screen it opens, so one can grow into the other. */
internal fun toolCardKey(tool: Tool) = "tool/${tool.name}"
internal fun formCardKey(formId: String) = "form/$formId"

/** Main screens stop growing here on tablets. */
internal val SCREEN_WIDTH = 720.dp

/** Home answers one question, "what would you like to prepare?", and every part of it is a way to say. */
@Composable
fun HomeScreen(
    onToolClick: (Tool) -> Unit,
    onFormClick: (ExamForm) -> Unit = {},
    onLimitClick: (Int) -> Unit = {},
    onCheckClick: () -> Unit = {},
    onAllExams: () -> Unit = {},
    onAllTools: () -> Unit = {},
    onAllFiles: () -> Unit = {},
    onFileClick: (ExportRecord) -> Unit = {},
    recent: List<ExportRecord> = emptyList(),
    showPreviews: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = SCREEN_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.medium, end = Spacing.medium, top = top + Spacing.gap, bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.gap),
        ) {
            item(key = "header") { Header() }
            item(key = "search") { SearchField(query, stringResource(R.string.home_search_hint)) { query = it } }
            if (query.isNotBlank()) {
                results(query, onToolClick, onFormClick, onLimitClick)
            } else {
                item(key = "check") { CheckCard(onCheckClick) }
                item(key = "exams title") {
                    SectionTitle(stringResource(R.string.home_section_exams), actionLabel = stringResource(R.string.home_all_exams), onAction = onAllExams)
                }
                item(key = "exams") { ExamGrid(onFormClick) }
                item(key = "tools title") {
                    SectionTitle(stringResource(R.string.home_section_popular), actionLabel = stringResource(R.string.home_all_tools), onAction = onAllTools)
                }
                item(key = "tools") { ToolGrid(onToolClick) }
                if (recent.isNotEmpty()) {
                    item(key = "recent title") {
                        SectionTitle(stringResource(R.string.home_section_recent), actionLabel = stringResource(R.string.home_all_files), onAction = onAllFiles)
                    }
                    recent.take(3).forEach { record ->
                        item(key = record.id) { FileRow(record, showPreviews, onClick = { onFileClick(record) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
        // With large text the badge goes under the name instead of squeezing it.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Icon(painterResource(R.drawable.ic_lock), contentDescription = null, tint = MaterialTheme.tones.success.ink, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.home_privacy_badge), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            stringResource(R.string.home_headline),
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** A search box with a clear button. Used on Home and in Files. */
@Composable
fun SearchField(query: String, hint: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(hint, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = if (query.isEmpty()) null else {
            { IconButton(onClick = { onChange("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.home_search_clear)) } }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "20 kb" typed into search, as a number. */
internal fun limitIn(query: String): Int? =
    Regex("""(\d{1,5})\s*kb""", RegexOption.IGNORE_CASE).find(query)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 5..20_000 }

/** Every word typed has to appear somewhere in [text]; a limit such as "50 KB" is handled apart. */
internal fun matches(query: String, text: String): Boolean {
    val words = query.lowercase().replace(Regex("""\d+\s*kb"""), " ").split(Regex("""\W+""")).filter { it.isNotBlank() }
    return words.isNotEmpty() && words.all { it in text.lowercase() }
}

private fun LazyListScope.results(query: String, onTool: (Tool) -> Unit, onForm: (ExamForm) -> Unit, onLimit: (Int) -> Unit) {
    item(key = "results") {
        val resources = LocalResources.current
        val limit = limitIn(query)
        val forms = ExamForm.entries.filter { matches(query, "${it.id} ${resources.getString(it.title)} ${resources.getString(it.covers)} exam form") }
        val tools = Tool.entries.filter { matches(query, "${resources.getString(it.title)} ${resources.getString(it.description)} ${it.searchWords}") }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
            if (limit != null) {
                ArtRow(R.drawable.art_filesize, stringResource(R.string.home_search_limit, limit), stringResource(R.string.home_search_limit_body), { onLimit(limit) })
            }
            forms.forEach { ArtRow(R.drawable.art_certificate, stringResource(it.title), stringResource(it.covers), { onForm(it) }) }
            tools.forEach { ArtRow(it.art, stringResource(it.title), stringResource(it.description), { onTool(it) }) }
            if (limit == null && forms.isEmpty() && tools.isEmpty()) {
                Text(stringResource(R.string.home_search_empty, query.trim()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CheckCard(onClick: () -> Unit) {
    PressCard(onClick, Modifier.fillMaxWidth(), border = null, container = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            Modifier.padding(start = Spacing.medium, end = Spacing.small, top = Spacing.gap, bottom = Spacing.gap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                Text(stringResource(R.string.home_check_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(stringResource(R.string.home_check_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Art(R.drawable.art_checklist, 96.dp)
        }
    }
}

/** Two or three across, one with large text. Rows line up in height. */
@Composable
internal fun <T> CardGrid(items: List<T>, columns: Int, card: @Composable (T, Modifier) -> Unit) {
    val across = if (LocalDensity.current.fontScale > 1.3f) (columns - 1).coerceAtLeast(1) else columns
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.gap)) {
        items.chunked(across).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.gap)) {
                row.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(across - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** All the exams at once, as small paper forms with their boxes in true shape. */
@Composable
private fun ExamGrid(onClick: (ExamForm) -> Unit) {
    CardGrid(ExamForm.entries, columns = 3) { form, modifier ->
        PressCard({ onClick(form) }, modifier.growsInto(formCardKey(form.id), MaterialTheme.shapes.medium)) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.small, vertical = Spacing.gap),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                Row(Modifier.height(36.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.extraSmall), verticalAlignment = Alignment.CenterVertically) {
                    form.files.take(2).forEach { FormBox(it, image = null, long = if (it.kind == FileKind.Photo) 34.dp else 38.dp) }
                }
                Text(stringResource(form.title), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ToolGrid(onClick: (Tool) -> Unit) {
    CardGrid(Tool.popular, columns = 2) { tool, modifier ->
        PressCard({ onClick(tool) }, modifier.growsInto(toolCardKey(tool), MaterialTheme.shapes.medium)) {
            Column(Modifier.fillMaxWidth().heightIn(min = 156.dp).padding(Spacing.gap), verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
                Art(tool.art, 72.dp)
                Text(stringResource(tool.title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(tool.description), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    FormKitTheme { HomeScreen(onToolClick = {}) }
}
