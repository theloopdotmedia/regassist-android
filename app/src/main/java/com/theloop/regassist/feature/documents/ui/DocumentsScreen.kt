package com.theloop.regassist.feature.documents.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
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
import com.theloop.regassist.core.ui.EmptyState
import com.theloop.regassist.core.ui.PreviewSurface
import com.theloop.regassist.core.ui.PrimaryButton
import com.theloop.regassist.core.ui.SecondaryButton
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.ThemePreviews
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.core.ui.theme.statusColors
import com.theloop.regassist.core.ui.timestampLabel
import com.theloop.regassist.feature.documents.data.Document
import com.theloop.regassist.feature.documents.domain.ChecklistItem
import com.theloop.regassist.feature.documents.domain.DetectionConfidence
import com.theloop.regassist.feature.documents.domain.DocumentFiles
import com.theloop.regassist.feature.documents.domain.DocumentTypes
import com.theloop.regassist.feature.documents.domain.ImportFailure
import com.theloop.regassist.feature.documents.domain.TypeOption
import kotlinx.coroutines.launch

/** The application's documents: what's needed, what's been added, and adding more. */
@Composable
fun DocumentsScreen(viewModel: DocumentsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scannerUnavailable = stringResource(R.string.scanner_unavailable)

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.onFilesPicked(uris)
    }
    val scan = rememberDocumentScanner(
        onScanned = viewModel::onScanned,
        onUnavailable = { scope.launch { snackbarHostState.showSnackbar(scannerUnavailable) } },
    )

    DocumentsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onScan = scan,
        onUpload = { pickFiles.launch(arrayOf(DocumentFiles.PDF, "image/*")) },
        onDelete = viewModel::onDelete,
        onChangeType = viewModel::onChangeType,
        onReread = viewModel::onReread,
        onDismissFailures = viewModel::onDismissFailures,
        loadThumbnail = viewModel::thumbnail,
        loadPage = viewModel::page,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentsContent(
    state: DocumentsUiState,
    snackbarHostState: SnackbarHostState,
    onScan: () -> Unit,
    onUpload: () -> Unit,
    onDelete: (Document) -> Unit,
    onChangeType: (Document, String) -> Unit,
    onReread: (Document) -> Unit,
    onDismissFailures: () -> Unit,
    loadThumbnail: suspend (Document) -> Bitmap?,
    loadPage: suspend (Document, Int, Int) -> Bitmap?,
) {
    val haptics = LocalHapticFeedback.current
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    // Ids, so they survive rotation; looked up again in case the document has gone.
    var viewingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var retypingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val viewing = state.documents.firstOrNull { it.document.id == viewingId }
    val deleting = state.documents.firstOrNull { it.document.id == deletingId }
    val retyping = state.documents.firstOrNull { it.document.id == retypingId }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // The empty state has its own buttons.
            if (state.documents.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.action_add_documents)) },
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    onClick = { showAddSheet = true },
                )
            }
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            modifier = Modifier.padding(padding),
            // Bottom padding keeps the last row clear of the FAB.
            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.md, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            fullWidth { state.progress?.let { ProgressCard(it) } }
            if (state.failures.isNotEmpty()) fullWidth { FailuresCard(state.failures, onDismissFailures) }
            if (state.documents.isEmpty()) {
                fullWidth { EmptyDocuments(state.checklist, isAdding = state.progress != null, onScan, onUpload) }
            } else {
                fullWidth { Checklist(state.checklist, isReading = state.isReading) }
                items(state.documents, key = { it.document.id }) { item ->
                    DocumentCard(
                        item = item,
                        loadThumbnail = loadThumbnail,
                        onOpen = { viewingId = item.document.id },
                        onChangeType = { retypingId = item.document.id },
                        onReread = { onReread(item.document) },
                        onDelete = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            deletingId = item.document.id
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            Column(Modifier.navigationBarsPadding().padding(bottom = Spacing.md)) {
                AddOption(R.drawable.ic_scan, R.string.action_scan, R.string.add_scan_description) {
                    showAddSheet = false
                    onScan()
                }
                AddOption(R.drawable.ic_upload, R.string.action_upload, R.string.add_upload_description) {
                    showAddSheet = false
                    onUpload()
                }
            }
        }
    }
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.delete_document_title)) },
            text = { Text(stringResource(R.string.delete_document_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(deleting.document)
                    deletingId = null
                    if (viewingId == deleting.document.id) viewingId = null
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (retyping != null) {
        TypePickerSheet(
            current = retyping.document.detectedType,
            options = state.typeOptions,
            onPick = { type ->
                onChangeType(retyping.document, type)
                retypingId = null
            },
            onDismiss = { retypingId = null },
        )
    }
    if (viewing != null) {
        DocumentViewer(item = viewing, loadPage = loadPage, onDismiss = { viewingId = null })
    }
}

private fun LazyGridScope.fullWidth(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun ProgressCard(progress: ImportProgress) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                text = stringResource(R.string.adding_progress, progress.done + 1, progress.total),
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { progress.done.toFloat() / progress.total },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FailuresCard(failures: List<FailedFile>, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = Spacing.md, top = Spacing.md, end = Spacing.sm, bottom = Spacing.xs)) {
            Text(
                text = pluralStringResource(R.plurals.files_not_added, failures.size, failures.size),
                style = MaterialTheme.typography.titleSmall,
            )
            failures.forEach {
                Text(
                    text = stringResource(it.reason.message, it.name),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = Spacing.xs, end = Spacing.sm),
                )
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.action_dismiss))
            }
        }
    }
}

