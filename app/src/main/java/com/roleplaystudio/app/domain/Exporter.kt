package com.roleplaystudio.app.domain

import com.roleplaystudio.app.Character
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.FORMAT_OPENAI
import com.roleplaystudio.app.Job
import com.roleplaystudio.app.JobStatus
import com.roleplaystudio.app.Message
import com.roleplaystudio.app.data.I18n
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportFile(
    val name: String,
    val size: Int,
    val chars: Int,
)

@Serializable
data class ExportCharacter(
    val id: String,
    val name: String,
    val files: List<ExportFile>,
)

@Serializable
data class ExportJob(
    val id: String,
    val createdAt: String,
    val updatedAt: String,
    val finishedAt: String?,
    val status: JobStatus,
    val pauseReason: String?,
    val activity: String? = null,
    val rounds: Int,
    val messagesCount: Int,
    val roundsCompleted: Int,
    val totalMessages: Int,
    val scenario: String,
    val settings: com.roleplaystudio.app.AdvancedSettings,
    val messages: List<Message>,
    val characters: List<ExportCharacter>,
    val api: com.roleplaystudio.app.JobApi,
    val memory: com.roleplaystudio.app.MemoryState,
    val usage: com.roleplaystudio.app.Usage,
)

object Exporter {
    private const val FORMAT_OPENAI_LABEL = "OpenAI Chat Completions"
    private const val FORMAT_ANTHROPIC_LABEL = "Anthropic Messages"

    private val prettyJson = Json {
        encodeDefaults = true
        prettyPrint = true
    }

    private fun formatLabel(format: String): String = when (format) {
        FORMAT_OPENAI -> FORMAT_OPENAI_LABEL
        FORMAT_ANTHROPIC -> FORMAT_ANTHROPIC_LABEL
        else -> format
    }

    private fun statusLabel(status: JobStatus): String = I18n.t(
        when (status) {
            JobStatus.RUNNING -> "生成中"
            JobStatus.COMPLETED -> "已完成"
            JobStatus.PAUSED -> "已暂停"
            JobStatus.CANCELLED -> "已停止"
        },
    )

    private fun exportCharacter(character: Character): ExportCharacter =
        ExportCharacter(
            id = character.id,
            name = character.name,
            files = character.files.map { file ->
                ExportFile(
                    name = file.name,
                    size = file.content.toByteArray(Charsets.UTF_8).size,
                    chars = file.content.length,
                )
            },
        )

    fun build(job: Job, format: String): String {
        val names = job.characters.joinToString(" × ") { it.name }
        val status = statusLabel(job.status)
        val progress = "${job.roundsCompleted} / ${job.rounds} ${I18n.t("轮")} · " +
            "${job.messages.size} ${I18n.t("条发言")}"
        val exportedAt = I18n.formatExportDate(I18n.nowIso())
        val title = I18n.t("角色对话记录")

        if (format == "json") {
            val dto = ExportJob(
                id = job.id,
                createdAt = job.createdAt,
                updatedAt = job.updatedAt,
                finishedAt = job.finishedAt,
                status = job.status,
                pauseReason = job.pauseReason,
                rounds = job.rounds,
                messagesCount = job.messages.size,
                roundsCompleted = job.roundsCompleted,
                totalMessages = job.totalMessages,
                scenario = job.scenario,
                settings = job.settings,
                messages = job.messages,
                characters = job.characters.map(::exportCharacter),
                api = job.api,
                memory = job.memory,
                usage = job.usage,
            )
            return prettyJson.encodeToString(dto)
        }

        if (format == "md") {
            val lines = mutableListOf(
                "# $title",
                "",
                "- ${I18n.t("角色：{names}", "names" to names)}",
                "- ${I18n.t("进度：{progress}", "progress" to progress)}",
                "- ${I18n.t("状态：{status}", "status" to status)}",
                "- ${I18n.t("模型接口：{format} · {model}", "format" to formatLabel(job.api.format), "model" to job.api.model)}",
                "- ${I18n.t("对话 ID：{id}", "id" to job.id)}",
                "- ${I18n.t("导出时间：{time}", "time" to exportedAt)}",
                "",
                "## ${I18n.t("场景")}",
                "",
                job.scenario,
                "",
                "## ${I18n.t("对话")}",
                "",
            )
            if (job.messages.isEmpty()) lines += I18n.t("（尚无发言）")
            var currentRound: Int? = null
            for (message in job.messages) {
                if (message.round != currentRound) {
                    currentRound = message.round
                    lines += "### ${I18n.t("第 {round} 轮", "round" to message.round)}"
                    lines += ""
                }
                lines += "**${message.name}**"
                lines += ""
                lines += message.content
                lines += ""
            }
            return "\uFEFF" + lines.joinToString("\n")
        }

        val lines = mutableListOf(
            title,
            "==============================",
            I18n.t("角色：{names}", "names" to names),
            I18n.t("进度：{progress}", "progress" to progress),
            I18n.t("状态：{status}", "status" to status),
            I18n.t(
                "模型接口：{format} · {model}",
                "format" to formatLabel(job.api.format),
                "model" to job.api.model,
            ),
            I18n.t("对话 ID：{id}", "id" to job.id),
            I18n.t("导出时间：{time}", "time" to exportedAt),
            "",
            I18n.t("场景"),
            "------------------------------",
            job.scenario,
            "",
            I18n.t("对话"),
            "==============================",
            "",
        )
        if (job.messages.isEmpty()) lines += I18n.t("（尚无发言）")
        var currentRound: Int? = null
        for (message in job.messages) {
            if (message.round != currentRound) {
                currentRound = message.round
                lines += "[${I18n.t("第 {round} 轮", "round" to message.round)}]"
                lines += ""
            }
            lines += "${message.name}："
            lines += message.content
            lines += ""
        }
        return "\uFEFF" + lines.joinToString("\n")
    }
}
