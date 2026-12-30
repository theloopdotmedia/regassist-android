package com.theloop.regassist.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theloop.regassist.BuildConfig
import com.theloop.regassist.R
import com.theloop.regassist.core.config.RefreshResult
import com.theloop.regassist.core.ui.AppLogo
import com.theloop.regassist.core.ui.AppTextField
import com.theloop.regassist.core.ui.CloseTopBar
import com.theloop.regassist.core.ui.LabeledValue
import com.theloop.regassist.core.ui.PreviewSurface
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.ThemePreviews
import com.theloop.regassist.core.ui.toDisplayString
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.domain.Address
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.ui.label
import com.theloop.regassist.feature.settings.domain.DealerField
import com.theloop.regassist.feature.settings.domain.DealerProfile
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The dealership printed as item 10 on every Form 20, entered once here, and the form rules in use. */
@Composable
fun SettingsScreen(onClose: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isClosed) {
        if (state.isClosed) onClose()
    }
    if (state.isLoading) return
    SettingsContent(state, onClose, viewModel::onChange, viewModel::onSave, viewModel::onCheckForUpdates)
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onClose: () -> Unit,
    onChange: (DealerField, String) -> Unit,
    onSave: () -> Unit,
    onCheckForUpdates: () -> Unit,
) {
    Scaffold(
        topBar = {
            CloseTopBar(closeDescription = stringResource(R.string.cd_close_settings), onClose = onClose) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
        },
        bottomBar = {
            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(Spacing.md),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.settings_dealer_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionCard(title = stringResource(R.string.section_dealer)) {
                DealerField.entries.forEach { field -> DealerTextField(field, state, onChange) }
            }
            FormRulesSection(state, onCheckForUpdates)
            SectionCard(title = stringResource(R.string.section_about), modifier = Modifier.padding(bottom = Spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    AppLogo(size = 48.dp)
                    Column {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Which version of the form and document rules is in use, with a way to fetch a newer one. */
@Composable
private fun FormRulesSection(state: SettingsUiState, onCheckForUpdates: () -> Unit) {
    SectionCard(title = stringResource(R.string.section_form_rules)) {
        LabeledValue(label = stringResource(R.string.label_rules_version), value = state.configVersion)
        state.configPublishedAt?.let {
            LabeledValue(label = stringResource(R.string.label_rules_published), value = it.toDisplayString())
        }
        LabeledValue(
            label = stringResource(R.string.label_rules_checked),
            value = state.configCheckedAt?.let(::checkedAtText) ?: stringResource(R.string.rules_never_checked),
        )
        state.updateResult?.let { result ->
            Text(
                text = when (result) {
                    RefreshResult.Updated -> stringResource(R.string.rules_updated, state.configVersion)
                    RefreshResult.UpToDate -> stringResource(R.string.rules_up_to_date)
                    RefreshResult.Failed -> stringResource(R.string.rules_check_failed)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (result == RefreshResult.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                // Read out when it appears, since it answers the button.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SecondaryButton(
            text = stringResource(R.string.action_check_for_updates),
            onClick = onCheckForUpdates,
            modifier = Modifier.fillMaxWidth(),
            loading = state.isCheckingForUpdates,
        )
    }
}

private fun checkedAtText(epochMillis: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

@Composable
private fun DealerTextField(field: DealerField, state: SettingsUiState, onChange: (DealerField, String) -> Unit) {
    val part = field.addressPart
    AppTextField(
        value = part?.let { state.profile.address[it] } ?: state.profile.name,
        onValueChange = { onChange(field, it) },
        label = stringResource(part?.label ?: R.string.label_dealer_name),
        helperText = if (part == AddressPart.Line2) stringResource(R.string.helper_optional) else null,
        error = state.errors[field]?.let { stringResource(it.message(field)) },
        keyboardOptions = if (part == AddressPart.PinCode) {
            KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
        } else {
            KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
        },
    )
}

// Only "required" and a malformed PIN code can happen here.
private fun FieldError.message(field: DealerField): Int =
    if (this == FieldError.InvalidFormat && field == DealerField.PinCode) R.string.error_pin_code else R.string.error_required

@ThemePreviews
@Composable
private fun SettingsPreview() {
    PreviewSurface {
        SettingsContent(
            state = SettingsUiState(
                profile = DealerProfile(name = "Sai Motors", address = Address(line1 = "12 MG Road", city = "Pune")),
                errors = mapOf(DealerField.PinCode to FieldError.Required),
                isLoading = false,
                configVersion = "2027.01.1",
                configPublishedAt = LocalDate.of(2027, 1, 5),
                updateResult = RefreshResult.UpToDate,
            ),
            onClose = {},
            onChange = { _, _ -> },
            onSave = {},
            onCheckForUpdates = {},
        )
    }
}
