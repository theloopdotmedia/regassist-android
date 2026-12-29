package com.theloop.regassist.feature.form.ui

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.PreviewSurface
import com.theloop.regassist.core.ui.ThemePreviews
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.core.ui.theme.statusColors
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.VahanEntryOrder
import com.theloop.regassist.feature.form.domain.outputValue
import kotlinx.coroutines.launch

/**
 * The form's values in Vahan's entry order, for copying one at a time into the portal.
 * Copied rows are ticked so the user can see where they are.
 */
@Composable
internal fun VahanCopyScreen(form: Form20, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val rows = VahanEntryOrder.mapNotNull { field -> form.outputValue(field)?.let { field to it } }
    var copied by rememberSaveable { mutableStateOf(emptySet<Form20Field>()) }
    val clipboard = LocalClipboard.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.vahan_copied)
    val labels = rows.associate { (field, _) -> field to stringResource(field.label) }

    VahanCopyContent(
        rows = rows,
        labels = labels,
        copied = copied,
        snackbarHostState = snackbarHostState,
        onClose = onClose,
        onCopy = { field, value ->
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            copied = copied + field
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(labels.getValue(field), value)))
                // Rapid copies replace each other instead of queueing.
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(copiedMessage.format(labels.getValue(field)), duration = SnackbarDuration.Short)
            }
        },
    )
}

@Composable
private fun VahanCopyContent(
    rows: List<Pair<Form20Field, String>>,
    labels: Map<Form20Field, String>,
    copied: Set<Form20Field>,
    snackbarHostState: SnackbarHostState,
    onClose: () -> Unit,
    onCopy: (Form20Field, String) -> Unit,
) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(start = Spacing.xs, end = Spacing.md, top = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.cd_close_vahan))
                }
                Text(
                    text = stringResource(R.string.vahan_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            item {
                Text(
                    text = stringResource(R.string.vahan_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Spacing.sm),
                )
            }
            itemsIndexed(rows, key = { _, (field, _) -> field }) { index, (field, value) ->
                CopyRow(
                    number = index + 1,
                    label = labels.getValue(field),
                    value = value,
                    isCopied = field in copied,
                    onClick = { onCopy(field, value) },
                )
            }
        }
    }
}

@Composable
private fun CopyRow(number: Int, label: String, value: String, isCopied: Boolean, onClick: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Row(
            modifier = Modifier
                // TalkBack says "double tap to copy" instead of a generic "activate".
                .clickable(onClickLabel = stringResource(R.string.action_copy), onClick = onClick)
                .padding(Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
            Icon(
                painter = painterResource(if (isCopied) R.drawable.ic_check else R.drawable.ic_copy),
                contentDescription = if (isCopied) stringResource(R.string.cd_copied) else null,
                tint = if (isCopied) MaterialTheme.statusColors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun VahanCopyPreview() {
    val rows = listOf(
        Form20Field.ChassisNumber to "MA1TA2B3C4D567890",
        Form20Field.EngineNumber to "JF50E1234567",
        Form20Field.OwnerName to "Ravi Kumar",
    )
    PreviewSurface {
        Box(Modifier.fillMaxSize()) {
            VahanCopyContent(
                rows = rows,
                labels = mapOf(
                    Form20Field.ChassisNumber to "Chassis number (VIN)",
                    Form20Field.EngineNumber to "Engine number",
                    Form20Field.OwnerName to "Owner name",
                ),
                copied = setOf(Form20Field.ChassisNumber),
                snackbarHostState = remember { SnackbarHostState() },
                onClose = {},
                onCopy = { _, _ -> },
            )
        }
    }
}
