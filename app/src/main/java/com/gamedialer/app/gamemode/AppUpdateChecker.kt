package com.gamedialer.app.gamemode

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateCheckResult(
    val isConfigured: Boolean,
    val isUpdateAvailable: Boolean = false,
    val latestVersionName: String? = null,
    val apkUrl: String? = null,
    val kernelsuZipUrl: String? = null,
    val releasePageUrl: String? = null,
    val notes: String? = null,
    val message: String
)

object AppUpdateChecker {
    const val GITHUB_USERNAME = "delwarcracker"
    const val GITHUB_REPO_URL = "https://github.com/delwarcracker/GameDialer"
    const val GITHUB_LATEST_RELEASE_URL = "https://github.com/delwarcracker/GameDialer/releases/latest"
    const val DEFAULT_UPDATE_URL =
        "https://raw.githubusercontent.com/delwarcracker/GameDialer/main/update.json"

    fun getCurrentVersionInfo(context: Context): Pair<Int, String> {
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
        }.getOrNull()
        val name = pkgInfo?.versionName ?: "2.7"
        val code = if (pkgInfo == null) 15
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode.toInt()
        else @Suppress("DEPRECATION") pkgInfo.versionCode
        return code to name
    }

    suspend fun checkForUpdate(
        context: Context,
        currentVersionCode: Int,
        currentVersionName: String
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val conn = openFollowingRedirects(DEFAULT_UPDATE_URL, accept = "application/json")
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
                notes = notes,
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

    suspend fun downloadToDownloadsFolder(
        context: Context,
        urlString: String,
        fileName: String,
        mimeType: String,
        onProgress: (Int) -> Unit
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val req = DownloadManager.Request(Uri.parse(urlString))
                    .setTitle(fileName)
                    .setDescription("Downloading GameDialer update...")
                    .setMimeType(mimeType)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                dm.enqueue(req)
                onProgress(100)
                Uri.parse("file://${Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)}/$fileName")
            }
        }

        var conn: HttpURLConnection? = null
        var insertedUri: Uri? = null
        try {
            conn = openFollowingRedirects(urlString)
            val respCode = conn.responseCode
            if (respCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $respCode)"))
            }

            val totalBytes = conn.contentLengthLong
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create file in Download folder"))
            insertedUri = uri

            val input: InputStream = conn.inputStream
            val out = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open Download file stream")

            out.use { output ->
                val buffer = ByteArray(16 * 1024)
                var downloaded = 0L
                var lastPct = -1
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (totalBytes > 0L) {
                        val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                }
                output.flush()
            }

            val doneValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            onProgress(100)
            Result.success(uri)
        } catch (e: Exception) {
            insertedUri?.let { uri ->
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun launchApkInstaller(context: Context, apkUri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(
                context,
                "Saved to Download folder! Allow 'Install unknown apps' to update directly.",
                Toast.LENGTH_LONG
            ).show()
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
            }
            return
        }
        runCatching {
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
        }.onFailure {
            Toast.makeText(
                context,
                "APK saved in Download folder — open Files app to install.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openFollowingRedirects(urlString: String, accept: String? = null): HttpURLConnection {
        var currentUrl = urlString
        for (hop in 0 until 6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "GameDialer-Updater")
                if (accept != null) setRequestProperty("Accept", accept)
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val nextLoc = conn.getHeaderField("Location")
                conn.disconnect()
                if (nextLoc.isNullOrBlank()) {
                    throw IllegalStateException("Redirect without Location header")
                }
                currentUrl = URL(URL(currentUrl), nextLoc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }
}
