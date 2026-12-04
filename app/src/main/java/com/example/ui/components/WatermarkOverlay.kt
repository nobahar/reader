package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.pdf.WatermarkConfig
import com.example.pdf.WatermarkStyle

@Composable
fun WatermarkOverlay(
    config: WatermarkConfig,
    isDarkSurface: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!config.enabled) return

    val label = config.text.trim().ifEmpty { "SAYAN Press" }
    val tintColor = if (isDarkSurface) Color(0xFFE2ECF5) else Color(0xFF0A2A47)
    val effectiveAlpha = config.opacity.coerceIn(0.06f, 0.50f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds(),
    ) {
        when (config.style) {
            WatermarkStyle.DIAGONAL -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .rotate(-34f)
                            .alpha(effectiveAlpha),
                    ) {
                        if (config.includeLogo) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_sayan_logo),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                colorFilter = if (isDarkSurface) ColorFilter.tint(tintColor) else null,
                                modifier = Modifier.size(64.dp),
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                            ),
                            color = tintColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            WatermarkStyle.TILED -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(effectiveAlpha)
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    repeat(4) { rowIndex ->
                        Row(
                            modifier = Modifier.fillMaxSize().weight(1f),
                            horizontalArrangement = if (rowIndex % 2 == 0) {
                                Arrangement.SpaceAround
                            } else {
                                Arrangement.SpaceEvenly
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(2) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.rotate(-28f),
                                ) {
                                    if (config.includeLogo) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_sayan_logo),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            colorFilter = if (isDarkSurface) ColorFilter.tint(tintColor) else null,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = tintColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            WatermarkStyle.STAMP -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.alpha((effectiveAlpha * 1.4f).coerceAtMost(0.75f)),
                    ) {
                        if (config.includeLogo) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_sayan_logo),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                colorFilter = if (isDarkSurface) ColorFilter.tint(tintColor) else null,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = tintColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
