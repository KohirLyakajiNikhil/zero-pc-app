package com.zeropc.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zeropc.app.AppViewModel
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo

private data class TabItem(val label: String, val icon: ImageVector)

@Composable
fun AppRoot(vm: AppViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }

    val hubUrl by vm.hubUrl.collectAsStateWithLifecycle()
    val connection by vm.connection.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val models by vm.models.collectAsStateWithLifecycle()
    val modelsLoading by vm.modelsLoading.collectAsStateWithLifecycle()
    val selectedModel by vm.selectedModel.collectAsStateWithLifecycle()
    val showAllModels by vm.showAllModels.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val chatBusy by vm.chatBusy.collectAsStateWithLifecycle()
    val chatActivity by vm.chatActivity.collectAsStateWithLifecycle()
    val chatLiveSteps by vm.chatLiveSteps.collectAsStateWithLifecycle()
    val githubStatus by vm.githubStatus.collectAsStateWithLifecycle()
    val statusLoading by vm.statusLoading.collectAsStateWithLifecycle()
    val statusError by vm.statusError.collectAsStateWithLifecycle()
    val actionBusy by vm.actionBusy.collectAsStateWithLifecycle()
    val studioPrompt by vm.studioPrompt.collectAsStateWithLifecycle()
    val studioHtml by vm.studioHtml.collectAsStateWithLifecycle()
    val studioHistory by vm.studioHistory.collectAsStateWithLifecycle()
    val studioBusy by vm.studioBusy.collectAsStateWithLifecycle()
    val studioMessage by vm.studioMessage.collectAsStateWithLifecycle()
    val studioMessageError by vm.studioMessageError.collectAsStateWithLifecycle()
    val configSaving by vm.configSaving.collectAsStateWithLifecycle()
    val configMessage by vm.configMessage.collectAsStateWithLifecycle()
    val configMessageError by vm.configMessageError.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()

    // First run without a configured hub opens Settings so setup is obvious.
    var tab by rememberSaveable { mutableStateOf(if (hubUrl.isBlank()) 5 else 0) }

    val dark = isDarkColors()
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    LaunchedEffect(Unit) {
        vm.snackbar.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openUrl: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
        }
    }

    val tabs = remember {
        listOf(
            TabItem("Chat", Icons.Rounded.ChatBubbleOutline),
            TabItem("Build", Icons.Rounded.Build),
            TabItem("Studio", Icons.Rounded.AutoAwesome),
            TabItem("Shell", Icons.Rounded.Code),
            TabItem("Cloud", Icons.Rounded.Cloud),
            TabItem("Settings", Icons.Rounded.Tune),
        )
    }

    ZeroBackground {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                ZeroNavBar(tabs = tabs, selected = tab, onSelect = { tab = it })
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ZeroTopBar(
                    connection = connection,
                    hasHubUrl = hubUrl.isNotBlank(),
                    onRetry = { if (hubUrl.isBlank()) tab = 5 else vm.refreshAll() },
                    onSettings = { tab = 5 },
                )
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 14 }) togetherWith fadeOut(tween(150))
                    },
                    label = "tab-content",
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                ) { current ->
                    when (current) {
                        0 -> ChatScreen(
                            vm = vm,
                            connection = connection,
                            models = models,
                            modelsLoading = modelsLoading,
                            selectedModel = selectedModel,
                            showAllModels = showAllModels,
                            messages = messages,
                            chatBusy = chatBusy,
                            chatActivity = chatActivity,
                            chatLiveSteps = chatLiveSteps,
                            onOpenUrl = openUrl,
                        )
                        1 -> BuildScreen(
                            vm = vm,
                            hubUrl = hubUrl,
                            connection = connection,
                            status = githubStatus,
                            statusLoading = statusLoading,
                            statusError = statusError,
                            actionBusy = actionBusy,
                            onOpenUrl = openUrl,
                        )
                        2 -> StudioScreen(
                            vm = vm,
                            hubUrl = hubUrl,
                            models = models,
                            modelsLoading = modelsLoading,
                            selectedModel = selectedModel,
                            showAllModels = showAllModels,
                            prompt = studioPrompt,
                            html = studioHtml,
                            history = studioHistory,
                            busy = studioBusy,
                            message = studioMessage,
                            messageError = studioMessageError,
                            onOpenUrl = openUrl,
                        )
                        3 -> TerminalScreen(
                            vm = vm,
                            connection = connection,
                        )
                        4 -> CloudScreen(
                            vm = vm,
                            connection = connection,
                        )
                        else -> SettingsScreen(
                            vm = vm,
                            hubUrl = hubUrl,
                            connection = connection,
                            config = config,
                            themeMode = themeMode,
                            chatCount = messages.size,
                            configSaving = configSaving,
                            configMessage = configMessage,
                            configMessageError = configMessageError,
                            onOpenUrl = openUrl,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZeroTopBar(
    connection: ConnectionInfo,
    hasHubUrl: Boolean,
    onRetry: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradientIconBox(icon = Icons.Rounded.Bolt, size = 42.dp, radius = 14.dp, iconSize = 24.dp)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Zero-PC",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onRetry() }
                    .padding(vertical = 2.dp),
            ) {
                val dotColor: Color
                val label: String
                when (connection.state) {
                    ConnState.ONLINE -> {
                        dotColor = SuccessColor
                        label = "Hub online · ${connection.ip.ifEmpty { "tailnet" }}"
                    }
                    ConnState.CHECKING -> {
                        dotColor = WarnColor
                        label = "Connecting to hub…"
                    }
                    ConnState.OFFLINE -> {
                        dotColor = ErrorColor
                        label = if (hasHubUrl) "Hub offline · tap to retry" else "No hub set · open Settings"
                    }
                }
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onSettings,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        ) {
            Icon(
                Icons.Rounded.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ZeroNavBar(
    tabs: List<TabItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        tonalElevation = 0.dp,
    ) {
        tabs.forEachIndexed { index, item ->
            val isSelected = selected == index
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(index) },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
