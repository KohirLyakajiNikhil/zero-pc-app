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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.OpenInNew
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
    var modelInput by rememberSaveable(config?.defaultModel ?: "") {
        mutableStateOf(config?.defaultModel ?: "")
    }

    val online = connection.state == ConnState.ONLINE
    val owner = config?.githubOwner?.ifEmpty { null } ?: "KohirLyakajiNikhil"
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
                placeholder = { Text(AppViewModel.DEFAULT_HUB_URL, fontSize = 13.5.sp) },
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
                text = "NVIDIA Build API key (nvapi-…). Stored only in the VM's chmod 600 .env file; used for all chat and website generation.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it },
                placeholder = { Text("qwen/qwen4-35b-a3b", fontSize = 13.5.sp) },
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
                    val dm = modelInput
                    ghInput = ""
                    nvInput = ""
                    vm.saveConfig(gh, nv, dm)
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
                    Text("v1.0.0 · package com.zeropc.app", style = MaterialTheme.typography.bodySmall, color = hc.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Your pocket command center for a headless cloud setup: the tiny GCP VM only runs Tailscale and the Zero-PC hub. NVIDIA Build handles AI inference, GitHub Actions builds the Android APKs, and the VM serves your website at /site/.",
                style = MaterialTheme.typography.bodySmall,
                color = hc.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            AboutLink("zero-pc-app — this app's source & releases", "https://github.com/$owner/zero-pc-app", onOpenUrl)
            AboutLink("zero-pc-hub — FastAPI orchestrator", "https://github.com/$owner/zero-pc-hub", onOpenUrl)
            AboutLink("web-dashboard — live site source", "https://github.com/$owner/web-dashboard", onOpenUrl)
            AboutLink("target-android-app — PoojaMic builds", "https://github.com/$owner/target-android-app", onOpenUrl)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "APK updates are signed with a fixed debug key, so new builds install straight over the old version. Tailscale must stay connected on this phone to reach the hub.",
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
