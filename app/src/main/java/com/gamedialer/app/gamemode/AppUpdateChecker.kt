package com.gamedialer.app.gamemode

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateCheckResult(
    val isConfigured: Boolean,
    val isUpdateAvailable: Boolean = false,
    val latestVersionName: String? = null,
    val apkUrl: String? = null,
    val kernelsuZipUrl: String? = null,
    val releasePageUrl: String? = null,
    val message: String
)

object AppUpdateChecker {
    private const val PREFS_NAME = "game_dialer_prefs"
    private const val KEY_EXTERNAL_UPDATE_URL = "external_update_url"

    const val GITHUB_USERNAME = "delwarcracker"
    const val GITHUB_REPO_URL = "https://github.com/delwarcracker/GameDialer"
    const val GITHUB_LATEST_RELEASE_URL = "https://github.com/delwarcracker/GameDialer/releases/latest"
    const val DEFAULT_UPDATE_URL =
        "https://raw.githubusercontent.com/delwarcracker/GameDialer/main/update.json"

    fun getUpdateUrl(@Suppress("UNUSED_PARAMETER") context: Context): String {
        return DEFAULT_UPDATE_URL
    }

    fun setUpdateUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EXTERNAL_UPDATE_URL, url.trim())
            .apply()
    }

    suspend fun checkForUpdate(
        context: Context,
        currentVersionCode: Int,
        currentVersionName: String
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        val urlString = getUpdateUrl(context)
        if (urlString.isBlank()) {
            return@withContext AppUpdateCheckResult(
                isConfigured = false,
                releasePageUrl = GITHUB_LATEST_RELEASE_URL,
                message = "Update URL not configured. Current: v$currentVersionName (Build $currentVersionCode)."
            )
        }

        try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext AppUpdateCheckResult(
                    isConfigured = true,
                    releasePageUrl = GITHUB_LATEST_RELEASE_URL,
                    message = "Update check failed (HTTP $code)."
                )
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }.trim()
            conn.disconnect()

            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", -1)
            val remoteName = json.optString("versionName", "").ifBlank { null }
            val apkDl = json.optString("apkUrl", json.optString("downloadUrl", "")).ifBlank { null }
            val zipDl = json.optString("kernelsuZipUrl", "").ifBlank { null }
            val pageUrl = json.optString("releasePageUrl", GITHUB_LATEST_RELEASE_URL).ifBlank {
                GITHUB_LATEST_RELEASE_URL
            }
            val notes = json.optString("notes", "").ifBlank { null }

            val isNewer = remoteCode > currentVersionCode
            val verLabel = remoteName ?: "Build $remoteCode"
            val msg = if (isNewer) {
                val noteSuffix = if (notes != null) "\n$notes" else ""
                "New update available: v$verLabel$noteSuffix"
            } else {
                "You are on the latest version (v$currentVersionName • Build $currentVersionCode)."
            }

            AppUpdateCheckResult(
                isConfigured = true,
                isUpdateAvailable = isNewer,
                latestVersionName = verLabel,
                apkUrl = apkDl,
                kernelsuZipUrl = zipDl,
                releasePageUrl = pageUrl,
                message = msg
            )
        } catch (e: Exception) {
            AppUpdateCheckResult(
                isConfigured = true,
                releasePageUrl = GITHUB_LATEST_RELEASE_URL,
                message = "Update check error: ${e.localizedMessage ?: "Unable to connect"}"
            )
        }
    }
}
