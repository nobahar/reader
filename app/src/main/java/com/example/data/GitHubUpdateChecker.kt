package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val downloadOrReleaseUrl: String,
    val isNewer: Boolean,
)

sealed interface UpdateCheckResult {
    data object RepoMissing : UpdateCheckResult
    data object NotFound : UpdateCheckResult
    data object NetworkError : UpdateCheckResult
    data class Success(val release: GitHubReleaseInfo) : UpdateCheckResult
}

object GitHubUpdateChecker {

    suspend fun checkLatestRelease(
        rawRepoInput: String,
        onProgress: (Int) -> Unit,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val repoSlug = normalizeRepoSlug(rawRepoInput) ?: return@withContext UpdateCheckResult.RepoMissing

        onProgress(10)
        var connection: HttpURLConnection? = null
        try {
            val apiUrl = URL("https://api.github.com/repos/$repoSlug/releases/latest")
            connection = (apiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SayanReader/${BuildConfig.VERSION_NAME}")
            }

            onProgress(35)
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                onProgress(100)
                return@withContext UpdateCheckResult.NotFound
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.NetworkError
            }

            val contentLength = connection.contentLengthLong
            val buffer = ByteArray(4096)
            val baos = ByteArrayOutputStream()
            var totalRead = 0L

            connection.inputStream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    baos.write(buffer, 0, read)
                    totalRead += read
                    val pct = if (contentLength > 0L) {
                        (35 + ((totalRead * 55L) / contentLength).toInt()).coerceIn(35, 92)
                    } else {
                        minOf(90, 40 + (totalRead / 512).toInt() * 5)
                    }
                    onProgress(pct)
                }
            }

            onProgress(96)
            val json = JSONObject(baos.toString(Charsets.UTF_8.name()))
            val tagName = json.optString("tag_name", "").ifBlank { json.optString("name", "0.0") }
            val title = json.optString("name", tagName).ifBlank { tagName }
            val body = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", "https://github.com/$repoSlug/releases")

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").ifBlank { null }
                        break
                    }
                }
            }

            val targetUrl = apkUrl ?: htmlUrl
            val newer = isNewerVersion(tagName, BuildConfig.VERSION_NAME)
            onProgress(100)

            UpdateCheckResult.Success(
                GitHubReleaseInfo(
                    tagName = tagName,
                    title = title,
                    releaseNotes = body,
                    downloadOrReleaseUrl = targetUrl,
                    isNewer = newer,
                )
            )
        } catch (e: Exception) {
            UpdateCheckResult.NetworkError
        } finally {
            connection?.disconnect()
        }
    }

    fun normalizeRepoSlug(raw: String): String? {
        val cleaned = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .trim('/')
        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        return "${parts[0]}/${parts[1]}"
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseNumericParts(remoteTag)
        val localParts = parseNumericParts(currentVersion)
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        return Regex("\\d+").findAll(version).mapNotNull { it.value.toIntOrNull() }.toList()
    }
}
