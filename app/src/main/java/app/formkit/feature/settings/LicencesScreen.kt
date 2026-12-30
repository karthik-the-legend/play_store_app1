package app.formkit.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.formkit.R
import app.formkit.core.ui.components.BackTopBar
import app.formkit.core.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The notices in assets/licenses, as they are. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicencesScreen(onBack: () -> Unit) {
    val assets = LocalContext.current.assets
    // A paragraph per item, so a long licence never has to be measured at once.
    val paragraphs by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) {
            assets.list(FOLDER).orEmpty().sortedBy { it != "NOTICES.txt" }.flatMap { name ->
                assets.open("$FOLDER/$name").bufferedReader().use { it.readText() }.removePrefix("\uFEFF").replace("\r", "").split(Regex("\n\\s*\n"))
            }
        }
    }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings_licences), onBack) }) { innerPadding ->
        LazyColumn(Modifier.padding(innerPadding).fillMaxSize(), contentPadding = PaddingValues(horizontal = Spacing.medium, vertical = Spacing.small)) {
            items(paragraphs) { Text(it.trim('\n'), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = Spacing.medium)) }
        }
    }
}

private const val FOLDER = "licenses"
