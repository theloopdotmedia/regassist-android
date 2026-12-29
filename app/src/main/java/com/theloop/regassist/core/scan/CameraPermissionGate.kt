package com.theloop.regassist.core.scan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.EmptyState
import com.theloop.regassist.core.ui.PreviewSurface
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.ThemePreviews
import com.theloop.regassist.core.ui.theme.Spacing

/**
 * Shows [content] once camera access is granted. Until then it explains why the camera is needed
 * before asking, and points to Settings once Android stops showing the prompt.
 */
@Composable
internal fun CameraPermissionGate(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    fun isGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    var granted by rememberSaveable { mutableStateOf(isGranted()) }
    // Once denied, Android shows the prompt again only while it still expects a rationale.
    var blocked by rememberSaveable { mutableStateOf(false) }
    // The user may grant access in Settings and come back.
    LifecycleResumeEffect(Unit) {
        granted = isGranted()
        onPauseOrDispose {}
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        blocked = !it && activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false
    }

    if (granted) {
        content()
        return
    }
    PermissionRationale(
        blocked = blocked,
        onAllow = {
            if (blocked) {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            } else {
                launcher.launch(Manifest.permission.CAMERA)
            }
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun PermissionRationale(blocked: Boolean, onAllow: () -> Unit, onDismiss: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.systemBarsPadding(), contentAlignment = Alignment.Center) {
            EmptyState(
                title = stringResource(R.string.camera_permission_title),
                message = stringResource(
                    if (blocked) R.string.camera_permission_blocked else R.string.camera_permission_message,
                ),
                icon = painterResource(R.drawable.ic_camera),
                action = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                    ) {
                        PrimaryButton(
                            text = stringResource(if (blocked) R.string.action_open_settings else R.string.action_allow_camera),
                            onClick = onAllow,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SecondaryButton(
                            text = stringResource(R.string.action_type_instead),
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            )
        }
    }
}

@ThemePreviews
@Composable
private fun PermissionRationalePreview() {
    PreviewSurface { PermissionRationale(blocked = false, onAllow = {}, onDismiss = {}) }
}

@ThemePreviews
@Composable
private fun PermissionBlockedPreview() {
    PreviewSurface { PermissionRationale(blocked = true, onAllow = {}, onDismiss = {}) }
}
