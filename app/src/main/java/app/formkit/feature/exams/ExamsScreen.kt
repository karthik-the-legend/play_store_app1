package app.formkit.feature.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.formkit.R
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.ExamNotice
import app.formkit.core.ui.components.ArtRow
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.FormBox
import app.formkit.core.ui.components.PressCard
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.growsInto
import app.formkit.core.ui.theme.tones
import app.formkit.feature.home.SCREEN_WIDTH
import app.formkit.feature.home.SearchField
import app.formkit.feature.home.formCardKey

/** Every exam FormKit has read the notice of, and what's already saved for each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(
    saved: Set<String>,
    onFormClick: (ExamForm) -> Unit,
    onCheckClick: () -> Unit,
    onOtherClick: () -> Unit,
    onNoticeClick: (ExamNotice) -> Unit = { onFormClick(it.form) },
) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = if (query.isBlank()) null else ExamNotice.all.filter { it.matches(query) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.exams_title), onBack = null) }) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = SCREEN_WIDTH).fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.gap),
            ) {
                item(key = "intro") {
                    Text(stringResource(R.string.exams_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item(key = "search") { SearchField(query, stringResource(R.string.exams_search)) { query = it } }
                if (found != null) {
                    if (found.isEmpty()) item(key = "none") { Text(stringResource(R.string.exams_none), style = MaterialTheme.typography.bodyLarge) }
                    items(found, key = { it.id }) { notice ->
                        ArtRow(R.drawable.art_certificate, notice.name, notice.number ?: notice.title, { onNoticeClick(notice) })
                    }
                } else items(ExamForm.entries, key = { it.id }) { form ->
                    ExamRow(form, form.needed.count { it in saved }, { onFormClick(form) }, Modifier.growsInto(formCardKey(form.id), MaterialTheme.shapes.medium))
                }
                item(key = "check") { ArtRow(R.drawable.art_checklist, stringResource(R.string.home_check_title), stringResource(R.string.home_check_body), onCheckClick) }
                item(key = "other") { ArtRow(R.drawable.art_filesize, stringResource(R.string.exams_other_title), stringResource(R.string.exams_other_body), onOtherClick) }
            }
        }
    }
}

@Composable
private fun ExamRow(form: ExamForm, saved: Int, onClick: () -> Unit, modifier: Modifier) {
    PressCard(onClick, modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(Spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) { FormBox(form.files.first(), image = null, long = 52.dp) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(form.title), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(form.covers), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (saved > 0) {
                        stringResource(R.string.form_progress, saved, form.needed.size)
                    } else {
                        pluralStringResource(R.plurals.form_files_to_upload, form.needed.size, form.needed.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.tones.exam.ink,
                    modifier = Modifier.padding(top = Spacing.extraSmall),
                )
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
