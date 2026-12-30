package app.formkit.feature.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.formkit.R
import app.formkit.core.ui.components.ArtRow
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.components.SectionTitle
import app.formkit.core.ui.theme.Spacing
import app.formkit.core.ui.theme.growsInto
import app.formkit.feature.home.SCREEN_WIDTH
import app.formkit.feature.home.Tool
import app.formkit.feature.home.toolCardKey

/** Every tool, by the kind of file it's for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(onToolClick: (Tool) -> Unit) {
    val groups = listOf(
        Tool.Category.Photo to R.string.home_section_photos,
        Tool.Category.Signature to R.string.home_section_signature,
        Tool.Category.Pdf to R.string.home_section_pdf,
    )
    Scaffold(topBar = { BackTopBar(stringResource(R.string.tools_title), onBack = null) }) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = SCREEN_WIDTH).fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.large),
                verticalArrangement = Arrangement.spacedBy(Spacing.gap),
            ) {
                groups.forEach { (category, title) ->
                    item(key = category) { SectionTitle(stringResource(title)) }
                    items(Tool.entries.filter { it.category == category }, key = { it }) { tool ->
                        ArtRow(
                            tool.art, stringResource(tool.title), stringResource(tool.description), { onToolClick(tool) },
                            Modifier.growsInto(toolCardKey(tool), MaterialTheme.shapes.medium),
                        )
                    }
                }
            }
        }
    }
}
