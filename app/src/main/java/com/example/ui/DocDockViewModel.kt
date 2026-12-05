package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppLanguage
import com.example.data.AppPreferences
import com.example.data.DocDockDatabase
import com.example.data.GitHubReleaseInfo
import com.example.data.GitHubUpdateChecker
import com.example.data.RecentDocumentEntity
import com.example.data.UpdateCheckResult
import com.example.pdf.DocumentEngine
import com.example.pdf.DocumentError
import com.example.pdf.DocumentSession
import com.example.pdf.OpenDocumentResult
import com.example.pdf.WatermarkConfig
import com.example.pdf.WatermarkExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DockTab {
    ALL,
    PINNED,
}

enum class FormatFilter {
    ALL,
    PDF,
    SPDF,
}

enum class ReadingMode {
    LIGHT,
    SEPIA,
    DARK,
}

enum class ExportStatus {
    IDLE,
    EXPORTING,
    SUCCESS,
    FAILED,
}

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data class Checking(val progressPercent: Int) : UpdateCheckState
    data object RepoMissing : UpdateCheckState
    data object NotFound : UpdateCheckState
    data object NetworkError : UpdateCheckState
    data class Result(val release: GitHubReleaseInfo) : UpdateCheckState
}

sealed interface ReaderState {
    data object Closed : ReaderState
    data class Loading(val displayName: String? = null) : ReaderState
    data class PasswordPrompt(
        val uri: Uri,
        val displayName: String,
        val isWrongPassword: Boolean = false,
    ) : ReaderState

    data class Open(
        val session: DocumentSession,
        val currentPage: Int = 0,
        val initialScrollPage: Int = 0,
        val readingMode: ReadingMode = ReadingMode.LIGHT,
        val showControls: Boolean = true,
        val showInfoDialog: Boolean = false,
        val showJumpDialog: Boolean = false,
        val showWatermarkDialog: Boolean = false,
        val showExportSpdfDialog: Boolean = false,
        val exportStatus: ExportStatus = ExportStatus.IDLE,
    ) : ReaderState

    data class Error(
        val error: DocumentError,
        val failedUri: Uri? = null,
    ) : ReaderState
}

data class DocDockUiState(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val antiScreenshotEnabled: Boolean = true,
    val watermarkConfig: WatermarkConfig = WatermarkConfig(),
    val showHomeWatermarkDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val githubRepo: String = "",
    val updateCheckState: UpdateCheckState = UpdateCheckState.Idle,
    val allDocuments: List<RecentDocumentEntity> = emptyList(),
    val filteredDocuments: List<RecentDocumentEntity> = emptyList(),
    val latestDocument: RecentDocumentEntity? = null,
    val dockTab: DockTab = DockTab.ALL,
    val formatFilter: FormatFilter = FormatFilter.ALL,
    val searchQuery: String = "",
    val readerState: ReaderState = ReaderState.Closed,
)

private data class SettingsState(
    val language: AppLanguage,
    val antiScreenshotEnabled: Boolean,
    val watermarkConfig: WatermarkConfig,
    val showHomeWatermarkDialog: Boolean,
    val showSettingsDialog: Boolean,
    val githubRepo: String,
    val updateCheckState: UpdateCheckState,
)

private data class LibraryFilterState(
    val dockTab: DockTab,
    val formatFilter: FormatFilter,
    val searchQuery: String,
)

class DocDockViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = DocDockDatabase.getInstance(application).recentDocumentDao()
    private val appPreferences = AppPreferences(application)
    private val documentEngine = DocumentEngine(application)
    private val watermarkExporter = WatermarkExporter(application)

    private val language = MutableStateFlow(appPreferences.loadLanguage())
    private val antiScreenshotEnabled = MutableStateFlow(appPreferences.loadAntiScreenshotEnabled())
    private val watermarkConfig = MutableStateFlow(appPreferences.loadWatermarkConfig())
    private val showHomeWatermarkDialog = MutableStateFlow(false)
    private val showSettingsDialog = MutableStateFlow(false)
    private val githubRepo = MutableStateFlow(appPreferences.loadGithubRepo())
    private val updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)

    private val dockTab = MutableStateFlow(DockTab.ALL)
    private val formatFilter = MutableStateFlow(FormatFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val readerState = MutableStateFlow<ReaderState>(ReaderState.Closed)

    private var activeSession: DocumentSession? = null
    private var pendingExportPassword: String? = null

    private val settingsFlow = combine(
        language,
        antiScreenshotEnabled,
        watermarkConfig,
        showHomeWatermarkDialog,
        showSettingsDialog,
    ) { lang, antiShot, wm, showWmDialog, showSettings ->
        SettingsState(
            language = lang,
            antiScreenshotEnabled = antiShot,
            watermarkConfig = wm,
            showHomeWatermarkDialog = showWmDialog,
            showSettingsDialog = showSettings,
            githubRepo = githubRepo.value,
            updateCheckState = updateCheckState.value,
        )
    }.combine(combine(githubRepo, updateCheckState) { repo, upd -> repo to upd }) { base, (repo, upd) ->
        base.copy(githubRepo = repo, updateCheckState = upd)
    }

    private val filterFlow = combine(
        dockTab,
        formatFilter,
        searchQuery,
    ) { tab, filter, query ->
        LibraryFilterState(tab, filter, query)
    }

    val uiState: StateFlow<DocDockUiState> = combine(
        dao.observeAll(),
        settingsFlow,
        filterFlow,
        readerState,
    ) { docs, settings, filters, reader ->
        val tabDocs = when (filters.dockTab) {
            DockTab.ALL -> docs
            DockTab.PINNED -> docs.filter { it.isPinned }
        }
        val formatDocs = when (filters.formatFilter) {
            FormatFilter.ALL -> tabDocs
            FormatFilter.PDF -> tabDocs.filter { it.extension.equals("pdf", ignoreCase = true) }
            FormatFilter.SPDF -> tabDocs.filter { it.extension.equals("spdf", ignoreCase = true) }
        }
        val trimmedQuery = filters.searchQuery.trim()
        val finalDocs = if (trimmedQuery.isEmpty()) {
            formatDocs
        } else {
            formatDocs.filter {
                it.displayName.contains(trimmedQuery, ignoreCase = true)
            }
        }
        DocDockUiState(
            language = settings.language,
            antiScreenshotEnabled = settings.antiScreenshotEnabled,
            watermarkConfig = settings.watermarkConfig,
            showHomeWatermarkDialog = settings.showHomeWatermarkDialog,
            showSettingsDialog = settings.showSettingsDialog,
            githubRepo = settings.githubRepo,
            updateCheckState = settings.updateCheckState,
            allDocuments = docs,
            filteredDocuments = finalDocs,
            latestDocument = docs.maxByOrNull { it.lastOpenedAt },
            dockTab = filters.dockTab,
            formatFilter = filters.formatFilter,
            searchQuery = filters.searchQuery,
            readerState = reader,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DocDockUiState(
            language = appPreferences.loadLanguage(),
            antiScreenshotEnabled = appPreferences.loadAntiScreenshotEnabled(),
            watermarkConfig = appPreferences.loadWatermarkConfig(),
            githubRepo = appPreferences.loadGithubRepo(),
        ),
    )

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.PERSIAN) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.PERSIAN
        }
        language.value = next
        appPreferences.saveLanguage(next)
    }

    fun toggleAntiScreenshot() {
        val next = !antiScreenshotEnabled.value
        antiScreenshotEnabled.value = next
        appPreferences.saveAntiScreenshotEnabled(next)
    }

    fun updateWatermarkConfig(config: WatermarkConfig) {
        watermarkConfig.value = config
        appPreferences.saveWatermarkConfig(config)
    }

    fun setHomeWatermarkDialogVisible(visible: Boolean) {
        showHomeWatermarkDialog.value = visible
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        showSettingsDialog.value = visible
        if (!visible && updateCheckState.value !is UpdateCheckState.Checking) {
            updateCheckState.value = UpdateCheckState.Idle
        }
    }

    fun updateGithubRepo(repo: String) {
        githubRepo.value = repo
        appPreferences.saveGithubRepo(repo)
    }

    fun checkForGithubUpdates() {
        if (updateCheckState.value is UpdateCheckState.Checking) return
        viewModelScope.launch {
            updateCheckState.value = UpdateCheckState.Checking(5)
            val result = GitHubUpdateChecker.checkLatestRelease(
                rawRepoInput = githubRepo.value,
                onProgress = { pct -> updateCheckState.value = UpdateCheckState.Checking(pct) },
            )
            updateCheckState.value = when (result) {
                UpdateCheckResult.RepoMissing -> UpdateCheckState.RepoMissing
                UpdateCheckResult.NotFound -> UpdateCheckState.NotFound
                UpdateCheckResult.NetworkError -> UpdateCheckState.NetworkError
                is UpdateCheckResult.Success -> UpdateCheckState.Result(result.release)
            }
        }
    }

    fun setDockTab(tab: DockTab) {
        dockTab.value = tab
    }

    fun setFormatFilter(filter: FormatFilter) {
        formatFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openDocument(
        uri: Uri,
        takePersistablePermission: Boolean = true,
        fallbackTitle: String? = null,
        password: String? = null,
    ) {
        viewModelScope.launch {
            if (takePersistablePermission) {
                runCatching {
                    getApplication<Application>().contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }

            closeActiveSession()
            readerState.value = ReaderState.Loading(displayName = fallbackTitle)

            when (val result = documentEngine.openUri(uri, password)) {
                is OpenDocumentResult.Success -> {
                    val session = result.session
                    activeSession = session
                    val existing = dao.getByUri(uri.toString())
                    val resumePage = (existing?.lastPageIndex ?: 0).coerceIn(0, (session.pageCount - 1).coerceAtLeast(0))
                    val now = System.currentTimeMillis()
                    dao.upsert(
                        RecentDocumentEntity(
                            uriString = uri.toString(),
                            displayName = session.metadata.displayName,
                            extension = session.metadata.format.name.lowercase(),
                            fileSizeBytes = session.metadata.fileSizeBytes,
                            pageCount = session.pageCount,
                            lastPageIndex = resumePage,
                            lastOpenedAt = now,
                            isPinned = existing?.isPinned ?: false,
                        )
                    )
                    readerState.value = ReaderState.Open(
                        session = session,
                        currentPage = resumePage,
                        initialScrollPage = resumePage,
                    )
                }

                is OpenDocumentResult.PasswordRequired -> {
                    readerState.value = ReaderState.PasswordPrompt(
                        uri = result.uri,
                        displayName = result.displayName,
                        isWrongPassword = result.isWrongPassword,
                    )
                }

                is OpenDocumentResult.Failure -> {
                    readerState.value = ReaderState.Error(
                        error = result.error,
                        failedUri = uri,
                    )
                }
            }
        }
    }

    fun closeReader() {
        closeActiveSession()
        pendingExportPassword = null
        readerState.value = ReaderState.Closed
    }

    fun onPageVisible(pageIndex: Int) {
        val current = readerState.value as? ReaderState.Open ?: return
        val clamped = pageIndex.coerceIn(0, (current.session.pageCount - 1).coerceAtLeast(0))
        if (clamped == current.currentPage) return

        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(currentPage = clamped) else state
        }
        viewModelScope.launch {
            dao.updateProgress(
                uriString = current.session.metadata.uri.toString(),
                pageIndex = clamped,
                openedAt = System.currentTimeMillis(),
            )
        }
    }

    fun toggleControls() {
        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(showControls = !state.showControls) else state
        }
    }

    fun cycleReadingMode() {
        readerState.update { state ->
            if (state is ReaderState.Open) {
                val nextMode = when (state.readingMode) {
                    ReadingMode.LIGHT -> ReadingMode.SEPIA
                    ReadingMode.SEPIA -> ReadingMode.DARK
                    ReadingMode.DARK -> ReadingMode.LIGHT
                }
                state.copy(readingMode = nextMode)
            } else {
                state
            }
        }
    }

    fun setInfoDialogVisible(visible: Boolean) {
        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(showInfoDialog = visible) else state
        }
    }

    fun setJumpDialogVisible(visible: Boolean) {
        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(showJumpDialog = visible) else state
        }
    }

    fun setReaderWatermarkDialogVisible(visible: Boolean) {
        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(showWatermarkDialog = visible) else state
        }
    }

    fun setExportSpdfDialogVisible(visible: Boolean) {
        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(showExportSpdfDialog = visible) else state
        }
    }

    fun setPendingExportPassword(password: String?) {
        pendingExportPassword = password?.takeIf { it.isNotEmpty() }
    }

    fun exportEncryptedSpdf(targetUri: Uri) {
        val openState = readerState.value as? ReaderState.Open ?: return
        val passwordToUse = pendingExportPassword
        pendingExportPassword = null

        viewModelScope.launch {
            readerState.update { state ->
                if (state is ReaderState.Open) {
                    state.copy(
                        exportStatus = ExportStatus.EXPORTING,
                        showExportSpdfDialog = false,
                        showWatermarkDialog = false,
                    )
                } else {
                    state
                }
            }
            val success = watermarkExporter.exportEncryptedSpdf(
                session = openState.session,
                targetUri = targetUri,
                watermark = watermarkConfig.value,
                password = passwordToUse,
            )
            readerState.update { state ->
                if (state is ReaderState.Open) {
                    state.copy(
                        exportStatus = if (success) ExportStatus.SUCCESS else ExportStatus.FAILED,
                    )
                } else {
                    state
                }
            }
        }
    }

    fun clearExportStatus() {
        readerState.update { state ->
            if (state is ReaderState.Open) state.copy(exportStatus = ExportStatus.IDLE) else state
        }
    }

    fun togglePin(document: RecentDocumentEntity) {
        viewModelScope.launch {
            dao.setPinned(document.uriString, !document.isPinned)
        }
    }

    fun removeDocument(document: RecentDocumentEntity) {
        viewModelScope.launch {
            dao.deleteByUri(document.uriString)
        }
    }

    private fun closeActiveSession() {
        activeSession?.let { runCatching { it.close() } }
        activeSession = null
    }

    override fun onCleared() {
        closeActiveSession()
        super.onCleared()
    }
}
