package com.example.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Normalizer

data class TextSearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val highlightStart: Int,
    val highlightEnd: Int,
)

object PdfTextSearcher {

    @Volatile
    private var loaderInitialized = false

    fun ensureInitialized(context: Context) {
        if (!loaderInitialized) {
            synchronized(this) {
                if (!loaderInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    loaderInitialized = true
                }
            }
        }
    }

    suspend fun extractPagesText(context: Context, pdfFile: File): List<String> = withContext(Dispatchers.IO) {
        ensureInitialized(context)
        val result = mutableListOf<String>()
        runCatching {
            PDDocument.load(pdfFile).use { document ->
                val count = document.numberOfPages
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                for (pageNum in 1..count) {
                    stripper.startPage = pageNum
                    stripper.endPage = pageNum
                    val rawText = runCatching { stripper.getText(document) }.getOrDefault("")
                    result.add(normalizeForDisplay(rawText))
                }
            }
        }
        result
    }

    fun searchInPages(pagesText: List<String>, rawQuery: String, maxMatches: Int = 200): List<TextSearchMatch> {
        val normalizedQuery = normalizeForSearch(rawQuery)
        if (normalizedQuery.isEmpty()) return emptyList()

        val matches = mutableListOf<TextSearchMatch>()
        for (pageIndex in pagesText.indices) {
            val pageText = pagesText[pageIndex]
            if (pageText.isEmpty()) continue
            val (normalizedPage, indexMap) = normalizeWithIndexMap(pageText)

            var searchFrom = 0
            while (searchFrom <= normalizedPage.length - normalizedQuery.length) {
                val foundIdx = normalizedPage.indexOf(normalizedQuery, startIndex = searchFrom)
                if (foundIdx < 0) break

                val origStart = indexMap.getOrElse(foundIdx) { 0 }
                val origEndIdx = (foundIdx + normalizedQuery.length - 1).coerceAtMost(indexMap.lastIndex)
                val origEnd = (indexMap.getOrElse(origEndIdx) { origStart } + 1).coerceAtMost(pageText.length)

                val snippetStart = (origStart - 38).coerceAtLeast(0)
                val snippetEnd = (origEnd + 48).coerceAtMost(pageText.length)
                val prefix = if (snippetStart > 0) "…" else ""
                val suffix = if (snippetEnd < pageText.length) "…" else ""

                val rawSlice = pageText.substring(snippetStart, snippetEnd).replace(Regex("\\s+"), " ")
                val sliceBeforeMatch = pageText.substring(snippetStart, origStart).replace(Regex("\\s+"), " ")
                val matchSlice = pageText.substring(origStart, origEnd).replace(Regex("\\s+"), " ")

                val snippet = "$prefix$rawSlice$suffix"
                val hlStart = prefix.length + sliceBeforeMatch.length
                val hlEnd = (hlStart + matchSlice.length).coerceAtMost(snippet.length)

                matches.add(
                    TextSearchMatch(
                        pageIndex = pageIndex,
                        snippet = snippet,
                        highlightStart = hlStart,
                        highlightEnd = hlEnd,
                    )
                )
                if (matches.size >= maxMatches) return matches
                searchFrom = foundIdx + normalizedQuery.length
            }
        }
        return matches
    }

    fun normalizeForDisplay(text: String): String {
        if (text.isEmpty()) return ""
        val nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC)
        return nfkc
            .replace('\u064A', '\u06CC') // Arabic Yeh -> Persian Yeh
            .replace('\u0649', '\u06CC') // Alef Maksura -> Persian Yeh
            .replace('\u0643', '\u06A9') // Arabic Kaf -> Persian Kaf
            .replace(Regex("[\\r\\t]+"), " ")
            .trim()
    }

    fun normalizeForSearch(text: String): String {
        val display = normalizeForDisplay(text).lowercase()
        val sb = StringBuilder(display.length)
        for (ch in display) {
            if (!isIgnoredSearchChar(ch)) {
                sb.append(
                    when (ch) {
                        '\u0623', '\u0625' -> '\u0627' // أ إ -> ا
                        '\u0629' -> '\u0647'           // ة -> ه
                        else -> ch
                    }
                )
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun normalizeWithIndexMap(displayText: String): Pair<String, IntArray> {
        val sb = StringBuilder(displayText.length)
        val map = IntArray(displayText.length)
        var outLen = 0
        var lastWasSpace = false

        for (i in displayText.indices) {
            val raw = displayText[i]
            if (isIgnoredSearchChar(raw)) continue
            val mapped = when (raw) {
                '\u0623', '\u0625' -> '\u0627'
                '\u0629' -> '\u0647'
                '\n', '\r', '\t' -> ' '
                else -> raw.lowercaseChar()
            }
            if (mapped == ' ') {
                if (lastWasSpace || outLen == 0) continue
                lastWasSpace = true
            } else {
                lastWasSpace = false
            }
            sb.append(mapped)
            map[outLen] = i
            outLen++
        }
        return sb.toString() to map.copyOf(outLen)
    }

    private fun isIgnoredSearchChar(ch: Char): Boolean {
        return ch == '\u0640' || // Tatweel
            ch == '\u200C' ||     // ZWNJ
            ch == '\u200D' ||     // ZWJ
            ch in '\u064B'..'\u065F' || // Arabic diacritics
            ch == '\u0670'
    }
}
