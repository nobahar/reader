package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.pdf.WatermarkConfig
import com.example.pdf.WatermarkStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatermarkSettingsDialog(
    config: WatermarkConfig,
    language: AppLanguage,
    canExportPdf: Boolean,
    isExporting: Boolean,
    onConfigChange: (WatermarkConfig) -> Unit,
    onExportPdfClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.watermark_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.watermark_enabled),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                        modifier = Modifier.testTag("watermark_enabled_switch"),
                    )
                }

                if (config.enabled) {
                    OutlinedTextField(
                        value = config.text,
                        onValueChange = { onConfigChange(config.copy(text = it)) },
                        label = { Text(stringResource(R.string.watermark_text_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watermark_text_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.watermark_include_logo),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Switch(
                            checked = config.includeLogo,
                            onCheckedChange = { onConfigChange(config.copy(includeLogo = it)) },
                            modifier = Modifier.testTag("watermark_logo_switch"),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.watermark_style_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val styles = listOf(
                                WatermarkStyle.DIAGONAL to stringResource(R.string.watermark_style_diagonal),
                                WatermarkStyle.TILED to stringResource(R.string.watermark_style_tiled),
                                WatermarkStyle.STAMP to stringResource(R.string.watermark_style_stamp),
                            )
                            styles.forEach { (style, label) ->
                                FilterChip(
                                    selected = config.style == style,
                                    onClick = { onConfigChange(config.copy(style = style)) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("watermark_style_${style.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Column {
                        val percent = (config.opacity * 100f).roundToInt().localizeDigits(language)
                        Text(
                            text = stringResource(R.string.watermark_opacity_label, percent),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = config.opacity,
                            onValueChange = { onConfigChange(config.copy(opacity = it)) },
                            valueRange = 0.06f..0.45f,
                        )
                    }
                }

                if (canExportPdf) {
                    OutlinedButton(
                        enabled = !isExporting,
                        onClick = onExportPdfClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("export_watermarked_pdf_button"),
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.watermark_exporting))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.watermark_export_pdf))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.reader_done))
            }
        },
    )
}
