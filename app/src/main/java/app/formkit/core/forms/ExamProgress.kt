package app.formkit.core.forms

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** What the user ticked off by eye, for one file. A new file starts again with nothing ticked. */
data class Looked(val uri: String, val ticks: Set<Look>)

/** How far someone has got with an exam, beyond the files themselves. Stays on the phone. */
@Singleton
class ExamProgress @Inject constructor(private val dataStore: DataStore<Preferences>) {

    private val preferences = dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }

    /** The ticks of [documents], by id. */
    fun looked(documents: Collection<String>): Flow<Map<String, Looked>> = preferences.map { prefs ->
        documents.mapNotNull { id ->
            val saved = prefs[lookedKey(id)] ?: return@mapNotNull null
            val uri = saved.firstOrNull { it.startsWith(URI) } ?: return@mapNotNull null
            id to Looked(uri.removePrefix(URI), Look.entries.filter { it.site in saved }.toSet())
        }.toMap()
    }.distinctUntilChanged()

    suspend fun look(document: String, uri: String, look: Look, seen: Boolean) {
        dataStore.edit { prefs ->
            val key = lookedKey(document)
            val before = prefs[key].orEmpty().takeIf { URI + uri in it } ?: setOf(URI + uri)
            prefs[key] = if (seen) before + look.site else before - look.site
        }
    }

    /** The notice chosen for [form], or its first. */
    fun notice(form: ExamForm): Flow<ExamNotice> = preferences.map { prefs ->
        ExamNotice.byId(prefs[noticeKey(form)])?.takeIf { it.form == form } ?: ExamNotice.of(form).first()
    }.distinctUntilChanged()

    suspend fun choose(notice: ExamNotice) {
        dataStore.edit { it[noticeKey(notice.form)] = notice.id }
    }

    private fun lookedKey(document: String) = stringSetPreferencesKey("looked_$document")
    private fun noticeKey(form: ExamForm) = stringPreferencesKey("notice_${form.id}")

    private companion object {
        /** Marks the entry that says which file the ticks are about. */
        const val URI = "uri "
    }
}
