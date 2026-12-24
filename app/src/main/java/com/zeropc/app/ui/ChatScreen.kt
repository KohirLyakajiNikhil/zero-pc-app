package com.zeropc.app.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zeropc.app.AppViewModel
import com.zeropc.app.ChatMessage
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo
import com.zeropc.app.data.AgentStep
import com.zeropc.app.data.ModelsInfo
import java.util.Locale

@Composable
fun ChatScreen(
    vm: AppViewModel,
    connection: ConnectionInfo,
    models: ModelsInfo,
    modelsLoading: Boolean,
    selectedModel: String,
    showAllModels: Boolean,
    messages: List<ChatMessage>,
    chatBusy: Boolean,
    chatActivity: String = "",
    chatLiveSteps: List<AgentStep> = emptyList(),
    onOpenUrl: (String) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var showModelSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, chatBusy, chatLiveSteps.size) {
        val count = messages.size + if (chatBusy) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (connection.state == ConnState.OFFLINE) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Hub offline",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            connection.message.ifEmpty { "Make sure Tailscale is connected." },
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = "Retry",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { vm.refreshAll(forceModels = true) },
                        showDot = false,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // Model selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { showModelSheet = true },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "MODEL",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            selectedModel.ifEmpty { "Select a model" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (modelsLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { vm.clearChat() },
                enabled = messages.isNotEmpty() && !chatBusy,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear chat",
                    tint = if (messages.isNotEmpty() && !chatBusy) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Messages
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                ChatEmptyState(
                    selectedModel = selectedModel,
                    onSuggestion = { input = it },
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                if (messages.size > 2) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Text(
                            text = "Resumed previous conversation — ${messages.size} messages in context. Keep chatting, or tap New chat to start over.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        MessageBubble(msg = msg, onOpenUrl = onOpenUrl)
                    }
                    if (chatBusy) {
                        item(key = "typing") {
                            TypingBubble(
                                model = selectedModel,
                                activity = chatActivity,
                                steps = chatLiveSteps,
                            )
                        }
                    }
                }
            }
        }

        // Composer
        ChatComposer(
            input = input,
            onInputChange = { input = it },
            busy = chatBusy,
            enabled = selectedModel.isNotEmpty(),
            onSend = {
                val text = input.trim()
                if (text.isNotEmpty()) {
                    vm.sendMessage(text)
                    input = ""
                }
            },
        )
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
private fun ChatEmptyState(
    selectedModel: String,
    onSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GradientIconBox(
            icon = Icons.Rounded.AutoAwesome,
            size = 64.dp,
            radius = 22.dp,
            iconSize = 30.dp,
        )
        Spacer(Modifier.height(14.dp))
        Text("How can I help?", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(5.dp))
        Text(
            text = if (selectedModel.isNotEmpty()) "GitHub + VM agent · $selectedModel"
            else "Pick a model above to start chatting",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        val suggestions = listOf(
            Triple("🚀", "Build PoojaMic and give me the APK", "Build target-android-app using your GitHub tools, check the latest release and give me the app-debug.apk download link to test on my phone."),
            Triple("🔍", "Check my repos & latest build status", "Check the VM hub status and show the latest GitHub Actions run and release for all my repos."),
            Triple("🛠", "Inspect the PoojaMic app structure", "List the files in target-android-app under app/src/main/java/com/poojamic/app and read app/build.gradle.kts to summarize the app."),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            suggestions.forEach { (emoji, label, prompt) ->
                Surface(
                    onClick = { onSuggestion(prompt) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "$emoji  $label",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatComposer(
    input: String,
    onInputChange: (String) -> Unit,
    busy: Boolean,
    enabled: Boolean,
    onSend: () -> Unit,
) {
    // While the agent is working you can still type and send follow-up instructions.
    val canSend = input.isNotBlank() && enabled
    val circleBrush = if (canSend || busy) BrandGradient
    else SolidColor(MaterialTheme.colorScheme.surfaceVariant)
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .padding(top = 6.dp, bottom = 10.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BasicTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                enabled = enabled,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                decorationBox = { inner ->
                    Box {
                        if (input.isEmpty()) {
                            Text(
                                if (busy) "Add instructions while the agent works…" else "Message Zero-PC…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                fontSize = 15.sp,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(circleBrush)
                    .clickable(enabled = canSend, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                if (busy && input.isBlank()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        Icons.Rounded.ArrowUpward,
                        contentDescription = if (busy) "Send instruction" else "Send",
                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage, onOpenUrl: (String) -> Unit) {
    if (msg.error) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(0.94f),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = msg.content,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        return
    }

    if (msg.role == "user") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 22.dp,
                            topEnd = 22.dp,
                            bottomEnd = 6.dp,
                            bottomStart = 22.dp,
                        )
                    )
                    .background(BrandGradient)
                    .padding(horizontal = 15.dp, vertical = 11.dp)
            ) {
                Text(
                    text = msg.content,
                    color = Color.White,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
            }
        }
        return
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 22.dp,
                bottomEnd = 22.dp,
                bottomStart = 22.dp,
            ),
            color = if (isDarkColors()) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                if (msg.reasoning.isNotBlank()) {
                    ReasoningPanel(msg.reasoning)
                }
                if (msg.steps.isNotEmpty()) {
                    if (msg.reasoning.isNotBlank()) Spacer(Modifier.height(8.dp))
                    AgentStepsPanel(msg.steps)
                }
                if (msg.content.isNotBlank()) {
                    if (msg.reasoning.isNotBlank() || msg.steps.isNotEmpty()) Spacer(Modifier.height(8.dp))
                    MarkdownText(msg.content)
                } else {
                    if (msg.reasoning.isNotBlank() || msg.steps.isNotEmpty()) Spacer(Modifier.height(8.dp))
                    Text(
                        text = "(No final answer" +
                            (if (msg.finishReason.isNotBlank()) " — finish: ${msg.finishReason}" else "") + ")",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                    )
                }
                val links = remember(msg.content) { extractLinks(msg.content) }
                if (links.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LinkChips(links = links, onOpenUrl = onOpenUrl)
                }
                if (msg.model.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = msg.model,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun toolLabel(tool: String): String = when (tool) {
    "get_vm_status" -> "Checked VM hub & GitHub"
    "list_files" -> "Listed repo files"
    "read_file" -> "Read file"
    "list_commits" -> "Listed commits"
    "write_files" -> "Committed files"
    "delete_file" -> "Deleted file"
    "trigger_workflow" -> "Triggered workflow"
    "get_build_status" -> "Checked builds & releases"
    else -> tool
}

@Composable
private fun AgentStepsPanel(steps: List<AgentStep>) {
    var expanded by remember { mutableStateOf(true) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "GitHub & VM actions (${steps.size})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse actions" else "Expand actions",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                steps.forEach { step ->
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = if (step.ok) Icons.Rounded.Check else Icons.Rounded.ErrorOutline,
                            contentDescription = if (step.ok) "Done" else "Failed",
                            tint = if (step.ok) SuccessColor else ErrorColor,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(13.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = toolLabel(step.tool),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val detail = step.summary.ifBlank { step.args }
                            if (detail.isNotBlank()) {
                                Text(
                                    text = detail,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val MD_LINK_REGEX = Regex("\\]\\((https?://[^\\s)]+)\\)")
private val BARE_URL_REGEX = Regex("https?://[^\\s<>\"')\\]]+")

private fun extractLinks(text: String): List<String> {
    if (text.isBlank()) return emptyList()
    val out = ArrayList<String>()
    val seen = HashSet<String>()
    fun add(raw: String) {
        var u = raw.trim().trimEnd('.', ',', ';', ':', '!', '?')
        if (u.endsWith(")") && !u.contains("(")) u = u.dropLast(1)
        if (!u.startsWith("http://") && !u.startsWith("https://")) return
        if (seen.add(u)) out.add(u)
    }
    MD_LINK_REGEX.findAll(text).forEach { add(it.groupValues[1]) }
    BARE_URL_REGEX.findAll(text).forEach { add(it.value) }
    return out.take(6)
}

private fun compactLinkLabel(url: String): String {
    val clean = url.substringAfter("://").removePrefix("www.").trimEnd('/')
    return if (clean.length <= 44) clean else clean.take(41) + "…"
}

@Composable
private fun LinkChips(links: List<String>, onOpenUrl: (String) -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        links.forEach { url ->
            val isApk = url.substringBefore('?').endsWith(".apk", ignoreCase = true)
            val label = if (isApk) {
                "Download " + url.substringBefore('?').substringAfterLast('/')
            } else {
                compactLinkLabel(url)
            }
            Surface(
                onClick = { onOpenUrl(url) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (isApk) Icons.Rounded.Download else Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isApk) {
                            Text(
                                text = "Opens in your browser to download & install",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasoningPanel(reasoning: String) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 3.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "Reasoning",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(16.dp),
            )
        }
        if (expanded) {
            Text(
                text = reasoning,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 4.dp, bottom = 4.dp)
                    .heightIn(max = 200.dp)
                    .verticalScroll(rememberScrollState()),
            )
        }
    }
}

@Composable
private fun TypingBubble(model: String, activity: String = "", steps: List<AgentStep> = emptyList()) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 22.dp,
                bottomEnd = 22.dp,
                bottomStart = 22.dp,
            ),
            color = if (isDarkColors()) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        activity.ifBlank { "Thinking with $model…" },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (steps.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    steps.takeLast(3).forEach { s ->
                        val prefix = if (s.ok) "✓ " else "✗ "
                        val label = s.tool + if (s.summary.isNotBlank()) " · ${s.summary}" else ""
                        Text(
                            prefix + label,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = if (s.ok) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        "You can keep typing — follow-ups are sent to the agent while it works.",
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

private fun providerLabel(provider: String?): String = when (provider) {
    "nvidia" -> "NVIDIA"
    "openrouter" -> "OpenRouter"
    "gemini" -> "Gemini"
    "groq" -> "Groq"
    "pollinations" -> "Pollinations"
    "kilo" -> "Kilo Gateway"
    "freeai" -> "Free.ai"
    null, "" -> "NVIDIA"
    else -> provider
}

private fun formatPingMs(ms: Int): String =
    if (ms >= 1000) String.format(Locale.US, "%.1fs", ms / 1000.0) else "$ms ms"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    models: ModelsInfo,
    selected: String,
    showAll: Boolean,
    loading: Boolean,
    onSelect: (String) -> Unit,
    onToggleAll: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onPingModels: () -> Unit,
    onDismiss: () -> Unit,
    effort: String = "none",
    onEffortSelect: (String) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val list = remember(models, showAll, query) {
        val base = if (showAll) models.all else models.chat
        if (query.isBlank()) base else base.filter { it.contains(query.trim(), ignoreCase = true) }
    }
    val health = models.health
    val running = health.running
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Choose a model",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onPingModels, enabled = !running && !loading) {
                    if (running) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = "Ping models and refresh health",
                            tint = if (loading) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh models",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${models.chat.size} chat models · ${models.all.size} total" +
                        (if (models.unhealthy.isNotEmpty()) " · ${models.unhealthy.size} unreachable hidden" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (!running) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = !loading, onClick = onPingModels)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            "Ping & refresh",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (running) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Pinging models… ${health.done}/${health.total} — fast ones get added and sorted first, dead ones get removed automatically.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (health.results.isNotEmpty()) {
                val ok = health.results.values.count { it.ok }
                val fail = health.results.values.count { !it.ok }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Last ping: $ok healthy, $fail unreachable. Unreachable models leave the chat list and come back when a ping succeeds.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search models…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Reasoning effort",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    effortChips(
                        current = effort,
                        onSelect = onEffortSelect,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (showAll) "Showing all endpoints (including embedding / vision tools and models hidden by ping)"
                    else "Showing chat-capable models that passed the last ping",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = showAll,
                    onCheckedChange = onToggleAll,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            Spacer(Modifier.height(4.dp))
            if (list.isEmpty()) {
                Text(
                    text = if (loading) "Loading models…" else "No models match. Tap Ping & refresh — keyless Kilo & Free.ai models and keyed providers are checked automatically.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(list, key = { it }) { id ->
                        val isSelected = id == selected
                        val meta = models.modelInfo[id]
                        val hr = health.results[id]
                        val pingOk = hr?.ok ?: meta?.healthy
                        val pingMs = hr?.ms?.takeIf { it > 0 } ?: meta?.pingMs ?: 0
                        val pingErr = hr?.error ?: meta?.pingError ?: ""
                        Surface(
                            onClick = { onSelect(id) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else Color.Transparent,
                            border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            else null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> MaterialTheme.colorScheme.primary
                                                pingOk == false -> ErrorColor
                                                else -> MaterialTheme.colorScheme.outline
                                            }
                                        )
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = id,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = buildString {
                                                val friendly = meta?.label.orEmpty().takeIf { it.isNotBlank() && it != id }
                                                if (friendly != null) {
                                                    append(if (friendly.length > 32) friendly.take(31) + "…" else friendly)
                                                    append(" · ")
                                                }
                                                append(providerLabel(meta?.provider))
                                                if (meta?.free == true) append(" · free")
                                                if (pingOk == true && pingMs > 0) append(" · ${formatPingMs(pingMs)}")
                                                if (id == models.default) append(" · server default")
                                            },
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (pingOk == false) {
                                        Text(
                                            text = "unreachable on last ping" + (if (pingErr.isNotBlank()) " — ${pingErr.take(90)}" else ""),
                                            fontSize = 10.sp,
                                            color = ErrorColor,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun effortChips(current: String, onSelect: (String) -> Unit) {
    val efforts = listOf(
        "none" to "None",
        "low" to "Low",
        "medium" to "Medium",
        "high" to "High",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        efforts.forEach { (value, label) ->
            val isSelected = current == value
            val hc = MaterialTheme.colorScheme
            Surface(
                onClick = { onSelect(value) },
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) hc.primary.copy(alpha = 0.2f) else hc.surfaceVariant.copy(alpha = 0.3f),
                border = if (isSelected) BorderStroke(1.dp, hc.primary.copy(alpha = 0.6f))
                else BorderStroke(1.dp, hc.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.padding(vertical = 2.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 10.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) hc.primary else hc.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }
    }
}
