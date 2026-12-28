package com.roleplaystudio.app.network

import com.roleplaystudio.app.ApiConfig
import com.roleplaystudio.app.FORMAT_OPENAI
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.domain.Validation
import com.roleplaystudio.app.domain.WireMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min

data class ModelResult(
    val text: String,
    val inputTokens: Int,
    val outputTokens: Int,
)

class ProviderException(
    message: String,
    val retryable: Boolean = false,
    val retryAfterMs: Long = 0L,
) : Exception(message)

class ModelClient(
    private val client: OkHttpClient = defaultClient(),
) {
    private val apiJson = Json { ignoreUnknownKeys = true }

    suspend fun callModel(
        api: ApiConfig,
        system: String,
        messages: List<WireMessage>,
        temperature: Double,
        maxTokens: Int,
        maxAttempts: Int = 3,
    ): ModelResult = withContext(Dispatchers.IO) {
        Validation.validateFormat(api.format)
        val url = Validation.resolveEndpoint(api.format, api.endpoint)
            ?: throw ProviderException(I18n.t("请求地址无效。"))
        val body = buildRequestBody(api, system, messages, temperature, maxTokens)

        var lastFailure: ProviderException? = null
        for (attempt in 1..maxAttempts) {
            coroutineContext.ensureActive()
            try {
                val response = execute(url, body, api)
                val status = response.code
                val text = response.use { it.body?.string().orEmpty() }
                if (!response.isSuccessful) {
                    if (isRedirect(status)) throw redirectFailure(status, url)
                    val message = httpErrorDetail(status, text, url)
                    val retryable = retryableStatus(status)
                    if (!retryable || attempt == maxAttempts) {
                        throw ProviderException(message, retryable)
                    }
                    lastFailure = ProviderException(message, true, parseRetryAfterMs(response))
                } else {
                    return@withContext parseAssistantResponse(api.format, text, url)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                val message = networkFailure(error, url)
                if (attempt == maxAttempts) throw ProviderException(message)
                lastFailure = ProviderException(message, retryable = true)
            } catch (error: ProviderException) {
                if (!error.retryable || attempt == maxAttempts) throw error
                lastFailure = error
            }

            val jitter = 0.8 + Math.random() * 0.4
            val waitMs = lastFailure?.retryAfterMs?.takeIf { it > 0 }
                ?: min(60_000L, (1_200L * (1L shl (attempt - 1)) * jitter).toLong())
            delay(waitMs)
        }
        throw lastFailure ?: ProviderException(I18n.t("接口请求失败。"))
    }

    private suspend fun execute(url: String, body: String, api: ApiConfig): Response {
        val request = Request.Builder()
            .url(url)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .applyAuth(api)
            .build()
        val call = client.newCall(request)
        return call.await()
    }

    private fun Request.Builder.applyAuth(api: ApiConfig): Request.Builder {
        if (api.format == FORMAT_OPENAI) {
            if (api.apiKey.isNotBlank()) header("Authorization", "Bearer ${api.apiKey}")
        } else {
            if (api.apiKey.isNotBlank()) header("x-api-key", api.apiKey)
            header("anthropic-version", "2023-06-01")
        }
        return this
    }

    private fun buildRequestBody(
        api: ApiConfig,
        system: String,
        messages: List<WireMessage>,
        temperature: Double,
        maxTokens: Int,
    ): String {
        val payload = buildJsonObject {
            put("model", JsonPrimitive(api.model))
            if (api.format == FORMAT_OPENAI) {
                put(
                    "messages",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", JsonPrimitive("system"))
                                put("content", JsonPrimitive(system))
                            },
                        )
                        messages.forEach { message ->
                            add(
                                buildJsonObject {
                                    put("role", JsonPrimitive(message.role))
                                    put("content", JsonPrimitive(message.content))
                                },
                            )
                        }
                    },
                )
                put("temperature", JsonPrimitive(temperature))
                put("max_tokens", JsonPrimitive(maxTokens))
                put("stream", JsonPrimitive(false))
            } else {
                put("system", JsonPrimitive(system))
                put(
                    "messages",
                    buildJsonArray {
                        messages.forEach { message ->
                            add(
                                buildJsonObject {
                                    put("role", JsonPrimitive(message.role))
                                    put("content", JsonPrimitive(message.content))
                                },
                            )
                        }
                    },
                )
                put("temperature", JsonPrimitive(temperature.coerceIn(0.0, 1.0)))
                put("max_tokens", JsonPrimitive(maxTokens))
            }
        }
        return payload.toString()
    }

    private fun parseAssistantResponse(format: String, text: String, url: String): ModelResult {
        val root = try {
            apiJson.parseToJsonElement(text)
        } catch (_: Throwable) {
            throw ProviderException(
                I18n.t(
                    "接口返回了非 JSON 内容，无法解析模型回复。请求地址：{url}。请确认端点地址、模型名称与接口格式是否匹配。",
                    "url" to url,
                ),
            )
        }
        if (format == FORMAT_OPENAI) {
            val choice = (root as? JsonObject)
                ?.get("choices")
                ?.let { it as? JsonArray }
                ?.firstOrNull()
                ?.let { it as? JsonObject }
            val contentElement = choice?.get("message")
                ?.let { it as? JsonObject }
                ?.get("content")
                ?: choice?.get("text")
            val content = extractText(contentElement).orEmpty()
            if (content.isBlank()) {
                val finish = (choice?.get("finish_reason") as? JsonPrimitive)?.content
                    ?.takeIf { it.isNotBlank() }
                    ?.let { "（finish_reason: $it）" }
                    .orEmpty()
                throw ProviderException(
                    I18n.t(
                        "接口返回成功，但没有可用的文本内容{finish}。请检查模型名称是否为对话模型、单条回复上限是否过小。请求地址：{url}",
                        "finish" to finish,
                        "url" to url,
                    ),
                )
            }
            val usage = (root as? JsonObject)?.get("usage") as? JsonObject
            return ModelResult(
                text = content,
                inputTokens = usage?.get("prompt_tokens").intValue(),
                outputTokens = usage?.get("completion_tokens").intValue(),
            )
        }

        val blocks = (root as? JsonObject)?.get("content") as? JsonArray
        val content = blocks.orEmpty()
            .mapNotNull { block ->
                val obj = block as? JsonObject ?: return@mapNotNull null
                val type = (obj["type"] as? JsonPrimitive)?.content
                val textValue = (obj["text"] as? JsonPrimitive)?.content
                if ((type == "text" || textValue != null) && textValue != null) textValue else null
            }
            .joinToString("")
        if (content.isBlank()) {
            val reason = ((root as? JsonObject)?.get("stop_reason") as? JsonPrimitive)?.content
                ?.takeIf { it.isNotBlank() }
                ?.let { "（stop_reason: $it）" }
                .orEmpty()
            throw ProviderException(
                I18n.t(
                    "接口返回成功，但没有可用的文本内容{reason}。请检查模型名称与 Anthropic Messages 格式是否匹配。请求地址：{url}",
                    "reason" to reason,
                    "url" to url,
                ),
            )
        }
        val usage = (root as? JsonObject)?.get("usage") as? JsonObject
        return ModelResult(
            text = content,
            inputTokens = usage?.get("input_tokens").intValue(),
            outputTokens = usage?.get("output_tokens").intValue(),
        )
    }

    private fun extractText(element: JsonElement?): String? = when (element) {
        null -> null
        is JsonPrimitive -> element.content
        is JsonArray -> element.joinToString("") { part ->
            when (part) {
                is JsonPrimitive -> part.content
                is JsonObject -> (part["text"] as? JsonPrimitive)?.content
                    ?: (part["content"] as? JsonPrimitive)?.content
                    ?: ""
                else -> ""
            }
        }
        else -> null
    }

    suspend fun fetchModels(api: ApiConfig): List<String> = withContext(Dispatchers.IO) {
        val url = Validation.resolveModelsEndpoint(api.format, api.endpoint)
            ?: throw ProviderException(I18n.t("请先填写合法的 API 端点，再读取模型列表。"))
        coroutineContext.ensureActive()
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .applyAuth(api)
            .build()
        val modelClient = client.newBuilder()
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
        var response: Response? = null
        var networkError: IOException? = null
        for (attempt in 0 until 2) {
            try {
                response = modelClient.newCall(request).await()
                break
            } catch (error: IOException) {
                networkError = error
                if (attempt == 0) {
                    // A stale pooled connection is common after an idle period.
                    delay(350)
                }
            }
        }
        val finalResponse = response ?: throw ProviderException(
            networkFailure(networkError ?: IOException("Network error"), url),
        )
        val status = finalResponse.code
        val text = finalResponse.use { it.body?.string().orEmpty() }
        if (!finalResponse.isSuccessful) {
            if (isRedirect(status)) throw redirectFailure(status, url)
            if (status == 404) {
                throw ProviderException(
                    I18n.t(
                        "该接口不支持模型列表（{url} 返回 404）。请关闭此提示后直接手动填写模型名称。",
                        "url" to url,
                    ),
                )
            }
            if (status == 401 || status == 403) {
                val detail = I18n.t(
                    "接口返回 HTTP {status}：{detail}",
                    "status" to status,
                    "detail" to extractHttpDetail(text),
                )
                throw ProviderException(
                    I18n.t("{detail}。请检查 API Key 是否填写正确。", "detail" to detail),
                )
            }
            throw ProviderException(httpErrorDetail(status, text, url))
        }
        val root = try {
            apiJson.parseToJsonElement(text)
        } catch (_: Throwable) {
            throw ProviderException(I18n.t("模型列表接口返回了非 JSON 内容，请手动填写模型名称。"))
        }
        val list = when {
            (root as? JsonObject)?.get("data") as? JsonArray != null -> root["data"] as JsonArray
            (root as? JsonObject)?.get("models") as? JsonArray != null -> root["models"] as JsonArray
            ((root as? JsonObject)?.get("result") as? JsonObject)?.get("data") as? JsonArray != null ->
                (root["result"] as JsonObject)["data"] as JsonArray
            else -> null
        } ?: throw ProviderException(I18n.t("模型列表接口的响应格式无法识别，请手动填写模型名称。"))

        val ids = LinkedHashSet<String>()
        for (entry in list) {
            val id = when (entry) {
                is JsonPrimitive -> entry.content
                is JsonObject -> sequenceOf("id", "name", "model")
                    .mapNotNull { (entry[it] as? JsonPrimitive)?.content }
                    .firstOrNull()
                    .orEmpty()
                else -> ""
            }.trim()
            if (id.isNotEmpty() && id.length <= 160) ids += id
            if (ids.size >= 500) break
        }
        if (ids.isEmpty()) throw ProviderException(I18n.t("接口没有返回任何模型，请手动填写模型名称。"))
        ids.sortedBy { it.lowercase(Locale.ROOT) }
    }

    private fun httpErrorDetail(status: Int, text: String, url: String): String {
        val detail = extractHttpDetail(text)
        return if (detail.isBlank()) {
            I18n.t("接口返回 HTTP {status}，响应内容为空。", "status" to status)
        } else {
            val detailText = I18n.t("接口返回 HTTP {status}：{detail}", "status" to status, "detail" to detail)
            I18n.t("{detail} 请求地址：{url}", "detail" to detailText, "url" to url)
        }
    }

    private fun extractHttpDetail(text: String): String {
        if (text.isBlank()) return ""
        var detail = ""
        try {
            val root = apiJson.parseToJsonElement(text) as? JsonObject
            if (root != null) {
                val error = root["error"]
                detail = when (error) {
                    is JsonPrimitive -> error.content
                    is JsonObject -> {
                        val message = (error["message"] as? JsonPrimitive)?.content.orEmpty()
                        val code = ((error["code"] as? JsonPrimitive)?.content
                            ?: (error["type"] as? JsonPrimitive)?.content).orEmpty()
                        if (message.isNotEmpty() && code.isNotEmpty() && !message.contains(code)) {
                            "$code：$message"
                        } else {
                            message.ifBlank { code }
                        }
                    }
                    else -> ""
                }
                if (detail.isBlank()) {
                    detail = (root["message"] as? JsonPrimitive)?.content.orEmpty()
                }
            }
        } catch (_: Throwable) {
            detail = text
        }
        return detail.replace(Regex("\\s+"), " ").trim().take(420)
    }

    private fun retryableStatus(status: Int): Boolean =
        status == 408 || status == 409 || status == 425 || status == 429 ||
            (status >= 500 && status != 501)

    private fun isRedirect(status: Int): Boolean =
        status == 301 || status == 302 || status == 303 || status == 307 || status == 308

    /**
     * Redirects are never followed: a redirect target might be a server the
     * user did not enter. The user must update the endpoint to the final URL.
     */
    private fun redirectFailure(status: Int, url: String): ProviderException = ProviderException(
        I18n.t(
            "接口返回了重定向（HTTP {status}）。应用不会自动跳转到其他地址；请把 API 端点改为最终地址后重试。请求地址：{url}",
            "status" to status,
            "url" to url,
        ),
    )

    private fun parseRetryAfterMs(response: Response): Long {
        val raw = response.header("retry-after") ?: return 0L
        val seconds = raw.trim().toLongOrNull()
        if (seconds != null && seconds >= 0) {
            return min(seconds * 1_000L, 60_000L)
        }
        return try {
            val timestamp = ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()
            (timestamp - System.currentTimeMillis()).coerceIn(0L, 60_000L)
        } catch (_: Throwable) {
            0L
        }
    }

    private fun networkFailure(error: IOException, url: String): String {
        val timedOut = error is SocketTimeoutException || error is InterruptedIOException ||
            error.message?.contains("timeout", ignoreCase = true) == true
        if (timedOut) {
            return I18n.t(
                "接口请求超时（{seconds} 秒未收到完整响应）。请求地址：{url}",
                "seconds" to 180,
                "url" to url,
            )
        }
        val reason = error.message?.takeIf { it.isNotBlank() } ?: I18n.t("网络错误")
        return I18n.t(
            "无法连接接口（{reason}）。请检查 API 端点、网络或代理设置。请求地址：{url}",
            "reason" to reason,
            "url" to url,
        )
    }

    private fun JsonElement?.intValue(): Int {
        return (this as? JsonPrimitive)?.intOrNull ?: 0
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation {
            try {
                cancel()
            } catch (_: Throwable) {
                // ignore
            }
        }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!continuation.isCancelled) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isCancelled) {
                        response.close()
                    } else {
                        continuation.resume(response)
                    }
                }
            },
        )
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val USER_AGENT = "RoleplayStudio-Android/1.0"
        private const val REQUEST_TIMEOUT_SECONDS = 180L

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .callTimeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            // Never follow redirects: the app may only connect to the host the
            // user explicitly entered. Redirect targets could be other servers.
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
