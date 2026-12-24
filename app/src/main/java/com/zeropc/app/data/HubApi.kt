package com.zeropc.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Error raised for any failed hub call; [message] is safe to show in the UI. */
class HubException(message: String, val code: Int = 0) : Exception(message)

data class HubHealth(val status: String, val ip: String, val version: String)

data class HubConfig(
    val githubOwner: String,
    val repoApp: String,
    val repoWeb: String,
    val repoController: String,
    val hasNvidiaKey: Boolean,
    val hasGithubToken: Boolean,
    val defaultModel: String,
    val tailscaleIp: String,
    val hasOpenrouterKey: Boolean = false,
    val hasGeminiKey: Boolean = false,
    val hasGroqKey: Boolean = false,
    val hasPollinationsKey: Boolean = false,
    val hasKiloKey: Boolean = false,
)

data class ModelHealth(val ok: Boolean, val ms: Int, val error: String)

data class HealthState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val checkedAt: Double = 0.0,
    val results: Map<String, ModelHealth> = emptyMap(),
)

data class ProviderInfo(
    val id: String,
    val label: String,
    val configured: Boolean,
    val free: Boolean,
    val chatCount: Int,
    val note: String,
)

data class ModelMeta(
    val provider: String = "",
    val label: String = "",
    val free: Boolean = false,
    val chat: Boolean = true,
    val note: String = "",
    val healthy: Boolean? = null,
    val pingMs: Int = 0,
    val pingError: String = "",
)

data class ModelsInfo(
    val chat: List<String>,
    val all: List<String>,
    val default: String,
    val count: Int,
    val hasNvidiaKey: Boolean,
    val providers: List<ProviderInfo> = emptyList(),
    val modelInfo: Map<String, ModelMeta> = emptyMap(),
    val unhealthy: List<String> = emptyList(),
    val health: HealthState = HealthState(),
)

data class UpdateInfo(
    val ok: Boolean,
    val latestVersionCode: Int,
    val latestVersionName: String,
    val updateAvailable: Boolean,
    val downloadUrl: String,
    val releaseNotes: String = "",
    val size: Long,
    val publishedAt: String,
    val htmlUrl: String,
    val error: String,
)

data class ChatTurn(val role: String, val content: String)

data class AgentStep(
    val tool: String,
    val ok: Boolean,
    val summary: String,
    val args: String,
)

data class ChatResult(
    val model: String,
    val content: String,
    val reasoning: String,
    val finishReason: String,
    val agent: Boolean = false,
    val steps: List<AgentStep> = emptyList(),
)

data class ChatJob(
    val jobId: String,
    val status: String,
    val model: String,
    val content: String,
    val reasoning: String,
    val finishReason: String,
    val error: String,
    val steps: List<AgentStep>,
    val pendingInstructions: Int,
)

data class TerminalResult(
    val ok: Boolean,
    val sessionId: String,
    val exitCode: Int,
    val output: String,
    val cwd: String,
    val timedOut: Boolean,
    val blocked: Boolean,
    val durationMs: Long,
)

data class ChatJobMessageResult(val delivered: Boolean, val status: String)

data class RunInfo(
    val name: String,
    val status: String,
    val conclusion: String,
    val htmlUrl: String,
    val updatedAt: String,
    val displayTitle: String,
    val runNumber: Int,
    val error: String,
)

data class ReleaseAsset(val name: String, val size: Long, val downloadUrl: String)

data class ReleaseInfo(
    val tagName: String,
    val name: String,
    val htmlUrl: String,
    val publishedAt: String,
    val assets: List<ReleaseAsset>,
    val error: String,
)

data class GithubStatus(
    val app: RunInfo?,
    val web: RunInfo?,
    val controller: RunInfo?,
    val appRelease: ReleaseInfo?,
    val controllerRelease: ReleaseInfo?,
    val owner: String,
    val repoApp: String,
    val repoWeb: String,
    val repoController: String,
)

data class TriggerResult(val ok: Boolean, val repo: String, val workflow: String, val url: String)

