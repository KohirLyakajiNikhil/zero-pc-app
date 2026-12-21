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
)

data class ModelsInfo(
    val chat: List<String>,
    val all: List<String>,
    val default: String,
    val count: Int,
    val hasNvidiaKey: Boolean,
)

data class ChatTurn(val role: String, val content: String)

data class ChatResult(
    val model: String,
    val content: String,
    val reasoning: String,
    val finishReason: String,
)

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

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun base(raw: String): String = raw.trim().trimEnd('/')

    private fun execute(method: String, url: String, body: JSONObject? = null): JSONObject {
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        when {
            method == "GET" -> builder.get()
            body != null -> builder.method(method, body.toString().toRequestBody(jsonType))
            else -> builder.post("".toRequestBody(null))
        }
        val text: String
        val code: Int
        try {
            client.newCall(builder.build()).execute().use { resp ->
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
        )
    }

    suspend fun updateConfig(
        baseUrl: String,
        githubToken: String?,
        nvidiaApiKey: String?,
        defaultModel: String?,
    ): ConfigSaveResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
        if (!githubToken.isNullOrBlank()) body.put("github_token", githubToken.trim())
        if (!nvidiaApiKey.isNullOrBlank()) body.put("nvidia_api_key", nvidiaApiKey.trim())
        if (!defaultModel.isNullOrBlank()) body.put("default_model", defaultModel.trim())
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

    suspend fun models(baseUrl: String, force: Boolean = false): ModelsInfo = withContext(Dispatchers.IO) {
        val url = "${base(baseUrl)}/api/models" + if (force) "?force=true" else ""
        val o = execute("GET", url)
        ModelsInfo(
            chat = o.stringList("chat"),
            all = o.stringList("all"),
            default = o.str("default"),
            count = o.optInt("count", 0),
            hasNvidiaKey = o.optBoolean("has_nvidia_key", false),
        )
    }

    suspend fun chat(
        baseUrl: String,
        model: String,
        messages: List<ChatTurn>,
        temperature: Double = 0.7,
        maxTokens: Int = 2048,
    ): ChatResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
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
        }
        val o = execute("POST", "${base(baseUrl)}/api/chat", body)
        ChatResult(
            model = o.str("model").ifEmpty { model },
            content = o.str("content"),
            reasoning = o.str("reasoning"),
            finishReason = o.str("finish_reason"),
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
        maxTokens: Int = 4096,
    ): WebsiteGenResult = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("prompt", prompt)
            put("model", model)
            put("max_tokens", maxTokens)
            if (!currentHtml.isNullOrBlank()) put("current_html", currentHtml)
        }
        val o = execute("POST", "${base(baseUrl)}/api/website/generate", body)
        WebsiteGenResult(
            html = o.str("html"),
            model = o.str("model").ifEmpty { model },
            finishReason = o.str("finish_reason"),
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
}
