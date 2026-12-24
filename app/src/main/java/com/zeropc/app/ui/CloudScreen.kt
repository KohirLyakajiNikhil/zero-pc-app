package com.zeropc.app.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zeropc.app.AppViewModel
import com.zeropc.app.ConnState
import com.zeropc.app.ConnectionInfo
import com.zeropc.app.data.GcpInstance
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val GCP_TRANSITIONAL = setOf(
    "PROVISIONING", "STAGING", "STOPPING", "SUSPENDING", "REPAIRING", "RESUMING", "DEPROVISIONING",
)

@Composable
fun CloudScreen(
    vm: AppViewModel,
    connection: ConnectionInfo,
) {
    val status by vm.gcpStatus.collectAsStateWithLifecycle()
    val loading by vm.gcpLoading.collectAsStateWithLifecycle()
    val error by vm.gcpError.collectAsStateWithLifecycle()
    val actionBusy by vm.gcpActionBusy.collectAsStateWithLifecycle()
    val message by vm.gcpMessage.collectAsStateWithLifecycle()
    val messageError by vm.gcpMessageError.collectAsStateWithLifecycle()

    var confirm by remember { mutableStateOf<Pair<GcpInstance, String>?>(null) }

    LaunchedEffect(connection.state) {
        if (connection.state == ConnState.ONLINE) vm.refreshGcp(silent = status != null)
    }

    val isResumed by rememberIsResumed()
    val transitional = status?.instances?.any { it.status.uppercase() in GCP_TRANSITIONAL } == true
    LaunchedEffect(transitional, connection.state, isResumed) {
        if (connection.state == ConnState.ONLINE && transitional && actionBusy.isEmpty() && isResumed) {
            while (isActive) {
                delay(5000)
                vm.refreshGcp(silent = true)
            }
        }
    }
    confirm?.let { (inst, action) ->
        val verb = action.replaceFirstChar { it.uppercase() }
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("$verb ${inst.name}?") },
            text = {
                Text(
                    when (action) {
                        "stop" -> "This shuts down the VM. Anything running on it stops until you start it again."
                        "reset" -> "This hard-resets the VM (like pulling the power plug). Unsaved work in memory is lost."
                        "suspend" -> "This suspends the VM and freezes its state until you resume it."
                        else -> "Are you sure?"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    vm.gcpInstanceAction(inst, action)
                }) { Text(verb) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text("Cancel") }
            },
        )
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
                    title = "Cloud & VMs",
                    subtitle = "Start, stop or reset your Google Cloud Compute Engine instances from the phone.",
                )
            }
            IconButton(
                onClick = { vm.refreshGcp() },
                enabled = connection.state == ConnState.ONLINE,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape),
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Refresh instances",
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

        if (error.isNotBlank()) {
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
                        text = error,
                        color = ErrorColor,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = "Retry",
                        color = MaterialTheme.colorScheme.primary,
                        showDot = false,
                        modifier = Modifier.clickable { vm.refreshGcp() },
                    )
                }
            }
        }

        val st = status
        if (st != null) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradientIconBox(icon = Icons.Rounded.Cloud, size = 38.dp, radius = 12.dp, iconSize = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "GCP PROJECT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = st.project.ifEmpty { "—" },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                        )
                        Text(
                            text = "Zone ${st.zone.ifEmpty { "—" }} · ${st.instances.size} instance" +
                                (if (st.instances.size == 1) "" else "s"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (message.isNotBlank()) {
            GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = message,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = if (messageError) ErrorColor else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (st == null && loading) {
            GlassCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Loading GCP instances…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (st != null && st.instances.isEmpty() && error.isBlank()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    text = "No Compute Engine instances found in ${st.project}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        st?.instances?.forEach { inst ->
            GcpInstanceCard(
                inst = inst,
                canAct = connection.state == ConnState.ONLINE && actionBusy.isEmpty(),
                actionBusy = actionBusy,
                onAction = { action ->
                    if (action == "start" || action == "resume") {
                        vm.gcpInstanceAction(inst, action)
                    } else {
                        confirm = inst to action
                    }
                },
            )
        }

        Text(
            text = "The hub VM uses its Compute service account (roles/compute.instanceAdmin.v1) to run gcloud compute. The phone only talks to the hub over Tailscale. The hub's own VM is protected — it can't stop, reset or suspend itself from here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun GcpInstanceCard(
    inst: GcpInstance,
    canAct: Boolean,
    actionBusy: String,
    onAction: (String) -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradientIconBox(icon = Icons.Rounded.Cloud, size = 42.dp, radius = 14.dp, iconSize = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = inst.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(inst.machineType, inst.zone).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = inst.status.ifBlank { "UNKNOWN" }.lowercase().replaceFirstChar { it.uppercase() },
                color = gcpStatusColor(inst.status),
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (inst.self) {
                InfoRow("Role", "Zero-PC hub VM (protected)", MaterialTheme.colorScheme.primary)
            }
            if (inst.externalIp.isNotBlank()) InfoRow("External IP", inst.externalIp)
            if (inst.internalIp.isNotBlank()) InfoRow("Internal IP", inst.internalIp)
            val created = relativeTime(inst.creationTimestamp)
            if (created.isNotBlank()) InfoRow("Created", created)
        }
        Spacer(Modifier.height(12.dp))
        if (inst.self) {
            Text(
                text = "Hosts this hub — manage stop/reset/suspend from the Google Cloud console if you ever need to.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            when (inst.status.uppercase()) {
                "RUNNING" -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton(
                            text = "Stop",
                            onClick = { onAction("stop") },
                            enabled = canAct,
                            loading = actionBusy == "${inst.name}:stop",
                            icon = Icons.Rounded.Stop,
                            modifier = Modifier.weight(1f),
                        )
                        GhostButton(
                            text = "Reset",
                            onClick = { onAction("reset") },
                            enabled = canAct,
                            loading = actionBusy == "${inst.name}:reset",
                            icon = Icons.Rounded.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    GhostButton(
                        text = "Suspend",
                        onClick = { onAction("suspend") },
                        enabled = canAct,
                        loading = actionBusy == "${inst.name}:suspend",
                        icon = Icons.Rounded.Pause,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                "TERMINATED", "STOPPED", "SUSPENDED" -> {
                    val suspended = inst.status.uppercase() == "SUSPENDED"
                    val action = if (suspended) "resume" else "start"
                    GradientButton(
                        text = if (suspended) "Resume VM" else "Start VM",
                        onClick = { onAction(action) },
                        enabled = canAct,
                        loading = actionBusy == "${inst.name}:$action",
                        icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = WarnColor,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${inst.status.lowercase().replaceFirstChar { it.uppercase() }} — buttons come back once the operation finishes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp),
        )
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun gcpStatusColor(status: String): Color {
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    return when (status.uppercase()) {
        "RUNNING" -> SuccessColor
        "PROVISIONING", "STAGING", "STOPPING", "SUSPENDING", "SUSPENDED", "REPAIRING", "RESUMING" -> WarnColor
        else -> neutral
    }
}
