package com.zeropc.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zeropc.app.AppViewModel
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo
import com.zeropc.app.TerminalEntry

private val QUICK_COMMANDS = listOf(
    "pwd",
    "ls -la",
    "df -h",
    "free -h",
    "uptime",
    "tailscale status",
    "docker ps",
    "git -C ~/zero-pc-hub log --oneline -5",
    "sudo systemctl status zero-pc-hub --no-pager -l",
)

/**
 * Terminal tab: an SSH-style shell for the hub VM. Commands are executed on
 * the VM by the hub (`POST /api/terminal/run`) over the Tailscale tunnel, so
 * no SSH keys or extra ports are needed on the phone. The hub keeps the
 * working directory per session and blocks secret files/commands.
 */
@Composable
fun TerminalScreen(
    vm: AppViewModel,
    connection: ConnectionInfo,
) {
    val entries by vm.terminalEntries.collectAsStateWithLifecycle()
    val busy by vm.terminalBusy.collectAsStateWithLifecycle()
    val cwd by vm.terminalCwd.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    val online = connection.state == ConnState.ONLINE

    LaunchedEffect(entries.size, busy) {
        withFrameNanos { }
        if (entries.isNotEmpty()) scroll.animateScrollTo(scroll.maxValue)
    }

    val send: () -> Unit = {
        val cmd = input.trim()
        if (cmd.isNotEmpty() && !busy && online) {
            vm.runTerminalCommand(cmd)
            input = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                ScreenTitle(
                    title = "VM Terminal",
                    subtitle = "Run shell commands on your hub VM over Tailscale. The session keeps its working directory between commands.",
                )
            }
            IconButton(
                onClick = { vm.resetTerminalSession() },
                enabled = !busy,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape),
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "New shell session",
                    tint = if (!busy) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                )
            }
            IconButton(
                onClick = { vm.clearTerminal() },
                enabled = entries.isNotEmpty() && !busy,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape),
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Clear terminal",
                    tint = if (entries.isNotEmpty() && !busy) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        StatusPill(
            text = if (cwd.isNotBlank()) "cwd $cwd" else "new session · home directory",
            color = if (online) SuccessColor else ErrorColor,
        )
        Spacer(Modifier.height(8.dp))

        if (connection.state == ConnState.OFFLINE) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = connection.message.ifEmpty { "Connect to the hub (and turn on Tailscale) to use the terminal." },
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isDarkColors()) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Your VM shell, in your pocket",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        "Type a command below or tap a quick command. Commands run as your hub VM user (sudo works without a password on the Zero-PC VM). The hub refuses commands that touch .env or key files, and output is capped to the last lines.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Try: df -h · free -h · tailscale status · docker ps · sudo systemctl status zero-pc-hub",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    entries.forEach { e -> TerminalBlock(e) }
                    if (busy) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Running on the VM…",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QUICK_COMMANDS.forEach { q ->
                Surface(
                    onClick = {
                        if (!busy && online) {
                            vm.runTerminalCommand(q)
                            input = ""
                        }
                    },
                    enabled = !busy && online,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = q,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        color = if (!busy && online) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        TerminalComposer(
            input = input,
            onInputChange = { input = it },
            busy = busy,
            enabled = online && !busy,
            onSend = send,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun TerminalBlock(e: TerminalEntry) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = "$ ${e.command}",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (e.output.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            SelectionContainer {
                Text(
                    text = e.output,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = if (e.ok) MaterialTheme.colorScheme.onSurface else ErrorColor,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val meta = buildString {
            append(if (e.ok) "✓ exit ${e.exitCode}" else "✗ exit ${e.exitCode}")
            if (e.timedOut) append(" · timed out")
            if (e.blocked) append(" · blocked by hub")
            if (e.durationMs > 0) append(" · ${e.durationMs} ms")
            if (e.cwd.isNotBlank()) append(" · ${e.cwd}")
        }
        Text(
            text = meta,
            fontSize = 10.5.sp,
            color = if (e.ok) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            else ErrorColor.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun TerminalComposer(
    input: String,
    onInputChange: (String) -> Unit,
    busy: Boolean,
    enabled: Boolean,
    onSend: () -> Unit,
) {
    val canSend = input.isNotBlank() && enabled
    val circleBrush = if (canSend || busy) BrandGradient
    else SolidColor(MaterialTheme.colorScheme.surfaceVariant)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                enabled = enabled,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                decorationBox = { inner ->
                    Box {
                        if (input.isEmpty()) {
                            Text(
                                if (busy) "Wait for the current command…" else "Type a command…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(circleBrush)
                    .clickable(enabled = canSend, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        Icons.Rounded.ArrowUpward,
                        contentDescription = "Run command",
                        tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}
