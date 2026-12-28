package com.roleplaystudio.app.domain

import com.roleplaystudio.app.AdvancedSettings
import com.roleplaystudio.app.ApiConfig
import com.roleplaystudio.app.Character
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.FORMAT_OPENAI
import com.roleplaystudio.app.MAX_FILE_CHARS
import com.roleplaystudio.app.MAX_FILES_PER_CHARACTER
import com.roleplaystudio.app.MAX_ROUNDS
import com.roleplaystudio.app.MAX_SCENARIO_CHARS
import com.roleplaystudio.app.MIN_ROUNDS
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.data.I18n
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import kotlin.math.round

class ValidationException(message: String) : IllegalArgumentException(message)

object Validation {
    private val controlRegex = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")
    private val pinRegex = Regex("^\\d{6}$")

    private fun fail(source: String, vararg params: Pair<String, Any?>): Nothing =
        throw ValidationException(I18n.t(source, *params))

    fun validateFormat(format: String): String {
        if (format != FORMAT_OPENAI && format != FORMAT_ANTHROPIC) {
            fail("API 兼容格式只能是 OpenAI Chat Completions 或 Anthropic Messages。")
        }
        return format
    }

    fun validatePin(value: String): String {
        val pin = value.trim()
        if (!pinRegex.matches(pin)) {
            fail("PIN 必须是 6 位数字。")
        }
        return pin
    }

    fun validateApiKey(value: String): String {
        val key = value.trim()
        if (key.isEmpty()) fail("请填写 API Key。")
        if (key.length > 4096) fail("API Key 过长（最多 4096 个字符）。")
        if (controlRegex.containsMatchIn(key)) fail("API Key 包含非法控制字符。")
        return key
    }

    fun validateModel(value: String): String {
        val model = value.trim()
        if (model.isEmpty()) fail("请填写模型名称。")
        if (model.length > 128) fail("模型名称最多 128 个字符。")
        if (controlRegex.containsMatchIn(model)) fail("模型名称包含非法控制字符。")
        return model
    }

    /**
     * Normalize a user-entered base URL or full endpoint to the final URL.
     * Returns null when the input cannot be used.
     */
    fun resolveEndpoint(format: String, rawEndpoint: String?): String? {
        if (format != FORMAT_OPENAI && format != FORMAT_ANTHROPIC) return null
        val input = rawEndpoint?.trim().orEmpty()
        if (input.isEmpty() || input.length > 2048) return null
        if (controlRegex.containsMatchIn(input) || input.contains('\r') || input.contains('\n')) return null
        val url = input.toHttpUrlOrNull() ?: return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null

        var path = url.encodedPath.trimEnd('/')
        if (format == FORMAT_OPENAI) {
            when {
                path.endsWith("/chat/completions", ignoreCase = true) -> Unit
                path.endsWith("/completions", ignoreCase = true) -> return null
                path.isEmpty() -> path = "/v1/chat/completions"
                path.endsWith("/v1", ignoreCase = true) -> path += "/chat/completions"
                else -> path += "/chat/completions"
            }
        } else {
            when {
                path.endsWith("/messages", ignoreCase = true) -> Unit
                path.isEmpty() -> path = "/v1/messages"
                path.endsWith("/v1", ignoreCase = true) -> path += "/messages"
                else -> path += "/v1/messages"
            }
        }
        return url.newBuilder()
            .encodedPath(path)
            .fragment(null)
            .build()
            .toString()
    }

    fun validateEndpoint(format: String, rawEndpoint: String?): String {
        if (rawEndpoint.isNullOrBlank()) fail("请填写 API 端点。")
        return resolveEndpoint(format, rawEndpoint)
            ?: fail("请填写合法的 API 端点（以 http:// 或 https:// 开头，且不要包含用户名或密码）。")
    }

    /**
     * Keep the same API base when the user switches protocols, so a stored
     * OpenAI /chat/completions URL becomes an Anthropic /v1/messages URL (and
     * vice versa) instead of being concatenated twice.
     */
    fun convertEndpointFormat(endpoint: String, previousFormat: String, newFormat: String): String {
        if (previousFormat == newFormat || endpoint.isBlank()) return endpoint
        val resolved = resolveEndpoint(previousFormat, endpoint) ?: return endpoint
        val url = resolved.toHttpUrlOrNull() ?: return endpoint
        val suffix = if (previousFormat == FORMAT_OPENAI) "/chat/completions" else "/messages"
        val currentPath = url.encodedPath
        if (!currentPath.endsWith(suffix, ignoreCase = true)) return endpoint
        val basePath = currentPath.dropLast(suffix.length).ifEmpty { "/" }
        val baseUrl = url.newBuilder().encodedPath(basePath).build().toString()
        return resolveEndpoint(newFormat, baseUrl) ?: endpoint
    }

