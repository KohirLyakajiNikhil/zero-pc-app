package com.zeropc.app

import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zeropc.app.data.ChatTurn
import com.zeropc.app.data.GithubStatus
import com.zeropc.app.data.HubClient
import com.zeropc.app.data.HubConfig
import com.zeropc.app.data.ModelsInfo
import com.zeropc.app.data.UpdateInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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

data class ChatMessage(
    val id: String,
    val role: String,
    val content: String,
    val reasoning: String = "",
    val model: String = "",
    val finishReason: String = "",
    val error: Boolean = false,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("zero_pc_prefs", Context.MODE_PRIVATE)
    private val api = HubClient()

    val hubUrl = MutableStateFlow(
        prefs.getString(KEY_HUB_URL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_HUB_URL
    )
    val connection = MutableStateFlow(ConnectionInfo())
    val config = MutableStateFlow<HubConfig?>(null)
    val models = MutableStateFlow(ModelsInfo(emptyList(), emptyList(), "", 0, false))
    val modelsLoading = MutableStateFlow(false)
    val selectedModel = MutableStateFlow(prefs.getString(KEY_MODEL, "") ?: "")
    val showAllModels = MutableStateFlow(prefs.getBoolean(KEY_SHOW_ALL, false))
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
    val updateDownloading = MutableStateFlow(false)
    val updateProgress = MutableStateFlow(0f)
    val updateMessage = MutableStateFlow("")
    val updateMessageError = MutableStateFlow(false)

    val messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatBusy = MutableStateFlow(false)

    val configSaving = MutableStateFlow(false)
    val configMessage = MutableStateFlow("")
    val configMessageError = MutableStateFlow(false)

    val githubStatus = MutableStateFlow<GithubStatus?>(null)
    val statusLoading = MutableStateFlow(false)
    val statusError = MutableStateFlow("")
    val actionBusy = MutableStateFlow("")

    val studioPrompt = MutableStateFlow("")
    val studioHtml = MutableStateFlow("")
    val studioBusy = MutableStateFlow("")
    val studioMessage = MutableStateFlow("")
    val studioMessageError = MutableStateFlow(false)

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
        refreshAll()
    }

    // ------------------------------------------------------------------
    // Connection / config / models
    // ------------------------------------------------------------------

    fun refreshAll(forceModels: Boolean = false) {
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
                connection.value = ConnectionInfo(
                    state = ConnState.OFFLINE,
                    message = e.message ?: "Connection failed",
                )
            }
        }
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
    ) {
        if (configSaving.value) return
        val gt = githubToken.trim()
        val nk = nvidiaApiKey.trim()
        val dm = defaultModel.trim()
        val ork = openrouterApiKey.trim()
        val gmk = geminiApiKey.trim()
        val grqk = groqApiKey.trim()
        val plk = pollinationsApiKey.trim()
        if (gt.isEmpty() && nk.isEmpty() && dm.isEmpty() && ork.isEmpty() && gmk.isEmpty() && grqk.isEmpty() && plk.isEmpty()) {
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
                if (nk.isNotEmpty() || ork.isNotEmpty() || gmk.isNotEmpty() || grqk.isNotEmpty() || plk.isNotEmpty()) {
                    loadModelsInternal(true)
                } else {
                    pickValidModel()
                }
            } catch (e: Exception) {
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
                    delay(1500)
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
        if (updateChecking.value || updateDownloading.value) return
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
                            (if (info.size > 0) " · ${fmtBytes(info.size)}" else "")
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
                updateMessage.value = e.message ?: "Could not check for updates"
                updateMessageError.value = true
            } finally {
                updateChecking.value = false
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = updateInfo.value ?: return
        if (!info.updateAvailable || info.downloadUrl.isEmpty() || updateDownloading.value) return
        val app = getApplication<Application>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            updateMessage.value = "Allow \"Install unknown apps\" for Zero-PC, come back and tap Download & install."
            updateMessageError.value = true
            try {
                app.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${app.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
            return
        }
        updateDownloading.value = true
        updateProgress.value = 0f
        updateMessage.value = "Downloading update…"
        updateMessageError.value = false
        viewModelScope.launch {
            try {
                val dir = File(app.filesDir, "updates")
                dir.mkdirs()
                dir.listFiles()?.forEach { if (it.isFile) it.delete() }
                val dest = File(dir, "zero-pc-${info.latestVersionCode}.apk")
                api.downloadFile(info.downloadUrl, dest) { read, total ->
                    updateProgress.value = if (total > 0) (read.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                }
                if (dest.length() < 100_000L) throw Exception("Downloaded file looks too small to be the APK")
                updateMessage.value = "Downloaded ${fmtBytes(dest.length())} — opening installer…"
                launchInstaller(app, dest)
            } catch (e: Exception) {
                updateMessage.value = e.message ?: "Update download failed"
                updateMessageError.value = true
            } finally {
                updateDownloading.value = false
            }
        }
    }

    private fun launchInstaller(app: Application, apk: File) {
        try {
            val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                clipData = ClipData.newRawUri("apk", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
            updateMessage.value = "Opening installer — confirm Install to finish updating."
            updateMessageError.value = false
        } catch (e: Exception) {
            updateMessage.value = "Could not open installer: ${e.message ?: "unknown"}. APK saved at ${apk.absolutePath}"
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
        if (text.isEmpty() || chatBusy.value) return
        val model = selectedModel.value
        if (model.isEmpty()) {
            snackbar.tryEmit("Pick a model first")
            return
        }
        messages.value = messages.value + ChatMessage(UUID.randomUUID().toString(), "user", text)
        persistMessages()
        chatBusy.value = true
        viewModelScope.launch {
            try {
                val history = messages.value
                    .filter { !it.error && it.content.isNotBlank() }
                    .map { ChatTurn(it.role, it.content) }
                val r = api.chat(hubUrl.value, model, history)
                val reply = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = r.content,
                    reasoning = r.reasoning,
                    model = r.model.ifEmpty { model },
                    finishReason = r.finishReason,
                )
                messages.value = messages.value + reply
            } catch (e: Exception) {
                messages.value = messages.value + ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = "assistant",
                    content = e.message ?: "Request failed",
                    error = true,
                )
            } finally {
                chatBusy.value = false
                persistMessages()
            }
        }
    }

    fun clearChat() {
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
                out.add(
                    ChatMessage(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        role = role,
                        content = o.optString("content", ""),
                        reasoning = o.optString("reasoning", ""),
                        model = o.optString("model", ""),
                        finishReason = o.optString("finishReason", ""),
                        error = o.optBoolean("error", false),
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

    fun generateSite() {
        val prompt = studioPrompt.value.trim()
        if (prompt.isEmpty()) {
            studioMessage.value = "Describe the website you want first."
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
        studioBusy.value = "generate"
        studioMessage.value = "Asking $model to design your site… this can take up to ~2 minutes."
        studioMessageError.value = false
        viewModelScope.launch {
            try {
                val current = studioHtml.value.takeIf { it.isNotBlank() }
                val r = api.generateWebsite(hubUrl.value, prompt, model, current)
                studioHtml.value = r.html
                studioMessage.value = "Generated ${r.html.length} characters with ${r.model}. Preview it, tweak it, then Deploy Live."
                studioMessageError.value = false
            } catch (e: Exception) {
                studioMessage.value = e.message ?: "Generation failed"
                studioMessageError.value = true
            } finally {
                studioBusy.value = ""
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
                    studioMessage.value = "Loaded current live page (${html.length} characters)."
                    studioMessageError.value = false
                }
            } catch (e: Exception) {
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
                refreshStatus(silent = true)
            } catch (e: Exception) {
                studioMessage.value = e.message ?: "Deploy failed"
                studioMessageError.value = true
            } finally {
                studioBusy.value = ""
            }
        }
    }

    // ------------------------------------------------------------------
    // Preferences
    // ------------------------------------------------------------------

    fun setThemeMode(mode: Int) {
        themeMode.value = mode
        prefs.edit().putInt(KEY_THEME, mode).apply()
    }

    companion object {
        const val DEFAULT_HUB_URL = "http://100.119.54.34:8000"
        private const val KEY_HUB_URL = "hub_url"
        private const val KEY_MODEL = "selected_model"
        private const val KEY_SHOW_ALL = "show_all_models"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_MESSAGES = "chat_messages"
    }
}