data class ConfigSaveResult(
    val ok: Boolean,
    val githubLogin: String,
    val githubWarning: String,
    val hasGithubToken: Boolean,
    val hasNvidiaKey: Boolean,
    val defaultModel: String,
)

data class WebsiteGenResult(
    val html: String,
    val model: String,
    val finishReason: String,
    val continuations: Int = 0,
    val complete: Boolean = true,
    val chars: Int = 0,
)

data class WebsiteDeployResult(
    val ok: Boolean,
    val local: Boolean,
    val path: String,
    val siteUrl: String,
    val githubOk: Boolean,
    val githubCommit: String,
    val githubError: String,
)

data class GcpInstance(
    val name: String,
    val zone: String,
    val status: String,
    val machineType: String,
    val internalIp: String,
    val externalIp: String,
    val creationTimestamp: String,
    val self: Boolean,
)

data class GcpStatus(
    val ok: Boolean,
    val project: String,
    val zone: String,
    val defaultInstance: String,
    val instances: List<GcpInstance>,
    val error: String = "",
)

data class GcpActionResult(
    val ok: Boolean,
    val name: String,
    val action: String,
    val zone: String,
    val message: String,
    val operation: String,
)

data class ProjectBuildState(
    val running: Boolean = false,
    val ok: Boolean = false,
    val stage: String = "",
    val error: String = "",
    val logTail: String = "",
    val versionName: String = "",
    val versionCode: Int = 0,
)

data class ProjectApk(
    val name: String,
    val size: Long,
    val downloadUrl: String,
    val publishedAt: String,
    val releaseUrl: String,
)

data class HubProject(
    val name: String,
    val repo: String,
    val type: String,
    val title: String,
    val description: String,
    val packageName: String,
    val port: Int,
    val url: String,
    val serviceActive: Boolean,
    val apk: ProjectApk?,
    val build: ProjectBuildState?,
    val repoUrl: String,
)

data class WebDeployResult(
    val ok: Boolean,
    val url: String,
    val active: String,
    val httpStatus: Int,
    val note: String,
)

data class WebStopResult(
    val ok: Boolean,
    val active: String,
    val error: String,
)

private fun JSONObject.str(key: String): String {
    val v = opt(key)
    return if (v == null || v == JSONObject.NULL) "" else v.toString()
}

private fun JSONObject.stringList(key: String): List<String> {
    val arr = optJSONArray(key) ?: return emptyList()
    val out = ArrayList<String>(arr.length())
    for (i in 0 until arr.length()) {
        val s = arr.optString(i, "")
        if (s.isNotEmpty()) out.add(s)
    }
    return out
}

class HubClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(300, TimeUnit.SECONDS)
        .build()

    // Website generation can stream/auto-continue for several minutes on large pages.
    private val longClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(420, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(480, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun base(raw: String): String = raw.trim().trimEnd('/')

    private fun execute(
        method: String,
        url: String,
        body: JSONObject? = null,
        longRequest: Boolean = false,
    ): JSONObject {
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        when {
            method == "GET" -> builder.get()
            body != null -> builder.method(method, body.toString().toRequestBody(jsonType))
            else -> builder.post("".toRequestBody(null))
        }
        val text: String
        val code: Int
        try {
            (if (longRequest) longClient else client).newCall(builder.build()).execute().use { resp ->
                code = resp.code
                text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw HubException(parseError(text, resp.code), resp.code)
            }
        } catch (e: HubException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw HubException("The hub timed out. Is the VM awake and Tailscale connected?")
        } catch (e: ConnectException) {
            throw HubException("Cannot reach the hub. Make sure Tailscale is ON and the hub URL is correct.")
        } catch (e: UnknownHostException) {
            throw HubException("Unknown host: ${e.message ?: "check the hub URL"}")
        } catch (e: IOException) {
            throw HubException("Network error: ${e.message ?: "connection failed"}")
        }
        if (text.isBlank()) return JSONObject()
        return try {
            JSONObject(text)
        } catch (e: Exception) {
            throw HubException("Unexpected response from hub (HTTP $code)")
        }
    }

    private fun parseError(text: String, code: Int): String {
        return try {
            val obj = JSONObject(text)
            val detail = obj.opt("detail")
            when (detail) {
                null, JSONObject.NULL -> "Hub error (HTTP $code)"
                is String -> detail
                else -> detail.toString()
            }
        } catch (e: Exception) {
            if (text.isBlank()) "Hub error (HTTP $code)" else text.take(300)
        }
    }

    suspend fun health(baseUrl: String): HubHealth = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/health")
        HubHealth(o.str("status"), o.str("ip"), o.str("version"))
    }

    suspend fun config(baseUrl: String): HubConfig = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/api/config")
        HubConfig(
            githubOwner = o.str("github_owner"),
            repoApp = o.str("repo_app"),
            repoWeb = o.str("repo_web"),
            repoController = o.str("repo_controller"),
            hasNvidiaKey = o.optBoolean("has_nvidia_key", false),
            hasGithubToken = o.optBoolean("has_github_token", false),
            defaultModel = o.str("default_model"),
            tailscaleIp = o.str("tailscale_ip"),
            hasOpenrouterKey = o.optBoolean("has_openrouter_key", false),
            hasGeminiKey = o.optBoolean("has_gemini_key", false),
            hasGroqKey = o.optBoolean("has_groq_key", false),
            hasPollinationsKey = o.optBoolean("has_pollinations_key", false),
            hasKiloKey = o.optBoolean("has_kilo_key", false),
        )
    }

    suspend fun updateConfig(
        baseUrl: String,
        githubToken: String?,
        nvidiaApiKey: String?,
        defaultModel: String?,
        openrouterApiKey: String? = null,
        geminiApiKey: String? = null,
        groqApiKey: String? = null,
        pollinationsApiKey: String? = null,
        kiloApiKey: String? = null,
    ): ConfigSaveResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
        if (!githubToken.isNullOrBlank()) body.put("github_token", githubToken.trim())
        if (!nvidiaApiKey.isNullOrBlank()) body.put("nvidia_api_key", nvidiaApiKey.trim())
        if (!defaultModel.isNullOrBlank()) body.put("default_model", defaultModel.trim())
        if (!openrouterApiKey.isNullOrBlank()) body.put("openrouter_api_key", openrouterApiKey.trim())
        if (!geminiApiKey.isNullOrBlank()) body.put("gemini_api_key", geminiApiKey.trim())
        if (!groqApiKey.isNullOrBlank()) body.put("groq_api_key", groqApiKey.trim())
        if (!pollinationsApiKey.isNullOrBlank()) body.put("pollinations_api_key", pollinationsApiKey.trim())
        if (!kiloApiKey.isNullOrBlank()) body.put("kilo_api_key", kiloApiKey.trim())
        val o = execute("POST", "${base(baseUrl)}/api/config", body)
        ConfigSaveResult(
            ok = o.optBoolean("ok", true),
            githubLogin = o.str("github_login"),
            githubWarning = o.str("github_warning"),
            hasGithubToken = o.optBoolean("has_github_token", false),
            hasNvidiaKey = o.optBoolean("has_nvidia_key", false),
            defaultModel = o.str("default_model"),
        )
    }

    private fun parseHealth(o: JSONObject?): HealthState {
        if (o == null) return HealthState()
        val results = HashMap<String, ModelHealth>()
        val res = o.optJSONObject("results")
        if (res != null) {
            val keys = res.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val r = res.optJSONObject(k) ?: continue
                results[k] = ModelHealth(
                    ok = r.optBoolean("ok", false),
                    ms = r.optInt("ms", 0),
                    error = r.str("error"),
                )
            }
        }
        return HealthState(
            running = o.optBoolean("running", false),
            done = o.optInt("done", 0),
            total = o.optInt("total", 0),
            checkedAt = o.optDouble("checked_at", 0.0),
            results = results,
        )
    }

    suspend fun models(baseUrl: String, force: Boolean = false): ModelsInfo = withContext(Dispatchers.IO) {
        val url = "${base(baseUrl)}/api/models" + if (force) "?force=true" else ""
        val o = execute("GET", url)
        val providers = ArrayList<ProviderInfo>()
        val parr = o.optJSONArray("providers")
        if (parr != null) {
            for (i in 0 until parr.length()) {
                val p = parr.optJSONObject(i) ?: continue
                providers.add(
                    ProviderInfo(
                        id = p.str("id"),
                        label = p.str("label"),
                        configured = p.optBoolean("configured", false),
                        free = p.optBoolean("free", false),
                        chatCount = p.optInt("chat_count", 0),
                        note = p.str("note"),
                    )
                )
            }
        }
        val modelInfo = HashMap<String, ModelMeta>()
        val mi = o.optJSONObject("model_info")
        if (mi != null) {
            val keys = mi.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val m = mi.optJSONObject(k) ?: continue
                val healthy = if (m.has("healthy") && !m.isNull("healthy")) m.optBoolean("healthy", true) else null
                modelInfo[k] = ModelMeta(
                    provider = m.str("provider"),
                    label = m.str("label"),
                    free = m.optBoolean("free", false),
                    chat = m.optBoolean("chat", true),
                    note = m.str("note"),
                    healthy = healthy,
                    pingMs = m.optInt("ping_ms", 0),
                    pingError = m.str("ping_error"),
                )
            }
        }
        ModelsInfo(
            chat = o.stringList("chat"),
            all = o.stringList("all"),
            default = o.str("default"),
            count = o.optInt("count", 0),
            hasNvidiaKey = o.optBoolean("has_nvidia_key", false),
            providers = providers,
            modelInfo = modelInfo,
            unhealthy = o.stringList("unhealthy"),
            health = parseHealth(o.optJSONObject("health")),
        )
    }

    suspend fun modelHealth(baseUrl: String): HealthState = withContext(Dispatchers.IO) {
        parseHealth(execute("GET", "${base(baseUrl)}/api/models/health"))
    }

    suspend fun startModelHealth(baseUrl: String): HealthState = withContext(Dispatchers.IO) {
        parseHealth(execute("POST", "${base(baseUrl)}/api/models/health/refresh"))
    }

    suspend fun resetModelHealth(baseUrl: String): HealthState = withContext(Dispatchers.IO) {
        parseHealth(execute("POST", "${base(baseUrl)}/api/models/health/reset"))
    }

    suspend fun appUpdate(baseUrl: String, versionCode: Long): UpdateInfo = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/api/app/update?version_code=$versionCode")
        UpdateInfo(
            ok = o.optBoolean("ok", false),
            latestVersionCode = o.optInt("latest_version_code", 0),
            latestVersionName = o.str("latest_version_name"),
            updateAvailable = o.optBoolean("update_available", false),
            downloadUrl = o.str("download_url"),
            releaseNotes = o.str("release_notes"),
            size = o.optLong("size", 0L),
            publishedAt = o.str("published_at"),
            htmlUrl = o.str("html_url"),
            error = o.str("error"),
        )
    }

    private fun parseSteps(o: JSONObject?): List<AgentStep> {
        val arr = o?.optJSONArray("steps") ?: return emptyList()
        val out = ArrayList<AgentStep>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val tool = s.str("tool")
            if (tool.isEmpty()) continue
            out.add(
                AgentStep(
                    tool = tool,
                    ok = s.optBoolean("ok", true),
                    summary = s.str("summary"),
                    args = s.str("args"),
                )
            )
        }
        return out
    }

    private fun chatBody(
        model: String,
        messages: List<ChatTurn>,
        temperature: Double,
        maxTokens: Int,
        agent: Boolean,
        effort: String?,
    ): JSONObject = JSONObject().apply {
        put("model", model)
        put("messages", JSONArray().apply {
            messages.forEach { m ->
                put(JSONObject().apply {
                    put("role", m.role)
                    put("content", m.content)
                })
            }
        })
        put("temperature", temperature)
        put("max_tokens", maxTokens)
        put("agent", agent)
        if (effort != null && effort.isNotEmpty() && effort != "none") put("effort", effort)
    }

    suspend fun chat(
        baseUrl: String,
        model: String,
        messages: List<ChatTurn>,
        temperature: Double = 0.7,
        maxTokens: Int = 2048,
        agent: Boolean = true,
        effort: String? = null,
    ): ChatResult = withContext(Dispatchers.IO) {
        val body = chatBody(model, messages, temperature, maxTokens, agent, effort)
        val o = execute("POST", "${base(baseUrl)}/api/chat", body)
        ChatResult(
            model = o.str("model").ifEmpty { model },
            content = o.str("content"),
            reasoning = o.str("reasoning"),
            finishReason = o.str("finish_reason"),
            agent = o.optBoolean("agent", agent),
            steps = parseSteps(o),
        )
    }

    private fun parseChatJob(o: JSONObject, fallbackModel: String): ChatJob {
        val result = o.optJSONObject("result")
        return ChatJob(
            jobId = o.str("job_id"),
            status = o.str("status"),
            model = (result?.str("model") ?: o.str("model")).ifEmpty { fallbackModel },
            content = result?.str("content") ?: o.str("content"),
            reasoning = result?.str("reasoning") ?: o.str("reasoning"),
            finishReason = result?.str("finish_reason") ?: o.str("finish_reason"),
            error = o.str("error"),
            steps = parseSteps(if (result != null && result.has("steps")) result else o),
            pendingInstructions = o.optInt("pending_instructions", 0),
        )
    }

    /** Starts a background agent run on the hub; returns immediately with a job id. */
    suspend fun chatJobStart(
        baseUrl: String,
        model: String,
        messages: List<ChatTurn>,
        temperature: Double = 0.7,
        maxTokens: Int = 2048,
        agent: Boolean = true,
        effort: String? = null,
    ): ChatJob = withContext(Dispatchers.IO) {
        val body = chatBody(model, messages, temperature, maxTokens, agent, effort)
        val o = execute("POST", "${base(baseUrl)}/api/chat/jobs", body)
        parseChatJob(o, model)
    }

    suspend fun chatJobStatus(baseUrl: String, jobId: String): ChatJob = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/api/chat/jobs/$jobId")
        parseChatJob(o, "")
    }

    /** Sends an extra instruction to a running job. delivered=false means the job already finished. */
    suspend fun chatJobMessage(baseUrl: String, jobId: String, content: String): ChatJobMessageResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("content", content) }
        val o = execute("POST", "${base(baseUrl)}/api/chat/jobs/$jobId/messages", body)
        ChatJobMessageResult(
            delivered = o.optBoolean("delivered", false),
            status = o.str("status"),
        )
    }

    private fun parseRun(o: JSONObject?): RunInfo? {
        if (o == null) return null
        return RunInfo(
            name = o.str("name"),
            status = o.str("status"),
            conclusion = o.str("conclusion"),
            htmlUrl = o.str("html_url"),
            updatedAt = o.str("updated_at"),
            displayTitle = o.str("display_title"),
            runNumber = o.optInt("run_number", 0),
            error = o.str("error"),
        )
    }

    private fun parseRelease(o: JSONObject?): ReleaseInfo? {
        if (o == null) return null
        val assets = ArrayList<ReleaseAsset>()
        val arr = o.optJSONArray("assets")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                assets.add(
                    ReleaseAsset(
                        name = a.str("name"),
                        size = a.optLong("size", 0L),
                        downloadUrl = a.str("download_url"),
                    )
                )
            }
        }
        return ReleaseInfo(
            tagName = o.str("tag_name"),
            name = o.str("name"),
            htmlUrl = o.str("html_url"),
            publishedAt = o.str("published_at"),
            assets = assets,
            error = o.str("error"),
        )
    }

    suspend fun githubStatus(baseUrl: String): GithubStatus = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/api/github/status")
        GithubStatus(
            app = parseRun(o.optJSONObject("app")),
            web = parseRun(o.optJSONObject("web")),
            controller = parseRun(o.optJSONObject("controller")),
            appRelease = parseRelease(o.optJSONObject("release")),
            controllerRelease = parseRelease(o.optJSONObject("controller_release")),
            owner = o.str("owner"),
            repoApp = o.str("repo_app"),
            repoWeb = o.str("repo_web"),
            repoController = o.str("repo_controller"),
        )
    }

    private suspend fun trigger(baseUrl: String, path: String): TriggerResult = withContext(Dispatchers.IO) {
        val o = execute("POST", "${base(baseUrl)}$path")
        TriggerResult(
            ok = o.optBoolean("ok", true),
            repo = o.str("repo"),
            workflow = o.str("workflow"),
            url = o.str("url"),
        )
    }

    suspend fun buildApk(baseUrl: String) = trigger(baseUrl, "/api/github/build-apk")
    suspend fun deployWeb(baseUrl: String) = trigger(baseUrl, "/api/github/deploy-web")
    suspend fun buildController(baseUrl: String) = trigger(baseUrl, "/api/github/build-controller")

    suspend fun generateWebsite(
        baseUrl: String,
        prompt: String,
        model: String,
        currentHtml: String?,
        history: List<ChatTurn> = emptyList(),
        maxTokens: Int = 8192,
        effort: String? = null,
    ): WebsiteGenResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("prompt", prompt)
            put("model", model)
            put("max_tokens", maxTokens)
            if (effort != null && effort.isNotEmpty() && effort != "none") put("effort", effort)
            if (!currentHtml.isNullOrBlank()) put("current_html", currentHtml)
            if (history.isNotEmpty()) {
                put("history", JSONArray().apply {
                    history.forEach { m ->
                        put(JSONObject().apply {
                            put("role", m.role)
                            put("content", m.content)
                        })
                    }
                })
            }
        }
        val o = execute("POST", "${base(baseUrl)}/api/website/generate", body, longRequest = true)
        WebsiteGenResult(
            html = o.str("html"),
            model = o.str("model").ifEmpty { model },
            finishReason = o.str("finish_reason"),
            continuations = o.optInt("continuations", 0),
            complete = o.optBoolean("complete", true),
            chars = o.optInt("chars", 0),
        )
    }

    suspend fun deployWebsite(baseUrl: String, html: String): WebsiteDeployResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("html", html)
            put("message", "Update website from Zero-PC Android app")
        }
        val o = execute("POST", "${base(baseUrl)}/api/website/deploy", body)
        val gh = o.optJSONObject("github")
        WebsiteDeployResult(
            ok = o.optBoolean("ok", true),
            local = o.optBoolean("local", false),
            path = o.str("path"),
            siteUrl = o.str("site_url"),
            githubOk = gh?.optBoolean("ok", true) ?: true,
            githubCommit = gh?.str("commit") ?: "",
            githubError = gh?.str("error") ?: "",
        )
    }

    suspend fun currentWebsite(baseUrl: String): String = withContext(Dispatchers.IO) {
        execute("GET", "${base(baseUrl)}/api/website/current").str("html")
    }

    // ------------------------------------------------------------------
    // GCP resource management
    // ------------------------------------------------------------------

    suspend fun gcpStatus(baseUrl: String): GcpStatus = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/api/gcp/status")
        val instances = ArrayList<GcpInstance>()
        val arr = o.optJSONArray("instances")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                val name = it.str("name")
                if (name.isEmpty()) continue
                instances.add(
                    GcpInstance(
                        name = name,
                        zone = it.str("zone"),
                        status = it.str("status"),
                        machineType = it.str("machine_type"),
                        internalIp = it.str("internal_ip"),
                        externalIp = it.str("external_ip"),
                        creationTimestamp = it.str("creation_timestamp"),
                        self = it.optBoolean("self", false),
                    )
                )
            }
        }
        GcpStatus(
            ok = o.optBoolean("ok", true),
            project = o.str("project"),
            zone = o.str("zone"),
            defaultInstance = o.str("default_instance"),
            instances = instances,
            error = o.str("error"),
        )
    }

    suspend fun gcpAction(baseUrl: String, name: String, zone: String, action: String): GcpActionResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("name", name)
            put("action", action)
            if (zone.isNotBlank()) put("zone", zone)
        }
        val o = execute("POST", "${base(baseUrl)}/api/gcp/instance/action", body)
        GcpActionResult(
            ok = o.optBoolean("ok", true),
            name = o.str("name"),
            action = o.str("action"),
            zone = o.str("zone"),
            message = o.str("message"),
            operation = o.str("operation"),
        )
    }

    // ------------------------------------------------------------------
    // Custom hub projects (new Android / fullstack web apps)
    // ------------------------------------------------------------------

    private fun parseBuild(o: JSONObject?): ProjectBuildState? {
        if (o == null) return null
        return ProjectBuildState(
            running = o.optBoolean("running", false),
            ok = o.optBoolean("ok", false),
            stage = o.str("stage"),
            error = o.str("error"),
            logTail = o.str("log_tail"),
            versionName = o.str("version_name"),
            versionCode = o.optInt("version_code", 0),
        )
    }

    private fun parseProject(o: JSONObject): HubProject {
        val apkObj = o.optJSONObject("apk")
        val apk = if (apkObj != null && apkObj.str("download_url").isNotEmpty()) {
            ProjectApk(
                name = apkObj.str("name"),
                size = apkObj.optLong("size", 0L),
                downloadUrl = apkObj.str("download_url"),
                publishedAt = apkObj.str("published_at"),
                releaseUrl = apkObj.str("release_url"),
            )
        } else {
            null
        }
        return HubProject(
            name = o.str("name"),
            repo = o.str("repo"),
            type = o.str("type"),
            title = o.str("title"),
            description = o.str("description"),
            packageName = o.str("package"),
            port = o.optInt("port", 0),
            url = o.str("url"),
            serviceActive = o.optBoolean("service_active", false),
            apk = apk,
            build = parseBuild(o.optJSONObject("build")),
            repoUrl = o.str("repo_url"),
        )
    }

    suspend fun projects(baseUrl: String): List<HubProject> = withContext(Dispatchers.IO) {
        val o = execute("GET", "${base(baseUrl)}/api/projects")
        val out = ArrayList<HubProject>()
        val arr = o.optJSONArray("projects")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                if (p.str("name").isNotEmpty()) out.add(parseProject(p))
            }
        }
        out
    }

    suspend fun buildProject(baseUrl: String, name: String): ProjectBuildState? = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("name", name) }
        val o = execute("POST", "${base(baseUrl)}/api/projects/build", body)
        parseBuild(o.optJSONObject("build"))
    }

    suspend fun deployWebProject(baseUrl: String, name: String): WebDeployResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("name", name) }
        val o = execute("POST", "${base(baseUrl)}/api/projects/web/deploy", body)
        WebDeployResult(
            ok = o.optBoolean("ok", true),
            url = o.str("url"),
            active = o.str("active"),
            httpStatus = o.optInt("http_status", 0),
            note = o.str("note"),
        )
    }

    suspend fun stopWebProject(baseUrl: String, name: String): WebStopResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("name", name) }
        val o = execute("POST", "${base(baseUrl)}/api/projects/web/stop", body)
        WebStopResult(
            ok = o.optBoolean("ok", false),
            active = o.str("active"),
            error = o.str("error"),
        )
    }

    // ------------------------------------------------------------------
    // VM terminal (hub-mediated shell on the VM, reachable over Tailscale)
    // ------------------------------------------------------------------

    suspend fun terminalRun(
        baseUrl: String,
        sessionId: String,
        command: String,
        timeoutSeconds: Int = 120,
    ): TerminalResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("session_id", sessionId)
            put("command", command)
            put("timeout_seconds", timeoutSeconds)
        }
        val o = execute("POST", "${base(baseUrl)}/api/terminal/run", body)
        TerminalResult(
            ok = o.optBoolean("ok", false),
            sessionId = o.str("session_id").ifEmpty { sessionId },
            exitCode = o.optInt("exit_code", -1),
            output = o.str("output"),
            cwd = o.str("cwd"),
            timedOut = o.optBoolean("timed_out", false),
            blocked = o.optBoolean("blocked", false),
            durationMs = o.optLong("duration_ms", 0L),
        )
    }
}
