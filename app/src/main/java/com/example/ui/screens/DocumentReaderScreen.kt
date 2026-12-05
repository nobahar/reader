package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.pdf.DocumentError
import com.example.pdf.DocumentSession
import com.example.pdf.WatermarkConfig
import com.example.ui.ExportStatus
import com.example.ui.ReaderSearchState
import com.example.ui.ReaderState
import com.example.ui.ReadingMode
import com.example.ui.components.FormatBadge
import com.example.ui.components.WatermarkOverlay
import com.example.ui.components.WatermarkSettingsDialog
import com.example.ui.components.formatFileSizeLocalized
import com.example.ui.components.localizeDigits
import com.example.ui.theme.SpdfEmerald
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun DocumentReaderScreen(
    readerState: ReaderState,
    language: AppLanguage,
    antiScreenshotEnabled: Boolean,
    watermarkConfig: WatermarkConfig,
    onClose: () -> Unit,
    onPickAnotherFile: () -> Unit,
    onUnlockSpdfWithPassword: (Uri, String) -> Unit,
    onPageVisible: (Int) -> Unit,
    onToggleControls: () -> Unit,
    onCycleReadingMode: () -> Unit,
    onShowInfoDialog: (Boolean) -> Unit,
    onShowJumpDialog: (Boolean) -> Unit,
    onShowWatermarkDialog: (Boolean) -> Unit,
    onShowExportSpdfDialog: (Boolean) -> Unit,
    onUpdateWatermarkConfig: (WatermarkConfig) -> Unit,
    onConfirmExportEncryptedSpdf: (optionalPassword: String?, suggestedFileName: String) -> Unit,
    onClearExportStatus: () -> Unit,
    onShareCurrent: () -> Unit,
    onToggleSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSetSearchExpanded: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNavigateSearchMatch: (Int) -> Unit,
    onSelectSearchMatch: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = true) {
        val openState = readerState as? ReaderState.Open
        if (openState?.searchState?.isVisible == true) {
            onCloseSearch()
        } else {
            onClose()
        }
    }

    when (readerState) {
        ReaderState.Closed -> Unit
        is ReaderState.Loading -> {
            ReaderLoadingView(
                displayName = readerState.displayName,
                onBack = onClose,
                modifier = modifier,
            )
        }

        is ReaderState.PasswordPrompt -> {
            SpdfPasswordPromptView(
                displayName = readerState.displayName,
                isWrongPassword = readerState.isWrongPassword,
                onUnlock = { password -> onUnlockSpdfWithPassword(readerState.uri, password) },
                onBack = onClose,
                modifier = modifier,
            )
        }

        is ReaderState.Error -> {
            ReaderErrorView(
                error = readerState.error,
                onBack = onClose,
                onPickAnotherFile = onPickAnotherFile,
                modifier = modifier,
            )
        }

        is ReaderState.Open -> {
            ReaderOpenContent(
                state = readerState,
                language = language,
                antiScreenshotEnabled = antiScreenshotEnabled || readerState.session.isEncryptedSpdf,
                watermarkConfig = watermarkConfig,
                onClose = onClose,
                onPageVisible = onPageVisible,
                onToggleControls = onToggleControls,
                onCycleReadingMode = onCycleReadingMode,
                onShowInfoDialog = onShowInfoDialog,
                onShowJumpDialog = onShowJumpDialog,
                onShowWatermarkDialog = onShowWatermarkDialog,
                onShowExportSpdfDialog = onShowExportSpdfDialog,
                onUpdateWatermarkConfig = onUpdateWatermarkConfig,
                onConfirmExportEncryptedSpdf = onConfirmExportEncryptedSpdf,
                onClearExportStatus = onClearExportStatus,
                onShareCurrent = onShareCurrent,
                onToggleSearch = onToggleSearch,
                onCloseSearch = onCloseSearch,
                onSetSearchExpanded = onSetSearchExpanded,
                onSearchQueryChange = onSearchQueryChange,
                onNavigateSearchMatch = onNavigateSearchMatch,
                onSelectSearchMatch = onSelectSearchMatch,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun ReaderOpenContent(
    state: ReaderState.Open,
    language: AppLanguage,
    antiScreenshotEnabled: Boolean,
    watermarkConfig: WatermarkConfig,
    onClose: () -> Unit,
    onPageVisible: (Int) -> Unit,
    onToggleControls: () -> Unit,
    onCycleReadingMode: () -> Unit,
    onShowInfoDialog: (Boolean) -> Unit,
    onShowJumpDialog: (Boolean) -> Unit,
    onShowWatermarkDialog: (Boolean) -> Unit,
    onShowExportSpdfDialog: (Boolean) -> Unit,
    onUpdateWatermarkConfig: (WatermarkConfig) -> Unit,
    onConfirmExportEncryptedSpdf: (optionalPassword: String?, suggestedFileName: String) -> Unit,
    onClearExportStatus: () -> Unit,
    onShareCurrent: () -> Unit,
    onToggleSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSetSearchExpanded: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNavigateSearchMatch: (Int) -> Unit,
    onSelectSearchMatch: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = state.session
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.initialScrollPage)
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val exportSuccessText = stringResource(R.string.spdf_export_success)
    val exportFailedText = stringResource(R.string.spdf_export_failed)

    LaunchedEffect(state.exportStatus) {
        when (state.exportStatus) {
            ExportStatus.SUCCESS -> {
                snackbarHostState.showSnackbar(exportSuccessText)
                onClearExportStatus()
            }
            ExportStatus.FAILED -> {
                snackbarHostState.showSnackbar(exportFailedText)
                onClearExportStatus()
            }
            else -> Unit
        }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(state.searchState.scrollTrigger) {
        val search = state.searchState
        val activeMatch = search.matches.getOrNull(search.activeMatchIndex)
        if (search.scrollTrigger > 0 && activeMatch != null) {
            scale = 1f
            offset = Offset.Zero
            listState.animateScrollToItem(activeMatch.pageIndex)
        }
    }

    val visiblePageIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }

    LaunchedEffect(visiblePageIndex) {
        onPageVisible(visiblePageIndex)
    }

    val canvasBackground = when (state.readingMode) {
        ReadingMode.LIGHT -> Color(0xFFE7E2D8)
        ReadingMode.SEPIA -> Color(0xFFE6D9C2)
        ReadingMode.DARK -> Color(0xFF101317)
    }

    val pageColorFilter = remember(state.readingMode) {
        when (state.readingMode) {
            ReadingMode.LIGHT -> null
            ReadingMode.SEPIA -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f, 0f, 0f, 8f,
                        0f, 0.91f, 0f, 0f, 4f,
                        0f, 0f, 0.80f, 0f, -4f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
            ReadingMode.DARK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.90f, 0f, 0f, 0f, 240f,
                        0f, -0.90f, 0f, 0f, 236f,
                        0f, 0f, -0.88f, 0f, 228f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBackground),
    ) {
        val density = LocalDensity.current
        val containerWidthPx = with(density) { maxWidth.roundToPx() }
        val containerHeightPx = with(density) { maxHeight.roundToPx() }
        val renderWidthPx = (containerWidthPx.coerceAtMost(1400) * 1.35f).roundToInt()

        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            val newScale = (scale * zoomChange).coerceIn(1f, 3.5f)
            scale = newScale
            if (newScale > 1.02f) {
                val maxPanX = (containerWidthPx * (newScale - 1f)) / 2f
                val maxPanY = (containerHeightPx * (newScale - 1f)) / 2f
                offset = Offset(
                    x = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                    y = (offset.y + panChange.y).coerceIn(-maxPanY, maxPanY),
                )
            } else {
                offset = Offset.Zero
            }
        }

        val activeMatchPage = state.searchState.matches.getOrNull(state.searchState.activeMatchIndex)?.pageIndex

        val topPadding = when {
            state.searchState.isVisible && state.searchState.isExpanded && state.searchState.matches.isNotEmpty() -> 240.dp
            state.searchState.isVisible && state.searchState.isExpanded -> 168.dp
            state.searchState.isVisible -> 128.dp
            else -> 88.dp
        }

        LazyColumn(
            state = listState,
            userScrollEnabled = scale <= 1.05f,
            contentPadding = PaddingValues(
                top = topPadding,
                bottom = 112.dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .transformable(
                    state = transformState,
                    lockRotationOnZoomPan = true,
                )
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onToggleControls() },
                        onDoubleTap = {
                            if (scale > 1.15f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.1f
                            }
                        },
                    )
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            items(
                count = session.pageCount,
                key = { pageIndex -> "${session.metadata.uri}_$pageIndex" },
            ) { pageIndex ->
                DocumentPageCard(
                    session = session,
                    pageIndex = pageIndex,
                    targetWidthPx = renderWidthPx,
                    colorFilter = pageColorFilter,
                    watermarkConfig = watermarkConfig,
                    isDarkSurface = state.readingMode == ReadingMode.DARK,
                    isSearchMatchedPage = state.searchState.isVisible && activeMatchPage == pageIndex,
                    language = language,
                )
            }
        }

        // Top Floating Reader Toolbar + Search Panel
        AnimatedVisibility(
            visible = state.showControls || state.searchState.isVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(
                modifier = Modifier.widthIn(max = 760.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedVisibility(visible = state.showControls || state.searchState.isExpanded) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                            ) {
                                Text(
                                    text = session.metadata.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FormatBadge(format = session.metadata.format)
                                    if (antiScreenshotEnabled) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = stringResource(R.string.anti_screenshot_badge_on),
                                            tint = SpdfEmerald,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onToggleSearch,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.reader_search_cd),
                                    tint = if (state.searchState.isVisible) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }

                            IconButton(
                                enabled = state.exportStatus != ExportStatus.EXPORTING,
                                onClick = { onShowExportSpdfDialog(true) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reader_download_spdf_button"),
                            ) {
                                if (state.exportStatus == ExportStatus.EXPORTING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = stringResource(R.string.action_download_spdf),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            IconButton(
                                onClick = onShareCurrent,
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                )
                            }

                            IconButton(
                                onClick = { onShowInfoDialog(true) },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = stringResource(R.string.action_info),
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = state.searchState.isVisible) {
                    ReaderSearchPanel(
                        searchState = state.searchState,
                        isSearchSupported = session.isTextSearchSupported,
                        language = language,
                        onQueryChange = onSearchQueryChange,
                        onPrevMatch = { onNavigateSearchMatch(-1) },
                        onNextMatch = { onNavigateSearchMatch(1) },
                        onSelectMatch = onSelectSearchMatch,
                        onExpandSearch = { onSetSearchExpanded(true) },
                        onCollapseSearch = { onSetSearchExpanded(false) },
                        onCloseSearch = onCloseSearch,
                    )
                }
            }
        }

        // Bottom Floating Reader Dock
        AnimatedVisibility(
            visible = state.showControls,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 8.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.widthIn(max = 560.dp),
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        enabled = state.currentPage > 0,
                        onClick = {
                            val prev = (state.currentPage - 1).coerceAtLeast(0)
                            coroutineScope.launch { listState.animateScrollToItem(prev) }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (language == AppLanguage.PERSIAN) {
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight
                            } else {
                                Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                            },
                            contentDescription = null,
                        )
                    }

                    Surface(
                        onClick = { onShowJumpDialog(true) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("reader_page_pill"),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.page_progress_format,
                                state.currentPage + 1,
                                session.pageCount,
                            ).localizeDigits(language),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }

                    IconButton(
                        enabled = state.currentPage < session.pageCount - 1,
                        onClick = {
                            val next = (state.currentPage + 1).coerceAtMost(session.pageCount - 1)
                            coroutineScope.launch { listState.animateScrollToItem(next) }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = if (language == AppLanguage.PERSIAN) {
                                Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                            } else {
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight
                            },
                            contentDescription = null,
                        )
                    }

                    IconButton(
                        onClick = onToggleSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bottom_reader_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.reader_search_cd),
                            tint = if (state.searchState.isVisible) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    IconButton(
                        onClick = { onShowWatermarkDialog(true) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_watermark_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrandingWatermark,
                            contentDescription = stringResource(R.string.watermark_title),
                            tint = if (watermarkConfig.enabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    IconButton(
                        onClick = onCycleReadingMode,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_theme_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = when (state.readingMode) {
                                ReadingMode.LIGHT -> stringResource(R.string.reader_mode_light)
                                ReadingMode.SEPIA -> stringResource(R.string.reader_mode_sepia)
                                ReadingMode.DARK -> stringResource(R.string.reader_mode_dark)
                            },
                        )
                    }

                    if (scale > 1.05f) {
                        IconButton(
                            onClick = {
                                scale = 1f
                                offset = Offset.Zero
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomOutMap,
                                contentDescription = stringResource(R.string.reader_zoom_reset),
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp),
        )
    }

    if (state.showJumpDialog) {
        JumpToPageDialog(
            currentPage = state.currentPage,
            pageCount = session.pageCount,
            language = language,
            onDismiss = { onShowJumpDialog(false) },
            onJump = { targetIndex ->
                onShowJumpDialog(false)
                coroutineScope.launch {
                    listState.scrollToItem(targetIndex)
                }
            },
        )
    }

    if (state.showInfoDialog) {
        DocumentInfoDialog(
            session = session,
            language = language,
            onDismiss = { onShowInfoDialog(false) },
        )
    }

    if (state.showWatermarkDialog) {
        WatermarkSettingsDialog(
            config = watermarkConfig,
            language = language,
            canExportSpdf = true,
            isExporting = state.exportStatus == ExportStatus.EXPORTING,
            onConfigChange = onUpdateWatermarkConfig,
            onExportSpdfClick = {
                onShowWatermarkDialog(false)
                onShowExportSpdfDialog(true)
            },
            onDismiss = { onShowWatermarkDialog(false) },
        )
    }

    if (state.showExportSpdfDialog) {
        val baseName = session.metadata.displayName.substringBeforeLast('.')
        val suggestedName = "${baseName}_protected.spdf"
        ExportEncryptedSpdfDialog(
            suggestedFileName = suggestedName,
            onConfirmDownload = { password ->
                onConfirmExportEncryptedSpdf(password, suggestedName)
            },
            onDismiss = { onShowExportSpdfDialog(false) },
        )
    }
}

@Composable
private fun ExportEncryptedSpdfDialog(
    suggestedFileName: String,
    onConfirmDownload: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(R.string.spdf_export_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.spdf_export_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.spdf_password_optional_label)) },
                    supportingText = { Text(stringResource(R.string.spdf_password_optional_hint)) },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_spdf_password_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDownload(password.takeIf { it.isNotEmpty() }) },
                modifier = Modifier.testTag("confirm_export_spdf_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.spdf_export_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.reader_cancel))
            }
        },
    )
}

