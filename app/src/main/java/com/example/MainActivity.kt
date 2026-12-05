package com.example

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.ui.DocDockViewModel
import com.example.ui.ReaderState
import com.example.ui.screens.DockHomeScreen
import com.example.ui.screens.DocumentReaderScreen
import com.example.ui.theme.DocDockTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: DocDockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current

            val isEncryptedSpdfOpen = (uiState.readerState as? ReaderState.Open)?.session?.isEncryptedSpdf == true
            val shouldBlockScreenshots = uiState.antiScreenshotEnabled || isEncryptedSpdfOpen

            LaunchedEffect(shouldBlockScreenshots) {
                if (shouldBlockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val localizedContext = remember(uiState.language, baseConfig) {
                createLocalizedContext(baseContext, baseConfig, uiState.language)
            }
            val layoutDirection = if (uiState.language == AppLanguage.PERSIAN) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }

            val documentPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument(),
                onResult = { uri ->
                    if (uri != null) {
                        viewModel.openDocument(uri = uri, takePersistablePermission = true)
                    }
                },
            )

            val exportSpdfLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("*/*"),
                onResult = { targetUri ->
                    if (targetUri != null) {
                        viewModel.exportEncryptedSpdf(targetUri)
                    } else {
                        viewModel.setPendingExportPassword(null)
                    }
                },
            )

            val launchFilePicker: () -> Unit = {
                documentPickerLauncher.launch(
                    arrayOf(
                        "application/pdf",
                        "application/spdf",
                        "application/octet-stream",
                        "*/*",
                    )
                )
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalLayoutDirection provides layoutDirection,
            ) {
                DocDockTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = uiState.readerState !is ReaderState.Closed,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "dock_reader_transition",
                        ) { isReaderVisible ->
                            if (isReaderVisible) {
                                DocumentReaderScreen(
                                    readerState = uiState.readerState,
                                    language = uiState.language,
                                    antiScreenshotEnabled = uiState.antiScreenshotEnabled,
                                    watermarkConfig = uiState.watermarkConfig,
                                    onClose = { viewModel.closeReader() },
                                    onPickAnotherFile = launchFilePicker,
                                    onUnlockSpdfWithPassword = { uri, password ->
                                        viewModel.openDocument(
                                            uri = uri,
                                            takePersistablePermission = false,
                                            password = password,
                                        )
                                    },
                                    onPageVisible = { viewModel.onPageVisible(it) },
                                    onToggleControls = { viewModel.toggleControls() },
                                    onCycleReadingMode = { viewModel.cycleReadingMode() },
                                    onShowInfoDialog = { viewModel.setInfoDialogVisible(it) },
                                    onShowJumpDialog = { viewModel.setJumpDialogVisible(it) },
                                    onShowWatermarkDialog = { viewModel.setReaderWatermarkDialogVisible(it) },
                                    onShowExportSpdfDialog = { viewModel.setExportSpdfDialogVisible(it) },
                                    onUpdateWatermarkConfig = { viewModel.updateWatermarkConfig(it) },
                                    onConfirmExportEncryptedSpdf = { password, suggestedName ->
                                        viewModel.setPendingExportPassword(password)
                                        exportSpdfLauncher.launch(suggestedName)
                                    },
                                    onClearExportStatus = { viewModel.clearExportStatus() },
                                    onShareCurrent = {
                                        val openState = uiState.readerState as? ReaderState.Open
                                        openState?.let {
                                            shareUri(
                                                uri = it.session.metadata.uri,
                                                title = it.session.metadata.displayName,
                                            )
                                        }
                                    },
                                    onToggleSearch = { viewModel.toggleReaderSearch() },
                                    onCloseSearch = { viewModel.closeReaderSearch() },
                                    onSetSearchExpanded = { viewModel.setReaderSearchExpanded(it) },
                                    onSearchQueryChange = { viewModel.updateReaderSearchQuery(it) },
                                    onNavigateSearchMatch = { viewModel.navigateReaderSearchMatch(it) },
                                    onSelectSearchMatch = { viewModel.selectReaderSearchMatch(it) },
                                )
                            } else {
                                DockHomeScreen(
                                    uiState = uiState,
                                    onPickFileClick = launchFilePicker,
                                    onOpenRecent = { doc ->
                                        val queryToPreload = uiState.searchQuery.trim().takeIf {
                                            it.isNotEmpty() && doc.uriString in uiState.contentMatchedUris
                                        }
                                        viewModel.openDocument(
                                            uri = Uri.parse(doc.uriString),
                                            takePersistablePermission = true,
                                            fallbackTitle = doc.displayName,
                                            initialSearchQuery = queryToPreload,
                                        )
                                    },
                                    onTogglePin = { doc -> viewModel.togglePin(doc) },
                                    onShareDocument = { doc ->
                                        shareUri(
                                            uri = Uri.parse(doc.uriString),
                                            title = doc.displayName,
                                        )
                                    },
                                    onRemoveDocument = { doc -> viewModel.removeDocument(doc) },
                                    onSelectDockTab = { tab -> viewModel.setDockTab(tab) },
                                    onSelectFormatFilter = { filter -> viewModel.setFormatFilter(filter) },
                                    onSearchQueryChange = { query -> viewModel.updateSearchQuery(query) },
                                    onToggleLanguage = { viewModel.toggleLanguage() },
                                    onToggleAntiScreenshot = { viewModel.toggleAntiScreenshot() },
                                    onOpenWatermarkDialog = { viewModel.setHomeWatermarkDialogVisible(true) },
                                    onCloseWatermarkDialog = { viewModel.setHomeWatermarkDialogVisible(false) },
                                    onUpdateWatermarkConfig = { viewModel.updateWatermarkConfig(it) },
                                    onOpenSettingsDialog = { viewModel.setSettingsDialogVisible(true) },
                                    onCloseSettingsDialog = { viewModel.setSettingsDialogVisible(false) },
                                    onGithubRepoChange = { viewModel.updateGithubRepo(it) },
                                    onCheckForUpdates = { viewModel.checkForGithubUpdates() },
                                    onOpenReleaseUrl = { url -> openExternalUrl(url) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data ?: return
            viewModel.openDocument(uri = dataUri, takePersistablePermission = false)
        }
    }

    private fun shareUri(uri: Uri, title: String) {
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = contentResolver.getType(uri) ?: "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(sendIntent, title))
        }
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(viewIntent)
        }
    }

    private fun createLocalizedContext(
        baseContext: Context,
        baseConfig: Configuration,
        language: AppLanguage,
    ): Context {
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val config = Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return baseContext.createConfigurationContext(config)
    }
}
