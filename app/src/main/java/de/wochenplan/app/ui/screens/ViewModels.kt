package de.wochenplan.app.ui.screens

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.wochenplan.app.AppContainer
import de.wochenplan.app.WochenplanApp
import de.wochenplan.app.data.db.ChipEntity
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.db.WeekTaskEntity
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.data.model.Progress
import de.wochenplan.app.data.model.TemplateSlot
import de.wochenplan.app.data.model.WeekTemplate
import de.wochenplan.app.data.model.progress
import de.wochenplan.app.data.repository.PlannerRepository
import de.wochenplan.app.ui.components.ApplyRequest
import de.wochenplan.app.util.weekStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.time.LocalDate

private fun CreationExtras.container(): AppContainer = (get(APPLICATION_KEY) as WochenplanApp).container

private fun <T> Flow<T>.asState(viewModel: ViewModel): StateFlow<T?> =
    stateIn(viewModel.viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

data class DayUi(val date: LocalDate, val chips: List<DayChip>, val note: String?)

data class WeekUiState(
    val weekStart: LocalDate,
    val today: LocalDate,
    val days: List<DayUi>,
    val tasks: List<WeekTaskEntity>,
    val library: List<ChipEntity>,
    val templates: List<WeekTemplate>,
    val settings: AppSettings,
) {
    val isCurrentWeek: Boolean get() = weekStart == today.weekStart
    val progress: Progress get() = days.flatMap { it.chips }.progress()
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeekViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository

    /** null follows the current week, also across midnight. */
    private val selectedWeek = MutableStateFlow<LocalDate?>(null)

    private data class WeekContent(val weekStart: LocalDate, val days: List<DayUi>, val tasks: List<WeekTaskEntity>)

    private val content = combine(selectedWeek, container.today) { selected, today -> selected ?: today.weekStart }
        .distinctUntilChanged()
        .flatMapLatest { start ->
            combine(
                repository.observeWeekChips(start),
                repository.observeWeekNotes(start),
                repository.observeWeekTasks(start),
            ) { chips, notes, tasks ->
                val chipsByDate = chips.groupBy { it.date }
                val notesByDate = notes.associate { it.date to it.text }
                val days = (0L..6L).map { start.plusDays(it) }
                    .map { DayUi(it, chipsByDate[it].orEmpty(), notesByDate[it]) }
                WeekContent(start, days, tasks)
            }
        }

    val state: StateFlow<WeekUiState?> = combine(
        content, container.today, repository.library, repository.templates, repository.settings,
    ) { week, today, library, templates, settings ->
        WeekUiState(week.weekStart, today, week.days, week.tasks, library, templates, settings)
    }.asState(this)

    private val shownWeek: LocalDate get() = selectedWeek.value ?: container.today.value.weekStart

    fun shiftWeek(delta: Long) {
        val target = shownWeek.plusWeeks(delta)
        selectedWeek.value = target.takeIf { it != container.today.value.weekStart }
    }

    fun goToCurrentWeek() { selectedWeek.value = null }

    private fun write(block: suspend PlannerRepository.() -> Unit) { container.launch { repository.block() } }

    fun cycle(dayChipId: Long) = write { cycleStatus(dayChipId) }
    fun toggleChip(date: LocalDate, chipId: Long) = write { toggleChip(date, chipId) }
    fun createChip(date: LocalDate, label: String, color: String, counts: Boolean) =
        write { createChipOnDay(date, label, color, counts) }
    fun editChip(chipId: Long, label: String, color: String, counts: Boolean) =
        write { saveChip(chipId, label, color, counts) }
    fun moveChip(dayChipId: Long, delta: Int) = write { moveDayChip(dayChipId, delta) }
    fun removeChip(dayChipId: Long) = write { removeDayChip(dayChipId) }
    fun saveNote(date: LocalDate, text: String) = write { saveNote(date, text) }
    fun addTask(title: String) { val week = shownWeek; write { addTask(week, title) } }
    fun toggleTask(id: Long) = write { toggleTask(id) }
    fun deleteTask(id: Long) = write { deleteTask(id) }
    fun resetStatus() { val week = shownWeek; write { resetWeekStatus(week) } }
    fun clearWeek() { val week = shownWeek; write { clearWeek(week) } }
    fun saveAsTemplate(name: String) { val week = shownWeek; write { saveWeekAsTemplate(name, week) } }
    fun applyTemplate(request: ApplyRequest) {
        // Show the result, also when the following week was the target.
        selectedWeek.value = request.weekStart.takeIf { it != container.today.value.weekStart }
        write { applyTemplate(request.templateId, request.weekStart, request.replace, request.carryOver) }
    }

    companion object {
        val Factory = viewModelFactory { initializer { WeekViewModel(container()) } }
    }
}

data class TimetableUiState(val blocks: List<TimetableBlockEntity>, val settings: AppSettings)

class TimetableViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    val state = combine(repository.blocks, repository.settings, ::TimetableUiState).asState(this)

    fun save(block: TimetableBlockEntity) { container.launch { repository.saveBlock(block) } }
    fun delete(id: Long) { container.launch { repository.deleteBlock(id) } }
    fun setVacation(on: Boolean) { container.launch { repository.updateSettings { it.copy(vacationMode = on) } } }

    companion object {
        val Factory = viewModelFactory { initializer { TimetableViewModel(container()) } }
    }
}

