package com.theloop.regassist.feature.application.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.CloseTopBar
import com.theloop.regassist.feature.documents.ui.DocumentsScreen
import com.theloop.regassist.feature.form.ui.FormScreen
import com.theloop.regassist.feature.form.ui.FormViewModel

private enum class ApplicationTab(val label: Int) {
    Documents(R.string.tab_documents),
    Form(R.string.tab_form),
}

/** One application: its documents and its Form 20, as tabs. */
@Composable
fun ApplicationScreen(
    isNew: Boolean,
    startOnForm: Boolean,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    // Created here, not only when the Form tab opens, so it always runs its save-on-close.
    formViewModel: FormViewModel = hiltViewModel(),
) {
    val form by formViewModel.uiState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(if (startOnForm) ApplicationTab.Form else ApplicationTab.Documents) }
    val owner = form.form.owner.fullName.trim()

    // Insets are applied once here, so the tabs' own scaffolds don't add them again.
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        CloseTopBar(closeDescription = stringResource(R.string.cd_close_application), onClose = onClose) {
            Text(
                text = owner.ifEmpty { stringResource(if (isNew) R.string.application_title_new else R.string.unnamed_owner) },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PrimaryTabRow(selectedTabIndex = tab.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            ApplicationTab.entries.forEach {
                Tab(
                    selected = tab == it,
                    onClick = { tab = it },
                    text = { Text(stringResource(it.label)) },
                )
            }
        }
        when (tab) {
            ApplicationTab.Documents -> DocumentsScreen()
            ApplicationTab.Form -> FormScreen(onClose = onClose, onOpenSettings = onOpenSettings, viewModel = formViewModel)
        }
    }
}
