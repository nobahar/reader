package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.RecentDocumentEntity
import com.example.pdf.DocumentFormat
import com.example.pdf.WatermarkConfig
import com.example.ui.DocDockUiState
import com.example.ui.DockTab
import com.example.ui.FormatFilter
import com.example.ui.components.FormatBadge
import com.example.ui.components.SettingsDialog
import com.example.ui.components.WatermarkSettingsDialog
import com.example.ui.components.formatFileSizeLocalized
import com.example.ui.components.localizeDigits
import com.example.ui.theme.BookmarkAmber
import com.example.ui.theme.PdfCrimson
import com.example.ui.theme.PdfCrimsonContainer
import com.example.ui.theme.SpdfEmerald
import com.example.ui.theme.SpdfEmeraldContainer
import kotlinx.coroutines.launch

@Composable
fun DockHomeScreen(
    uiState: DocDockUiState,
    onPickFileClick: () -> Unit,
    onOpenRecent: (RecentDocumentEntity) -> Unit,
    onTogglePin: (RecentDocumentEntity) -> Unit,
    onShareDocument: (RecentDocumentEntity) -> Unit,
    onRemoveDocument: (RecentDocumentEntity) -> Unit,
    onSelectDockTab: (DockTab) -> Unit,
    onSelectFormatFilter: (FormatFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleAntiScreenshot: () -> Unit,
    onOpenWatermarkDialog: () -> Unit,
    onCloseWatermarkDialog: () -> Unit,
    onUpdateWatermarkConfig: (WatermarkConfig) -> Unit,
    onOpenSettingsDialog: () -> Unit,
    onCloseSettingsDialog: () -> Unit,
    onGithubRepoChange: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val antiShotEnabledMsg = stringResource(R.string.anti_screenshot_enabled_msg)
    val antiShotDisabledMsg = stringResource(R.string.anti_screenshot_disabled_msg)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
        ) {
            EditorialHeader(
                language = uiState.language,
                antiScreenshotEnabled = uiState.antiScreenshotEnabled,
                watermarkEnabled = uiState.watermarkConfig.enabled,
                onToggleLanguage = onToggleLanguage,
                onToggleAntiScreenshot = {
                    val willEnable = !uiState.antiScreenshotEnabled
                    onToggleAntiScreenshot()
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            if (willEnable) antiShotEnabledMsg else antiShotDisabledMsg
                        )
                    }
                },
                onOpenWatermarkDialog = onOpenWatermarkDialog,
                onOpenSettingsDialog = onOpenSettingsDialog,
            )

            if (uiState.allDocuments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 110.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyDockHeroCard(
                        antiScreenshotEnabled = uiState.antiScreenshotEnabled,
                        watermarkEnabled = uiState.watermarkConfig.enabled,
                        onPickFileClick = onPickFileClick,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 6.dp,
                        bottom = 128.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val latest = uiState.latestDocument
                    if (latest != null && uiState.dockTab == DockTab.ALL && uiState.searchQuery.isBlank()) {
                        item(key = "featured_resume") {
                            ContinueReadingCard(
                                document = latest,
                                language = uiState.language,
                                onClick = { onOpenRecent(latest) },
                            )
                        }
                    }

                    item(key = "search_and_filters") {
                        SearchAndFormatFilters(
                            searchQuery = uiState.searchQuery,
                            formatFilter = uiState.formatFilter,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectFormatFilter = onSelectFormatFilter,
                        )
                    }

                    item(key = "section_title") {
                        Text(
                            text = if (uiState.dockTab == DockTab.PINNED) {
                                stringResource(R.string.tab_pinned)
                            } else {
                                stringResource(R.string.recent_documents)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                        )
                    }

                    if (uiState.filteredDocuments.isEmpty()) {
                        item(key = "filtered_empty") {
                            FilteredEmptyMessage(
                                isPinnedTab = uiState.dockTab == DockTab.PINNED,
                            )
                        }
                    } else {
                        items(
                            items = uiState.filteredDocuments,
                            key = { it.uriString },
                        ) { document ->
                            DocumentDockCard(
                                document = document,
                                language = uiState.language,
                                isContentMatch = document.uriString in uiState.contentMatchedUris,
                                onClick = { onOpenRecent(document) },
                                onTogglePin = { onTogglePin(document) },
                                onShare = { onShareDocument(document) },
                                onRemove = { onRemoveDocument(document) },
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
                .padding(bottom = 88.dp),
        )

        FloatingDocumentDock(
            activeTab = uiState.dockTab,
            onSelectTab = onSelectDockTab,
            onOpenFileClick = onPickFileClick,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }

    if (uiState.showHomeWatermarkDialog) {
        WatermarkSettingsDialog(
            config = uiState.watermarkConfig,
            language = uiState.language,
            canExportSpdf = false,
            isExporting = false,
            onConfigChange = onUpdateWatermarkConfig,
            onExportSpdfClick = {},
            onDismiss = onCloseWatermarkDialog,
        )
    }

    if (uiState.showSettingsDialog) {
        SettingsDialog(
            language = uiState.language,
            antiScreenshotEnabled = uiState.antiScreenshotEnabled,
            githubRepo = uiState.githubRepo,
            updateState = uiState.updateCheckState,
            onToggleLanguage = onToggleLanguage,
            onToggleAntiScreenshot = onToggleAntiScreenshot,
            onOpenWatermarkSettings = onOpenWatermarkDialog,
            onGithubRepoChange = onGithubRepoChange,
            onCheckForUpdates = onCheckForUpdates,
            onOpenReleaseUrl = onOpenReleaseUrl,
            onDismiss = onCloseSettingsDialog,
        )
    }
}

@Composable
private fun EditorialHeader(
    language: AppLanguage,
    antiScreenshotEnabled: Boolean,
    watermarkEnabled: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleAntiScreenshot: () -> Unit,
    onOpenWatermarkDialog: () -> Unit,
    onOpenSettingsDialog: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(46.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_sayan_logo),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                onClick = onToggleAntiScreenshot,
                shape = RoundedCornerShape(14.dp),
                color = if (antiScreenshotEnabled) {
                    SpdfEmeraldContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_anti_screenshot_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (antiScreenshotEnabled) Icons.Rounded.VerifiedUser else Icons.Rounded.Security,
                        contentDescription = stringResource(R.string.anti_screenshot_cd),
                        tint = if (antiScreenshotEnabled) SpdfEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                onClick = onOpenWatermarkDialog,
                shape = RoundedCornerShape(14.dp),
                color = if (watermarkEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_watermark_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrandingWatermark,
                        contentDescription = stringResource(R.string.watermark_title),
                        tint = if (watermarkEnabled) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                onClick = onToggleLanguage,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("language_switch_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = stringResource(R.string.cd_language_switch),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (language == AppLanguage.PERSIAN) {
                            stringResource(R.string.language_short_en)
                        } else {
                            stringResource(R.string.language_short_fa)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Surface(
                onClick = onOpenSettingsDialog,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_settings_button"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.settings_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyDockHeroCard(
    antiScreenshotEnabled: Boolean,
    watermarkEnabled: Boolean,
    onPickFileClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_doc_empty_state),
                contentDescription = stringResource(R.string.cd_empty_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(20.dp)),
            )

            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FormatBadge(format = DocumentFormat.PDF)
                FormatBadge(format = DocumentFormat.SPDF)
                if (antiScreenshotEnabled) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpdfEmeraldContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.anti_screenshot_badge_on),
                            style = MaterialTheme.typography.labelSmall,
                            color = SpdfEmerald,
                        )
                    }
                }
                if (watermarkEnabled) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.watermark_badge_active),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.empty_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.empty_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onPickFileClick,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("empty_open_file_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.dock_open_hint),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    document: RecentDocumentEntity,
    language: AppLanguage,
    onClick: () -> Unit,
) {
    val format = if (document.extension.equals("spdf", ignoreCase = true)) {
        DocumentFormat.SPDF
    } else {
        DocumentFormat.PDF
    }
    val progress = if (document.pageCount > 0) {
        ((document.lastPageIndex + 1).toFloat() / document.pageCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("continue_reading_card"),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.continue_reading),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                FormatBadge(format = format)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = document.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            R.string.page_progress_format,
                            document.lastPageIndex + 1,
                            document.pageCount,
                        ).localizeDigits(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.continue_reading),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }
    }
}

