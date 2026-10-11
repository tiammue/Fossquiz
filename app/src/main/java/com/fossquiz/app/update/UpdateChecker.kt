package com.fossquiz.app.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.fossquiz.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class UpdateChecker(private val appContext: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    fun currentVersionName(): String = BuildConfig.VERSION_NAME

    fun repository(): String = BuildConfig.UPDATE_REPO.ifBlank { "tiammue/Fossquiz" }

    fun savedToken(): String = prefs.getString(KEY_TOKEN, null)
        ?.takeIf { it.isNotBlank() }
        ?: BuildConfig.UPDATE_TOKEN

    fun saveToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token.trim()).apply()
    }

    suspend fun checkForUpdate(): Result<AvailableUpdate?> = withContext(Dispatchers.IO) {
        runCatching {
            val repo = repository()
            val release = getJson(
                url = "https://api.github.com/repos/$repo/releases/latest",
                deserializer = GithubRelease.serializer(),
            )
            val latestAsset = release.assets.firstOrNull { it.name.equals("latest.json", ignoreCase = true) }
            val latest = latestAsset?.let { asset ->
                val body = downloadText(assetApiUrl(asset))
                json.decodeFromString(LatestJson.serializer(), body)
            }
            val versionCode = latest?.versionCode ?: parseVersionCodeFromTag(release.tagName)
            val versionName = latest?.versionName ?: release.tagName.removePrefix("v")
            if (versionCode <= currentVersionCode()) return@runCatching null

            val apkName = latest?.apkAssetName
            val apkAsset = release.assets.firstOrNull { asset ->
                when {
                    apkName != null -> asset.name.equals(apkName, ignoreCase = true)
                    else -> asset.name.endsWith(".apk", ignoreCase = true)
                }
            } ?: error("Release ${release.tagName} has no APK asset.")

            AvailableUpdate(
                versionName = versionName,
                versionCode = versionCode,
                releaseNotes = release.body.orEmpty().trim(),
                apkAsset = apkAsset,
                latestJson = latest,
            )
        }
    }

    suspend fun downloadApk(update: AvailableUpdate, onProgress: (Float) -> Unit = {}): File =
        withContext(Dispatchers.IO) {
            val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, update.apkAsset.name.ifBlank { "fossquiz-update.apk" })
            if (target.exists()) target.delete()
            downloadToFile(assetApiUrl(update.apkAsset), target, update.apkAsset.size, onProgress)
            target
        }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun installPermissionSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val resInfo = appContext.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        for (resolveInfo in resInfo) {
            appContext.grantUriPermission(
                resolveInfo.activityInfo.packageName,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        appContext.startActivity(intent)
    }

    private fun assetApiUrl(asset: GithubAsset): String {
        return asset.apiUrl.ifBlank {
            "https://api.github.com/repos/${repository()}/releases/assets/${asset.id}"
        }
    }

    private fun parseVersionCodeFromTag(tag: String): Int {
        val match = Regex("""v?(\d+)\.(\d+)\.(\d+)""").find(tag)
            ?: error("Could not parse version from tag $tag")
        val (major, minor, patch) = match.destructured
        return major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt()
    }

    private fun <T> getJson(
        url: String,
        deserializer: kotlinx.serialization.DeserializationStrategy<T>,
    ): T {
        val text = withConnection(url, accept = "application/vnd.github+json") { connection ->
            if (connection.responseCode !in 200..299) {
                error(readError(connection))
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        }
        return json.decodeFromString(deserializer, text)
    }

    private fun downloadText(url: String): String {
        return withConnection(url, accept = "application/octet-stream") { connection ->
            if (connection.responseCode !in 200..299) {
                error(readError(connection))
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        }
    }

    private fun downloadToFile(
        url: String,
        target: File,
        expectedSize: Long,
        onProgress: (Float) -> Unit,
    ) {
        withConnection(url, accept = "application/octet-stream") { connection ->
            if (connection.responseCode !in 200..299) {
                error(readError(connection))
            }
            val total = when {
                expectedSize > 0 -> expectedSize
                connection.contentLengthLong > 0 -> connection.contentLengthLong
                else -> -1L
            }
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) onProgress((written.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        }
        onProgress(1f)
    }

    private fun <T> withConnection(url: String, accept: String, block: (HttpURLConnection) -> T): T {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", accept)
            setRequestProperty("User-Agent", "Fossquiz/${BuildConfig.VERSION_NAME}")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            val token = savedToken()
            if (token.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer $token")
            }
        }
        try {
            return block(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun readError(connection: HttpURLConnection): String {
        val body = (connection.errorStream ?: connection.inputStream)
            ?.bufferedReader()
            ?.use { it.readText() }
            .orEmpty()
        return when (connection.responseCode) {
            401, 403 -> "GitHub denied access. For a private repo, add a personal access token with Contents: Read."
            404 -> "No releases found for ${repository()}."
            else -> "Update check failed (${connection.responseCode}). $body"
        }.trim()
    }

    companion object {
        private const val PREFS = "fossquiz_updates"
        private const val KEY_TOKEN = "github_token"
    }
}
