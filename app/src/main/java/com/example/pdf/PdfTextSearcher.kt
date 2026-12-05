package com.example.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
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

data class PdfSearchOutcome(
    val matches: List<TextSearchMatch>,
    val hasSelectableText: Boolean,
)

object PdfTextSearcher {

    const val MAX_INDEX_CHARS = 500_000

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
        extractPagesTextFromFile(pdfFile)
    }

    fun extractPagesTextFromFile(pdfFile: File): List<String> {
        val result = mutableListOf<String>()
        val doc = runCatching {
            PDDocument.load(pdfFile, "", MemoryUsageSetting.setupTempFileOnly())
        }.getOrElse {
            runCatching { PDDocument.load(pdfFile) }.getOrNull()
        } ?: return emptyList()

        doc.use { document ->
            val count = document.numberOfPages
            val sortedStripper = PDFTextStripper().apply { sortByPosition = true }
            val rawStripper = PDFTextStripper().apply { sortByPosition = false }

            for (pageNum in 1..count) {
                sortedStripper.startPage = pageNum
                sortedStripper.endPage = pageNum
                var extracted = runCatching { sortedStripper.getText(document) }.getOrDefault("")
                if (extracted.isBlank()) {
                    rawStripper.startPage = pageNum
                    rawStripper.endPage = pageNum
                    extracted = runCatching { rawStripper.getText(document) }.getOrDefault("")
                }
                result.add(normalizeForDisplay(extracted))
            }
        }
        return result
    }

    fun buildSearchableIndex(pagesText: List<String>, maxChars: Int = MAX_INDEX_CHARS): String {
        if (pagesText.isEmpty()) return ""
        val sb = StringBuilder()
        for (page in pagesText) {
            if (page.isBlank()) continue
            val norm = normalizeForSearch(page)
            if (norm.isNotEmpty()) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(norm)
                if (sb.length >= maxChars) break
            }
        }
        return if (sb.length > maxChars) sb.substring(0, maxChars) else sb.toString()
    }

    fun searchInPagesOutcome(
        pagesText: List<String>,
        rawQuery: String,
        maxMatches: Int = 200,
    ): PdfSearchOutcome {
        val hasText = pagesText.any { it.isNotBlank() }
        val matches = searchInPages(pagesText, rawQuery, maxMatches)
        return PdfSearchOutcome(matches = matches, hasSelectableText = hasText)
    }

    fun searchInPages(
        pagesText: List<String>,
        rawQuery: String,
        maxMatches: Int = 200,
    ): List<TextSearchMatch> {
        val normalizedQuery = normalizeForSearch(rawQuery)
        if (normalizedQuery.isEmpty()) return emptyList()

        val spacelessQuery = normalizedQuery.replace(" ", "")
        val containsRtl = normalizedQuery.any { isRtlChar(it) }
        val reversedQuery = if (containsRtl && normalizedQuery.length >= 2) normalizedQuery.reversed() else null
        val reversedSpacelessQuery = if (containsRtl && spacelessQuery.length >= 2) spacelessQuery.reversed() else null

        val matches = mutableListOf<TextSearchMatch>()

        for (pageIndex in pagesText.indices) {
            val pageText = pagesText[pageIndex]
            if (pageText.isBlank()) continue

            val (normalizedPage, indexMap) = normalizeWithIndexMap(pageText, stripSpaces = false)
            var foundOnPage = collectMatchesForNeedle(
                pageIndex = pageIndex,
                pageText = pageText,
                normalizedPage = normalizedPage,
                indexMap = indexMap,
                needle = normalizedQuery,
                reverseSnippet = false,
                out = matches,
                maxMatches = maxMatches,
            )

            // Fallback 1: space-tolerant match (handles split glyphs like "س ا ی ا ن" or ZWNJ-to-space)
            if (foundOnPage == 0 && spacelessQuery.length >= 2) {
                val (spacelessPage, spacelessMap) = normalizeWithIndexMap(pageText, stripSpaces = true)
                foundOnPage = collectMatchesForNeedle(
                    pageIndex = pageIndex,
                    pageText = pageText,
                    normalizedPage = spacelessPage,
                    indexMap = spacelessMap,
                    needle = spacelessQuery,
                    reverseSnippet = false,
                    out = matches,
                    maxMatches = maxMatches,
                )
            }

            // Fallback 2: visual-order RTL PDFs where characters were stored backwards in PDF stream
            if (foundOnPage == 0 && reversedQuery != null) {
                foundOnPage = collectMatchesForNeedle(
                    pageIndex = pageIndex,
                    pageText = pageText,
                    normalizedPage = normalizedPage,
                    indexMap = indexMap,
                    needle = reversedQuery,
                    reverseSnippet = true,
                    out = matches,
                    maxMatches = maxMatches,
                )
            }

            if (foundOnPage == 0 && reversedSpacelessQuery != null) {
                val (spacelessPage, spacelessMap) = normalizeWithIndexMap(pageText, stripSpaces = true)
                collectMatchesForNeedle(
                    pageIndex = pageIndex,
                    pageText = pageText,
                    normalizedPage = spacelessPage,
                    indexMap = spacelessMap,
                    needle = reversedSpacelessQuery,
                    reverseSnippet = true,
                    out = matches,
                    maxMatches = maxMatches,
                )
            }

            if (matches.size >= maxMatches) break
        }
        return matches
    }

    private fun collectMatchesForNeedle(
        pageIndex: Int,
        pageText: String,
        normalizedPage: String,
        indexMap: IntArray,
        needle: String,
        reverseSnippet: Boolean,
        out: MutableList<TextSearchMatch>,
        maxMatches: Int,
    ): Int {
        if (needle.isEmpty() || normalizedPage.length < needle.length) return 0
        var added = 0
        var searchFrom = 0

        while (searchFrom <= normalizedPage.length - needle.length) {
            val foundIdx = normalizedPage.indexOf(needle, startIndex = searchFrom)
            if (foundIdx < 0) break

            val origStart = indexMap.getOrElse(foundIdx) { 0 }
            val origEndIdx = (foundIdx + needle.length - 1).coerceAtMost(indexMap.lastIndex)
            val origEnd = (indexMap.getOrElse(origEndIdx) { origStart } + 1).coerceAtMost(pageText.length)

            val snippetStart = (origStart - 36).coerceAtLeast(0)
            val snippetEnd = (origEnd + 46).coerceAtMost(pageText.length)
            val prefix = if (snippetStart > 0) "…" else ""
            val suffix = if (snippetEnd < pageText.length) "…" else ""

            val match = if (reverseSnippet) {
                val rawSlice = pageText.substring(snippetStart, snippetEnd).replace(Regex("\\s+"), " ").reversed()
                val sliceAfterOrigEnd = pageText.substring(origEnd, snippetEnd).replace(Regex("\\s+"), " ").reversed()
                val matchSlice = pageText.substring(origStart, origEnd).replace(Regex("\\s+"), " ").reversed()
                val snippet = "$prefix$rawSlice$suffix"
                val hlStart = prefix.length + sliceAfterOrigEnd.length
                val hlEnd = (hlStart + matchSlice.length).coerceAtMost(snippet.length)
                TextSearchMatch(
                    pageIndex = pageIndex,
                    snippet = snippet,
                    highlightStart = hlStart,
                    highlightEnd = hlEnd,
                )
            } else {
                val rawSlice = pageText.substring(snippetStart, snippetEnd).replace(Regex("\\s+"), " ")
                val sliceBeforeMatch = pageText.substring(snippetStart, origStart).replace(Regex("\\s+"), " ")
                val matchSlice = pageText.substring(origStart, origEnd).replace(Regex("\\s+"), " ")
                val snippet = "$prefix$rawSlice$suffix"
                val hlStart = prefix.length + sliceBeforeMatch.length
                val hlEnd = (hlStart + matchSlice.length).coerceAtMost(snippet.length)
                TextSearchMatch(
                    pageIndex = pageIndex,
                    snippet = snippet,
                    highlightStart = hlStart,
                    highlightEnd = hlEnd,
                )
            }

            out.add(match)
            added++
            if (out.size >= maxMatches) return added
            searchFrom = foundIdx + needle.length
        }
        return added
    }

    fun normalizeForDisplay(text: String): String {
        if (text.isEmpty()) return ""
        val nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC)
        return nfkc
            .replace('\u064A', '\u06CC') // Arabic Yeh -> Persian Yeh
            .replace('\u0649', '\u06CC') // Alef Maksura -> Persian Yeh
            .replace('\u0643', '\u06A9') // Arabic Kaf -> Persian Kaf
            .replace(Regex("[\\u200B\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF\\u061C\\u00AD]"), "")
            .replace(Regex("[\\r\\t]+"), " ")
            .trim()
    }

    fun normalizeForSearch(text: String): String {
        val display = normalizeForDisplay(text).lowercase()
        val sb = StringBuilder(display.length)
        var lastWasSpace = false
        for (ch in display) {
            if (isIgnoredSearchChar(ch)) continue
            val mapped = mapSearchChar(ch)
            if (mapped == ' ') {
                if (lastWasSpace || sb.isEmpty()) continue
                lastWasSpace = true
            } else {
                lastWasSpace = false
            }
            sb.append(mapped)
        }
        return sb.toString().trim()
    }

    private fun normalizeWithIndexMap(displayText: String, stripSpaces: Boolean): Pair<String, IntArray> {
        val sb = StringBuilder(displayText.length)
        val map = IntArray(displayText.length)
        var outLen = 0
        var lastWasSpace = false

        for (i in displayText.indices) {
            val raw = displayText[i]
            if (isIgnoredSearchChar(raw)) continue
            val mapped = mapSearchChar(raw)
            if (mapped == ' ') {
                if (stripSpaces || lastWasSpace || outLen == 0) continue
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

    private fun mapSearchChar(ch: Char): Char = when (ch) {
        '\u064A', '\u0649', '\u0626', '\u06CE' -> '\u06CC' // ي ى ئ ێ -> ی
        '\u0643' -> '\u06A9'                               // ك -> ک
        '\u0622', '\u0623', '\u0625', '\u0671' -> '\u0627' // آ أ إ ٱ -> ا
        '\u0629', '\u06C0' -> '\u0647'                     // ة ۀ -> ه
        '\u0624' -> '\u0648'                               // ؤ -> و
        in '\u06F0'..'\u06F9' -> ('0'.code + (ch.code - '\u06F0'.code)).toChar() // ۰-۹ -> 0-9
        in '\u0660'..'\u0669' -> ('0'.code + (ch.code - '\u0660'.code)).toChar() // ٠-٩ -> 0-9
        '\n', '\r', '\t', '\u00A0' -> ' '
        else -> ch.lowercaseChar()
    }

    private fun isIgnoredSearchChar(ch: Char): Boolean {
        return ch == '\u0640' ||              // Tatweel
            ch == '\u200B' ||                 // Zero-width space
            ch == '\u200C' ||                 // ZWNJ
            ch == '\u200D' ||                 // ZWJ
            ch == '\u200E' || ch == '\u200F' || // LRM / RLM
            ch == '\u061C' ||                 // Arabic Letter Mark
            ch == '\uFEFF' ||                 // BOM
            ch == '\u00AD' ||                 // Soft hyphen
            ch in '\u202A'..'\u202E' ||       // Bidi embeddings/overrides
            ch in '\u2066'..'\u2069' ||       // Bidi isolates
            ch in '\u064B'..'\u065F' ||       // Arabic diacritics
            ch == '\u0670'
    }

    private fun isRtlChar(ch: Char): Boolean {
        val dir = Character.getDirectionality(ch)
        return dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
    }
}