data class TemplatesUiState(val library: List<ChipEntity>, val templates: List<WeekTemplate>, val currentWeek: LocalDate)

class TemplatesViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    val state = combine(repository.library, repository.templates, container.today) { library, templates, today ->
        TemplatesUiState(library, templates, today.weekStart)
    }.asState(this)

    fun saveChip(id: Long?, label: String, color: String, counts: Boolean, onSaved: (Long) -> Unit = {}) {
        container.launch {
            val saved = repository.saveChip(id, label, color, counts)
            withContext(Dispatchers.Main) { onSaved(saved) }
        }
    }
    fun deleteChip(id: Long) { container.launch { repository.deleteChip(id) } }
    fun saveTemplate(id: Long?, name: String, slots: List<TemplateSlot>) {
        container.launch { repository.saveTemplate(id, name, slots) }
    }
    fun saveCurrentWeek(name: String) {
        val week = container.today.value.weekStart
        container.launch { repository.saveWeekAsTemplate(name, week) }
    }
    fun deleteTemplate(id: Long) { container.launch { repository.deleteTemplate(id) } }
    fun apply(request: ApplyRequest) {
        container.launch { repository.applyTemplate(request.templateId, request.weekStart, request.replace, request.carryOver) }
    }

    companion object {
        val Factory = viewModelFactory { initializer { TemplatesViewModel(container()) } }
    }
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repository = container.repository
    val settings = repository.settings.asState(this)

    /** One-shot result text for a toast. */
    val message = MutableStateFlow<String?>(null)

    fun update(transform: (AppSettings) -> AppSettings) { container.launch { repository.updateSettings(transform) } }

    fun export(resolver: ContentResolver, uri: Uri) = report("Backup gespeichert", "Export fehlgeschlagen") {
        val text = repository.exportBackup()
        val stream = resolver.openOutputStream(uri, "wt") ?: error("Datei nicht beschreibbar")
        stream.bufferedWriter().use { it.write(text) }
    }

    fun import(resolver: ContentResolver, uri: Uri) =
        report("Backup wiederhergestellt", "Kein gültiges Wochenplan-Backup. Deine Daten sind unverändert.") {
            val stream = resolver.openInputStream(uri) ?: error("Datei nicht lesbar")
            repository.importBackup(stream.bufferedReader().use { it.readText() })
        }

    private fun report(success: String, failure: String, block: suspend () -> Unit) {
        container.launch {
            message.value = try {
                withContext(Dispatchers.IO) { block() }
                success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Backup", failure, e)
                failure
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { SettingsViewModel(container()) } }
    }
}
