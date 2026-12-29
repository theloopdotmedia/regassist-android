package com.theloop.regassist.core.scan

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppTextField
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.UppercaseTransformation
import com.theloop.regassist.core.ui.theme.Motion
import com.theloop.regassist.core.ui.theme.Spacing

/**
 * Full-screen camera that reads text inside a frame and offers the best match for the user to
 * confirm or correct. Nothing is accepted without the user's tap.
 *
 * [findMatch] receives the text lines inside the frame and returns the best candidate, or null.
 */
@Composable
fun TextScanner(
    title: String,
    hint: String,
    findMatch: (List<String>) -> String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    CameraPermissionGate(onDismiss = onDismiss) {
        LightSystemBarIcons()
        val haptics = LocalHapticFeedback.current
        var match by remember { mutableStateOf<String?>(null) }
        var unavailable by remember { mutableStateOf(false) }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            ScannerCamera(
                // Stop reading while the user checks a match.
                paused = match != null,
                findMatch = findMatch,
                onMatch = {
                    // The phone is pointed away from the screen, so a buzz says "got it".
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    match = it
                },
                onUnavailable = { unavailable = true },
            )
            ScannerTopBar(title = title, onDismiss = onDismiss)
            AnimatedContent(
                targetState = if (unavailable) null else match,
                modifier = Modifier.align(Alignment.BottomCenter),
                transitionSpec = { Motion.overlayEnter togetherWith Motion.overlayExit },
                contentAlignment = Alignment.BottomCenter,
                label = "match",
            ) { found ->
                when {
                    unavailable -> CameraUnavailable(onDismiss)
                    found == null -> Text(
                        text = hint,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(Spacing.xl),
                    )
                    else -> ConfirmMatch(initial = found, onConfirm = onConfirm, onRescan = { match = null })
                }
            }
        }
    }
}

// The frame: a wide box for one line of text, a little above the middle.
private const val FRAME_WIDTH_FRACTION = 0.88f
private const val FRAME_ASPECT = 3.2f
private const val FRAME_CENTER_FRACTION = 0.42f

@Composable
private fun ScannerCamera(
    paused: Boolean,
    findMatch: (List<String>) -> String?,
    onMatch: (String) -> Unit,
    onUnavailable: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember { LifecycleCameraController(context) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val frame = frameFor(size)
    var torchOn by remember { mutableStateOf(false) }
    var hasTorch by remember { mutableStateOf(false) }
    // The analyzer outlives recompositions, so it reads the latest values through these.
    val currentFrame by rememberUpdatedState(frame)
    val currentPaused by rememberUpdatedState(paused)
    val currentFindMatch by rememberUpdatedState(findMatch)
    val currentOnMatch by rememberUpdatedState(onMatch)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)

    DisposableEffect(controller, lifecycleOwner) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val stable = StableMatch()
        val executor = ContextCompat.getMainExecutor(context)
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.setImageAnalysisAnalyzer(
            executor,
            // View-referenced coordinates line up with the preview, and so with the frame.
            MlKitAnalyzer(listOf(recognizer), ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED, executor) { result ->
                if (currentPaused) {
                    stable.reset()
                    return@MlKitAnalyzer
                }
                val text = result.getValue(recognizer) ?: return@MlKitAnalyzer
                val lines = text.textBlocks.flatMap { it.lines }
                    .filter { line ->
                        val box = line.boundingBox ?: return@filter false
                        currentFrame.contains(Offset(box.exactCenterX(), box.exactCenterY()))
                    }
                    .map { it.text }
                stable.offer(currentFindMatch(lines))?.let(currentOnMatch)
            },
        )
        controller.bindToLifecycle(lifecycleOwner)
        controller.initializationFuture.addListener(
            {
                // No back camera, or CameraX failed to start: say so rather than show a black screen.
                val ready = runCatching { controller.initializationFuture.get() }.isSuccess &&
                    controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                if (ready) hasTorch = controller.cameraInfo?.hasFlashUnit() == true else currentOnUnavailable()
            },
            executor,
        )
        onDispose {
            controller.unbind()
            recognizer.close()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it },
    ) {
        AndroidView(
            factory = { PreviewView(it).apply { this.controller = controller } },
            modifier = Modifier.fillMaxSize(),
        )
        FrameOverlay(frame)
        if (hasTorch) {
            IconButton(
                onClick = {
                    torchOn = !torchOn
                    controller.enableTorch(torchOn)
                },
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (torchOn) Color.White else Color.Black.copy(alpha = 0.4f),
                    contentColor = if (torchOn) Color.Black else Color.White,
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(Spacing.sm),
            ) {
                Icon(
                    painter = painterResource(if (torchOn) R.drawable.ic_flash_on else R.drawable.ic_flash_off),
                    contentDescription = stringResource(if (torchOn) R.string.cd_torch_off else R.string.cd_torch_on),
                )
            }
        }
    }
}

