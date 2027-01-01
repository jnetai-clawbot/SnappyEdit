package com.jnet.snappyedit.core

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateCheckResult(
    val success: Boolean,
    val latestTag: String,
    val releaseUrl: String,
    val notes: String,
    val errorMessage: String? = null
)

object AppInfo {
    const val REPO = "jnetai-clawbot/SnappyEdit"
    const val REPO_URL = "https://github.com/jnetai-clawbot/SnappyEdit"
    const val RELEASES_URL = "$REPO_URL/releases"
    const val LATEST_RELEASE_URL = "$REPO_URL/releases/latest"
    const val API_LATEST_RELEASE = "https://api.github.com/repos/$REPO/releases/latest"
    const val WEBSITE = "https://jnetai.com"

    fun shareText(currentVersion: String): String =
        "Snappy Edit v$currentVersion — powerful image, GIF and video editor for Android.\n$REPO_URL"

    fun normalizeVersion(tag: String): String =
        tag.trim().removePrefix("v").removePrefix("V").trim()

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = normalizeVersion(latestTag).split(".", "-").mapNotNull { it.toIntOrNull() }
        val current = normalizeVersion(currentVersion).split(".", "-").mapNotNull { it.toIntOrNull() }
        if (latest.isEmpty() || current.isEmpty()) {
            return normalizeVersion(latestTag) != normalizeVersion(currentVersion)
        }
        val count = maxOf(latest.size, current.size)
        for (i in 0 until count) {
            val l = latest.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    fun checkForUpdate(currentVersion: String): UpdateCheckResult {
        return try {
            val connection = (URL(API_LATEST_RELEASE).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SnappyEdit/$currentVersion")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw java.io.IOException("GitHub API returned HTTP $code")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "")
                val url = json.optString("html_url", LATEST_RELEASE_URL)
                val notes = json.optString("body", "")
                Diag.info(
                    ErrorCodes.UPDATE_CHECK,
                    "AppInfo",
                    "Update check OK: latest=$tag current=$currentVersion"
                )
                UpdateCheckResult(
                    success = true,
                    latestTag = tag.ifBlank { currentVersion },
                    releaseUrl = url.ifBlank { LATEST_RELEASE_URL },
                    notes = notes
                )
            } finally {
                connection.disconnect()
            }
        } catch (t: Throwable) {
            Diag.error(
                ErrorCodes.UPDATE_CHECK,
                "AppInfo",
                "Update check failed; app will fall back to the GitHub releases page",
                t
            )
            UpdateCheckResult(
                success = false,
                latestTag = "",
                releaseUrl = LATEST_RELEASE_URL,
                notes = "",
                errorMessage = "Update check failed (${ErrorCodes.UPDATE_CHECK}): ${t.message ?: t.javaClass.simpleName}"
            )
        }
    }
}
