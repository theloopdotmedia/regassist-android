package com.theloop.regassist.feature.home.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.core.data.ApplicationScope
import com.theloop.regassist.feature.documents.data.DocumentEntity
import com.theloop.regassist.feature.documents.data.DocumentRepository
import com.theloop.regassist.feature.extraction.data.FormExtraction
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.SavedApplication
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.Form20
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class HomeUiState(
    val isLoading: Boolean = true,
    /** Forms matching the search and filter, most recently edited first. */
    val forms: List<SavedApplication> = emptyList(),
    val filter: ApplicationStatus? = null,
    /** How many stored forms have each status, for the filter chips. */
    val counts: Map<ApplicationStatus, Int> = emptyMap(),
) {
    val total: Int get() = counts.values.sum()
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ApplicationRepository,
    private val documents: DocumentRepository,
    private val configs: ConfigRepository,
    private val extraction: FormExtraction,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    // Compose state rather than a flow, so the search field never lags behind typing.
    var query by mutableStateOf("")
        private set

    private val filter = MutableStateFlow<ApplicationStatus?>(null)

    val uiState: StateFlow<HomeUiState> =
        combine(repository.observeAll(), snapshotFlow { query }, filter) { forms, query, filter ->
            HomeUiState(
                isLoading = false,
                forms = forms.filter { (filter == null || it.status == filter) && it.matches(query) },
                filter = filter,
                counts = forms.groupingBy { it.status }.eachCount(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    fun onQueryChange(value: String) {
        query = value
    }

    /** Selects [status], or shows every form again when it's already selected. */
    fun onFilterChange(status: ApplicationStatus?) {
        filter.value = status.takeIf { it != filter.value }
    }

    // Deleted applications whose deletion can still be undone, with their document rows. Their
    // files stay until then. The lock keeps a quick undo from running before its delete.
    private val pendingDeletes = mutableMapOf<Long, List<DocumentEntity>>()
    private val deleteLock = Mutex()

    private var isCreating = false

    /** Stores a new, empty application and returns its id; null if one is already being created. */
    suspend fun createApplication(): Long? {
        if (isCreating) return null
        isCreating = true
        return try {
            repository.save(null, Form20(), configs.config.value.form20.steps.first())
        } finally {
            isCreating = false
        }
    }

    fun onDelete(form: SavedApplication) {
        viewModelScope.launch {
            deleteLock.withLock {
                pendingDeletes[form.id] = documents.snapshot(form.id)
                repository.delete(form.id)
            }
        }
    }

    fun onUndoDelete(form: SavedApplication) {
        viewModelScope.launch {
            deleteLock.withLock {
                val rows = pendingDeletes.remove(form.id) ?: return@withLock
                repository.restore(form)
                documents.restore(rows)
                // The values read from them went with the application, so they're read again.
                rows.forEach { extraction.extract(it.id) }
            }
        }
    }

    /** The deletion of [form] can no longer be undone, so its files go. */
    fun onUndoWindowClosed(form: SavedApplication) {
        viewModelScope.launch {
            deleteLock.withLock {
                if (pendingDeletes.remove(form.id) != null) documents.deleteFiles(form.id)
            }
        }
    }

    // Nothing can be undone once the list is gone.
    override fun onCleared() {
        val ids = pendingDeletes.keys.toList()
        pendingDeletes.clear()
        if (ids.isNotEmpty()) appScope.launch { ids.forEach { documents.deleteFiles(it) } }
    }

    private companion object {
        // Keeps the query alive across configuration changes.
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** Matches the owner's name, chassis or mobile, ignoring case and surrounding spaces. */
internal fun SavedApplication.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return listOf(form.owner.fullName, form.vehicle.chassisNumber, form.owner.mobile)
        .any { it.contains(q, ignoreCase = true) }
}

/** The last six characters of a chassis number, uppercased, or null when there's none. */
internal fun chassisTail(chassisNumber: String): String? =
    chassisNumber.trim().uppercase().takeLast(CHASSIS_VISIBLE).ifEmpty { null }

private const val CHASSIS_VISIBLE = 6
