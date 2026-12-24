package com.zeropc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zeropc.app.AppViewModel
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo
import com.zeropc.app.data.HubConfig

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    hubUrl: String,
    connection: ConnectionInfo,
    config: HubConfig?,
    themeMode: Int,
    chatCount: Int,
    configSaving: Boolean,
    configMessage: String,
    configMessageError: Boolean,
    onOpenUrl: (String) -> Unit,
) {
    var urlInput by rememberSaveable(hubUrl) { mutableStateOf(hubUrl) }
    var ghInput by remember { mutableStateOf("") }
    var nvInput by remember { mutableStateOf("") }
    var orInput by remember { mutableStateOf("") }
    var gemInput by remember { mutableStateOf("") }
    var groqInput by remember { mutableStateOf("") }
    var pollInput by remember { mutableStateOf("") }
    var kiloInput by remember { mutableStateOf("") }
    var modelInput by rememberSaveable(config?.defaultModel ?: "") {
        mutableStateOf(config?.defaultModel ?: "")
    }

    val models by vm.models.collectAsStateWithLifecycle()
    val healthBusy by vm.healthBusy.collectAsStateWithLifecycle()
    val healthMessage by vm.healthMessage.collectAsStateWithLifecycle()
    val healthMessageError by vm.healthMessageError.collectAsStateWithLifecycle()
    val updateInfo by vm.updateInfo.collectAsStateWithLifecycle()
    val updateChecking by vm.updateChecking.collectAsStateWithLifecycle()
    val updateMessage by vm.updateMessage.collectAsStateWithLifecycle()
    val updateMessageError by vm.updateMessageError.collectAsStateWithLifecycle()

    val online = connection.state == ConnState.ONLINE
    val owner = config?.githubOwner.orEmpty()
    val hc = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(
            title = "Settings",
            subtitle = "Hub connection, API keys, appearance and app info.",
        )

        // ---------------- Hub connection ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Text("HUB CONNECTION", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = hc.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = { Text(AppViewModel.DEFAULT_HUB_URL.ifEmpty { AppViewModel.SAMPLE_HUB_URL }, fontSize = 13.5.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (connection.state) {
                    ConnState.ONLINE -> StatusPill(
                        text = "Online · ${connection.ip.ifEmpty { "hub" }}" +
                            (if (connection.latencyMs > 0) " · ${connection.latencyMs} ms" else ""),
                        color = SuccessColor,
                    )
                    ConnState.CHECKING -> StatusPill(text = "Checking…", color = WarnColor)
                    ConnState.OFFLINE -> StatusPill(text = "Offline", color = ErrorColor)
                }
                Spacer(Modifier.weight(1f))
                if (AppViewModel.DEFAULT_HUB_URL.isNotBlank() && urlInput != AppViewModel.DEFAULT_HUB_URL) {
                    Text(
                        text = "Reset default",
                        color = hc.primary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable {
                                urlInput = AppViewModel.DEFAULT_HUB_URL
                                vm.saveHubUrl(AppViewModel.DEFAULT_HUB_URL)
                            }
                            .padding(6.dp),
                    )
                }
            }
            if (connection.state == ConnState.OFFLINE && connection.message.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(connection.message, fontSize = 12.5.sp, color = ErrorColor)
            }
            Spacer(Modifier.height(10.dp))
            GradientButton(
                text = "Connect",
                onClick = { vm.saveHubUrl(urlInput) },
                loading = connection.state == ConnState.CHECKING,
                enabled = urlInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "The FastAPI hub on your GCP VM. Use its Tailscale IP — this phone must have Tailscale switched on (an app can only reach the tailnet while Tailscale is connected).",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
        }

        // ---------------- App updates ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIconBox(icon = Icons.Rounded.CloudDownload, size = 38.dp, radius = 12.dp, iconSize = 20.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("App updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Installed v${vm.appVersionName} · build ${vm.appVersionCode}",
                        style = MaterialTheme.typography.bodySmall,
                        color = hc.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "The app asks the hub if a newer release exists, then hands the download to your browser. This app itself never downloads or launches APKs and doesn't request the \"install unknown apps\" permission, and every update is signed with the same private release key — so Play Protect stays happy and installs update in place.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            GhostButton(
                text = if (updateChecking) "Checking for updates…" else "Check for update",
                onClick = { vm.checkForUpdate() },
                enabled = online && !updateChecking,
                loading = updateChecking,
                icon = Icons.Rounded.CloudDownload,
                modifier = Modifier.fillMaxWidth(),
            )
            val info = updateInfo
            if (info != null && info.updateAvailable) {
                Spacer(Modifier.height(8.dp))
                GradientButton(
                    text = "Download v${info.latestVersionName.ifEmpty { "new" }} (build ${info.latestVersionCode})" +
                        (if (info.size > 0) " · ${formatBytes(info.size)}" else "") + " in browser",
                    onClick = { vm.openUpdateInBrowser() },
                    icon = Icons.Rounded.OpenInNew,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (info != null && info.releaseNotes.isNotBlank() && info.latestVersionCode > 0) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = hc.primary.copy(alpha = 0.07f),
                    border = BorderStroke(1.dp, hc.primary.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = "WHAT'S NEW IN v${info.latestVersionName.ifEmpty { info.latestVersionCode.toString() }}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = hc.primary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            MarkdownText(info.releaseNotes)
                        }
                    }
                }
            }
            if (updateMessage.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = updateMessage,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = if (updateMessageError) ErrorColor else hc.onSurfaceVariant,
                )
            }
            if (info != null && info.htmlUrl.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                AboutLink("Open release page", info.htmlUrl, onOpenUrl)
            }
        }

        // ---------------- API keys ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Text("API KEYS & DEFAULT MODEL", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = hc.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    text = "NVIDIA key " + if (config?.hasNvidiaKey == true) "✓" else "missing",
                    color = if (config?.hasNvidiaKey == true) SuccessColor else ErrorColor,
                )
                StatusPill(
                    text = "GitHub token " + if (config?.hasGithubToken == true) "✓" else "missing",
                    color = if (config?.hasGithubToken == true) SuccessColor else ErrorColor,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    text = "OpenRouter " + if (config?.hasOpenrouterKey == true) "✓" else "off",
                    color = if (config?.hasOpenrouterKey == true) SuccessColor else hc.onSurfaceVariant,
                    showDot = false,
                )
                StatusPill(
                    text = "Gemini " + if (config?.hasGeminiKey == true) "✓" else "off",
                    color = if (config?.hasGeminiKey == true) SuccessColor else hc.onSurfaceVariant,
                    showDot = false,
                )
                StatusPill(
                    text = "Groq " + if (config?.hasGroqKey == true) "✓" else "off",
                    color = if (config?.hasGroqKey == true) SuccessColor else hc.onSurfaceVariant,
                    showDot = false,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    text = "Kilo " + if (config?.hasKiloKey == true) "✓ key" else "keyless",
                    color = SuccessColor,
                    showDot = false,
                )
                StatusPill(
                    text = "Free.ai keyless",
                    color = SuccessColor,
                    showDot = false,
                )
            }
            if (config != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Repos: ${config.repoApp}, ${config.repoWeb}, ${config.repoController.ifEmpty { "zero-pc-app" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = hc.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = ghInput,
                onValueChange = { ghInput = it },
                placeholder = { Text("github_pat_… (leave blank to keep current)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "GitHub Personal Access Token — fine-grained, with Actions + Contents read/write on target-android-app, web-dashboard and zero-pc-app. Leave blank to keep the current token.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = nvInput,
                onValueChange = { nvInput = it },
                placeholder = { Text("nvapi-… (leave blank to keep current)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "NVIDIA Build API key (nvapi-…). Stored only in the VM's chmod 600 .env file; primary chat and website generation provider.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = orInput,
                onValueChange = { orInput = it },
                placeholder = { Text("OpenRouter key sk-or-… (optional free key)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "OpenRouter free models — create a free key at openrouter.ai/keys to unlock ~14 :free chat models.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = gemInput,
                onValueChange = { gemInput = it },
                placeholder = { Text("Gemini key AIza… (optional free key)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Google Gemini — free key at aistudio.google.com/apikey (free tier has per-minute / daily quotas).",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = groqInput,
                onValueChange = { groqInput = it },
                placeholder = { Text("Groq key gsk_… (optional free key)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Groq — free key at console.groq.com/keys. Very fast open-source models with a generous free tier.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = pollInput,
                onValueChange = { pollInput = it },
                placeholder = { Text("Pollinations key (optional — works without one)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pollinations works without a key, but the anonymous tier is limited to about 1 reply every 45 s per network. A free key raises the limit.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = kiloInput,
                onValueChange = { kiloInput = it },
                placeholder = { Text("Kilo Gateway key (optional — keyless works too)", fontSize = 13.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Kilo Gateway (ai-gateway.kilo.ai) and Free.ai work with no key at all — the hub pings their free models automatically. An optional Kilo key raises rate limits and unlocks more models.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it },
                placeholder = { Text("nvidia/nemotron-3.5-super-vl-120b-a12b", fontSize = 13.5.sp) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = hc.primary,
                    unfocusedBorderColor = hc.outlineVariant,
                    focusedContainerColor = hc.surface.copy(alpha = 0.4f),
                    unfocusedContainerColor = hc.surface.copy(alpha = 0.4f),
                ),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Default model id served by the hub when a client doesn't pick one.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            GradientButton(
                text = if (configSaving) "Saving…" else "Save keys",
                onClick = {
                    val gh = ghInput
                    val nv = nvInput
                    val orKey = orInput
                    val gm = gemInput
                    val gq = groqInput
                    val pl = pollInput
                    val kl = kiloInput
                    val dm = modelInput
                    ghInput = ""
                    nvInput = ""
                    orInput = ""
                    gemInput = ""
                    groqInput = ""
                    pollInput = ""
                    kiloInput = ""
                    vm.saveConfig(gh, nv, dm, orKey, gm, gq, pl, kl)
                },
                enabled = online && !configSaving,
                loading = configSaving,
                modifier = Modifier.fillMaxWidth(),
            )
            if (configMessage.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (configMessageError) hc.errorContainer.copy(alpha = 0.6f) else hc.primary.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (configMessageError) hc.error.copy(alpha = 0.4f) else hc.primary.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (configSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = hc.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = configMessage,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = if (configMessageError) hc.onErrorContainer else hc.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // ---------------- Model health ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIconBox(icon = Icons.Rounded.Speed, size = 38.dp, radius = 12.dp, iconSize = 20.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Model health (ping)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${models.chat.size} in chat list · ${models.all.size} total" +
                            (if (models.unhealthy.isNotEmpty()) " · ${models.unhealthy.size} hidden by ping" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = hc.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Nothing is hard-coded: the hub pings every chat-capable model and updates the list dynamically. Reachable models are added to the chat list (fastest first); unreachable ones are removed until a later ping succeeds. Results are saved on the hub.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            val running = models.health.running || healthBusy
            GradientButton(
                text = if (running) "Pinging… ${models.health.done}/${models.health.total}" else "Ping & refresh models",
                onClick = { vm.refreshModelHealth() },
                enabled = online && !healthBusy,
                loading = running,
                icon = Icons.Rounded.Speed,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!running) {
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    text = "Restore all models",
                    onClick = { vm.resetModelHealth() },
                    enabled = online && !healthBusy && models.health.results.isNotEmpty(),
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (healthMessage.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = healthMessage,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = if (healthMessageError) ErrorColor else hc.onSurfaceVariant,
                )
            }
            if (models.unhealthy.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Hidden by last ping: " + models.unhealthy.take(6).joinToString(", ") +
                        (if (models.unhealthy.size > 6) " …" else ""),
                    fontSize = 11.sp,
                    color = ErrorColor.copy(alpha = 0.9f),
                )
            }
        }

        // ---------------- Appearance ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Text("APPEARANCE", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = hc.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            PillToggle(
                options = listOf("System", "Light", "Dark"),
                selectedIndex = themeMode.coerceIn(0, 2),
                onSelect = { vm.setThemeMode(it) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ---------------- Battery & privacy ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Text("BATTERY & PRIVACY", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = hc.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Built to sip power: no background services, no push SDKs, no analytics, no ads. All live refresh (chat job progress, build status, Cloud VM states) runs only while the app is in the foreground and pauses completely when you switch away or lock the phone. Chat history stays on this phone; hub API keys and tokens stay on your VM (.env) and are never stored in the app.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "On Android: Settings → Battery → Zero-PC → Restricted is safe — the app only talks to your hub while you have it open.",
                fontSize = 11.5.sp,
                color = hc.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }

        // ---------------- Chat data ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Chat history", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (chatCount == 0) "No messages stored on this phone."
                        else "$chatCount messages stored locally on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = hc.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                GhostButton(
                    text = "Clear chat",
                    onClick = { vm.clearChat() },
                    enabled = chatCount > 0,
                )
            }
        }

        // ---------------- About ----------------
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIconBox(icon = Icons.Rounded.AutoAwesome, size = 48.dp, radius = 16.dp, iconSize = 24.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Zero-PC Controller", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("v${vm.appVersionName} · build ${vm.appVersionCode} · package com.zeropc.app", style = MaterialTheme.typography.bodySmall, color = hc.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Open-source, self-hosted command center for a headless cloud PC: the GCP VM runs Tailscale, the Zero-PC hub, an Android release builder and fullstack web hosting. NVIDIA Build plus keyless free models (Kilo Gateway, Free.ai) and optional free providers (OpenRouter, Gemini, Groq, Pollinations) handle AI inference. Chat runs a background agent that can run VM commands, inspect/delete GitHub repos, commit code, build and fix Android apps, create and deploy fullstack apps with APK links, and manage GCP instances. The Shell tab is your VM terminal over Tailscale; the Studio tab builds websites conversationally; the Cloud tab starts/stops/resets VMs.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            AboutLink("zero-pc-app — source, releases & license", AppViewModel.PROJECT_HOME, onOpenUrl)
            AboutLink("Privacy policy", AppViewModel.PROJECT_HOME + "/blob/main/PRIVACY.md", onOpenUrl)
            AboutLink("Architecture & Play Store notes", AppViewModel.PROJECT_HOME + "/blob/main/docs/ARCHITECTURE.md", onOpenUrl)
            if (owner.isNotBlank()) {
                AboutLink("zero-pc-hub — FastAPI orchestrator (yours)", "https://github.com/$owner/zero-pc-hub", onOpenUrl)
                AboutLink("web-dashboard — live site source (yours)", "https://github.com/$owner/web-dashboard", onOpenUrl)
                AboutLink("target-android-app — PoojaMic builds (yours)", "https://github.com/$owner/target-android-app", onOpenUrl)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "APK updates are signed with a private release key (never the public debug key), so Play Protect trusts the signing identity and new builds install straight over the old version. Tailscale must stay connected on this phone to reach the hub. MIT licensed.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun AboutLink(label: String, url: String, onOpenUrl: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenUrl(url) }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Rounded.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
        )
    }
}
