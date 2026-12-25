package app.formkit.feature.forms

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.formkit.core.di.IoDispatcher
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FormFile
import app.formkit.core.history.ExportHistoryRepository
import app.formkit.core.history.ExportRecord
import app.formkit.core.imaging.PixelSize
import app.formkit.core.imaging.SourceImageDecoder
import app.formkit.core.storage.FileExporter
import app.formkit.core.storage.SourceImporter
import app.formkit.core.storage.Workspaces
import app.formkit.navigation.FormRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** What was found in a file the user asked to have checked. */
sealed interface PickedCheck {
    data object Reading : PickedCheck
    data object Unreadable : PickedCheck
    data class Read(val sizeBytes: Long, val size: PixelSize, val isJpeg: Boolean) : PickedCheck
}

@HiltViewModel
class FormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    history: ExportHistoryRepository,
    private val exporter: FileExporter,
    private val importer: SourceImporter,
    private val decoder: SourceImageDecoder,
    private val workspaces: Workspaces,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    val form: ExamForm = ExamForm.byId(savedStateHandle[FormRoute.FORM_ID]) ?: ExamForm.entries.first()

    /** The newest saved file for each part of the form, leaving out any deleted since. */
    val ready: StateFlow<Map<String, ExportRecord>> = history.records
        .map { records ->
            form.files.mapNotNull { file ->
                records.firstOrNull { it.formFile == file.id && exporter.exists(Uri.parse(it.uri)) }?.let { file.id to it }
            }.toMap()
        }
        .flowOn(ioDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _checks = MutableStateFlow<Map<String, PickedCheck>>(emptyMap())
    val checks: StateFlow<Map<String, PickedCheck>> = _checks.asStateFlow()

    fun check(file: FormFile, uri: Uri) {
        _checks.update { it + (file.id to PickedCheck.Reading) }
        viewModelScope.launch {
            val workspace = workspaces.create(WORKSPACE_PREFIX)
            val found = try {
                withContext(ioDispatcher) {
                    val imported = importer.import(uri, workspace)
                    // The type comes from the file's bytes: renaming a PNG to .jpg doesn't fool a form either.
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(imported.file.path, bounds)
                    PickedCheck.Read(imported.sizeBytes, decoder.readSize(imported.file), bounds.outMimeType == "image/jpeg")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                PickedCheck.Unreadable
            } finally {
                withContext(NonCancellable) { workspaces.delete(workspace.path) }
            }
            _checks.update { it + (file.id to found) }
        }
    }

    private companion object {
        const val WORKSPACE_PREFIX = "check"
    }
}
