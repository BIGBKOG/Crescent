package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private val Context.githubUpdateDataStore: DataStore<Preferences> by preferencesDataStore(name = "github_updates_prefs")

const val DEFAULT_GITHUB_REPO = "BIGBKOG/Crescent"

data class GitHubUpdatePrefs(
    val repo: String = DEFAULT_GITHUB_REPO,
    val autoCheckEnabled: Boolean = true,
    val lastCheckedMillis: Long = 0L,
)

class GitHubUpdateRepository(private val context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val repo = stringPreferencesKey("github_repo")
        val autoCheck = booleanPreferencesKey("github_auto_check")
        val lastCheckedMillis = longPreferencesKey("github_last_checked_millis")
    }

    val prefsFlow: Flow<GitHubUpdatePrefs> = appContext.githubUpdateDataStore.data.map { p ->
        GitHubUpdatePrefs(
            repo = p[Keys.repo]?.takeIf { it.isNotBlank() } ?: DEFAULT_GITHUB_REPO,
            autoCheckEnabled = p[Keys.autoCheck] ?: true,
            lastCheckedMillis = p[Keys.lastCheckedMillis] ?: 0L,
        )
    }

    suspend fun saveRepo(raw: String): String? {
        val normalized = GitHubVersionUtils.normalizeRepo(raw) ?: return null
        appContext.githubUpdateDataStore.edit { it[Keys.repo] = normalized }
        return normalized
    }

    suspend fun clearRepo() {
        appContext.githubUpdateDataStore.edit { it.remove(Keys.repo) }
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        appContext.githubUpdateDataStore.edit { it[Keys.autoCheck] = enabled }
    }

    fun getInstalledVersionName(): String = runCatching {
        val pm = appContext.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(appContext.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(appContext.packageName, 0)
        }
        info.versionName.orEmpty()
    }.getOrDefault("").ifBlank { "1.0.0" }

    suspend fun checkForUpdates(
        channel: UpdateChannel,
        repoRaw: String,
    ): GitHubUpdateState = withContext(Dispatchers.IO) {
        val repo = GitHubVersionUtils.normalizeRepo(repoRaw)
            ?: return@withContext GitHubUpdateState.NeedsRepository
        val currentVersion = getInstalledVersionName()

        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$repo/releases?per_page=25")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "${channel.displayName}Updater/$currentVersion")
            }

            val code = connection.responseCode
            when {
                code == 404 -> {
                    return@withContext GitHubUpdateState.Error(
                        "Repository '$repo' wasn’t found or is private.",
                    )
                }
                code == 403 || code == 429 -> {
                    return@withContext GitHubUpdateState.Error(
                        "GitHub rate limit reached. Try again in a few minutes.",
                    )
                }
                code !in 200..299 -> {
                    return@withContext GitHubUpdateState.Error(
                        "Couldn’t reach GitHub releases (HTTP $code).",
                    )
                }
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val array = JSONArray(body)
            var bestRelease: GitHubReleaseInfo? = null

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false)) continue
                if (obj.optBoolean("prerelease", false)) continue

                val tagName = obj.optString("tag_name").trim()
                if (tagName.isEmpty()) continue
                if (!GitHubVersionUtils.matchesChannel(tagName, channel)) continue

                val htmlUrl = obj.optString("html_url").trim()
                val publishedAt = obj.optString("published_at").trim().take(10)
                val notes = obj.optString("body").trim()
                val assets = obj.optJSONArray("assets")

                var chosenUrl = htmlUrl
                var chosenAssetName: String? = null
                var chosenAssetSize: Long? = null

                if (assets != null) {
                    var fallbackApk: Triple<String, String, Long>? = null
                    for (j in 0 until assets.length()) {
                        val asset = assets.optJSONObject(j) ?: continue
                        val name = asset.optString("name").trim()
                        val dlUrl = asset.optString("browser_download_url").trim()
                        val size = asset.optLong("size", 0L)
                        if (!name.lowercase(Locale.US).endsWith(".apk") || dlUrl.isEmpty()) continue

                        if (name.lowercase(Locale.US).contains(channel.apkPrefix)) {
                            chosenUrl = dlUrl
                            chosenAssetName = name
                            chosenAssetSize = size.takeIf { it > 0L }
                            break
                        } else if (fallbackApk == null) {
                            fallbackApk = Triple(name, dlUrl, size)
                        }
                    }
                    if (chosenAssetName == null && fallbackApk != null) {
                        chosenAssetName = fallbackApk.first
                        chosenUrl = fallbackApk.second
                        chosenAssetSize = fallbackApk.third.takeIf { it > 0L }
                    }
                }

                val candidate = GitHubReleaseInfo(
                    tagName = tagName,
                    version = GitHubVersionUtils.extractVersion(tagName),
                    releaseNotes = notes,
                    publishedAt = publishedAt,
                    downloadUrl = chosenUrl.ifBlank { htmlUrl },
                    assetName = chosenAssetName,
                    assetSizeBytes = chosenAssetSize,
                    htmlUrl = htmlUrl,
                )

                if (bestRelease == null ||
                    GitHubVersionUtils.compareVersions(candidate.version, bestRelease.version) > 0
                ) {
                    bestRelease = candidate
                }
            }

            appContext.githubUpdateDataStore.edit {
                it[Keys.lastCheckedMillis] = System.currentTimeMillis()
            }

            if (bestRelease == null) {
                GitHubUpdateState.UpToDate(currentVersion = currentVersion, latestRelease = null)
            } else if (GitHubVersionUtils.compareVersions(bestRelease.version, currentVersion) > 0) {
                GitHubUpdateState.UpdateAvailable(currentVersion = currentVersion, release = bestRelease)
            } else {
                GitHubUpdateState.UpToDate(currentVersion = currentVersion, latestRelease = bestRelease)
            }
        } catch (t: Throwable) {
            GitHubUpdateState.Error("Couldn’t check GitHub updates. Check your connection and try again.")
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { appContext.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    } else {
        true
    }

    fun openUnknownSourcesSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun downloadApk(
        channel: UpdateChannel,
        release: GitHubReleaseInfo,
    ): Flow<DownloadProgress> = flow {
        val rawUrl = release.downloadUrl.trim()
        if (!rawUrl.startsWith("https://")) {
            emit(DownloadProgress.Failed("Invalid APK download URL."))
            return@flow
        }

        val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        // Clean older cached APKs so app storage stays slim.
        updatesDir.listFiles()?.forEach { old ->
            runCatching { old.delete() }
        }

        val safeFileName = (release.assetName ?: "${channel.displayName}-V${release.version}.apk")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .let { if (it.lowercase(Locale.US).endsWith(".apk")) it else "$it.apk" }

        val partFile = File(updatesDir, "$safeFileName.part")
        val finalFile = File(updatesDir, safeFileName)
        var connection: HttpURLConnection? = null

        try {
            var currentUrl = rawUrl
            var redirects = 0
            while (true) {
                if (!currentUrl.startsWith("https://")) {
                    emit(DownloadProgress.Failed("Refused non-HTTPS redirect during download."))
                    return@flow
                }
                connection?.disconnect()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                    setRequestProperty("User-Agent", "${channel.displayName}Updater/${getInstalledVersionName()}")
                }
                connection = conn
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location").orEmpty().trim()
                    if (location.isEmpty() || redirects >= 5) {
                        emit(DownloadProgress.Failed("Too many redirects while downloading update."))
                        return@flow
                    }
                    currentUrl = if (location.startsWith("http")) location else URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    emit(DownloadProgress.Failed("Download failed (HTTP $code)."))
                    return@flow
                }
                break
            }

            val conn = connection ?: run {
                emit(DownloadProgress.Failed("Couldn’t open download connection."))
                return@flow
            }
            val contentType = conn.contentType.orEmpty().lowercase(Locale.US)
            if (contentType.contains("text/html")) {
                emit(DownloadProgress.Failed("Release link returned a web page instead of an APK file."))
                return@flow
            }

            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: (release.assetSizeBytes ?: -1L)
            var downloaded = 0L
            var lastEmitMillis = 0L
            emit(DownloadProgress.Progress(0L, totalBytes))

            conn.inputStream.use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMillis >= 100L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastEmitMillis = now
                            emit(DownloadProgress.Progress(downloaded, totalBytes))
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L || !partFile.exists()) {
                runCatching { partFile.delete() }
                emit(DownloadProgress.Failed("Downloaded APK was empty."))
                return@flow
            }

            if (finalFile.exists()) runCatching { finalFile.delete() }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                runCatching { partFile.delete() }
            }

            emit(DownloadProgress.Completed(finalFile))
        } catch (cancel: CancellationException) {
            runCatching { partFile.delete() }
            throw cancel
        } catch (_: Throwable) {
            runCatching { partFile.delete() }
            emit(DownloadProgress.Failed("Download interrupted. Check your connection and try again."))
        } finally {
            connection?.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    fun installApk(apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return runCatching {
            val authority = "${appContext.packageName}.update_fileprovider"
            val uri = FileProvider.getUriForFile(appContext, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openUrl(url: String): Boolean {
        val safeUrl = url.trim()
        if (!safeUrl.startsWith("https://") && !safeUrl.startsWith("http://")) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