private val ImportFailure.message: Int
    get() = when (this) {
        ImportFailure.TooLarge -> R.string.import_too_large
        ImportFailure.Unsupported -> R.string.import_unsupported
        ImportFailure.Unreadable -> R.string.import_unreadable
        ImportFailure.StorageFailed -> R.string.import_storage_failed
    }

@Composable
private fun EmptyDocuments(checklist: List<ChecklistItem>, isAdding: Boolean, onScan: () -> Unit, onUpload: () -> Unit) {
    EmptyState(
        title = stringResource(R.string.documents_empty_title),
        message = stringResource(
            R.string.documents_empty_message,
            checklist.joinToString(", ") { it.label },
        ),
        icon = painterResource(R.drawable.ic_document),
        action = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PrimaryButton(text = stringResource(R.string.action_scan), onClick = onScan, enabled = !isAdding)
                SecondaryButton(text = stringResource(R.string.action_upload), onClick = onUpload, enabled = !isAdding)
            }
        },
    )
}

@Composable
private fun Checklist(items: List<ChecklistItem>, isReading: Boolean) {
    SectionCard(title = stringResource(R.string.checklist_title)) {
        items.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.isPresent) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.cd_document_added),
                        tint = MaterialTheme.statusColors.onSuccessContainer,
                        modifier = Modifier
                            .size(24.dp)
                            .background(MaterialTheme.statusColors.successContainer, MaterialTheme.shapes.small),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_pending),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = Spacing.sm),
                )
                // While documents are being read, a missing tick doesn't mean it's missing.
                if (!item.isPresent) {
                    Text(
                        text = stringResource(if (isReading) R.string.checklist_not_checked else R.string.checklist_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddOption(icon: Int, title: Int, description: Int, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = { Text(stringResource(description)) },
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DocumentCard(
    item: DocumentItem,
    loadThumbnail: suspend (Document) -> Bitmap?,
    onOpen: () -> Unit,
    onChangeType: () -> Unit,
    onReread: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val document = item.document
    val deleteLabel = stringResource(R.string.action_delete)
    val changeTypeLabel = stringResource(R.string.action_change_type)
    var showMenu by remember { mutableStateOf(false) }
    AppCard(modifier) {
        Column(
            Modifier
                .combinedClickable(onClick = onOpen, onLongClick = onDelete, onLongClickLabel = deleteLabel)
                .semantics { customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true }) },
        ) {
            Thumbnail(document, loadThumbnail)
            Row(
                modifier = Modifier.padding(start = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.clickable(onClickLabel = changeTypeLabel, role = Role.Button, onClick = onChangeType),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        document.detectionConfidence?.takeIf { document.isRead }?.let { ConfidenceDot(it) }
                        Text(
                            text = item.displayLabel(),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (item.typeLabel == null || !document.isRead) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val details = stringResource(
                        R.string.document_details,
                        pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount),
                        timestampLabel(document.addedAt),
                    )
                    Text(
                        text = if (document.typeSetManually) {
                            stringResource(R.string.document_details, stringResource(R.string.document_type_set_by_you), details)
                        } else {
                            details
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (document.isRead && document.pagesSkipped > 0) {
                        Text(
                            text = stringResource(R.string.document_pages_skipped, Document.MAX_READ_PAGES, document.pageCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.cd_more_options))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(changeTypeLabel) },
                            onClick = {
                                showMenu = false
                                onChangeType()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_reread)) },
                            enabled = document.isRead,
                            onClick = {
                                showMenu = false
                                onReread()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(deleteLabel) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

/** What the card and viewer call the document: being read, its type, or that it's none of them. */
@Composable
internal fun DocumentItem.displayLabel(): String = when {
    !document.isRead -> stringResource(R.string.document_reading)
    typeLabel != null -> typeLabel
    document.typeSetManually -> stringResource(R.string.document_type_other)
    else -> stringResource(R.string.document_unrecognised)
}

/** Green when the detection found more than enough clues, grey when only just enough. */
@Composable
private fun ConfidenceDot(confidence: DetectionConfidence) {
    val description = stringResource(
        when (confidence) {
            DetectionConfidence.High -> R.string.cd_confidence_high
            DetectionConfidence.Medium -> R.string.cd_confidence_medium
        },
    )
    Box(
        Modifier
            .padding(end = Spacing.xs)
            .size(8.dp)
            .background(
                color = when (confidence) {
                    DetectionConfidence.High -> MaterialTheme.statusColors.onSuccessContainer
                    DetectionConfidence.Medium -> MaterialTheme.colorScheme.outline
                },
                shape = CircleShape,
            )
            .semantics { contentDescription = description },
    )
}

/** Every type in the config, and Other, to set a document's type by hand. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypePickerSheet(current: String?, options: List<TypeOption>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val other = TypeOption(DocumentTypes.OTHER, stringResource(R.string.document_type_other))
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.type_picker_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                .semantics { heading() },
        )
        LazyColumn(Modifier.navigationBarsPadding()) {
            items(options + other, key = { it.value }) { option ->
                val selected = option.value == current
                ListItem(
                    headlineContent = { Text(option.label) },
                    leadingContent = { RadioButton(selected = selected, onClick = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.selectable(selected = selected, role = Role.RadioButton) { onPick(option.value) },
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(document: Document, loadThumbnail: suspend (Document) -> Bitmap?) {
    val thumbnail by produceState<ThumbnailState>(ThumbnailState.Loading, document.filePath) {
        value = loadThumbnail(document)?.let { ThumbnailState.Loaded(it.asImageBitmap()) } ?: ThumbnailState.Failed
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(THUMBNAIL_ASPECT)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when (val state = thumbnail) {
            ThumbnailState.Loading -> Unit
            ThumbnailState.Failed -> Icon(
                painter = painterResource(R.drawable.ic_document),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is ThumbnailState.Loaded -> {
                // Pages fill the card from the top; wider ones, like ID cards, show whole.
                val isWide = state.bitmap.width > state.bitmap.height
                Image(
                    bitmap = state.bitmap,
                    contentDescription = null,
                    contentScale = if (isWide) ContentScale.Fit else ContentScale.Crop,
                    alignment = if (isWide) Alignment.Center else Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private sealed interface ThumbnailState {
    data object Loading : ThumbnailState
    data object Failed : ThumbnailState
    data class Loaded(val bitmap: ImageBitmap) : ThumbnailState
}

// A4 portrait, near enough, which most documents are.
private const val THUMBNAIL_ASPECT = 0.75f

@ThemePreviews
@Composable
private fun DocumentsEmptyPreview() {
    PreviewSurface {
        DocumentsContent(
            state = DocumentsUiState(
                isLoading = false,
                checklist = listOf(
                    ChecklistItem("Invoice", "Tax invoice", isPresent = false),
                    ChecklistItem("Insurance", "Insurance certificate or cover note", isPresent = false),
                ),
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onScan = {}, onUpload = {}, onDelete = {}, onChangeType = { _, _ -> }, onReread = {}, onDismissFailures = {},
            loadThumbnail = { null }, loadPage = { _, _, _ -> null },
        )
    }
}

@ThemePreviews
@Composable
private fun DocumentsListPreview() {
    val document = Document(
        id = 1,
        applicationId = 1,
        filePath = "/a.pdf",
        mimeType = DocumentFiles.PDF,
        pageCount = 3,
        detectedType = "Invoice",
        detectionConfidence = DetectionConfidence.High,
        typeSetManually = false,
        isRead = true,
        addedAt = System.currentTimeMillis(),
    )
    PreviewSurface {
        DocumentsContent(
            state = DocumentsUiState(
                isLoading = false,
                checklist = listOf(
                    ChecklistItem("Invoice", "Tax invoice", isPresent = true),
                    ChecklistItem("Insurance", "Insurance certificate or cover note", isPresent = false),
                ),
                documents = listOf(
                    DocumentItem(document, "Tax invoice"),
                    DocumentItem(document.copy(id = 2, detectedType = null, isRead = false), null),
                    DocumentItem(document.copy(id = 3, detectedType = DocumentTypes.OTHER, detectionConfidence = null), null),
                    DocumentItem(
                        document.copy(id = 4, pageCount = 14, detectedType = "AddressProof:Aadhaar", detectionConfidence = null, typeSetManually = true),
                        "Proof of address · Aadhaar",
                    ),
                ),
                isReading = true,
                progress = ImportProgress(done = 1, total = 3),
                failures = listOf(FailedFile("scan.tiff", ImportFailure.Unsupported)),
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onScan = {}, onUpload = {}, onDelete = {}, onChangeType = { _, _ -> }, onReread = {}, onDismissFailures = {},
            loadThumbnail = { null }, loadPage = { _, _, _ -> null },
        )
    }
}
