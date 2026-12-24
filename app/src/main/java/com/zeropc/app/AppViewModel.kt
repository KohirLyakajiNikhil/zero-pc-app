package com.zeropc.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zeropc.app.data.AgentStep
import com.zeropc.app.data.ChatTurn
import com.zeropc.app.data.GcpInstance
import com.zeropc.app.data.GcpStatus
import com.zeropc.app.data.GithubStatus
import com.zeropc.app.data.HubClient
import com.zeropc.app.data.HubConfig
import com.zeropc.app.data.HubException
import com.zeropc.app.data.HubProject
import com.zeropc.app.data.ModelsInfo
import com.zeropc.app.data.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

enum class ConnState { CHECKING, ONLINE, OFFLINE }

data class ConnectionInfo(
    val state: ConnState = ConnState.CHECKING,
    val ip: String = "",
    val version: String = "",
    val message: String = "",
    val latencyMs: Long = 0,
)

data class ConnectionError(
    val time: Long,
    val endpoint: String,
    val message: String,
)

data class ChatMessage(
    val id: String,
    val role: String,
    val content: String,
    val reasoning: String = "",
    val model: String = "",
    val finishReason: String = "",
    val error: Boolean = false,
    val steps: List<AgentStep> = emptyList(),
)

data class TerminalEntry(
    val id: String,
    val command: String,
    val output: String,
    val ok: Boolean,
    val exitCode: Int,
    val cwd: String,
    val durationMs: Long = 0L,
    val blocked: Boolean = false,
    val timedOut: Boolean = false,
)

