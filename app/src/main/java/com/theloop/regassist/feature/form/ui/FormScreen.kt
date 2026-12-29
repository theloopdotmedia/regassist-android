package com.theloop.regassist.feature.form.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.StepProgressBar
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.domain.FormStep
import kotlinx.coroutines.launch

private const val TRANSITION_MS = 250

@Composable
fun FormScreen(viewModel: FormViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focus = remember { FormFocus() }
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val completedMessage = stringResource(R.string.form_completed)

    BackHandler(enabled = state.step != FormStep.Owner, onBack = viewModel::onBack)

    LaunchedEffect(state.showCompletedMessage) {
        if (state.showCompletedMessage) {
            // Outside this effect, which restarts as soon as the message is marked shown.
            scope.launch { snackbarHostState.showSnackbar(completedMessage) }
            viewModel.onCompletedMessageShown()
        }
    }
    // Review has nothing to type, so put the keyboard away.
    LaunchedEffect(state.step) {
        if (state.step == FormStep.Review) focusManager.clearFocus()
    }

    if (state.isLoading) return

    val fieldContext = FormFieldContext(
        errors = state.errors,
        focus = focus,
        onTextChange = viewModel::onTextChange,
        onBlur = viewModel::onFieldBlur,
    )

    Scaffold(
        topBar = {
            StepProgressBar(
                steps = FormStep.entries.map { stringResource(it.label) },
                currentStep = state.step.ordinal,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(Spacing.md),
            )
        },
        bottomBar = {
            // Sits above the keyboard so Next is always one tap away.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (state.step != FormStep.Owner) {
                    SecondaryButton(
                        text = stringResource(R.string.action_back),
                        onClick = viewModel::onBack,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.step == FormStep.Review) {
                    PrimaryButton(
                        text = stringResource(R.string.action_finish),
                        onClick = viewModel::onFinish,
                        modifier = Modifier.weight(1f),
                        loading = state.isFinishing,
                    )
                } else {
                    PrimaryButton(
                        text = stringResource(R.string.action_next),
                        onClick = viewModel::onNext,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        AnimatedContent(
            targetState = state.step,
            modifier = Modifier.padding(padding),
            transitionSpec = {
                // Forward slides in from the right, back from the left.
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally(tween(TRANSITION_MS)) { direction * it / 4 } +
                    fadeIn(tween(TRANSITION_MS))) togetherWith
                    (slideOutHorizontally(tween(TRANSITION_MS)) { -direction * it / 4 } +
                        fadeOut(tween(TRANSITION_MS / 2)))
            },
            label = "step",
        ) { step ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                when (step) {
                    FormStep.Owner -> OwnerStep(state.form.owner, fieldContext, viewModel::onNext)
                    FormStep.Vehicle -> VehicleStep(
                        vehicle = state.form.vehicle,
                        catalog = state.catalog,
                        isEditingSpecs = state.isEditingSpecs,
                        context = fieldContext,
                        onMakerSelect = viewModel::onMakerSelect,
                        onModelSelect = viewModel::onModelSelect,
                        onVariantSelect = viewModel::onVariantSelect,
                        onEditSpecs = viewModel::onEditSpecs,
                        onFuelTypeChange = viewModel::onFuelTypeChange,
                        onBodyTypeChange = viewModel::onBodyTypeChange,
                        onNext = viewModel::onNext,
                    )
                    FormStep.FinanceInsurance -> FinanceInsuranceStep(
                        finance = state.form.finance,
                        insurance = state.form.insurance,
                        context = fieldContext,
                        onHypothecatedChange = viewModel::onHypothecatedChange,
                        onValidityChange = viewModel::onValidityChange,
                    )
                    FormStep.Review -> ReviewStep(state.form, viewModel::onEditStep)
                }
            }
            // Runs inside the step's own content, so the target field is composed before it's focused.
            val target = state.focusField
            LaunchedEffect(target) {
                if (target != null && target in step.fields) {
                    focus.focus(target)
                    viewModel.onFocusHandled()
                }
            }
        }
    }
}
