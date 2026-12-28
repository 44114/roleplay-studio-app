package com.roleplaystudio.app

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale
import java.util.UUID

const val FORMAT_OPENAI = "openai"
const val FORMAT_ANTHROPIC = "anthropic"
const val MAX_FILES_PER_CHARACTER = 10
const val MAX_FILE_CHARS = 200_000
const val MAX_SCENARIO_CHARS = 6_000
const val MIN_ROUNDS = 1
const val MAX_ROUNDS = 10_000
const val DEFAULT_ROUNDS = 1000

@Serializable
data class SettingFile(
    val name: String,
    val content: String,
)

@Serializable
data class Character(
    val id: String,
    val name: String,
    val files: List<SettingFile> = emptyList(),
)

@Serializable
data class AdvancedSettings(
    val temperature: Double = 0.9,
    val maxTokens: Int = 4096,
    val contextWindow: Int = com.roleplaystudio.app.domain.CONTEXT_WINDOW_DEFAULT,
    val memory: Boolean = true,
)

@Serializable
data class PinRecord(
    val algorithm: String = "pbkdf2-sha256",
    val iterations: Int = 120_000,
    val salt: String,
    val hash: String,
)

/** API configuration held in memory. The key is encrypted before it touches disk. */
data class ApiConfig(
    val format: String,
    val endpoint: String,
    val model: String,
    val apiKey: String,
)

data class AppConfig(
    val format: String,
    val endpoint: String,
    val model: String,
    val apiKey: String,
    val characters: List<Character>,
    val pin: PinRecord,
) {
    fun api(): ApiConfig = ApiConfig(format, endpoint, model, apiKey)
}

@Serializable
data class SavedConfig(
    val format: String = FORMAT_OPENAI,
    val endpoint: String = "",
    val model: String = "gpt-4o-mini",
    val encryptedApiKey: String = "",
    val characters: List<Character> = emptyList(),
    val pin: PinRecord? = null,
)

@Serializable
data class JobApi(
    val format: String,
    val endpoint: String,
    val model: String,
)

@Serializable
enum class JobStatus {
    @SerialName("running")
    RUNNING,

    @SerialName("completed")
    COMPLETED,

    @SerialName("paused")
    PAUSED,

    @SerialName("cancelled")
    CANCELLED,
}

@Serializable
data class Message(
    val seq: Int,
    val round: Int,
    val speaker: String,
    val name: String,
    val content: String,
    val createdAt: String,
)

@Serializable
data class MemoryState(
    val summary: String = "",
    val through: Int = 0,
)

@Serializable
data class Usage(
    val calls: Int = 0,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
)

@Serializable
data class Job(
    val id: String,
    val createdAt: String,
    val updatedAt: String,
    val finishedAt: String? = null,
    val status: JobStatus = JobStatus.RUNNING,
    val pauseReason: String? = null,
    val rounds: Int,
    val scenario: String,
    val settings: AdvancedSettings,
    val messages: List<Message> = emptyList(),
    val characters: List<Character>,
    val api: JobApi,
    val memory: MemoryState = MemoryState(),
    val usage: Usage = Usage(),
) {
    val totalMessages: Int
        get() = rounds * 2

    val roundsCompleted: Int
        get() = messages.size / 2

    val names: String
        get() = characters.joinToString(" × ") { it.name }
}

fun newJobId(): String =
    "job_${System.currentTimeMillis().toString(36)}_${UUID.randomUUID().toString().replace("-", "").take(8)}"

fun characterLabel(id: String): String = if (id == "A") "A" else "B"

fun String.initialForAvatar(): Char =
    this.trim().firstOrNull() ?: '·'

fun String.lowercaseLocale(): String = lowercase(Locale.ROOT)
