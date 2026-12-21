package com.zeropc.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zeropc.app.AppViewModel
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo
import com.zeropc.app.data.GithubStatus
import com.zeropc.app.data.ReleaseAsset
import com.zeropc.app.data.RunInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private data class RunPill(val label: String, val color: Color)

@Composable
private fun runPill(run: RunInfo?): RunPill {
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    if (run == null) return RunPill("No runs", neutral)
    if (run.error.isNotBlank()) return RunPill("Error", ErrorColor)
    return when {
        run.status == "completed" && run.conclusion == "success" -> RunPill("Success", SuccessColor)
        run.status == "completed" -> {
            val label = run.conclusion.ifBlank { "failed" }
            RunPill(label.replaceFirstChar { it.uppercase() }, ErrorColor)
        }
        run.status == "in_progress" -> RunPill("Building…", WarnColor)
        run.status == "queued" -> RunPill("Queued", WarnColor)
        else -> RunPill(run.status.ifBlank { "Unknown" }, neutral)
    }
}

@Composable
fun BuildScreen(
    vm: AppViewModel,
    hubUrl: String,
    connection: ConnectionInfo,
    status: GithubStatus?,
    statusLoading: Boolean,
    statusError: String,
    actionBusy: String,
    onOpenUrl: (String) -> Unit,
) {
    LaunchedEffect(connection.state) {
        if (connection.state == ConnState.ONLINE) vm.refreshStatus(silent = true)
    }
    val active = listOfNotNull(status?.app, status?.web, status?.controller)
        .any { it.status == "queued" || it.status == "in_progress" }
    LaunchedEffect(active, connection.state) {
        if (connection.state == ConnState.ONLINE && active) {
            while (isActive) {
                delay(5000)
                vm.refreshStatus(silent = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                ScreenTitle(
                    title = "Build & Ship",
                    subtitle = "Trigger GitHub Actions, grab APKs and deploy your site — all from the phone.",
                )
            }
            IconButton(
                onClick = { vm.refreshStatus() },
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape),
            ) {
                if (statusLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh status",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (connection.state == ConnState.OFFLINE) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Hub offline", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            connection.message.ifEmpty { "Check that Tailscale is connected on this phone." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = "Retry",
                        color = MaterialTheme.colorScheme.primary,
                        showDot = false,
                        modifier = Modifier.clickable { vm.refreshAll(forceModels = false) },
                    )
                }
            }
        }

        if (statusError.isNotBlank()) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = statusError,
                        color = ErrorColor,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = "Retry",
                        color = MaterialTheme.colorScheme.primary,
                        showDot = false,
                        modifier = Modifier.clickable { vm.refreshStatus() },
                    )
                }
            }
        }

        if (status == null && statusLoading) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Loading GitHub status…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val canAct = connection.state == ConnState.ONLINE && actionBusy.isEmpty()
        val owner = status?.owner?.ifEmpty { "KohirLyakajiNikhil" } ?: "KohirLyakajiNikhil"

        // 1 — PoojaMic APK
        val appRelease = status?.appRelease
        val apkAsset = appRelease?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        ProjectCard(
            icon = Icons.Rounded.Smartphone,
            title = "PoojaMic App",
            subtitle = "${status?.repoApp?.ifEmpty { "target-android-app" } ?: "target-android-app"} · Android APK",
            run = status?.app,
            onOpenUrl = onOpenUrl,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = "Build APK",
                    onClick = { vm.triggerBuild("apk") },
                    enabled = canAct,
                    loading = actionBusy == "apk",
                    icon = Icons.Rounded.Bolt,
                    modifier = Modifier.weight(1f),
                )
                if (apkAsset != null) {
                    GhostButton(
                        text = "Download" + formatBytes(apkAsset.size).let { if (it.isNotEmpty()) " · $it" else "" },
                        onClick = { onOpenUrl(apkAsset.downloadUrl) },
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val releaseNote = when {
                apkAsset != null -> "Release ${appRelease.tagName} · ${apkAsset.name} — tap Download to install the latest debug build."
                appRelease?.error?.isNotBlank() == true -> "Release error: ${appRelease.error}"
                else -> "No APK in the latest-dev release yet — tap Build APK to make one."
            }
            Text(
                text = releaseNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 2 — Zero-PC Controller (this app)
        val ctrlRelease = status?.controllerRelease
        val ctrlAsset = ctrlRelease?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        ProjectCard(
            icon = Icons.Rounded.AutoAwesome,
            title = "Zero-PC Controller",
            subtitle = "${status?.repoController?.ifEmpty { "zero-pc-app" } ?: "zero-pc-app"} · this app",
            run = status?.controller,
            onOpenUrl = onOpenUrl,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = "Rebuild app",
                    onClick = { vm.triggerBuild("controller") },
                    enabled = canAct,
                    loading = actionBusy == "controller",
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.weight(1f),
                )
                if (ctrlAsset != null) {
                    GhostButton(
                        text = "Download APK",
                        onClick = { onOpenUrl(ctrlAsset.downloadUrl) },
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (ctrlAsset != null) {
                    "Latest build ${relativeTime(status?.controller?.updatedAt ?: ctrlRelease.publishedAt)} · " +
                        "${formatBytes(ctrlAsset.size)}. Signed with the same key, so it installs right over this app."
                } else {
                    "No controller APK in the latest-dev release yet — tap Rebuild app or open the repo on GitHub ($owner)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 3 — Web dashboard
        ProjectCard(
            icon = Icons.Rounded.Language,
            title = "Web Dashboard",
            subtitle = "${status?.repoWeb?.ifEmpty { "web-dashboard" } ?: "web-dashboard"} · live at /site/",
            run = status?.web,
            onOpenUrl = onOpenUrl,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = "Deploy site",
                    onClick = { vm.triggerBuild("web") },
                    enabled = canAct,
                    loading = actionBusy == "web",
                    icon = Icons.Rounded.RocketLaunch,
                    modifier = Modifier.weight(1f),
                )
                GhostButton(
                    text = "Open live site",
                    onClick = { onOpenUrl(hubUrl.trimEnd('/') + "/site/") },
                    icon = Icons.Rounded.OpenInNew,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Deploy pulls the latest web-dashboard commit onto the VM. Use Studio to generate brand-new pages.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = "GitHub-hosted runners on public repos are free — builds usually finish in 2–4 minutes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ProjectCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    run: RunInfo?,
    onOpenUrl: (String) -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientIconBox(icon = icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val pill = runPill(run)
            StatusPill(text = pill.label, color = pill.color)
        }
        Spacer(Modifier.height(12.dp))
        RunSummary(run = run, onOpenUrl = onOpenUrl)
        Spacer(Modifier.height(12.dp))
        actions()
    }
}

@Composable
private fun RunSummary(run: RunInfo?, onOpenUrl: (String) -> Unit) {
    if (run == null) {
        Text(
            text = "No workflow runs found yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    if (run.error.isNotBlank()) {
        Text(
            text = "GitHub error: ${run.error}",
            style = MaterialTheme.typography.bodySmall,
            color = ErrorColor,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (run.displayTitle.isNotBlank()) {
            Text(
                text = run.displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val meta = buildString {
            if (run.runNumber > 0) append("Run #${run.runNumber} · ")
            append(run.status.ifBlank { "unknown" })
            if (run.conclusion.isNotBlank()) append(" / ${run.conclusion}")
            val whenText = relativeTime(run.updatedAt)
            if (whenText.isNotBlank()) append(" · $whenText")
        }
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (run.htmlUrl.isNotBlank()) {
            Text(
                text = "View run on GitHub →",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenUrl(run.htmlUrl) }
                    .padding(vertical = 3.dp),
            )
        }
    }
}