data class StudioTurn(
    val id: String,
    val role: String,
    val content: String,
    val error: Boolean = false,
    val model: String = "",
    val chars: Int = 0,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("zero_pc_prefs", Context.MODE_PRIVATE)
    private val api = HubClient()

    private val initialHubUrl: String =
        prefs.getString(KEY_HUB_URL, null)?.trim().orEmpty().ifEmpty { DEFAULT_HUB_URL }
    val hubUrl = MutableStateFlow(initialHubUrl)
    val connection = MutableStateFlow(ConnectionInfo())
    val lastConnectionError = MutableStateFlow<ConnectionError?>(null)
    val config = MutableStateFlow<HubConfig?>(null)
    val models = MutableStateFlow(ModelsInfo(emptyList(), emptyList(), "", 0, false))
    val modelsLoading = MutableStateFlow(false)
    val selectedModel = MutableStateFlow(prefs.getString(KEY_MODEL, "") ?: "")
    val showAllModels = MutableStateFlow(prefs.getBoolean(KEY_SHOW_ALL, false))
    val selectedEffort = MutableStateFlow(prefs.getString(KEY_EFFORT, "none") ?: "none")
    val themeMode = MutableStateFlow(prefs.getInt(KEY_THEME, 0))

    // Model health ping
    val healthBusy = MutableStateFlow(false)
    val healthMessage = MutableStateFlow("")
    val healthMessageError = MutableStateFlow(false)

    // App updates
    val appVersionName: String
    val appVersionCode: Long
    val updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateChecking = MutableStateFlow(false)
    val updateMessage = MutableStateFlow("")
    val updateMessageError = MutableStateFlow(false)

    val messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatBusy = MutableStateFlow(false)
    val chatActivity = MutableStateFlow("")
    val chatLiveSteps = MutableStateFlow<List<AgentStep>>(emptyList())
    private var activeJobId: String? = null
    private val pendingFollowUps = mutableListOf<String>()

    val configSaving = MutableStateFlow(false)
    val configMessage = MutableStateFlow("")
    val configMessageError = MutableStateFlow(false)

    val githubStatus = MutableStateFlow<GithubStatus?>(null)
    val statusLoading = MutableStateFlow(false)
    val statusError = MutableStateFlow("")
    val actionBusy = MutableStateFlow("")

    val studioPrompt = MutableStateFlow("")
    val studioHtml = MutableStateFlow("")
    val studioHistory = MutableStateFlow<List<StudioTurn>>(emptyList())
    val studioBusy = MutableStateFlow("")
    val studioMessage = MutableStateFlow("")
    val studioMessageError = MutableStateFlow(false)

    // GCP cloud resources
    val gcpStatus = MutableStateFlow<GcpStatus?>(null)
    val gcpLoading = MutableStateFlow(false)
    val gcpError = MutableStateFlow("")
    val gcpActionBusy = MutableStateFlow("")
    val gcpMessage = MutableStateFlow("")
    val gcpMessageError = MutableStateFlow(false)

    // Custom projects created from chat (built/deployed on the VM)
    val projects = MutableStateFlow<List<HubProject>>(emptyList())
    val projectsLoading = MutableStateFlow(false)
    val projectsError = MutableStateFlow("")
    val projectBusy = MutableStateFlow("")
    val projectMessage = MutableStateFlow("")
    val projectMessageError = MutableStateFlow(false)

    // VM terminal (hub-mediated shell session)
    val terminalEntries = MutableStateFlow<List<TerminalEntry>>(emptyList())
    val terminalBusy = MutableStateFlow(false)
    val terminalCwd = MutableStateFlow(prefs.getString(KEY_TERM_CWD, "").orEmpty())
    private var terminalSessionId: String =
        prefs.getString(KEY_TERM_SESSION, null)?.takeIf { it.isNotBlank() } ?: newSessionId()

    // Power: polling loops pause while the app is in the background.
    private val appVisible = MutableStateFlow(true)

    val snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)

    init {
        val pi = try {
            application.packageManager.getPackageInfo(application.packageName, 0)
        } catch (_: Exception) {
            null
        }
        appVersionName = pi?.versionName ?: ""
        appVersionCode = when {
            pi == null -> 0L
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> pi.longVersionCode
            else -> @Suppress("DEPRECATION") pi.versionCode.toLong()
        }
        messages.value = loadMessages()
        if (prefs.getString(KEY_TERM_SESSION, null).isNullOrBlank()) {
            prefs.edit().putString(KEY_TERM_SESSION, terminalSessionId).apply()
        }
        // If the app was closed while an agent task was running, reconnect to it.
        val savedJob = prefs.getString(KEY_ACTIVE_JOB, null)?.trim().orEmpty()
        if (savedJob.isNotEmpty()) {
            activeJobId = savedJob
            chatBusy.value = true
            chatActivity.value = "Reconnecting to running task…"
            viewModelScope.launch { pollChatJob(savedJob, selectedModel.value) }
        }
        studioHtml.value = prefs.getString(KEY_STUDIO_HTML, "").orEmpty()
        studioHistory.value = loadStudioHistory()
        refreshAll()
    }

    // ------------------------------------------------------------------
    // App lifecycle / power management
    // ------------------------------------------------------------------

    /** Called from the Activity lifecycle; backgrounded apps stop polling entirely. */
    fun setAppVisible(visible: Boolean) {
        appVisible.value = visible
    }

    /**
     * Waits without waking the CPU while the app is backgrounded, so polling
     * loops (chat jobs, builds, GCP transitions, terminal) never drain battery
     * in the background. They resume immediately when the app returns.
     */
    private suspend fun powerDelay(ms: Long) {
        delay(ms)
        appVisible.first { it }
    }

    // ------------------------------------------------------------------
    // Connection / config / models
    // ------------------------------------------------------------------

    fun refreshAll(forceModels: Boolean = false) {
        if (hubUrl.value.isBlank()) {
            connection.value = ConnectionInfo(
                state = ConnState.OFFLINE,
                message = "No hub configured yet — open Settings and enter your hub URL.",
            )
            return
        }
        viewModelScope.launch {
            connection.value = ConnectionInfo(
                state = ConnState.CHECKING,
                ip = connection.value.ip,
                version = connection.value.version,
            )
            val started = System.currentTimeMillis()
            try {
                val h = api.health(hubUrl.value)
                connection.value = ConnectionInfo(
                    state = ConnState.ONLINE,
                    ip = h.ip,
                    version = h.version,
                    latencyMs = System.currentTimeMillis() - started,
                )
                loadModelsInternal(forceModels)
                loadConfigInternal()
                refreshStatus(silent = true)
            } catch (e: Exception) {
                val msg = e.message ?: "Connection failed"
                connection.value = ConnectionInfo(
                    state = ConnState.OFFLINE,
                    message = msg,
                )
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/health",
                    message = msg,
                )
            }
        }
    }

    fun clearConnectionError() {
        lastConnectionError.value = null
    }

    private suspend fun loadConfigInternal() {
        try {
            config.value = api.config(hubUrl.value)
        } catch (_: Exception) {
        }
    }

    fun loadModels(force: Boolean = false) {
        viewModelScope.launch { loadModelsInternal(force) }
    }

    private suspend fun loadModelsInternal(force: Boolean) {
        if (modelsLoading.value) return
        modelsLoading.value = true
        try {
            val m = api.models(hubUrl.value, force)
            models.value = m
            pickValidModel()
        } catch (e: Exception) {
            lastConnectionError.value = ConnectionError(
                time = System.currentTimeMillis(),
                endpoint = hubUrl.value + "/api/models",
                message = e.message ?: "failed to load models",
            )
            snackbar.tryEmit("Models: ${e.message ?: "failed to load"}")
        } finally {
            modelsLoading.value = false
        }
    }

    private fun visibleModels(): List<String> {
        val m = models.value
        return if (showAllModels.value) m.all else m.chat
    }

    private fun pickValidModel() {
        val list = visibleModels()
        val current = selectedModel.value
        val pick = when {
            current.isNotEmpty() && list.contains(current) -> current
            models.value.default.isNotEmpty() && list.contains(models.value.default) -> models.value.default
            list.isNotEmpty() -> list.first()
            else -> ""
        }
        if (pick != current) {
            selectedModel.value = pick
            prefs.edit().putString(KEY_MODEL, pick).apply()
        }
    }

    fun selectModel(id: String) {
        selectedModel.value = id
        prefs.edit().putString(KEY_MODEL, id).apply()
    }

    fun selectEffort(effort: String) {
        selectedEffort.value = effort
        prefs.edit().putString(KEY_EFFORT, effort).apply()
    }

    fun setShowAll(value: Boolean) {
        showAllModels.value = value
        prefs.edit().putBoolean(KEY_SHOW_ALL, value).apply()
        pickValidModel()
    }

    fun saveHubUrl(raw: String) {
        var url = raw.trim().trimEnd('/')
        if (url.isEmpty()) {
            snackbar.tryEmit("Enter a hub URL")
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://$url"
        hubUrl.value = url
        prefs.edit().putString(KEY_HUB_URL, url).apply()
        models.value = ModelsInfo(emptyList(), emptyList(), "", 0, false)
        config.value = null
        githubStatus.value = null
        configMessage.value = ""
        gcpStatus.value = null
        gcpError.value = ""
        gcpMessage.value = ""
        projects.value = emptyList()
        projectsError.value = ""
        projectMessage.value = ""
        refreshAll(forceModels = true)
    }

    fun saveConfig(
        githubToken: String,
        nvidiaApiKey: String,
        defaultModel: String,
        openrouterApiKey: String = "",
        geminiApiKey: String = "",
        groqApiKey: String = "",
        pollinationsApiKey: String = "",
        kiloApiKey: String = "",
    ) {
        if (configSaving.value) return
        val gt = githubToken.trim()
        val nk = nvidiaApiKey.trim()
        val dm = defaultModel.trim()
        val ork = openrouterApiKey.trim()
        val gmk = geminiApiKey.trim()
        val grqk = groqApiKey.trim()
        val plk = pollinationsApiKey.trim()
        val klk = kiloApiKey.trim()
        if (gt.isEmpty() && nk.isEmpty() && dm.isEmpty() && ork.isEmpty() && gmk.isEmpty() && grqk.isEmpty() && plk.isEmpty() && klk.isEmpty()) {
            configMessage.value = "Nothing to save — fill at least one field."
            configMessageError.value = true
            return
        }
        configSaving.value = true
        configMessage.value = ""
        configMessageError.value = false
        viewModelScope.launch {
            try {
                val r = api.updateConfig(
                    baseUrl = hubUrl.value,
                    githubToken = gt.takeIf { it.isNotEmpty() },
                    nvidiaApiKey = nk.takeIf { it.isNotEmpty() },
                    defaultModel = dm.takeIf { it.isNotEmpty() },
                    openrouterApiKey = ork.takeIf { it.isNotEmpty() },
                    geminiApiKey = gmk.takeIf { it.isNotEmpty() },
                    groqApiKey = grqk.takeIf { it.isNotEmpty() },
                    pollinationsApiKey = plk.takeIf { it.isNotEmpty() },
                    kiloApiKey = klk.takeIf { it.isNotEmpty() },
                )
                val sb = StringBuilder("Saved to hub .env.")
                if (r.githubLogin.isNotEmpty()) sb.append(" GitHub login: ${r.githubLogin}.")
                if (r.githubWarning.isNotEmpty()) sb.append(" ⚠ ${r.githubWarning}")
                configMessage.value = sb.toString()
                configMessageError.value = r.githubWarning.isNotEmpty()
                snackbar.tryEmit("Settings saved")
                loadConfigInternal()
                if (dm.isNotEmpty()) {
                    selectedModel.value = dm
                    prefs.edit().putString(KEY_MODEL, dm).apply()
                }
                if (nk.isNotEmpty() || ork.isNotEmpty() || gmk.isNotEmpty() || grqk.isNotEmpty() || plk.isNotEmpty() || klk.isNotEmpty()) {
                    loadModelsInternal(true)
                } else {
                    pickValidModel()
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/config",
                    message = e.message ?: "Save failed",
                )
                configMessage.value = e.message ?: "Save failed"
                configMessageError.value = true
            } finally {
                configSaving.value = false
            }
        }
    }

    // ------------------------------------------------------------------
    // Model health (ping & refresh)
    // ------------------------------------------------------------------

    fun refreshModelHealth() {
        if (healthBusy.value) return
        healthBusy.value = true
        healthMessage.value = "Starting model ping…"
        healthMessageError.value = false
        viewModelScope.launch {
            try {
                var h = api.startModelHealth(hubUrl.value)
                models.value = models.value.copy(health = h)
                healthMessage.value = if (h.running) "Pinging ${h.total} models…" else "Pinging models…"
                var ticks = 0
                while (h.running && ticks < 100) {
                    powerDelay(1500)
                    ticks += 1
                    h = api.modelHealth(hubUrl.value)
                    models.value = models.value.copy(health = h)
                    healthMessage.value = "Pinging models… ${h.done}/${h.total}"
                }
                val m = api.models(hubUrl.value, force = true)
                models.value = m
                pickValidModel()
                val okCount = m.health.results.values.count { it.ok }
                val failCount = m.health.results.values.count { !it.ok }
                healthMessage.value = if (m.health.results.isEmpty()) "No ping results yet."
                else "Ping done: $okCount healthy, $failCount unreachable (removed from the chat list; still visible under All)."
                healthMessageError.value = okCount == 0 && failCount > 0
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/models/health/refresh",
                    message = e.message ?: "Model ping failed",
                )
                healthMessage.value = e.message ?: "Model ping failed"
                healthMessageError.value = true
            } finally {
                healthBusy.value = false
            }
        }
    }

    fun resetModelHealth() {
        if (healthBusy.value) return
        healthBusy.value = true
        healthMessage.value = "Restoring all models…"
        healthMessageError.value = false
        viewModelScope.launch {
            try {
                api.resetModelHealth(hubUrl.value)
                val m = api.models(hubUrl.value, force = true)
                models.value = m
                pickValidModel()
                healthMessage.value = "Ping results cleared — every chat-capable model is back in the chat list."
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/models/health/reset",
                    message = e.message ?: "Could not reset model health",
                )
                healthMessage.value = e.message ?: "Could not reset model health"
                healthMessageError.value = true
            } finally {
                healthBusy.value = false
            }
        }
    }

    // ------------------------------------------------------------------
    // In-app updates
    // ------------------------------------------------------------------

    fun checkForUpdate() {
        if (updateChecking.value) return
        updateChecking.value = true
        updateMessage.value = "Checking for updates…"
        updateMessageError.value = false
        viewModelScope.launch {
            try {
                val info = api.appUpdate(hubUrl.value, appVersionCode)
                updateInfo.value = info
                when {
                    !info.ok -> {
                        updateMessage.value = info.error.ifEmpty { "Could not check for updates." }
                        updateMessageError.value = true
                    }
                    info.updateAvailable -> {
                        val name = info.latestVersionName.ifEmpty { "new build" }
                        updateMessage.value = "Update available: v$name (build ${info.latestVersionCode})" +
                            (if (info.size > 0) " · ${fmtBytes(info.size)}" else "") +
                            " — download it in your browser below."
                        updateMessageError.value = false
                    }
                    info.latestVersionCode > 0 -> {
                        updateMessage.value = "You're on the latest version (v$appVersionName · build $appVersionCode)."
                        updateMessageError.value = false
                    }
                    else -> {
                        updateMessage.value = "Latest release has no version info yet — rebuild the app once, then check again."
                        updateMessageError.value = false
                    }
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/app/update",
                    message = e.message ?: "Could not check for updates",
                )
                updateMessage.value = e.message ?: "Could not check for updates"
                updateMessageError.value = true
            } finally {
                updateChecking.value = false
            }
        }
    }

    /**
     * Hands the APK download to the phone's browser instead of downloading and
     * launching an installer in-app. Self-installing from inside a sideloaded app
     * needs REQUEST_INSTALL_PACKAGES and looks like a dropper to Play Protect.
     * The browser's download manager handles the install; this app only opens the URL.
     */
    fun openUpdateInBrowser() {
        val info = updateInfo.value ?: return
        val url = info.downloadUrl.ifEmpty { info.htmlUrl }
        if (url.isEmpty()) {
            updateMessage.value = "No download link in the latest release yet."
            updateMessageError.value = true
            return
        }
        val app = getApplication<Application>()
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
            updateMessage.value = "Download opened in your browser — open the downloaded APK and tap Install. It updates the app in place (same release key), keeping your chats."
            updateMessageError.value = false
        } catch (e: Exception) {
            updateMessage.value = "Couldn't open a browser. Download link: $url"
            updateMessageError.value = true
        }
    }

    private fun fmtBytes(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    // ------------------------------------------------------------------
    // Chat
    // ------------------------------------------------------------------

    fun sendMessage(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        if (hubUrl.value.isBlank()) {
            snackbar.tryEmit("Set your hub URL in Settings first")
            return
        }
        val model = selectedModel.value
        if (model.isEmpty()) {
            snackbar.tryEmit("Pick a model first")
            return
        }
        messages.value = messages.value + ChatMessage(UUID.randomUUID().toString(), "user", text)
        persistMessages()
        if (chatBusy.value) {
            // The agent is still working: queue this as a follow-up instruction.
            pendingFollowUps.add(text)
            val jobId = activeJobId
            if (jobId != null) {
                viewModelScope.launch { deliverPendingFollowUps(jobId) }
            }
            return
        }
        startChatJob(model)
    }

    private suspend fun deliverPendingFollowUps(jobId: String) {
        val snapshot = pendingFollowUps.toList()
        if (snapshot.isEmpty()) return
        for (txt in snapshot) {
            try {
                val r = api.chatJobMessage(hubUrl.value, jobId, txt)
                if (r.delivered) {
                    pendingFollowUps.remove(txt)
                    snackbar.tryEmit("Sent to the agent — it will apply this while working")
                } else {
                    // Job already finished; the poll loop starts a fresh run with full history.
                    break
                }
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun startChatJob(model: String) {
        chatBusy.value = true
        chatActivity.value = "Starting agent…"
        chatLiveSteps.value = emptyList()
        viewModelScope.launch {
            val effort = selectedEffort.value.takeIf { it != "none" }
            val history = messages.value
                .filter { !it.error && it.content.isNotBlank() }
                .map { ChatTurn(it.role, it.content) }
            try {
                val job = api.chatJobStart(hubUrl.value, model, history, effort = effort)
                activeJobId = job.jobId
                prefs.edit().putString(KEY_ACTIVE_JOB, job.jobId).apply()
                chatActivity.value = "Thinking with ${job.model.ifEmpty { model }}…"
                deliverPendingFollowUps(job.jobId)
                pollChatJob(job.jobId, model)
            } catch (e: HubException) {
                if (e.code == 404) {
                    // Hub predates async jobs — fall back to the blocking endpoint.
                    try {
                        val r = api.chat(hubUrl.value, model, history, effort = effort)
                        val reply = ChatMessage(
                            id = UUID.randomUUID().toString(),
                            role = "assistant",
                            content = r.content,
                            reasoning = r.reasoning,
                            model = r.model.ifEmpty { model },
                            finishReason = r.finishReason,
                            steps = r.steps,
                        )
                        messages.value = messages.value + reply
                        clearActiveJob()
                        persistMessages()
                        restartForPending(selectedModel.value.ifEmpty { model })
                    } catch (e2: Exception) {
                        failChat(e2)
                    }
                } else {
                    failChat(e)
                }
            } catch (e: Exception) {
                failChat(e)
            }
        }
    }

    /** Starts a fresh run for follow-up messages that arrived after the previous job finished. */
    private fun restartForPending(model: String) {
        if (pendingFollowUps.isEmpty()) return
        pendingFollowUps.clear()
        startChatJob(model)
    }

    private fun failChat(e: Exception) {
        pendingFollowUps.clear()
        lastConnectionError.value = ConnectionError(
            time = System.currentTimeMillis(),
            endpoint = hubUrl.value + "/api/chat/jobs",
            message = e.message ?: "Request failed",
        )
        messages.value = messages.value + ChatMessage(
            id = UUID.randomUUID().toString(),
            role = "assistant",
            content = e.message ?: "Request failed",
            error = true,
        )
        clearActiveJob()
        persistMessages()
    }

    private suspend fun pollChatJob(jobId: String, fallbackModel: String) {
        var failures = 0
        while (true) {
            powerDelay(1400)
            val job = try {
                api.chatJobStatus(hubUrl.value, jobId)
            } catch (e: Exception) {
                if (e is HubException && (e.code == 400 || e.code == 404)) {
                    pendingFollowUps.clear()
                    messages.value = messages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = "The hub no longer has this task (it may have restarted). Please send your message again.",
                        error = true,
                    )
                    clearActiveJob()
                    persistMessages()
                    return
                }
                failures++
                if (failures >= 10) {
                    pendingFollowUps.clear()
                    lastConnectionError.value = ConnectionError(
                        time = System.currentTimeMillis(),
                        endpoint = hubUrl.value + "/api/chat/jobs/$jobId",
                        message = e.message ?: "connection lost",
                    )
                    messages.value = messages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = "Lost connection to the hub while the agent was working: ${e.message ?: "network error"}. The task may still finish on the hub — send a new message to continue.",
                        error = true,
                    )
                    clearActiveJob()
                    persistMessages()
                    return
                }
                continue
            }
            failures = 0
            chatLiveSteps.value = job.steps
            when (job.status) {
                "queued" -> chatActivity.value = "Queued…"
                "running" -> {
                    if (pendingFollowUps.isNotEmpty()) deliverPendingFollowUps(jobId)
                    val lastStep = job.steps.lastOrNull()
                    chatActivity.value = if (lastStep != null) {
                        (if (lastStep.ok) "Working · " else "Fixing · ") + lastStep.summary.take(90)
                    } else {
                        "Thinking with ${job.model.ifEmpty { fallbackModel }}…"
                    }
                }
                "done" -> {
                    val reply = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = job.content,
                        reasoning = job.reasoning,
                        model = job.model.ifEmpty { fallbackModel },
                        finishReason = job.finishReason,
                        steps = job.steps,
                    )
                    messages.value = messages.value + reply
                    clearActiveJob()
                    persistMessages()
                    restartForPending(selectedModel.value.ifEmpty { fallbackModel })
                    return
                }
                "error" -> {
                    val msg = job.error.ifEmpty { "The agent failed." }
                    lastConnectionError.value = ConnectionError(
                        time = System.currentTimeMillis(),
                        endpoint = hubUrl.value + "/api/chat/jobs/$jobId",
                        message = msg,
                    )
                    messages.value = messages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = msg,
                        error = true,
                    )
                    clearActiveJob()
                    persistMessages()
                    restartForPending(selectedModel.value.ifEmpty { fallbackModel })
                    return
                }
                else -> {}
            }
        }
    }

    private fun clearActiveJob() {
        activeJobId = null
        chatBusy.value = false
        chatActivity.value = ""
        chatLiveSteps.value = emptyList()
        prefs.edit().remove(KEY_ACTIVE_JOB).apply()
    }

    fun clearChat() {
        if (chatBusy.value) {
            snackbar.tryEmit("Agent is still working — wait for it to finish before clearing")
            return
        }
        messages.value = emptyList()
        persistMessages()
        snackbar.tryEmit("Chat cleared")
    }

    private fun persistMessages() {
        try {
            val arr = JSONArray()
            messages.value.takeLast(80).forEach { m ->
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("role", m.role)
                    put("content", m.content)
                    put("reasoning", m.reasoning)
                    put("model", m.model)
                    put("finishReason", m.finishReason)
                    put("error", m.error)
                    put("steps", JSONArray().apply {
                        m.steps.forEach { s ->
                            put(JSONObject().apply {
                                put("tool", s.tool)
                                put("ok", s.ok)
                                put("summary", s.summary)
                                put("args", s.args)
                            })
                        }
                    })
                })
            }
            prefs.edit().putString(KEY_MESSAGES, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    private fun loadMessages(): List<ChatMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<ChatMessage>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val role = o.optString("role", "")
                if (role != "user" && role != "assistant") continue
                val steps = ArrayList<AgentStep>()
                val sarr = o.optJSONArray("steps")
                if (sarr != null) {
                    for (j in 0 until sarr.length()) {
                        val s = sarr.optJSONObject(j) ?: continue
                        val tool = s.optString("tool", "")
                        if (tool.isEmpty()) continue
                        steps.add(
                            AgentStep(
                                tool = tool,
                                ok = s.optBoolean("ok", true),
                                summary = s.optString("summary", ""),
                                args = s.optString("args", ""),
                            )
                        )
                    }
                }
                out.add(
                    ChatMessage(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        role = role,
                        content = o.optString("content", ""),
                        reasoning = o.optString("reasoning", ""),
                        model = o.optString("model", ""),
                        finishReason = o.optString("finishReason", ""),
                        error = o.optBoolean("error", false),
                        steps = steps,
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ------------------------------------------------------------------
    // GitHub orchestration
    // ------------------------------------------------------------------

    fun refreshStatus(silent: Boolean = false) {
        if (statusLoading.value) return
        statusLoading.value = true
        if (!silent) statusError.value = ""
        viewModelScope.launch {
            try {
                githubStatus.value = api.githubStatus(hubUrl.value)
                statusError.value = ""
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/github/status",
                    message = e.message ?: "Could not load GitHub status",
                )
                statusError.value = e.message ?: "Could not load GitHub status"
            } finally {
                statusLoading.value = false
            }
        }
    }

    fun triggerBuild(kind: String) {
        if (actionBusy.value.isNotEmpty()) return
        actionBusy.value = kind
        viewModelScope.launch {
            try {
                when (kind) {
                    "apk" -> api.buildApk(hubUrl.value)
                    "controller" -> api.buildController(hubUrl.value)
                    else -> api.deployWeb(hubUrl.value)
                }
                val label = when (kind) {
                    "apk" -> "APK build triggered 🚀"
                    "controller" -> "App rebuild triggered 🚀"
                    else -> "Website deploy triggered 🚀"
                }
                snackbar.tryEmit(label)
                delay(1500)
                githubStatus.value = api.githubStatus(hubUrl.value)
                statusError.value = ""
                actionBusy.value = ""
                delay(3500)
                if (!statusLoading.value) {
                    githubStatus.value = api.githubStatus(hubUrl.value)
                    statusError.value = ""
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/github/trigger",
                    message = e.message ?: "Trigger failed",
                )
                snackbar.tryEmit(e.message ?: "Trigger failed")
                actionBusy.value = ""
            }
        }
    }

    // ------------------------------------------------------------------
    // Website studio
    // ------------------------------------------------------------------

    fun updateStudioPrompt(prompt: String) {
        studioPrompt.value = prompt
    }

    fun updateStudioHtml(html: String) {
        studioHtml.value = html
    }

    /** Start a brand-new website: clears the refined page and the Studio chat. */
    fun newStudioSite() {
        if (studioBusy.value.isNotEmpty()) return
        studioHtml.value = ""
        studioHistory.value = emptyList()
        studioMessage.value = "New website started — describe what you want to build."
        studioMessageError.value = false
        persistStudio()
    }

    fun generateSite() {
        val prompt = studioPrompt.value.trim()
        if (prompt.isEmpty()) {
            studioMessage.value = "Describe the website or the change you want first."
            studioMessageError.value = true
            return
        }
        if (studioBusy.value.isNotEmpty()) return
        val model = selectedModel.value
        if (model.isEmpty()) {
            studioMessage.value = "Pick a model first."
            studioMessageError.value = true
            return
        }
        val currentHtml = studioHtml.value.takeIf { it.isNotBlank() }
        val isFirst = currentHtml == null
        val priorHistory = studioHistory.value
            .filter { !it.error && it.content.isNotBlank() }
            .map { ChatTurn(it.role, it.content) }

        // Show the user's message in the thread right away.
        studioHistory.value = studioHistory.value + StudioTurn(
            id = UUID.randomUUID().toString(),
            role = "user",
            content = prompt,
        )
        studioPrompt.value = ""
        studioBusy.value = "generate"
        studioMessage.value = if (isFirst) {
            "Asking $model to design your site… this usually takes 30–90 seconds (large pages can take a few minutes)."
        } else {
            "Asking $model to refine your site… it returns the complete updated page, usually in 30–90 seconds."
        }
        studioMessageError.value = false
        viewModelScope.launch {
            try {
                val r = api.generateWebsite(
                    baseUrl = hubUrl.value,
                    prompt = prompt,
                    model = model,
                    currentHtml = currentHtml,
                    history = priorHistory,
                    maxTokens = 8192,
                    effort = selectedEffort.value.takeIf { it != "none" },
                )
                studioHtml.value = r.html
                studioMessage.value = "Generated ${r.html.length} characters with ${r.model}" +
                    (if (r.continuations > 0) " (auto-completed after truncation)" else "") +
                    " — complete HTML ready to preview, refine or deploy."
                studioMessageError.value = false
                val note = buildString {
                    if (isFirst) append("Generated the complete page") else append("Updated the page")
                    append(" (${r.html.length} characters)")
                    if (r.continuations > 0) append(" · auto-completed after truncation")
                    append(".")
                }
                studioHistory.value = studioHistory.value + StudioTurn(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = note,
                    model = r.model,
                    chars = r.html.length,
                )
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/website/generate",
                    message = e.message ?: "Generation failed",
                )
                val msg = e.message ?: "Generation failed"
                studioMessage.value = msg
                studioMessageError.value = true
                studioHistory.value = studioHistory.value + StudioTurn(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = msg,
                    error = true,
                )
            } finally {
                studioBusy.value = ""
                persistStudio()
            }
        }
    }

    fun loadCurrentSite() {
        if (studioBusy.value.isNotEmpty()) return
        studioBusy.value = "load"
        studioMessage.value = "Loading the current live page…"
        studioMessageError.value = false
        viewModelScope.launch {
            try {
                val html = api.currentWebsite(hubUrl.value)
                if (html.isBlank()) {
                    studioMessage.value = "No live page found yet — generate one first."
                    studioMessageError.value = true
                } else {
                    studioHtml.value = html
                    studioHistory.value = listOf(
                        StudioTurn(
                            id = UUID.randomUUID().toString(),
                            role = "assistant",
                            content = "Loaded the current live page (${html.length} characters). Ask for any change to refine it.",
                            chars = html.length,
                        )
                    )
                    studioMessage.value = "Loaded current live page (${html.length} characters). Send a message to refine it."
                    studioMessageError.value = false
                    persistStudio()
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/website/current",
                    message = e.message ?: "Could not load current site",
                )
                studioMessage.value = e.message ?: "Could not load current site"
                studioMessageError.value = true
            } finally {
                studioBusy.value = ""
            }
        }
    }

    fun deploySite() {
        val html = studioHtml.value
        if (html.isBlank()) {
            studioMessage.value = "Nothing to deploy — generate a site first."
            studioMessageError.value = true
            return
        }
        if (studioBusy.value.isNotEmpty()) return
        studioBusy.value = "deploy"
        studioMessage.value = "Deploying to your VM and GitHub…"
        studioMessageError.value = false
        viewModelScope.launch {
            try {
                val r = api.deployWebsite(hubUrl.value, html)
                if (r.githubOk) {
                    val commit = if (r.githubCommit.length >= 7) r.githubCommit.take(7) else r.githubCommit
                    studioMessage.value = "Deployed live at /site/ and committed to GitHub" +
                        (if (commit.isNotEmpty()) " ($commit)." else ".")
                    studioMessageError.value = false
                } else {
                    studioMessage.value = "Live on the VM at /site/, but the GitHub save failed: " +
                        r.githubError.ifEmpty { "unknown error" }
                    studioMessageError.value = true
                }
                persistStudio()
                refreshStatus(silent = true)
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/website/deploy",
                    message = e.message ?: "Deploy failed",
                )
                studioMessage.value = e.message ?: "Deploy failed"
                studioMessageError.value = true
            } finally {
                studioBusy.value = ""
            }
        }
    }

    private fun persistStudio() {
        try {
            val arr = JSONArray()
            studioHistory.value.takeLast(40).forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("role", t.role)
                    put("content", t.content)
                    put("error", t.error)
                    put("model", t.model)
                    put("chars", t.chars)
                })
            }
            prefs.edit()
                .putString(KEY_STUDIO_HTML, studioHtml.value)
                .putString(KEY_STUDIO_HISTORY, arr.toString())
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun loadStudioHistory(): List<StudioTurn> {
        val raw = prefs.getString(KEY_STUDIO_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<StudioTurn>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val role = o.optString("role", "")
                if (role != "user" && role != "assistant") continue
                out.add(
                    StudioTurn(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        role = role,
                        content = o.optString("content", ""),
                        error = o.optBoolean("error", false),
                        model = o.optString("model", ""),
                        chars = o.optInt("chars", 0),
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ------------------------------------------------------------------
    // GCP cloud resources
    // ------------------------------------------------------------------

    fun refreshGcp(silent: Boolean = false) {
        if (gcpLoading.value) return
        gcpLoading.value = true
        if (!silent) gcpError.value = ""
        viewModelScope.launch {
            try {
                gcpStatus.value = api.gcpStatus(hubUrl.value)
                gcpError.value = ""
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/gcp/status",
                    message = e.message ?: "Could not load GCP instances",
                )
                gcpError.value = e.message ?: "Could not load GCP instances"
            } finally {
                gcpLoading.value = false
            }
        }
    }

    fun gcpInstanceAction(instance: GcpInstance, action: String) {
        if (gcpActionBusy.value.isNotEmpty()) return
        gcpActionBusy.value = "${instance.name}:$action"
        gcpMessage.value = ""
        gcpMessageError.value = false
        viewModelScope.launch {
            val verb = action.replaceFirstChar { it.uppercase() }
            try {
                val r = api.gcpAction(hubUrl.value, instance.name, instance.zone, action)
                gcpMessage.value = r.message.ifEmpty { "$verb requested for ${instance.name}…" }
                val target = when (action) {
                    "start", "resume", "reset" -> "RUNNING"
                    "stop" -> "TERMINATED"
                    "suspend" -> "SUSPENDED"
                    else -> ""
                }
                // A reset keeps the instance RUNNING, so wait a couple of polls before declaring success.
                val minTicks = if (action == "reset") 2 else 1
                var done = false
                var ticks = 0
                while (!done && ticks < 20) {
                    powerDelay(4000)
                    ticks += 1
                    val st = api.gcpStatus(hubUrl.value)
                    gcpStatus.value = st
                    gcpError.value = ""
                    val cur = st.instances.firstOrNull { it.name == instance.name }?.status.orEmpty().uppercase()
                    if (ticks >= minTicks && target.isNotEmpty() && cur == target) done = true
                    gcpMessage.value = when {
                        done -> "${instance.name} is now ${statusWord(target)}."
                        action == "reset" -> "Resetting ${instance.name}…"
                        else -> "${instance.name}: status ${cur.ifEmpty { "unknown" }} — waiting for $action to finish…"
                    }
                }
                if (!done) {
                    gcpMessage.value = "${instance.name}: $verb is still in progress — refresh again in a moment."
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/gcp/instance/action",
                    message = e.message ?: "Action failed",
                )
                gcpMessage.value = e.message ?: "Action failed"
                gcpMessageError.value = true
            } finally {
                gcpActionBusy.value = ""
            }
        }
    }

    private fun statusWord(status: String): String = when (status.uppercase()) {
        "RUNNING" -> "running"
        "TERMINATED", "STOPPED" -> "stopped"
        "STOPPING" -> "stopping"
        "STAGING", "PROVISIONING" -> "starting"
        "SUSPENDED" -> "suspended"
        "SUSPENDING" -> "suspending"
        "RESUMING" -> "resuming"
        "REPAIRING" -> "repairing"
        "" -> "unknown"
        else -> status.lowercase()
    }

    // ------------------------------------------------------------------
    // Custom hub projects (new Android / fullstack web apps)
    // ------------------------------------------------------------------

    fun refreshProjects(silent: Boolean = false) {
        if (projectsLoading.value) return
        projectsLoading.value = true
        if (!silent) projectsError.value = ""
        viewModelScope.launch {
            try {
                projects.value = api.projects(hubUrl.value)
                projectsError.value = ""
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/projects",
                    message = e.message ?: "Could not load projects",
                )
                projectsError.value = e.message ?: "Could not load projects"
            } finally {
                projectsLoading.value = false
            }
        }
    }

    fun buildHubProject(name: String) {
        if (projectBusy.value.isNotEmpty()) return
        projectBusy.value = "build:$name"
        projectMessage.value = "Starting Android release build for $name on the VM…"
        projectMessageError.value = false
        viewModelScope.launch {
            try {
                api.buildProject(hubUrl.value, name)
                var finished = false
                var ticks = 0
                var okPolls = 0
                while (!finished && ticks < 240) {
                    powerDelay(4000)
                    ticks += 1
                    val list = api.projects(hubUrl.value)
                    projects.value = list
                    projectsError.value = ""
                    val p = list.firstOrNull { it.name == name }
                    val b = p?.build
                    val apk = p?.apk
                    if (b == null) {
                        finished = true
                        if (apk != null) {
                            projectMessage.value = "$name: ${apk.name} is ready to download."
                            projectMessageError.value = false
                        } else {
                            projectMessage.value = "$name: build state was lost (the hub may have restarted) — start the build again."
                            projectMessageError.value = true
                        }
                    } else if (b.running) {
                        projectMessage.value = "$name: ${b.stage.ifEmpty { "building" }}…" +
                            (if (b.versionName.isNotEmpty()) " v${b.versionName} (build ${b.versionCode})" else "")
                    } else if (b.ok) {
                        if (apk == null && okPolls < 4) {
                            // The release asset can take a moment to show up on GitHub after the upload.
                            okPolls += 1
                            projectMessage.value = "$name built — waiting for the release link…"
                        } else {
                            finished = true
                            if (apk != null) {
                                projectMessage.value = "$name built — ${apk.name} is ready to download" +
                                    (if (apk.size > 0) " (${fmtBytes(apk.size)})" else "") + "."
                                projectMessageError.value = false
                            } else {
                                projectMessage.value = "$name built, but the GitHub release link hasn't appeared yet — tap refresh in a moment."
                                projectMessageError.value = true
                            }
                        }
                    } else if (b.error.isNotBlank()) {
                        finished = true
                        projectMessage.value = "Build failed: ${b.error.take(400)}"
                        projectMessageError.value = true
                    } else {
                        finished = true
                        projectMessage.value = if (apk != null) "$name: ${apk.name} is ready to download." else "$name: build finished."
                        projectMessageError.value = apk == null
                    }
                }
                if (!finished) {
                    projectMessage.value = "$name is still building on the VM — this can take a few minutes. Tap refresh to check again."
                    projectMessageError.value = false
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/projects/build",
                    message = e.message ?: "Build failed",
                )
                projectMessage.value = e.message ?: "Build failed"
                projectMessageError.value = true
                try {
                    projects.value = api.projects(hubUrl.value)
                } catch (_: Exception) {
                }
            } finally {
                projectBusy.value = ""
            }
        }
    }

    fun deployHubProject(name: String) {
        if (projectBusy.value.isNotEmpty()) return
        projectBusy.value = "deploy:$name"
        projectMessage.value = "Syncing $name on the VM and starting its service…"
        projectMessageError.value = false
        viewModelScope.launch {
            try {
                val r = api.deployWebProject(hubUrl.value, name)
                val ok = r.ok && r.active == "active"
                projectMessage.value = if (ok) {
                    "$name is live at ${r.url}" + (if (r.httpStatus > 0) " (HTTP ${r.httpStatus})" else "") + "."
                } else {
                    "$name: ${r.note.ifEmpty { "service is ${r.active.ifEmpty { "unknown" }}" }}"
                }
                projectMessageError.value = !ok
                try {
                    projects.value = api.projects(hubUrl.value)
                    projectsError.value = ""
                } catch (_: Exception) {
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/projects/web/deploy",
                    message = e.message ?: "Deploy failed",
                )
                projectMessage.value = e.message ?: "Deploy failed"
                projectMessageError.value = true
                try {
                    projects.value = api.projects(hubUrl.value)
                } catch (_: Exception) {
                }
            } finally {
                projectBusy.value = ""
            }
        }
    }

    fun stopHubProject(name: String) {
        if (projectBusy.value.isNotEmpty()) return
        projectBusy.value = "stop:$name"
        projectMessage.value = "Stopping $name…"
        projectMessageError.value = false
        viewModelScope.launch {
            try {
                val r = api.stopWebProject(hubUrl.value, name)
                projectMessage.value = if (r.ok) "$name stopped." else "$name: ${r.error.ifEmpty { "could not stop the service" }}"
                projectMessageError.value = !r.ok
                try {
                    projects.value = api.projects(hubUrl.value)
                } catch (_: Exception) {
                }
            } catch (e: Exception) {
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/projects/web/stop",
                    message = e.message ?: "Stop failed",
                )
                projectMessage.value = e.message ?: "Stop failed"
                projectMessageError.value = true
            } finally {
                projectBusy.value = ""
            }
        }
    }

    // ------------------------------------------------------------------
    // VM terminal (hub-mediated shell over Tailscale)
    // ------------------------------------------------------------------

    fun runTerminalCommand(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty() || terminalBusy.value) return
        if (hubUrl.value.isBlank()) {
            snackbar.tryEmit("Set your hub URL in Settings first")
            return
        }
        terminalBusy.value = true
        viewModelScope.launch {
            try {
                val r = api.terminalRun(hubUrl.value, terminalSessionId, cmd, timeoutSeconds = 120)
                val entry = TerminalEntry(
                    id = UUID.randomUUID().toString(),
                    command = cmd,
                    output = r.output,
                    ok = r.ok,
                    exitCode = r.exitCode,
                    cwd = r.cwd,
                    durationMs = r.durationMs,
                    blocked = r.blocked,
                    timedOut = r.timedOut,
                )
                terminalEntries.value = (terminalEntries.value + entry).takeLast(150)
                if (r.sessionId.isNotEmpty()) terminalSessionId = r.sessionId
                if (r.cwd.isNotEmpty()) {
                    terminalCwd.value = r.cwd
                    prefs.edit().putString(KEY_TERM_CWD, r.cwd).apply()
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Command failed"
                lastConnectionError.value = ConnectionError(
                    time = System.currentTimeMillis(),
                    endpoint = hubUrl.value + "/api/terminal/run",
                    message = msg,
                )
                terminalEntries.value = (terminalEntries.value + TerminalEntry(
                    id = UUID.randomUUID().toString(),
                    command = cmd,
                    output = msg,
                    ok = false,
                    exitCode = -1,
                    cwd = terminalCwd.value,
                )).takeLast(150)
            } finally {
                terminalBusy.value = false
            }
        }
    }

    fun clearTerminal() {
        terminalEntries.value = emptyList()
    }

    /** Starts a fresh shell session (cwd back to the home directory on the VM). */
    fun resetTerminalSession() {
        if (terminalBusy.value) return
        terminalSessionId = newSessionId()
        prefs.edit()
            .putString(KEY_TERM_SESSION, terminalSessionId)
            .remove(KEY_TERM_CWD)
            .apply()
        terminalCwd.value = ""
        terminalEntries.value = emptyList()
        snackbar.tryEmit("New shell session started")
    }

    // ------------------------------------------------------------------
    // Preferences
    // ------------------------------------------------------------------

    fun setThemeMode(mode: Int) {
        themeMode.value = mode
        prefs.edit().putInt(KEY_THEME, mode).apply()
    }

    companion object {
        /**
         * Default hub URL baked in at build time via -Pzeropc.defaultHubUrl=...
         * (CI injects the deployment's URL; open-source builds default to empty
         * and the app opens Settings for first-run setup).
         */
        val DEFAULT_HUB_URL: String = BuildConfig.DEFAULT_HUB_URL
        const val SAMPLE_HUB_URL = "http://100.x.x.x:8000"
        const val PROJECT_HOME = "https://github.com/KohirLyakajiNikhil/zero-pc-app"
        private const val KEY_HUB_URL = "hub_url"
        private const val KEY_MODEL = "selected_model"
        private const val KEY_SHOW_ALL = "show_all_models"
        private const val KEY_EFFORT = "selected_effort"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_MESSAGES = "chat_messages"
        private const val KEY_ACTIVE_JOB = "chat_active_job"
        private const val KEY_STUDIO_HTML = "studio_html"
        private const val KEY_STUDIO_HISTORY = "studio_history"
        private const val KEY_TERM_SESSION = "terminal_session"
        private const val KEY_TERM_CWD = "terminal_cwd"

        private fun newSessionId(): String =
            UUID.randomUUID().toString().replace("-", "").take(16)
    }
}
