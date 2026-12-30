package app.formkit.feature.forms

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.formkit.core.di.IoDispatcher
import app.formkit.core.export.ImageExports
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.saveName
import app.formkit.core.forms.ExamNotice
import app.formkit.core.forms.ExamProgress
import app.formkit.core.forms.FileChecker
import app.formkit.core.forms.FileFacts
import app.formkit.core.forms.Look
import app.formkit.core.forms.PickedCheck
import app.formkit.core.history.ExportHistoryRepository
import app.formkit.core.history.ExportRecord
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.pdf.PdfDocuments
import app.formkit.core.storage.FileExporter
import app.formkit.core.storage.SourceImporter
import app.formkit.core.storage.Workspaces
import app.formkit.core.ui.components.checkOf
import app.formkit.core.ui.components.looksOf
import app.formkit.navigation.FormRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Where one document has got to: the file that would be uploaded, what was measured in it, and what was ticked off by eye. */
data class DocumentState(
    val id: String,
    /** The file: one the user picked here, or the newest one FormKit saved for this document. */
    val uri: String? = null,
    val check: PickedCheck? = null,
    /** True for a file FormKit saved, false for one that's only been picked. */
    val saved: Boolean = false,
    val ticks: Set<Look> = emptySet(),
) {
    val facts: FileFacts? get() = (check as? PickedCheck.Read)?.facts

    /** Every measured rule is met. It says nothing about what the picture shows. */
    val ready: Boolean get() = facts?.let { checkOf(id, it)?.passes } == true

    /** Everything the notice insists on has been looked at by the user. */
    val reviewed: Boolean get() = looksOf(id).all { (look, must) -> !must || look in ticks }
}

/** One-off news for the screen. */
sealed interface FormEvent {
    data class Zipped(val files: Int) : FormEvent
    data object ZipFailed : FormEvent
    data object KeepFailed : FormEvent
}