    fun resolveModelsEndpoint(format: String, endpoint: String): String? {
        val resolved = resolveEndpoint(format, endpoint) ?: return null
        val url = resolved.toHttpUrlOrNull() ?: return null
        val path = if (format == FORMAT_OPENAI) {
            url.encodedPath.replace(Regex("/chat/completions$", RegexOption.IGNORE_CASE), "/models")
        } else {
            url.encodedPath.replace(Regex("/messages$", RegexOption.IGNORE_CASE), "/models")
        }
        return url.newBuilder().encodedPath(path).build().toString()
    }

    fun validateApiConfig(
        format: String,
        endpointRaw: String,
        modelRaw: String,
        apiKeyRaw: String,
        existingKey: String = "",
    ): ApiConfig {
        validateFormat(format)
        val endpoint = validateEndpoint(format, endpointRaw)
        val model = validateModel(modelRaw)
        val apiKey = if (apiKeyRaw.trim().isEmpty()) {
            existingKey
        } else {
            validateApiKey(apiKeyRaw)
        }
        // Local/private model servers (for example Ollama) commonly need no key.
        if (apiKey.isEmpty() && !isLocalEndpoint(endpoint)) fail("请填写 API Key。")
        return ApiConfig(format = format, endpoint = endpoint, model = model, apiKey = apiKey)
    }

    fun isLocalEndpoint(endpoint: String): Boolean {
        val url = endpoint.toHttpUrlOrNull() ?: return false
        val host = url.host.lowercase(Locale.ROOT)
        if (host == "localhost" || host == "::1" || host == "0.0.0.0") return true
        if (host.startsWith("127.")) return true
        if (host.startsWith("10.")) return true
        if (host.startsWith("192.168.")) return true
        if (host.startsWith("169.254.")) return true
        if (host.startsWith("172.")) {
            val second = host.split('.').getOrNull(1)?.toIntOrNull() ?: return false
            return second in 16..31
        }
        return host.endsWith(".local")
    }

    private fun normalizeCharacterName(value: String): String =
        value.trim().replace(Regex("[ \\t]+"), " ")

    fun validateCharacterName(value: String): String {
        val name = normalizeCharacterName(value)
        if (name.isEmpty()) fail("请填写{label}。", "label" to I18n.t("角色名"))
        if (name.length > 32) fail("{label}最多 32 个字符。", "label" to I18n.t("角色名"))
        if (controlRegex.containsMatchIn(name) || name.contains('\n') || name.contains('\r')) {
            fail("{label}不能包含换行或控制字符。", "label" to I18n.t("角色名"))
        }
        return name
    }

    fun normalizeFileName(value: String): String {
        val base = value.split('/', '\\').lastOrNull().orEmpty().trim()
        if (base.isEmpty()) fail("设定文件数据无效。")
        if (base.length > 255) fail("设定文件名过长（最多 255 个字符）。")
        if (controlRegex.containsMatchIn(base)) fail("设定文件名包含非法控制字符。")
        if (!base.endsWith(".md", ignoreCase = true) && !base.endsWith(".txt", ignoreCase = true)) {
            fail("设定文件「{name}」格式不支持，仅支持 .md 和 .txt 文件。", "name" to base)
        }
        return base
    }

    fun validateSettingFiles(
        files: List<SettingFile>,
        characterId: String,
        requireAtLeastOne: Boolean = true,
    ): List<SettingFile> {
        val label = characterLabelText(characterId)
        if (files.isEmpty() && requireAtLeastOne) {
            fail("{characterLabel}至少需要上传 {min} 份设定文件。", "characterLabel" to label, "min" to 1)
        }
        if (files.size > MAX_FILES_PER_CHARACTER) {
            fail(
                "{characterLabel}最多上传 {max} 份设定文件。",
                "characterLabel" to label,
                "max" to MAX_FILES_PER_CHARACTER,
            )
        }
        val seen = mutableSetOf<String>()
        val normalized = mutableListOf<SettingFile>()
        for (file in files) {
            val name = normalizeFileName(file.name)
            val lower = name.lowercase(Locale.ROOT)
            if (!seen.add(lower)) {
                fail(
                    "{characterLabel}中存在同名设定文件「{name}」。",
                    "characterLabel" to label,
                    "name" to name,
                )
            }
            val content = file.content.replace("\r\n", "\n").replace("\r", "\n").trim()
            if (content.isEmpty()) {
                fail("设定文件「{name}」内容为空。", "name" to name)
            }
            if (content.contains('\u0000')) {
                fail("设定文件「{name}」包含二进制内容，无法作为文本读取。", "name" to name)
            }
            if (content.length > MAX_FILE_CHARS) {
                fail(
                    "设定文件「{name}」过大，单个文件最多 {max} 个字符。",
                    "name" to name,
                    "max" to MAX_FILE_CHARS,
                )
            }
            normalized += SettingFile(name, content)
        }
        return normalized
    }

