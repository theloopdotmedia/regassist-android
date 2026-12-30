package com.theloop.regassist.feature.form.ui

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theloop.regassist.R
import com.theloop.regassist.core.scan.TextScanner
import com.theloop.regassist.core.ui.CloseTopBar
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.StepProgressBar
import com.theloop.regassist.core.ui.theme.Motion
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.bestScanMatch
import com.theloop.regassist.feature.form.share.exportForm20Pdf
import com.theloop.regassist.feature.form.share.shareForm20Pdf
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

private const val TAG = "FormScreen"

@Composable
fun FormScreen(onClose: () -> Unit, onOpenSettings: () -> Unit, viewModel: FormViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focus = remember { FormFocus() }
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = state.step != FormStep.Owner, onBack = viewModel::onBack)

    LaunchedEffect(state.isClosed) {
        if (state.isClosed) onClose()
    }
    // Review has nothing to type, so put the keyboard away.
    LaunchedEffect(state.step) {
        if (state.step == FormStep.Review) focusManager.clearFocus()
    }

    if (state.isLoading) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val pdfFailed = stringResource(R.string.pdf_failed)
    var isSharing by remember { mutableStateOf(false) }
    var showVahanCopy by rememberSaveable { mutableStateOf(false) }

    // Rebuilt only when errors change, so typing in one field doesn't recompose all the others.
    val fieldContext = remember(state.errors) {
        FormFieldContext(
            errors = state.errors,
            focus = focus,
            onTextChange = viewModel::onTextChange,
            onDateChange = viewModel::onDateChange,
            onBlur = viewModel::onFieldBlur,
        )
    }
    val vehicleActions = remember {
        VehicleActions(
            onMakerSelect = viewModel::onMakerSelect,
            onModelSelect = viewModel::onModelSelect,
            onVariantSelect = viewModel::onVariantSelect,
            onEditSpecs = viewModel::onEditSpecs,
            onVehicleClassChange = viewModel::onVehicleClassChange,
            onBodyTypeChange = viewModel::onBodyTypeChange,
            onFuelTypeChange = viewModel::onFuelTypeChange,
            onVehicleStatusChange = viewModel::onVehicleStatusChange,
            onScan = viewModel::onScan,
        )
    }
    // A buzz tells the user something needs fixing before they can go on.
    val onNext = {
        if (!viewModel.onNext()) haptics.performHapticFeedback(HapticFeedbackType.Reject)
    }
    val onSubmit = {
        val type = if (viewModel.onSubmit()) HapticFeedbackType.Confirm else HapticFeedbackType.Reject
        haptics.performHapticFeedback(type)
    }
    val onSharePdf: () -> Unit = {
        scope.launch {
            isSharing = true
            try {
                shareForm20Pdf(context, exportForm20Pdf(context, state.form, state.dealer))
                viewModel.onFormGenerated()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Writing to the cache or finding a share target can fail; say so instead of crashing.
                Log.w(TAG, "Couldn't share the PDF", e)
                haptics.performHapticFeedback(HapticFeedbackType.Reject)
                snackbarHostState.showSnackbar(pdfFailed)
            } finally {
                isSharing = false
            }
        }
    }

    Box {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                // Progress is saved as the user types, so closing never loses work.
                CloseTopBar(
                    closeDescription = stringResource(R.string.cd_close_form),
                    onClose = onClose,
                    verticalAlignment = Alignment.Top,
                ) {
                    StepProgressBar(
                        steps = FormStep.entries.map { stringResource(it.label) },
                        currentStep = state.step.ordinal,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = Spacing.sm),
                    )
                }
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
                    if (state.step == FormStep.Review && state.isSubmitted) {
                        PrimaryButton(
                            text = stringResource(R.string.action_done),
                            onClick = onClose,
                            modifier = Modifier.weight(1f),
                        )
                    } else if (state.step == FormStep.Review) {
                        PrimaryButton(
                            text = stringResource(R.string.action_submit),
                            onClick = onSubmit,
                            modifier = Modifier.weight(1f),
                            loading = state.isSubmitting,
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.action_next),
                            onClick = onNext,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = state.step,
                modifier = Modifier.padding(padding),
                transitionSpec = {
                    val forward = targetState > initialState
                    Motion.enter(forward) togetherWith Motion.exit(forward)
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
                        FormStep.Owner -> OwnerStep(
                            form = state.form,
                            context = fieldContext,
                            onRelationTypeChange = viewModel::onRelationTypeChange,
                            onOwnershipTypeChange = viewModel::onOwnershipTypeChange,
                            onBornOutsideIndiaChange = viewModel::onBornOutsideIndiaChange,
                        )
                        FormStep.Address -> AddressStep(state.form, fieldContext, viewModel::onSameAddressChange)
                        FormStep.Vehicle -> VehicleStep(
                            form = state.form,
                            catalog = state.catalog,
                            isEditingSpecs = state.isEditingSpecs,
                            context = fieldContext,
                            actions = vehicleActions,
                        )
                        FormStep.FinanceInsurance -> FinanceInsuranceStep(
                            form = state.form,
                            context = fieldContext,
                            onFinanceTypeChange = viewModel::onFinanceTypeChange,
                            onInsuranceExemptedChange = viewModel::onInsuranceExemptedChange,
                        )
                        FormStep.Review -> ReviewStep(
                            form = state.form,
                            status = state.status,
                            dealer = state.dealer,
                            isSharing = isSharing,
                            onEdit = viewModel::onEditStep,
                            onFixErrors = viewModel::onFixErrors,
                            onStatusChange = viewModel::onStatusChange,
                            onOpenSettings = onOpenSettings,
                            onSharePdf = onSharePdf,
                            onVahanCopy = { showVahanCopy = true },
                        )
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
        AnimatedVisibility(visible = showVahanCopy, enter = Motion.overlayEnter, exit = Motion.overlayExit) {
            VahanCopyScreen(form = state.form, onClose = { showVahanCopy = false })
        }
        // Over the form, so it keeps its place while the camera is open. AnimatedContent keeps the
        // last field while the scanner animates away.
        AnimatedContent(
            targetState = state.scanField,
            transitionSpec = { Motion.overlayEnter togetherWith Motion.overlayExit },
            label = "scanner",
        ) { field ->
            if (field != null) {
                TextScanner(
                    title = stringResource(field.scanTitle),
                    hint = stringResource(field.scanHint),
                    findMatch = { bestScanMatch(field, it) },
                    onConfirm = viewModel::onScanConfirm,
                    onDismiss = viewModel::onScanDismiss,
                )
            }
        }
    }
}

private val Form20Field.scanTitle: Int
    get() = if (this == Form20Field.ChassisNumber) R.string.scan_chassis_title else R.string.scan_engine_title

private val Form20Field.scanHint: Int
    get() = if (this == Form20Field.ChassisNumber) R.string.scan_chassis_hint else R.string.scan_engine_hint
