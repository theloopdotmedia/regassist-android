package com.theloop.regassist.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.core.config.RefreshResult
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.settings.data.DealerProfileRepository
import com.theloop.regassist.feature.settings.domain.DealerField
import com.theloop.regassist.feature.settings.domain.DealerProfile
import com.theloop.regassist.feature.settings.domain.errors
import com.theloop.regassist.feature.settings.domain.trimmed
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val profile: DealerProfile = DealerProfile(),
    /** Shown once Save is tapped; each clears when its field is edited. */
    val errors: Map<DealerField, FieldError> = emptyMap(),
    val isLoading: Boolean = true,
    /** Set once the profile is saved, so the screen can close. */
    val isClosed: Boolean = false,
    /** The form and document rules in use. */
    val configVersion: String = "",
    val configPublishedAt: LocalDate? = null,
    /** When the server last answered a check, in epoch millis. */
    val configCheckedAt: Long? = null,
    val isCheckingForUpdates: Boolean = false,
    /** What the last tap on "Check for updates" found; null until then. */
    val updateResult: RefreshResult? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: DealerProfileRepository,
    private val configs: ConfigRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = repository.observe().first()
            _uiState.update { it.copy(profile = profile, isLoading = false) }
        }
        viewModelScope.launch {
            combine(configs.config, configs.lastCheckedAt, ::Pair).collect { (config, checkedAt) ->
                _uiState.update {
                    it.copy(configVersion = config.version, configPublishedAt = config.publishedAt, configCheckedAt = checkedAt)
                }
            }
        }
    }

    fun onCheckForUpdates() {
        if (_uiState.value.isCheckingForUpdates) return
        _uiState.update { it.copy(isCheckingForUpdates = true, updateResult = null) }
        viewModelScope.launch {
            val result = configs.refresh()
            _uiState.update { it.copy(isCheckingForUpdates = false, updateResult = result) }
        }
    }

    fun onChange(field: DealerField, value: String) {
        _uiState.update { state ->
            val profile = state.profile
            val changed = when (val part = field.addressPart) {
                null -> profile.copy(name = value)
                else -> profile.copy(address = profile.address.with(part, value))
            }
            state.copy(profile = changed, errors = state.errors - field)
        }
    }

    /** Saves a complete profile and closes; otherwise shows what's missing. */
    fun onSave() {
        val profile = _uiState.value.profile.trimmed()
        val errors = profile.errors()
        if (errors.isNotEmpty()) {
            _uiState.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            repository.save(profile)
            _uiState.update { it.copy(profile = profile, isClosed = true) }
        }
    }
}
