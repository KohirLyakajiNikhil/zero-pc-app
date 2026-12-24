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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zeropc.app.AppViewModel
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo
import com.zeropc.app.data.GithubStatus
import com.zeropc.app.data.HubProject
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
    val projects by vm.projects.collectAsStateWithLifecycle()
    val projectsLoading by vm.projectsLoading.collectAsStateWithLifecycle()
    val projectsError by vm.projectsError.collectAsStateWithLifecycle()
    val projectBusy by vm.projectBusy.collectAsStateWithLifecycle()
    val projectMessage by vm.projectMessage.collectAsStateWithLifecycle()
    val projectMessageError by vm.projectMessageError.collectAsStateWithLifecycle()

    val isResumed by rememberIsResumed()
    LaunchedEffect(connection.state) {
        if (connection.state == ConnState.ONLINE) {
            vm.refreshStatus(silent = true)
            vm.refreshProjects(silent = true)
        }
    }
    val active = listOfNotNull(status?.app, status?.web, status?.controller)
        .any { it.status == "queued" || it.status == "in_progress" }
    // Poll only while this screen is visible in the foreground — no background wakeups.
    LaunchedEffect(active, connection.state, isResumed) {
        if (connection.state == ConnState.ONLINE && active && isResumed) {
            while (isActive) {
                delay(5000)
                vm.refreshStatus(silent = true)
            }
        }
    }
    val projectBuilding = projects.any { it.build?.running == true }
    LaunchedEffect(projectBuilding, connection.state, isResumed) {
        if (connection.state == ConnState.ONLINE && projectBuilding && isResumed) {
            while (isActive) {
                delay(4000)
                vm.refreshProjects(silent = true)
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
                    subtitle = "Trigger builds, grab APKs and deploy your apps and site — all from the phone.",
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
        val owner = status?.owner.orEmpty().ifEmpty { "your GitHub account" }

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

        // 4 — Custom projects (created from chat, built/deployed on the VM)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Custom projects",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "New Android & fullstack web apps created from Chat, built and hosted on your hub VM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = { vm.refreshProjects() },
                enabled = connection.state == ConnState.ONLINE,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape),
            ) {
                if (projectsLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh custom projects",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (projectsError.isNotBlank()) {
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
                        text = projectsError,
                        color = ErrorColor,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = "Retry",
                        color = MaterialTheme.colorScheme.primary,
                        showDot = false,
                        modifier = Modifier.clickable { vm.refreshProjects() },
                    )
                }
            }
        }

        if (projectMessage.isNotBlank()) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = projectMessage,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = if (projectMessageError) ErrorColor else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (projects.isEmpty()) {
            if (projectsLoading) {
                GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Loading custom projects…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(
                        text = "No custom projects yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Open Chat and ask, for example: \"Create an Android app called Notes with a counter and dark theme, then build the APK\" or \"Create a fullstack web app for habit tracking and deploy it live\". New apps show up here with Build, Download and Deploy buttons.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        projects.forEach { project ->
            CustomProjectCard(
                project = project,
                canAct = connection.state == ConnState.ONLINE && actionBusy.isEmpty() && projectBusy.isEmpty(),
                projectBusy = projectBusy,
                onBuild = { vm.buildHubProject(project.name) },
                onDeploy = { vm.deployHubProject(project.name) },
                onStop = { vm.stopHubProject(project.name) },
                onOpenUrl = onOpenUrl,
            )
        }

        Text(
            text = "GitHub-hosted runners on public repos are free — CI builds usually finish in 2–4 minutes. Custom Android projects build on your hub VM with their own release keystore.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CustomProjectCard(
    project: HubProject,
    canAct: Boolean,
    projectBusy: String,
    onBuild: () -> Unit,
    onDeploy: () -> Unit,
    onStop: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val isAndroid = project.type == "android"
    val build = project.build
    val apk = project.apk
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val pill = if (isAndroid) {
        when {
            build?.running == true -> RunPill("Building…", WarnColor)
            build?.ok == true -> RunPill("Built", SuccessColor)
            build != null && build.error.isNotBlank() -> RunPill("Failed", ErrorColor)
            apk != null -> RunPill("APK ready", SuccessColor)
            else -> RunPill("Not built", neutral)
        }
    } else {
        if (project.serviceActive) RunPill("Live", SuccessColor) else RunPill("Stopped", neutral)
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientIconBox(icon = if (isAndroid) Icons.Rounded.Smartphone else Icons.Rounded.Language)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = project.title.ifBlank { project.name },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = project.name + " · " + if (isAndroid) "Android release APK · VM build" else "Node fullstack · VM service",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(text = pill.label, color = pill.color)
        }
        if (project.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = project.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))

        if (isAndroid) {
            val building = build?.running == true
            if (building && build != null) {
                Text(
                    text = "Building on the VM" +
                        (if (build.versionName.isNotBlank()) " · v${build.versionName} (build ${build.versionCode})" else "") +
                        " · stage: ${build.stage.ifEmpty { "working" }}…",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarnColor,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
            } else if (build != null && build.error.isNotBlank()) {
                Text(
                    text = "Build failed: ${build.error.take(500)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorColor,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
            } else if (apk != null) {
                val apkSize = formatBytes(apk.size)
                val whenText = relativeTime(apk.publishedAt)
                Text(
                    text = "Signed release ${apk.name}" +
                        (if (apkSize.isNotEmpty()) " · $apkSize" else "") +
                        (if (whenText.isNotBlank()) " · $whenText" else "") +
                        " — installs over older builds (same project key).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            } else {
                Text(
                    text = "No APK yet — build the signed release on the VM, then download it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = if (apk != null) "Rebuild APK" else "Build APK",
                    onClick = onBuild,
                    enabled = canAct && !building,
                    loading = projectBusy == "build:${project.name}" || building,
                    icon = Icons.Rounded.Bolt,
                    modifier = Modifier.weight(1f),
                )
                if (apk != null) {
                    GhostButton(
                        text = "Download APK",
                        onClick = { onOpenUrl(apk.downloadUrl) },
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            val live = project.serviceActive && project.url.isNotBlank()
            Text(
                text = when {
                    live -> "Live at ${project.url}"
                    project.url.isNotBlank() -> "Deploys as a systemd service at ${project.url} (currently stopped)."
                    else -> "No port assigned yet — deploy to start the service."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (live) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (live) FontWeight.Medium else FontWeight.Normal,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = if (live) "Redeploy live" else "Deploy live",
                    onClick = onDeploy,
                    enabled = canAct,
                    loading = projectBusy == "deploy:${project.name}",
                    icon = Icons.Rounded.RocketLaunch,
                    modifier = Modifier.weight(1f),
                )
                if (live) {
                    GhostButton(
                        text = "Open live",
                        onClick = { onOpenUrl(project.url) },
                        icon = Icons.Rounded.OpenInNew,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (project.serviceActive) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (projectBusy == "stop:${project.name}") "Stopping service…" else "Stop service",
                    color = if (canAct) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = canAct) { onStop() }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                )
            }
        }

        if (project.repoUrl.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "View repo on GitHub →",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenUrl(project.repoUrl) }
                    .padding(vertical = 3.dp),
            )
        }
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
