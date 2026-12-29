package com.example.update

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.ThermalGreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun GitHubUpdateCard(
    channel: UpdateChannel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { GitHubUpdateRepository(context) }
    val prefs by repo.prefsFlow.collectAsStateWithLifecycle(initialValue = GitHubUpdatePrefs())
    val currentVersion = remember(repo) { repo.getInstalledVersionName() }

    var updateState by remember(channel) { mutableStateOf<GitHubUpdateState>(GitHubUpdateState.Idle) }
    var downloadJob by remember(channel) { mutableStateOf<Job?>(null) }
    var isEditingRepo by remember { mutableStateOf(false) }
    var repoDraft by remember { mutableStateOf("") }
    var repoError by remember { mutableStateOf<String?>(null) }
    var autoCheckedOnce by remember(channel) { mutableStateOf(false) }

    // Cancel any active download when leaving the card.
    DisposableEffect(Unit) {
        onDispose {
            downloadJob?.cancel()
            downloadJob = null
        }
    }

    // Re-check "Install unknown apps" permission when returning from system settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val st = updateState
                if (st is GitHubUpdateState.ReadyToInstall) {
                    val needsPerm = !repo.canInstallPackages()
                    if (needsPerm != st.needsInstallPermission) {
                        updateState = st.copy(needsInstallPermission = needsPerm)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(prefs.repo, isEditingRepo) {
        if (isEditingRepo) {
            repoDraft = prefs.repo
        }
    }

    LaunchedEffect(prefs.repo, prefs.autoCheckEnabled, channel) {
        if (!autoCheckedOnce && prefs.repo.isNotBlank() && prefs.autoCheckEnabled) {
            autoCheckedOnce = true
            updateState = GitHubUpdateState.Checking
            updateState = repo.checkForUpdates(channel, prefs.repo)
        }
    }

    fun triggerCheck(targetRepo: String = prefs.repo) {
        if (targetRepo.isBlank()) {
            updateState = GitHubUpdateState.NeedsRepository
            isEditingRepo = true
            return
        }
        downloadJob?.cancel()
        downloadJob = null
        scope.launch {
            updateState = GitHubUpdateState.Checking
            updateState = repo.checkForUpdates(channel, targetRepo)
        }
    }

    fun startDownload(release: GitHubReleaseInfo) {
        if (release.assetName == null || !release.downloadUrl.lowercase().endsWith(".apk")) {
            repo.openUrl(release.htmlUrl.ifBlank { release.downloadUrl })
            return
        }
        downloadJob?.cancel()
        downloadJob = scope.launch {
            updateState = GitHubUpdateState.Downloading(
                release = release,
                bytesDownloaded = 0L,
                totalBytes = release.assetSizeBytes ?: -1L,
            )
            repo.downloadApk(channel, release).collect { progress ->
                when (progress) {
                    is DownloadProgress.Progress -> {
                        updateState = GitHubUpdateState.Downloading(
                            release = release,
                            bytesDownloaded = progress.bytesDownloaded,
                            totalBytes = progress.totalBytes,
                        )
                    }
                    is DownloadProgress.Completed -> {
                        val canInstall = repo.canInstallPackages()
                        updateState = GitHubUpdateState.ReadyToInstall(
                            release = release,
                            apkFile = progress.file,
                            needsInstallPermission = !canInstall,
                        )
                        if (canInstall) {
                            repo.installApk(progress.file)
                        }
                    }
                    is DownloadProgress.Failed -> {
                        updateState = GitHubUpdateState.Error(
                            message = progress.message,
                            fallbackRelease = release,
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .padding(14.dp)
            .testTag("github_update_card_${channel.apkPrefix}"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(RainBlue.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = RainBlue,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${channel.displayName} Updates (GitHub)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val lastCheckSuffix = if (prefs.lastCheckedMillis > 0L) {
                        val formatted = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(prefs.lastCheckedMillis))
                        " · Checked $formatted"
                    } else {
                        ""
                    }
                    Text(
                        text = "Installed v$currentVersion$lastCheckSuffix",
                        style = MaterialTheme.typography.bodySmall.copy(color = OnSkyMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (prefs.repo.isNotBlank() && !isEditingRepo) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable {
                            repoError = null
                            repoDraft = prefs.repo
                            isEditingRepo = true
                        }
                        .testTag("github_update_edit_repo_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit GitHub repository",
                        tint = OnSkySecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Repository configuration field
        AnimatedVisibility(visible = prefs.repo.isBlank() || isEditingRepo) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter your GitHub repository (owner/repo or URL) to pull and install releases.",
                    style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(
                            0.9.dp,
                            if (repoError != null) ThermalCoral.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                            RoundedCornerShape(14.dp),
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (repoDraft.isEmpty()) {
                            Text(
                                text = DEFAULT_GITHUB_REPO,
                                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyMuted),
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = repoDraft,
                            onValueChange = {
                                repoDraft = it
                                repoError = null
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = OnSkyPrimary),
                            cursorBrush = SolidColor(RainBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_repo_input"),
                        )
                    }
                }
                if (repoError != null) {
                    Text(
                        text = repoError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(color = ThermalCoral),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                val saved = repo.saveRepo(repoDraft)
                                if (saved == null) {
                                    repoError = "Use format owner/repo or a valid github.com link."
                                } else {
                                    repoError = null
                                    isEditingRepo = false
                                    triggerCheck(saved)
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RainBlue),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("github_repo_save_button"),
                    ) {
                        Text("Save & Check", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    if (isEditingRepo && prefs.repo.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                repoError = null
                                isEditingRepo = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("github_repo_cancel_button"),
                        ) {
                            Text("Cancel", color = OnSkyPrimary)
                        }
                    }
                }
            }
        }

        // Configured repo controls
        if (prefs.repo.isNotBlank() && !isEditingRepo) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prefs.repo,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = RainBlue,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Auto-check on open",
                        style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                    )
                }
                Switch(
                    checked = prefs.autoCheckEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { repo.setAutoCheckEnabled(enabled) }
                    },
                    modifier = Modifier.testTag("github_auto_check_switch"),
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = RainBlue,
                        checkedThumbColor = Color.White,
                    ),
                )
            }

            // Status panel
            when (val st = updateState) {
                GitHubUpdateState.Idle, GitHubUpdateState.NeedsRepository -> Unit
                GitHubUpdateState.Checking -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            color = RainBlue,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Checking GitHub releases…",
                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                        )
                    }
                }
                is GitHubUpdateState.UpToDate -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ThermalGreen.copy(alpha = 0.14f))
                            .border(0.8.dp, ThermalGreen.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Up to date",
                            tint = ThermalGreen,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (st.latestRelease != null) {
                                "You’re up to date (latest: v${st.latestRelease.version})."
                            } else {
                                "You’re up to date (no ${channel.displayName} releases found yet)."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkyPrimary),
                        )
                    }
                }
                is GitHubUpdateState.UpdateAvailable -> {
                    val release = st.release
                    val hasDirectApk = release.assetName != null && release.downloadUrl.lowercase().endsWith(".apk")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SolarAmber.copy(alpha = 0.14f))
                            .border(0.9.dp, SolarAmber.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDownload,
                                contentDescription = "Update available",
                                tint = SolarAmber,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Update available: v${release.version}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = OnSkyPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        val metaParts = buildList {
                            release.assetName?.let { add(it) }
                            release.assetSizeBytes?.let {
                                val sizeLabel = GitHubVersionUtils.formatBytes(it)
                                if (sizeLabel.isNotBlank()) add(sizeLabel)
                            }
                            if (release.publishedAt.isNotBlank()) add(release.publishedAt)
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.copy(color = OnSkySecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (release.releaseNotes.isNotBlank()) {
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall.copy(color = OnSkyPrimary.copy(alpha = 0.9f)),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { startDownload(release) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RainBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("github_download_update_button"),
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasDirectApk) "Download & Install" else "Open Release",
                                    color = Color.White,
                                    maxLines = 1,
                                )
                            }
                            if (release.htmlUrl.isNotBlank() && release.htmlUrl != release.downloadUrl) {
                                OutlinedButton(
                                    onClick = { repo.openUrl(release.htmlUrl) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("github_open_release_button"),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open GitHub release page",
                                        tint = OnSkyPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                is GitHubUpdateState.Downloading -> {
                    val fraction = if (st.totalBytes > 0L) {
                        (st.bytesDownloaded.toFloat() / st.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                    val progressLabel = if (st.totalBytes > 0L) {
                        val pct = ((fraction ?: 0f) * 100).toInt()
                        "${GitHubVersionUtils.formatBytes(st.bytesDownloaded)} / ${GitHubVersionUtils.formatBytes(st.totalBytes)} ($pct%)"
                    } else {
                        GitHubVersionUtils.formatBytes(st.bytesDownloaded).ifBlank { "Starting download…" }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(RainBlue.copy(alpha = 0.14f))
                            .border(0.9.dp, RainBlue.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Downloading v${st.release.version}…",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = OnSkyPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            Text(
                                text = progressLabel,
                                style = MaterialTheme.typography.labelSmall.copy(color = OnSkySecondary),
                            )
                        }
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = RainBlue,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = RainBlue,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                downloadJob?.cancel()
                                downloadJob = null
                                updateState = GitHubUpdateState.UpdateAvailable(currentVersion, st.release)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("github_cancel_download_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancel Download", color = OnSkyPrimary)
                        }
                    }
                }
                is GitHubUpdateState.ReadyToInstall -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ThermalGreen.copy(alpha = 0.14f))
                            .border(0.9.dp, ThermalGreen.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = "Ready to install",
                                tint = ThermalGreen,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Ready to install v${st.release.version}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = OnSkyPrimary,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Text(
                            text = if (st.needsInstallPermission) {
                                "Allow “Install unknown apps” for ${channel.displayName}, then return to finish installing."
                            } else {
                                "${st.apkFile.name} is downloaded and ready."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                        )
                        Button(
                            onClick = {
                                if (!repo.canInstallPackages()) {
                                    repo.openUnknownSourcesSettings()
                                } else {
                                    val launched = repo.installApk(st.apkFile)
                                    if (!launched) {
                                        updateState = GitHubUpdateState.Error(
                                            message = "Couldn’t launch the Android installer. You can download it from the release page instead.",
                                            fallbackRelease = st.release,
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ThermalGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("github_install_update_button"),
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (st.needsInstallPermission) "Allow & Install" else "Install Update",
                                color = Color.Black,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                is GitHubUpdateState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ThermalCoral.copy(alpha = 0.14f))
                            .border(0.8.dp, ThermalCoral.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Update check error",
                                tint = ThermalCoral,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = st.message,
                                style = MaterialTheme.typography.bodySmall.copy(color = OnSkyPrimary),
                            )
                        }
                        val fallback = st.fallbackRelease
                        if (fallback != null) {
                            OutlinedButton(
                                onClick = { repo.openUrl(fallback.downloadUrl.ifBlank { fallback.htmlUrl }) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("github_fallback_browser_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open in Browser", color = OnSkyPrimary)
                            }
                        }
                    }
                }
            }

            if (updateState !is GitHubUpdateState.Downloading) {
                OutlinedButton(
                    onClick = { triggerCheck() },
                    enabled = updateState !is GitHubUpdateState.Checking,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("github_check_updates_button"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = RainBlue, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check for Updates", color = OnSkyPrimary, maxLines = 1)
                }
            }
        }
    }
}
