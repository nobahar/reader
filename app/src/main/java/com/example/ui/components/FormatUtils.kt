package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.pdf.DocumentFormat
import com.example.ui.theme.PdfCrimson
import com.example.ui.theme.PdfCrimsonContainer
import com.example.ui.theme.SpdfEmerald
import com.example.ui.theme.SpdfEmeraldContainer

fun Int.localizeDigits(language: AppLanguage): String = toString().localizeDigits(language)

fun String.localizeDigits(language: AppLanguage): String {
    if (language != AppLanguage.PERSIAN) return this
    val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    val builder = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            builder.append(persianDigits[ch - '0'])
        } else {
            builder.append(ch)
        }
    }
    return builder.toString()
}

@Composable
fun formatFileSizeLocalized(bytes: Long, language: AppLanguage): String {
    if (bytes <= 0L) return stringResource(R.string.size_unknown)
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        val kbStr = kb.toInt().coerceAtLeast(1).localizeDigits(language)
        return stringResource(R.string.size_kb_format, kbStr)
    }
    val mb = kb / 1024.0
    val mbStr = String.format(java.util.Locale.US, "%.1f", mb).localizeDigits(language)
    return stringResource(R.string.size_mb_format, mbStr)
}

@Composable
fun FormatBadge(
    format: DocumentFormat,
    modifier: Modifier = Modifier,
) {
    val isSpdf = format == DocumentFormat.SPDF
    val bgColor = if (isSpdf) SpdfEmeraldContainer else PdfCrimsonContainer
    val textColor = if (isSpdf) SpdfEmerald else PdfCrimson

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = format.badge,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
        )
    }
}