    fun validatePickedFile(name: String, rawContent: String): SettingFile {
        val fileName = normalizeFileName(name)
        val content = rawContent.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n").trim()
        if (content.isEmpty()) fail("设定文件「{name}」内容为空。", "name" to fileName)
        if (content.contains('\u0000')) {
            fail("设定文件「{name}」包含二进制内容，无法作为文本读取。", "name" to fileName)
        }
        if (content.length > MAX_FILE_CHARS) {
            fail(
                "设定文件「{name}」过大，单个文件最多 {max} 个字符。",
                "name" to fileName,
                "max" to MAX_FILE_CHARS,
            )
        }
        return SettingFile(fileName, content)
    }

    private fun characterLabelText(characterId: String): String =
        I18n.t(if (characterId == "A") "角色 A" else "角色 B")

    fun validateCharacters(
        nameA: String,
        filesA: List<SettingFile>,
        nameB: String,
        filesB: List<SettingFile>,
    ): List<Character> {
        val a = validateCharacterName(nameA)
        val b = validateCharacterName(nameB)
        if (a.lowercase(Locale.ROOT) == b.lowercase(Locale.ROOT)) {
            fail("两个角色的名字不能相同，请为它们取不同的名字。")
        }
        return listOf(
            Character("A", a, validateSettingFiles(filesA, "A")),
            Character("B", b, validateSettingFiles(filesB, "B")),
        )
    }

    fun validateCharacterUpdate(
        nameA: String,
        replacementA: List<SettingFile>?,
        currentFilesA: List<SettingFile>,
        nameB: String,
        replacementB: List<SettingFile>?,
        currentFilesB: List<SettingFile>,
    ): List<Character> {
        val a = validateCharacterName(nameA)
        val b = validateCharacterName(nameB)
        if (a.lowercase(Locale.ROOT) == b.lowercase(Locale.ROOT)) {
            fail("两个角色的名字不能相同，请为它们取不同的名字。")
        }
        val filesA = replacementA?.let { validateSettingFiles(it, "A") } ?: currentFilesA
        val filesB = replacementB?.let { validateSettingFiles(it, "B") } ?: currentFilesB
        if (filesA.isEmpty()) fail("{characterLabel}至少需要上传 {min} 份设定文件。", "characterLabel" to I18n.t("角色 A"), "min" to 1)
        if (filesB.isEmpty()) fail("{characterLabel}至少需要上传 {min} 份设定文件。", "characterLabel" to I18n.t("角色 B"), "min" to 1)
        return listOf(Character("A", a, filesA), Character("B", b, filesB))
    }

    fun parseRounds(text: String): Int {
        val rounds = text.trim().toIntOrNull() ?: fail("对话轮数必须是整数。")
        if (rounds < MIN_ROUNDS || rounds > MAX_ROUNDS) {
            fail("对话轮数需在 {min} 到 {max} 之间。", "min" to MIN_ROUNDS, "max" to MAX_ROUNDS)
        }
        return rounds
    }

    fun validateScenario(value: String): String {
        val scenario = value.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (scenario.isEmpty()) fail("请填写场景与开场设定。")
        if (scenario.contains('\u0000')) fail("场景中包含非法字符。")
        if (scenario.length > MAX_SCENARIO_CHARS) {
            fail("场景最多 {max} 个字符。", "max" to MAX_SCENARIO_CHARS)
        }
        return scenario
    }

    fun parseAdvanced(
        temperatureText: String,
        maxTokensText: String,
        contextText: String,
        memory: Boolean,
    ): AdvancedSettings {
        val temperature = temperatureText.trim().toDoubleOrNull()
            ?: fail("创意度需在 0 到 2 之间。")
        if (!temperature.isFinite() || temperature < 0.0 || temperature > 2.0) {
            fail("创意度需在 0 到 2 之间。")
        }
        val maxTokens = maxTokensText.trim().toIntOrNull()
            ?: fail("单条回复上限需为 64 到 8192 之间的整数。")
        if (maxTokens < 64 || maxTokens > 8192) {
            fail("单条回复上限需为 64 到 8192 之间的整数。")
        }
        val context = contextText.trim().toIntOrNull()
            ?: fail("上下文窗口需为 1024 到 2000000 之间的整数。")
        if (context < CONTEXT_WINDOW_MIN || context > CONTEXT_WINDOW_MAX) {
            fail("上下文窗口需为 1024 到 2000000 之间的整数。")
        }
        if (inputTokenBudget(context, maxTokens) < MIN_INPUT_BUDGET_TOKENS) {
            fail("上下文窗口过小，无法为回复留出空间；请增大上下文窗口或降低单条回复上限。")
        }
        return AdvancedSettings(
            temperature = round(temperature * 100.0) / 100.0,
            maxTokens = maxTokens,
            contextWindow = context,
            memory = memory,
        )
    }

    fun validatePickedFileName(name: String): String = normalizeFileName(name)
}
