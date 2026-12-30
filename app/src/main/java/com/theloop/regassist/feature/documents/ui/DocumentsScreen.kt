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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.semantics.customActions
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
import com.theloop.regassist.feature.documents.domain.DocumentFiles
import com.theloop.regassist.feature.documents.domain.ImportFailure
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
    onDismissFailures: () -> Unit,
    loadThumbnail: suspend (Document) -> Bitmap?,
    loadPage: suspend (Document, Int, Int) -> Bitmap?,
) {
    val haptics = LocalHapticFeedback.current
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    // Ids, so they survive rotation; looked up again in case the document has gone.
    var viewingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val viewing = state.documents.firstOrNull { it.document.id == viewingId }
    val deleting = state.documents.firstOrNull { it.document.id == deletingId }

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
                fullWidth { Checklist(state.checklist) }
                items(state.documents, key = { it.document.id }) { item ->
                    DocumentCard(
                        item = item,
                        loadThumbnail = loadThumbnail,
                        onOpen = { viewingId = item.document.id },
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
private fun Checklist(items: List<ChecklistItem>) {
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
                // Until documents are recognised, a missing tick doesn't mean it's missing.
                if (!item.isPresent) {
                    Text(
                        text = stringResource(R.string.checklist_not_checked),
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
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val document = item.document
    val deleteLabel = stringResource(R.string.action_delete)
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
                    Text(
                        text = item.typeLabel ?: stringResource(R.string.document_detecting),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (item.typeLabel == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.document_details,
                            pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount),
                            timestampLabel(document.addedAt),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.cd_more_options))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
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
            is ThumbnailState.Loaded -> Image(
                bitmap = state.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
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
            onScan = {}, onUpload = {}, onDelete = {}, onDismissFailures = {},
            loadThumbnail = { null }, loadPage = { _, _, _ -> null },
        )
    }
}

@ThemePreviews
@Composable
private fun DocumentsListPreview() {
    val document = Document(1, 1, "/a.pdf", DocumentFiles.PDF, 3, null, System.currentTimeMillis())
    PreviewSurface {
        DocumentsContent(
            state = DocumentsUiState(
                isLoading = false,
                checklist = listOf(
                    ChecklistItem("Invoice", "Tax invoice", isPresent = true),
                    ChecklistItem("Insurance", "Insurance certificate or cover note", isPresent = false),
                ),
                documents = listOf(DocumentItem(document, "Tax invoice"), DocumentItem(document.copy(id = 2), null)),
                progress = ImportProgress(done = 1, total = 3),
                failures = listOf(FailedFile("scan.tiff", ImportFailure.Unsupported)),
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onScan = {}, onUpload = {}, onDelete = {}, onDismissFailures = {},
            loadThumbnail = { null }, loadPage = { _, _, _ -> null },
        )
    }
}
