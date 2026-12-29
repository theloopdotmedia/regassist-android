package com.theloop.regassist.feature.home.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.feature.form.data.FormRepository
import com.theloop.regassist.feature.form.data.SavedForm
import com.theloop.regassist.feature.form.domain.FormStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    /** Forms matching the search and filter, most recently edited first. */
    val forms: List<SavedForm> = emptyList(),
    val filter: FormStatus? = null,
    /** How many stored forms have each status, for the filter chips. */
    val counts: Map<FormStatus, Int> = emptyMap(),
) {
    val total: Int get() = counts.values.sum()
}

@HiltViewModel
class HomeViewModel @Inject constructor(private val repository: FormRepository) : ViewModel() {

    // Compose state rather than a flow, so the search field never lags behind typing.
    var query by mutableStateOf("")
        private set

    private val filter = MutableStateFlow<FormStatus?>(null)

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
    fun onFilterChange(status: FormStatus?) {
        filter.value = status.takeIf { it != filter.value }
    }

    fun onDelete(form: SavedForm) {
        viewModelScope.launch { repository.delete(form.id) }
    }

    fun onUndoDelete(form: SavedForm) {
        viewModelScope.launch { repository.restore(form) }
    }

    private companion object {
        // Keeps the query alive across configuration changes.
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** Matches the owner's name, chassis or mobile, ignoring case and surrounding spaces. */
internal fun SavedForm.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return listOf(form.owner.name, form.vehicle.chassisNumber, form.owner.mobile)
        .any { it.contains(q, ignoreCase = true) }
}

/** The last six characters of a chassis number, uppercased, or null when there's none. */
internal fun chassisTail(chassisNumber: String): String? =
    chassisNumber.trim().uppercase().takeLast(CHASSIS_VISIBLE).ifEmpty { null }

private const val CHASSIS_VISIBLE = 6
