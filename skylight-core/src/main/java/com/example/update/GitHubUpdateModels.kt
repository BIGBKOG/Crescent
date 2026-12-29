package com.example.update

import androidx.compose.runtime.Immutable
import java.io.File
import java.util.Locale

enum class UpdateChannel(
    val displayName: String,
    val apkPrefix: String,
    val tagPrefix: String,
) {
    CRESCENT(
        displayName = "Crescent",
        apkPrefix = "crescent",
        tagPrefix = "crescent-",
    ),
    SKYLIGHT(
        displayName = "Skylight",
        apkPrefix = "skylight",
        tagPrefix = "skylight-",
    ),
}

@Immutable
data class GitHubReleaseInfo(
    val tagName: String,
    val version: String,
    val releaseNotes: String,
    val publishedAt: String,
    val downloadUrl: String,
    val assetName: String?,
    val assetSizeBytes: Long?,
    val htmlUrl: String,
)

@Immutable
sealed interface GitHubUpdateState {
    data object Idle : GitHubUpdateState
    data object Checking : GitHubUpdateState
    data object NeedsRepository : GitHubUpdateState
    data class UpToDate(
        val currentVersion: String,
        val latestRelease: GitHubReleaseInfo?,
    ) : GitHubUpdateState

    data class UpdateAvailable(
        val currentVersion: String,
        val release: GitHubReleaseInfo,
    ) : GitHubUpdateState

    data class Downloading(
        val release: GitHubReleaseInfo,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : GitHubUpdateState

    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean,
    ) : GitHubUpdateState

    data class Error(
        val message: String,
        val fallbackRelease: GitHubReleaseInfo? = null,
    ) : GitHubUpdateState
}

sealed interface DownloadProgress {
    data class Progress(val bytesDownloaded: Long, val totalBytes: Long) : DownloadProgress
    data class Completed(val file: File) : DownloadProgress
    data class Failed(val message: String) : DownloadProgress
}

object GitHubVersionUtils {

    private val repoSegmentRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    /**
     * Accepts "owner/repo" or any "https://github.com/owner/repo..." URL
     * and returns a normalized "owner/repo" string, or null if invalid.
     */
    fun normalizeRepo(raw: String): String? {
        var trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        trimmed = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        if (trimmed.startsWith("github.com/", ignoreCase = true)) {
            trimmed = trimmed.substringAfter("github.com/")
        }
        val parts = trimmed
            .substringBefore('?')
            .substringBefore('#')
            .split('/')
            .filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        val normalized = "$owner/$repo"
        return normalized.takeIf { repoSegmentRegex.matches(it) }
    }

    /**
     * Matches GitHub release tags published by android-release.yml (Crescent-V*, V*, v*)
     * and skylight-release.yml (Skylight-V*).
     */
    fun matchesChannel(tagName: String, channel: UpdateChannel): Boolean {
        val lower = tagName.trim().lowercase(Locale.US)
        return when (channel) {
            UpdateChannel.SKYLIGHT -> lower.startsWith("skylight-")
            UpdateChannel.CRESCENT -> {
                lower.startsWith("crescent-") ||
                    (lower.startsWith("v") && lower.length > 1 && lower[1].isDigit())
            }
        }
    }

    fun extractVersion(tagName: String): String {
        var cleaned = tagName.trim()
        val lower = cleaned.lowercase(Locale.US)
        if (lower.startsWith("crescent-")) cleaned = cleaned.substring("crescent-".length)
        else if (lower.startsWith("skylight-")) cleaned = cleaned.substring("skylight-".length)
        if (cleaned.startsWith("v", ignoreCase = true)) cleaned = cleaned.substring(1)
        return cleaned.trim().ifEmpty { tagName.trim() }
    }

    /**
     * Returns positive if [a] > [b], negative if [a] < [b], or 0 if equal.
     */
    fun compareVersions(a: String, b: String): Int {
        val pa = parseNumericParts(extractVersion(a))
        val pb = parseNumericParts(extractVersion(b))
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun parseNumericParts(version: String): List<Int> {
        val core = version.substringBefore('-').substringBefore('+')
        return core.split('.').mapNotNull { it.trim().toIntOrNull() }.ifEmpty { listOf(0) }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }
}
