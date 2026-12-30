package app.formkit.feature.check

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FileChecker
import app.formkit.core.forms.PickedCheck
import app.formkit.navigation.CheckRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [document] is a form's picture or its certificates, by id. */
data class CheckState(val form: ExamForm? = null, val document: String? = null, val check: PickedCheck? = null)

/** The ids of everything [form] wants that can be checked as a file. */
fun documentsOf(form: ExamForm): List<String> = form.files.map { it.id } + form.documents.map { it.id }

@HiltViewModel
class CheckViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val checker: FileChecker,
) : ViewModel() {

    private val _state = MutableStateFlow(
        saved.get<String>(CheckRoute.DOCUMENT).let { id -> CheckState(id?.let(ExamForm::ofFile), id) },
    )
    val state: StateFlow<CheckState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        read()
    }

    fun chooseForm(form: ExamForm) = choose(form, documentsOf(form).first())

    fun chooseDocument(id: String) = choose(_state.value.form, id)

    private fun choose(form: ExamForm?, id: String) {
        saved[CheckRoute.DOCUMENT] = id
        // The same facts are simply held against the new rule.
        _state.update { it.copy(form = form, document = id) }
    }

    fun pick(uri: Uri) {
        saved[CheckRoute.SOURCE] = uri.toString()
        read()
    }

    private fun read() {
        val source = saved.get<String>(CheckRoute.SOURCE) ?: return
        job?.cancel()
        _state.update { it.copy(check = PickedCheck.Reading) }
        job = viewModelScope.launch {
            val found = checker.check(Uri.parse(source))
            _state.update { it.copy(check = found) }
        }
    }
}