@Composable
private fun SpdfPasswordPromptView(
    displayName: String,
    isWrongPassword: Boolean,
    onUnlock: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = SpdfEmerald,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.spdf_unlock_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.spdf_unlock_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.spdf_password_label)) },
                    isError = isWrongPassword,
                    supportingText = if (isWrongPassword) {
                        { Text(stringResource(R.string.spdf_wrong_password)) }
                    } else null,
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlock_spdf_password_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(stringResource(R.string.reader_cancel))
                    }
                    Button(
                        enabled = password.isNotEmpty(),
                        onClick = { onUnlock(password) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("unlock_spdf_button"),
                    ) {
                        Text(stringResource(R.string.spdf_unlock_button))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderSearchPanel(
    searchState: ReaderSearchState,
    isSearchSupported: Boolean,
    language: AppLanguage,
    onQueryChange: (String) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onSelectMatch: (Int) -> Unit,
    onExpandSearch: () -> Unit,
    onCollapseSearch: () -> Unit,
    onCloseSearch: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    if (!searchState.isExpanded) {
        val activeMatch = searchState.matches.getOrNull(searchState.activeMatchIndex)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 8.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reader_search_collapsed_bar"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onExpandSearch() }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (activeMatch != null) {
                            stringResource(
                                R.string.reader_search_collapsed_summary,
                                searchState.query,
                                (searchState.activeMatchIndex + 1).localizeDigits(language),
                                searchState.matches.size.localizeDigits(language),
                                (activeMatch.pageIndex + 1).localizeDigits(language),
                            )
                        } else {
                            searchState.query
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (searchState.matches.size > 1) {
                    IconButton(
                        onClick = onPrevMatch,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.reader_search_prev),
                        )
                    }
                    IconButton(
                        onClick = onNextMatch,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.reader_search_next),
                        )
                    }
                }

                IconButton(
                    onClick = onExpandSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reader_search_expand_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.reader_search_expand),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }

                IconButton(
                    onClick = onCloseSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reader_search_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_clear_search),
                    )
                }
            }
        }
        return
    }

    LaunchedEffect(searchState.isExpanded) {
        if (searchState.isExpanded) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = searchState.query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.reader_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = {
                            if (searchState.query.isNotEmpty()) {
                                onQueryChange("")
                            } else {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onCloseSearch()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            if (searchState.matches.isNotEmpty()) {
                                onSelectMatch(searchState.activeMatchIndex)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .testTag("reader_search_input"),
                )

                if (searchState.matches.isNotEmpty()) {
                    IconButton(
                        onClick = onPrevMatch,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.reader_search_prev),
                        )
                    }
                    IconButton(
                        onClick = onNextMatch,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.reader_search_next),
                        )
                    }
                }
            }

            if (!isSearchSupported) {
                Text(
                    text = stringResource(R.string.reader_search_not_searchable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else if (searchState.isSearching) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.reader_search_indexing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (searchState.query.isNotBlank() && searchState.matches.isEmpty()) {
                Text(
                    text = stringResource(
                        if (searchState.hasSelectableText) {
                            R.string.reader_search_no_results
                        } else {
                            R.string.reader_search_scanned_pdf
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (searchState.hasSelectableText) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                )
            } else if (searchState.matches.isNotEmpty()) {
                val activeMatch = searchState.matches.getOrNull(searchState.activeMatchIndex)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (activeMatch != null) {
                        Text(
                            text = stringResource(
                                R.string.reader_search_counter,
                                (searchState.activeMatchIndex + 1).localizeDigits(language),
                                searchState.matches.size.localizeDigits(language),
                                (activeMatch.pageIndex + 1).localizeDigits(language),
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onCollapseSearch()
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("reader_search_collapse_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandLess,
                            contentDescription = stringResource(R.string.reader_search_collapse),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val highlightBg = MaterialTheme.colorScheme.primaryContainer
                val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 116.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    itemsIndexed(searchState.matches) { idx, match ->
                        val isActive = idx == searchState.activeMatchIndex
                        val annotatedSnippet = remember(match, highlightBg, highlightFg) {
                            buildAnnotatedString {
                                val text = match.snippet
                                val s = match.highlightStart.coerceIn(0, text.length)
                                val e = match.highlightEnd.coerceIn(s, text.length)
                                append(text.substring(0, s))
                                withStyle(
                                    SpanStyle(
                                        background = highlightBg,
                                        color = highlightFg,
                                        fontWeight = FontWeight.Bold,
                                    )
                                ) {
                                    append(text.substring(s, e))
                                }
                                append(text.substring(e))
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = if (isActive) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    onSelectMatch(idx)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.reader_search_page_badge,
                                            (match.pageIndex + 1).localizeDigits(language),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = annotatedSnippet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentPageCard(
    session: DocumentSession,
    pageIndex: Int,
    targetWidthPx: Int,
    colorFilter: ColorFilter?,
    watermarkConfig: WatermarkConfig,
    isDarkSurface: Boolean,
    isSearchMatchedPage: Boolean,
    language: AppLanguage,
) {
    val aspectRatio by produceState(initialValue = 0.707f, session, pageIndex) {
        value = session.getPageAspectRatio(pageIndex)
    }
    val renderedBitmap by produceState<Bitmap?>(initialValue = null, session, pageIndex, targetWidthPx) {
        value = session.renderPage(pageIndex, targetWidthPx)
    }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = if (isSearchMatchedPage) {
            BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
        } else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSearchMatchedPage) 6.dp else 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 820.dp)
            .aspectRatio(aspectRatio.coerceIn(0.35f, 2.5f)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = renderedBitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_page_image, pageIndex + 1),
                    contentScale = ContentScale.Fit,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                    )
                }
            }

            WatermarkOverlay(
                config = watermarkConfig,
                isDarkSurface = isDarkSurface,
                modifier = Modifier.fillMaxSize(),
            )

            if (isSearchMatchedPage) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.reader_search_match_page_banner,
                            (pageIndex + 1).localizeDigits(language),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun JumpToPageDialog(
    currentPage: Int,
    pageCount: Int,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit,
) {
    var selectedPage by remember(currentPage) { mutableIntStateOf(currentPage + 1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.reader_jump_page),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.page_progress_format,
                        selectedPage,
                        pageCount,
                    ).localizeDigits(language),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (pageCount > 1) {
                    Slider(
                        value = selectedPage.toFloat(),
                        onValueChange = { selectedPage = it.roundToInt().coerceIn(1, pageCount) },
                        valueRange = 1f..pageCount.toFloat(),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onJump((selectedPage - 1).coerceIn(0, pageCount - 1)) }) {
                Text(stringResource(R.string.reader_jump_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.reader_cancel))
            }
        },
    )
}

@Composable
private fun DocumentInfoDialog(
    session: DocumentSession,
    language: AppLanguage,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.action_info),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoRow(
                    label = stringResource(R.string.info_file_name),
                    value = session.metadata.displayName,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.info_format),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FormatBadge(format = session.metadata.format)
                }
                if (session.isEncryptedSpdf) {
                    Text(
                        text = stringResource(R.string.spdf_aes_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = SpdfEmerald,
                    )
                } else if (session.isZipSpdfContainer) {
                    Text(
                        text = stringResource(R.string.spdf_container_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                InfoRow(
                    label = stringResource(R.string.info_pages),
                    value = stringResource(R.string.pages_count_format, session.pageCount).localizeDigits(language),
                )
                InfoRow(
                    label = stringResource(R.string.info_size),
                    value = formatFileSizeLocalized(session.metadata.fileSizeBytes, language),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_back))
            }
        },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ReaderLoadingView(
    displayName: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .minimumInteractiveComponentSize(),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp),
        ) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.reader_loading),
                style = MaterialTheme.typography.titleMedium,
            )
            if (!displayName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ReaderErrorView(
    error: DocumentError,
    onBack: () -> Unit,
    onPickAnotherFile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messageRes = when (error) {
        DocumentError.UNSUPPORTED_FORMAT -> R.string.error_unsupported_extension
        DocumentError.PASSWORD_PROTECTED -> R.string.error_password_protected
        DocumentError.CORRUPT_OR_UNREADABLE -> R.string.error_open_failed
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(stringResource(R.string.action_back))
                    }
                    Button(
                        onClick = onPickAnotherFile,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_pick_another))
                    }
                }
            }
        }
    }
}
