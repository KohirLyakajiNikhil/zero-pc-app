package com.zeropc.app.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zeropc.app.AppViewModel
import com.zeropc.app.StudioTurn
import com.zeropc.app.data.ModelsInfo

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StudioScreen(
    vm: AppViewModel,
    hubUrl: String,
    models: ModelsInfo,
    modelsLoading: Boolean,
    selectedModel: String,
    showAllModels: Boolean,
    prompt: String,
    html: String,
    history: List<StudioTurn>,
    busy: String,
    message: String,
    messageError: Boolean,
    onOpenUrl: (String) -> Unit,
) {
    var viewMode by rememberSaveable { mutableStateOf(0) }
    var showModelSheet by remember { mutableStateOf(false) }
    val hasHtml = html.isNotBlank()
    val canGenerate = busy.isEmpty() && prompt.isNotBlank() && selectedModel.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "Website Studio",
            subtitle = "Chat with AI to design or refine a single-file site, preview & edit it, then ship it live.",
        )

        // Chat + prompt card
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "WEBSITE CHAT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (history.isNotEmpty() || hasHtml) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = busy.isEmpty()) { vm.newStudioSite() },
                    ) {
                        Text(
                            text = "Start fresh",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                onClick = { showModelSheet = true },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = selectedModel.ifEmpty { "Pick a model" },
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (history.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Describe the website you want. After it's generated, keep messaging to refine it — every update returns the complete page and builds on the current one.",
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                if (history.size > 8) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Continuing previous site work — ${history.size} messages in context. Keep messaging to refine, or tap Start fresh for a new site.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    history.takeLast(8).forEach { turn ->
                        StudioTurnBubble(turn)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { vm.updateStudioPrompt(it) },
                placeholder = {
                    Text(
                        text = if (hasHtml) {
                            "Ask for a change… e.g. 'Make the hero darker and add a pricing section'"
                        } else {
                            "Describe the website you want… e.g. 'A dark portfolio for a photographer with a gallery grid and a contact section'"
                        },
                        fontSize = 13.5.sp,
                    )
                },
                minLines = 2,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canGenerate) vm.generateSite() }),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = when {
                        busy == "generate" -> "Working…"
                        hasHtml -> "Send update"
                        else -> "Generate site"
                    },
                    onClick = { vm.generateSite() },
                    enabled = canGenerate,
                    loading = busy == "generate",
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.weight(1f),
                )
                GhostButton(
                    text = "Load current",
                    onClick = { vm.loadCurrentSite() },
                    enabled = busy.isEmpty(),
                    loading = busy == "load",
                    icon = Icons.Rounded.CloudDownload,
                    modifier = Modifier.weight(1f),
                )
            }
            if (message.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (messageError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (messageError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (busy.isNotEmpty()) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp),
                                strokeWidth = 2.dp,
                                color = if (messageError) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = message,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = if (messageError) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (busy == "generate") {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "The hub streams the page, validates it is complete and auto-continues if it gets cut off — usually 30–90 seconds (large pages can take a few minutes). Keep the app open.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Preview / HTML card
        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Preview / HTML",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                PillToggle(
                    options = listOf("Preview", "HTML"),
                    selectedIndex = viewMode,
                    onSelect = { viewMode = it },
                    modifier = Modifier.width(170.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(370.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (html.isBlank()) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (viewMode == 0) {
                    if (html.isBlank()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Nothing to preview yet — describe your site above, or load the current live page.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    setBackgroundColor(AndroidColor.WHITE)
                                    webViewClient = WebViewClient()
                                }
                            },
                            update = { web ->
                                if (web.tag != html) {
                                    web.tag = html
                                    web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = html,
                        onValueChange = { vm.updateStudioHtml(it) },
                        placeholder = { Text("Generated HTML appears here — you can also edit or paste your own.", fontSize = 12.sp) },
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxSize(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (html.isBlank()) "No page loaded"
                else "${html.length} characters · ${String.format(java.util.Locale.US, "%.1f KB", html.length / 1024.0)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradientButton(
                    text = if (busy == "deploy") "Deploying…" else "Deploy Live",
                    onClick = { vm.deploySite() },
                    enabled = busy.isEmpty() && html.isNotBlank(),
                    loading = busy == "deploy",
                    icon = Icons.Rounded.RocketLaunch,
                    modifier = Modifier.weight(1f),
                )
                GhostButton(
                    text = "Open /site/",
                    onClick = { onOpenUrl(hubUrl.trimEnd('/') + "/site/") },
                    enabled = true,
                    icon = Icons.Rounded.OpenInNew,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Deploy writes /site/ on the VM immediately and commits index.html to GitHub. Each chat message builds on the current page — tap Start fresh for a brand-new site.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showModelSheet) {
        ModelPickerSheet(
            models = models,
            selected = selectedModel,
            showAll = showAllModels,
            loading = modelsLoading,
            effort = vm.selectedEffort.value,
            onEffortSelect = { vm.selectEffort(it) },
            onSelect = {
                vm.selectModel(it)
                showModelSheet = false
            },
            onToggleAll = { vm.setShowAll(it) },
            onRefresh = { vm.loadModels(true) },
            onPingModels = { vm.refreshModelHealth() },
            onDismiss = { showModelSheet = false },
        )
    }
}

@Composable
private fun StudioTurnBubble(turn: StudioTurn) {
    val hc = MaterialTheme.colorScheme
    if (turn.role == "user") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 4.dp, bottomStart = 14.dp),
                color = hc.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, hc.primary.copy(alpha = 0.25f)),
                modifier = Modifier.widthIn(max = 290.dp),
            ) {
                Text(
                    text = turn.content,
                    color = hc.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
                color = if (turn.error) hc.errorContainer.copy(alpha = 0.6f)
                else if (isDarkColors()) hc.surfaceVariant.copy(alpha = 0.5f)
                else hc.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(
                    1.dp,
                    if (turn.error) hc.error.copy(alpha = 0.4f) else hc.outlineVariant.copy(alpha = 0.8f),
                ),
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = turn.content,
                        color = if (turn.error) hc.onErrorContainer else hc.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    if (turn.model.isNotBlank() || turn.chars > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = listOf(
                                turn.model,
                                if (turn.chars > 0) "${turn.chars} chars" else "",
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            fontSize = 10.5.sp,
                            color = hc.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
