package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppLanguage
import com.example.data.GitHubReleaseInfo
import com.example.ui.UpdateCheckState
import com.example.ui.theme.SpdfEmerald
import com.example.ui.theme.SpdfEmeraldContainer

@Composable
fun SettingsDialog(
    language: AppLanguage,
    antiScreenshotEnabled: Boolean,
    githubRepo: String,
    updateState: UpdateCheckState,
    onToggleLanguage: () -> Unit,
    onToggleAntiScreenshot: () -> Unit,
    onOpenWatermarkSettings: () -> Unit,
    onGithubRepoChange: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Language switcher row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.settings_language_label),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("settings_language_button"),
                    ) {
                        Text(
                            text = if (language == AppLanguage.PERSIAN) "فارسی / EN" else "English / فا",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                // Anti-Screenshot toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = SpdfEmerald,
                        )
                        Text(
                            text = stringResource(R.string.settings_anti_screenshot_label),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Switch(
                        checked = antiScreenshotEnabled,
                        onCheckedChange = { onToggleAntiScreenshot() },
                        modifier = Modifier.testTag("settings_anti_screenshot_switch"),
                    )
                }

                // Watermark settings button
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenWatermarkSettings()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_watermark_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrandingWatermark,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_watermark_button))
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                // GitHub Updates Section
                Text(
                    text = stringResource(
                        R.string.settings_version_format,
                        BuildConfig.VERSION_NAME,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                OutlinedTextField(
                    value = githubRepo,
                    onValueChange = onGithubRepoChange,
                    label = { Text(stringResource(R.string.settings_github_repo_label)) },
                    placeholder = { Text(stringResource(R.string.settings_github_repo_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_github_repo_input"),
                )

                Button(
                    enabled = updateState !is UpdateCheckState.Checking,
                    onClick = onCheckForUpdates,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_check_update_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_check_update))
                }

                when (updateState) {
                    UpdateCheckState.Idle -> Unit
                    is UpdateCheckState.Checking -> {
                        val pct = updateState.progressPercent.coerceIn(0, 100)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.settings_checking_progress,
                                    pct.localizeDigits(language),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }

                    UpdateCheckState.RepoMissing -> {
                        StatusNoteText(
                            text = stringResource(R.string.settings_update_repo_missing),
                            isError = true,
                        )
                    }

                    UpdateCheckState.NotFound -> {
                        StatusNoteText(
                            text = stringResource(R.string.settings_update_not_found),
                            isError = true,
                        )
                    }

                    UpdateCheckState.NetworkError -> {
                        StatusNoteText(
                            text = stringResource(R.string.settings_update_network_error),
                            isError = true,
                        )
                    }

                    is UpdateCheckState.Result -> {
                        UpdateReleaseCard(
                            release = updateState.release,
                            language = language,
                            onOpenReleaseUrl = onOpenReleaseUrl,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.settings_update_apk_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.reader_done))
            }
        },
    )
}

@Composable
private fun UpdateReleaseCard(
    release: GitHubReleaseInfo,
    language: AppLanguage,
    onOpenReleaseUrl: (String) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = SpdfEmeraldContainer,
        ),
        border = BorderStroke(1.dp, SpdfEmerald.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_update_result_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!release.isNewer) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SpdfEmerald,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = if (release.isNewer) {
                        stringResource(R.string.settings_update_available, release.tagName)
                    } else {
                        stringResource(
                            R.string.settings_up_to_date,
                            BuildConfig.VERSION_NAME,
                        )
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SpdfEmerald,
                )
            }

            if (release.releaseNotes.isNotBlank()) {
                Text(
                    text = release.releaseNotes.take(240),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (release.isNewer) {
                Button(
                    onClick = { onOpenReleaseUrl(release.downloadOrReleaseUrl) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_release_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_open_release))
                }
            }
        }
    }
}

@Composable
private fun StatusNoteText(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
