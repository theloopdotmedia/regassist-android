package com.theloop.regassist.feature.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppCard
import com.theloop.regassist.core.ui.AppLogo
import com.theloop.regassist.core.ui.AppSearchField
import com.theloop.regassist.core.ui.EmptyState
import com.theloop.regassist.core.ui.PreviewSurface
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.StatusChip
import com.theloop.regassist.core.ui.ThemePreviews
import com.theloop.regassist.core.ui.timestampLabel
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.data.SavedApplication
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.VehicleDetails
import com.theloop.regassist.feature.form.ui.label
import com.theloop.regassist.feature.form.ui.tone
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenApplication: (SavedApplication) -> Unit,
    onApplicationCreated: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val deletedMessage = stringResource(R.string.form_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    HomeContent(
        state = state,
        query = viewModel.query,
        snackbarHostState = snackbarHostState,
        onQueryChange = viewModel::onQueryChange,
        onFilterChange = viewModel::onFilterChange,
        onOpenForm = onOpenApplication,
        onNewForm = { scope.launch { viewModel.createApplication()?.let(onApplicationCreated) } },
        onOpenSettings = onOpenSettings,
        onDelete = { form ->
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            viewModel.onDelete(form)
            scope.launch {
                // Replace any earlier undo offer; that deletion is then final.
                snackbarHostState.currentSnackbarData?.dismiss()
                var undone = false
                try {
                    undone = snackbarHostState.showSnackbar(
                        message = deletedMessage,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    ) == SnackbarResult.ActionPerformed
                } finally {
                    // Also when leaving Home cancels the snackbar: there's no undoing it then.
                    if (undone) viewModel.onUndoDelete(form) else viewModel.onUndoWindowClosed(form)
                }
            }
        },
    )
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    query: String,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (ApplicationStatus?) -> Unit,
    onOpenForm: (SavedApplication) -> Unit,
    onNewForm: () -> Unit,
    onOpenSettings: () -> Unit,
    onDelete: (SavedApplication) -> Unit,
) {
    val isFirstLaunch = !state.isLoading && state.total == 0
    Scaffold(
        // Above the keyboard, so Undo stays reachable while searching.
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.imePadding()) },
        floatingActionButton = {
            // The empty state has its own button for the first form.
            if (!state.isLoading && !isFirstLaunch) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.action_new_form)) },
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    onClick = onNewForm,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            Row(
                modifier = Modifier.padding(start = Spacing.md, end = Spacing.xs, top = Spacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppLogo(size = 36.dp, modifier = Modifier.padding(end = Spacing.sm))
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.cd_settings))
                }
            }
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                isFirstLaunch -> FirstLaunch(onNewForm)
                else -> {
                    AppSearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        placeholder = stringResource(R.string.search_hint),
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.md),
                    )
                    StatusFilters(state, onFilterChange)
                    if (state.forms.isEmpty()) {
                        EmptyState(
                            title = stringResource(R.string.no_results_title),
                            message = stringResource(R.string.no_results_message),
                            icon = painterResource(R.drawable.ic_search),
                            modifier = Modifier.padding(top = Spacing.lg),
                        )
                    } else {
                        FormList(state.forms, onOpenForm, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun FirstLaunch(onNewForm: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyState(
            title = stringResource(R.string.empty_title),
            message = stringResource(R.string.empty_message),
            icon = painterResource(R.drawable.ic_document),
            action = {
                PrimaryButton(
                    text = stringResource(R.string.action_start_first_form),
                    onClick = onNewForm,
                    modifier = Modifier.padding(top = Spacing.md),
                )
            },
        )
    }
}

@Composable
private fun StatusFilters(state: HomeUiState, onFilterChange: (ApplicationStatus?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        FilterChip(
            selected = state.filter == null,
            onClick = { onFilterChange(null) },
            label = { Text(stringResource(R.string.filter_with_count, stringResource(R.string.filter_all), state.total)) },
        )
        ApplicationStatus.entries.forEach { status ->
            FilterChip(
                selected = state.filter == status,
                onClick = { onFilterChange(status) },
                label = {
                    Text(
                        stringResource(
                            R.string.filter_with_count,
                            stringResource(status.label),
                            state.counts[status] ?: 0,
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun FormList(
    forms: List<SavedApplication>,
    onOpenForm: (SavedApplication) -> Unit,
    onDelete: (SavedApplication) -> Unit,
) {
    LazyColumn(
        // Bottom padding keeps the last card clear of the FAB.
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        items(forms, key = { it.id }) { form ->
            SwipeToDelete(onDelete = { onDelete(form) }, modifier = Modifier.animateItem()) {
                FormCard(form, onClick = { onOpenForm(form) }, onDelete = { onDelete(form) })
            }
        }
    }
}

@Composable
private fun SwipeToDelete(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.medium)
                    .padding(horizontal = Spacing.lg),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
        content = { content() },
    )
}

@Composable
private fun FormCard(saved: SavedApplication, onClick: () -> Unit, onDelete: () -> Unit) {
    val owner = saved.form.owner.fullName.trim()
    val vehicle = saved.form.vehicle
    val model = listOf(vehicle.maker, vehicle.model, vehicle.variant).filter { it.isNotBlank() }.joinToString(" ")
    val chassis = chassisTail(vehicle.chassisNumber)
    val deleteLabel = stringResource(R.string.cd_delete)
    AppCard {
        Column(
            modifier = Modifier
                .clickable(onClick = onClick)
                // Swiping isn't available to TalkBack users, so offer delete as an action too.
                .semantics {
                    customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                }
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = owner.ifEmpty { stringResource(R.string.unnamed_owner) },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (owner.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(Spacing.sm))
                StatusChip(text = stringResource(saved.status.label), tone = saved.status.tone)
            }
            Text(
                text = model.ifEmpty { stringResource(R.string.model_not_selected) },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row {
                val chassisDescription = chassis?.let { stringResource(R.string.cd_chassis_ending, it) }
                Text(
                    text = chassis?.let { stringResource(R.string.chassis_masked, it) }
                        ?: stringResource(R.string.chassis_missing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        // Read "ending in 123456" rather than the dots.
                        .semantics { chassisDescription?.let { contentDescription = it } },
                )
                Text(
                    text = timestampLabel(saved.updatedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun HomeListPreview() {
    val forms = listOf(
        previewForm(1, "Ravi Kumar", "Honda", "Activa 6G", "DLX", "MA1TA2B3C4D567890", ApplicationStatus.InReview),
        previewForm(2, "Priya Sharma", "TVS", "Jupiter", "", "", ApplicationStatus.DocumentsPending),
        previewForm(3, "Arjun Mehta", "Royal Enfield", "Classic 350", "Halcyon", "ME3U3S5C1RA123456", ApplicationStatus.Registered),
    )
    PreviewSurface {
        HomeContent(
            state = HomeUiState(
                isLoading = false,
                forms = forms,
                counts = forms.groupingBy { it.status }.eachCount(),
            ),
            query = "",
            snackbarHostState = remember { SnackbarHostState() },
            onQueryChange = {}, onFilterChange = {}, onOpenForm = {}, onNewForm = {}, onOpenSettings = {}, onDelete = {},
        )
    }
}

@ThemePreviews
@Composable
private fun HomeEmptyPreview() {
    PreviewSurface {
        HomeContent(
            state = HomeUiState(isLoading = false),
            query = "",
            snackbarHostState = remember { SnackbarHostState() },
            onQueryChange = {}, onFilterChange = {}, onOpenForm = {}, onNewForm = {}, onOpenSettings = {}, onDelete = {},
        )
    }
}

private fun previewForm(
    id: Long,
    owner: String,
    maker: String,
    model: String,
    variant: String,
    chassis: String,
    status: ApplicationStatus,
) = SavedApplication(
    id = id,
    form = Form20(
        owner = OwnerDetails(fullName = owner),
        vehicle = VehicleDetails(maker = maker, model = model, variant = variant, chassisNumber = chassis),
    ),
    step = FormStep.Review,
    status = status,
    history = emptyList(),
    editedFields = emptySet(),
    updatedAt = System.currentTimeMillis(),
)