@HiltViewModel
class FormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    history: ExportHistoryRepository,
    private val exporter: FileExporter,
    private val exports: ImageExports,
    private val checker: FileChecker,
    private val importer: SourceImporter,
    private val workspaces: Workspaces,
    private val pdfs: PdfDocuments,
    private val progress: ExamProgress,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    val form: ExamForm = ExamForm.byId(savedStateHandle[FormRoute.FORM_ID]) ?: ExamForm.entries.first()

    val notice: StateFlow<ExamNotice> = progress.notice(form).stateIn(viewModelScope, SharingStarted.Eagerly, ExamNotice.of(form).first())

    /** A file picked on this screen. It's read where it is; FormKit keeps no copy. */
    private data class Picked(val uri: String, val check: PickedCheck, val atMillis: Long)

    private val picked = MutableStateFlow<Map<String, Picked>>(emptyMap())

    /** Certificates the user added beyond the ones every candidate needs. */
    private val added = MutableStateFlow(0)

    /** What was measured in each saved file, by its address, so none is read twice. */
    private val measured = MutableStateFlow<Map<String, PickedCheck>>(emptyMap())

    private val _event = MutableStateFlow<FormEvent?>(null)
    val event: StateFlow<FormEvent?> = _event.asStateFlow()

    /** The newest saved file for each document, leaving out any deleted since. */
    private val saved: StateFlow<Map<String, ExportRecord>> = history.records
        .map { records ->
            records.filter { it.formFile != null && ExamForm.ofFile(it.formFile) == form }
                .distinctBy { it.formFile }
                .filter { exporter.exists(Uri.parse(it.uri)) }
                .associateBy { it.formFile.orEmpty() }
        }
        .flowOn(ioDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Extra certificates share their form's first certificate rule. */
    private val extraOf = form.documents.firstOrNull()

    private val ids = combine(saved, added) { saved, added ->
        val extras = saved.keys.mapNotNull { it.substringAfter('#', "").toIntOrNull() }.maxOrNull()?.minus(FIRST_EXTRA - 1) ?: 0
        form.files.map { it.id } + form.documents.map { it.id } +
            List(maxOf(extras, added)) { extraOf?.extra(FIRST_EXTRA + it)?.id }.filterNotNull()
    }

    /** Every document of the exam, in order. */
    val documents: StateFlow<List<DocumentState>> = combine(
        ids, saved, picked, measured, progress.looked(form.files.map { it.id } + form.documents.map { it.id } + (FIRST_EXTRA..MAX_EXTRA).mapNotNull { extraOf?.extra(it)?.id }),
    ) { ids, saved, picked, measured, looked ->
        ids.map { id ->
            val record = saved[id]
            // Whichever is newer is the one being worked on, so a file fixed and saved replaces the one it was made from.
            val pick = picked[id]?.takeIf { record == null || it.atMillis > record.createdAtMillis }
            val uri = pick?.uri ?: record?.uri
            DocumentState(
                id = id, uri = uri,
                check = pick?.check ?: record?.let { measured[it.uri] ?: PickedCheck.Reading },
                saved = pick == null && record != null,
                ticks = looked[id]?.takeIf { it.uri == uri }?.ticks.orEmpty(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, (form.files.map { it.id } + form.documents.map { it.id }).map { DocumentState(it) })

    init {
        // Found by search: that notice is the one to show, now and next time.
        ExamNotice.byId(savedStateHandle[FormRoute.NOTICE_ID])?.let(::choose)
        // A saved file is measured again rather than trusted: it may have been changed since.
        viewModelScope.launch {
            saved.collect { records ->
                for (record in records.values) {
                    if (record.uri in measured.value) continue
                    val found = checker.check(Uri.parse(record.uri))
                    measured.update { it + (record.uri to found) }
                }
            }
        }
    }

    fun choose(notice: ExamNotice) {
        viewModelScope.launch { progress.choose(notice) }
    }

    fun addDocument() = added.update { before ->
        val shown = documents.value.count { '#' in it.id }
        (maxOf(before, shown) + 1).coerceAtMost(MAX_EXTRA - FIRST_EXTRA + 1)
    }

    /** Measures a picked file against the rules of document [id]. */
    fun check(id: String, uri: Uri) {
        val mine = Picked(uri.toString(), PickedCheck.Reading, System.currentTimeMillis())
        picked.update { it + (id to mine) }
        viewModelScope.launch {
            val found = checker.check(uri)
            // A newer pick may have replaced this one while it was being read.
            picked.update { all -> if (all[id] === mine) all + (id to mine.copy(check = found)) else all }
        }
    }

    fun look(document: DocumentState, look: Look, seen: Boolean) {
        val uri = document.uri ?: return
        viewModelScope.launch { progress.look(document.id, uri, look, seen) }
    }

    /** Saves a copy of a picked file that passes, or of a PDF once its pages are on A4. The new copy is then measured like any other. */
    fun keep(id: String) {
        val document = documents.value.firstOrNull { it.id == id } ?: return
        val source = document.uri ?: return
        val facts = document.facts ?: return
        viewModelScope.launch {
            val workspace = workspaces.create("keep")
            try {
                var file = importer.import(Uri.parse(source), workspace).file
                val size = facts.size
                if (size != null) {
                    exports.save(file, ExamForm.fileById(id).saveName(OutputFormat.Jpeg) ?: "$id.jpg".replace('/', '-'), OutputFormat.Jpeg, ExamForm.fileById(id)?.maxKb?.times(BYTES), size, formFile = id)
                } else {
                    val rules = ExamForm.documentsById(id) ?: return@launch
                    if (rules.a4 && facts.a4 == false) {
                        val sheets = File(workspace, "a4.pdf")
                        pdfs.putOnA4(file, sheets)
                        file = sheets
                    }
                    // No limit here: a PDF that's still too big is saved, measured, and then offered to Compress PDF.
                    exports.saveDocument(file, "${rules.fileName}.pdf", PDF, size = null, formFile = id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _event.value = FormEvent.KeepFailed
            } finally {
                withContext(NonCancellable) { workspaces.delete(workspace.path) }
            }
        }
    }

    /** Every file that passed its technical checks, under the name its form expects. */
    private fun forZip(): List<Pair<String, Uri>> = documents.value.filter { it.ready }.mapNotNull { document ->
        val uri = document.uri ?: return@mapNotNull null
        val picture = ExamForm.fileById(document.id)
        val name = if (picture != null) "${picture.named ?: document.id.substringAfter('/')}.jpg" else "${ExamForm.documentsById(document.id)?.fileName}.pdf"
        name to Uri.parse(uri)
    }

    fun zip(target: Uri) {
        val files = forZip()
        viewModelScope.launch {
            _event.value = try {
                exporter.zip(target, files)
                FormEvent.Zipped(files.size)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                FormEvent.ZipFailed
            }
        }
    }

    fun eventShown() {
        _event.value = null
    }

    private companion object {
        /** The certificate every candidate gives is number one. */
        const val FIRST_EXTRA = 2
        const val MAX_EXTRA = 9
        const val BYTES = 1000L
        const val PDF = "application/pdf"
    }
}