@Composable
private fun SearchAndFormatFilters(
    searchQuery: String,
    formatFilter: FormatFilter,
    onSearchQueryChange: (String) -> Unit,
    onSelectFormatFilter: (FormatFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.search_placeholder),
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
                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear_search),
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("search_documents_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(
                FormatFilter.ALL to stringResource(R.string.filter_all),
                FormatFilter.PDF to stringResource(R.string.filter_pdf),
                FormatFilter.SPDF to stringResource(R.string.filter_spdf),
            )
            filters.forEach { (filter, label) ->
                val selected = formatFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFormatFilter(filter) },
                    label = {
                        Text(
                            text = label,
                            style = if (filter == FormatFilter.ALL) {
                                MaterialTheme.typography.labelLarge
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun DocumentDockCard(
    document: RecentDocumentEntity,
    language: AppLanguage,
    isContentMatch: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
) {
    val isSpdf = document.extension.equals("spdf", ignoreCase = true)
    val format = if (isSpdf) DocumentFormat.SPDF else DocumentFormat.PDF
    val badgeBg = if (isSpdf) SpdfEmeraldContainer else PdfCrimsonContainer
    val badgeInk = if (isSpdf) SpdfEmerald else PdfCrimson

    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("document_card_${document.displayName}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = format.badge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = badgeInk,
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.page_progress_format,
                            document.lastPageIndex + 1,
                            document.pageCount,
                        ).localizeDigits(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        text = formatFileSizeLocalized(document.fileSizeBytes, language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isContentMatch) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpdfEmeraldContainer)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.dock_content_match_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = SpdfEmerald,
                        )
                    }
                }
            }

            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = if (document.isPinned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = stringResource(R.string.cd_toggle_pin),
                    tint = if (document.isPinned) BookmarkAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_actions),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_share)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_remove)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilteredEmptyMessage(isPinnedTab: Boolean) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = if (isPinnedTab) Icons.Rounded.BookmarkBorder else Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(
                    if (isPinnedTab) R.string.empty_pinned_title else R.string.empty_search_title
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(
                    if (isPinnedTab) R.string.empty_pinned_description else R.string.empty_search_description
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FloatingDocumentDock(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    onOpenFileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.widthIn(max = 560.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DockTabPill(
                label = stringResource(R.string.tab_all),
                selected = activeTab == DockTab.ALL,
                icon = Icons.Rounded.Description,
                onClick = { onSelectTab(DockTab.ALL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_tab_all"),
            )

            DockTabPill(
                label = stringResource(R.string.tab_pinned),
                selected = activeTab == DockTab.PINNED,
                icon = if (activeTab == DockTab.PINNED) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                onClick = { onSelectTab(DockTab.PINNED) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_tab_pinned"),
            )

            Button(
                onClick = onOpenFileClick,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dock_open_file_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(R.string.cd_open_file),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.dock_open_file),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DockTabPill(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