/** The frame within a preview of [size], in the same pixels as the analyzer's coordinates. */
private fun frameFor(size: IntSize): Rect {
    val width = size.width * FRAME_WIDTH_FRACTION
    val frameSize = Size(width, width / FRAME_ASPECT)
    val center = Offset(size.width / 2f, size.height * FRAME_CENTER_FRACTION)
    return Rect(center - Offset(frameSize.width / 2, frameSize.height / 2), frameSize)
}

/** Dims everything outside [frame] and outlines it. */
@Composable
private fun FrameOverlay(frame: Rect) {
    val radius = with(LocalDensity.current) { CornerRadius(16.dp.toPx()) }
    val stroke = with(LocalDensity.current) { 3.dp.toPx() }
    Canvas(
        Modifier
            .fillMaxSize()
            // Offscreen, so the cut-out clears only the dimming and not the preview below.
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        drawRect(Color.Black.copy(alpha = 0.55f))
        drawRoundRect(Color.Transparent, frame.topLeft, frame.size, radius, blendMode = BlendMode.Clear)
        drawRoundRect(Color.White, frame.topLeft, frame.size, radius, style = Stroke(stroke))
    }
}

@Composable
private fun ScannerTopBar(title: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .statusBarsPadding()
            .padding(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onDismiss) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.cd_close_scanner),
                tint = Color.White,
            )
        }
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

/** A panel along the bottom of the camera, for anything the user needs to act on. */
@Composable
private fun ScannerSheet(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            content = content,
        )
    }
}

@Composable
private fun CameraUnavailable(onDismiss: () -> Unit) {
    ScannerSheet {
        Text(
            text = stringResource(R.string.scan_camera_unavailable_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.scan_camera_unavailable_message), style = MaterialTheme.typography.bodyMedium)
        PrimaryButton(text = stringResource(R.string.action_type_instead), onClick = onDismiss)
    }
}

/** The match, editable, for the user to accept or scan again. */
@Composable
private fun ConfirmMatch(initial: String, onConfirm: (String) -> Unit, onRescan: () -> Unit) {
    var value by remember(initial) { mutableStateOf(initial) }
    ScannerSheet {
        Text(
            text = stringResource(R.string.scan_confirm_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        AppTextField(
            value = value,
            onValueChange = { value = it },
            label = stringResource(R.string.scan_confirm_label),
            helperText = stringResource(R.string.scan_confirm_helper),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            visualTransformation = UppercaseTransformation,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SecondaryButton(
                text = stringResource(R.string.action_scan_again),
                onClick = onRescan,
                modifier = Modifier.weight(1f),
            )
            PrimaryButton(
                text = stringResource(R.string.action_use_this),
                onClick = { onConfirm(value) },
                modifier = Modifier.weight(1f),
                enabled = value.isNotBlank(),
            )
        }
    }
}

/** White status and navigation bar icons over the dark camera, restored on exit. */
@Composable
private fun LightSystemBarIcons() {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        val lightStatus = bars.isAppearanceLightStatusBars
        val lightNavigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        onDispose {
            bars.isAppearanceLightStatusBars = lightStatus
            bars.isAppearanceLightNavigationBars = lightNavigation
        }
    }
}
