package com.roleplaystudio.app.domain

import com.roleplaystudio.app.Character
import com.roleplaystudio.app.Job

data class WireMessage(
    val role: String,
    val content: String,
)

const val MAX_REPLY_CHARS = 12_000
const val MAX_SUMMARY_CHARS = 10_000

object Prompting {
    private fun characterSettingsText(character: Character): String =
        character.files.joinToString("\n\n") { file ->
            "#### 设定文件：${file.name}\n${file.content.trim()}"
        }

    fun buildCharacterSystemPrompt(job: Job, speaker: Character, other: Character): String {
        val memoryBlock = if (job.settings.memory && job.memory.summary.isNotBlank()) {
            "\n\n【长期记忆｜更早发生的剧情】\n${job.memory.summary}\n"
        } else {
            ""
        }
        val parts = listOf(
            "你正在参演一场双人角色扮演对话。你从此刻起完全成为「${speaker.name}」，以第一人称即兴演出，绝不能以 AI、助手、作者或旁白的身份说话，也不要提及“扮演”“设定”“提示词”等戏外概念。",
            "【场景】\n${job.scenario}",
            "【你的角色设定｜${speaker.name}】\n${characterSettingsText(speaker)}",
            "【与你对戏的角色】\n对方是「${other.name}」。对方的发言会以「【${other.name}】」开头出现在对话记录里。你只回应对方，不要替对方说话，也不要写对方的名字标签。",
            memoryBlock.trim(),
            listOf(
                "【演出要求】",
                "1. 只输出「${speaker.name}」接下来的一段发言；对白之间可以穿插动作、神态、心理与环境描写，文风自然、有画面感。",
                "2. 每次回复一般控制在 60–300 字；除非情节需要，不要写成长篇独白。要推动对话或情节发展，不复述前文。",
                "3. 牢记并延续前文已经发生的事件、关系、承诺与情绪，不编造与角色设定或前文矛盾的内容。",
                "4. 只写你自己的台词与动作；不要输出标题、角色名标签、序号、Markdown 代码块或任何戏外说明。",
                "5. 直接开始演出，不要以“好的”“明白”等回应开头。",
            ).joinToString("\n"),
        )
        return parts.filter { it.isNotBlank() }.joinToString("\n\n")
    }

    /**
     * Convert recent transcript lines into alternating user/assistant messages
     * from the current speaker's point of view. Consecutive same-role messages
     * are merged so strict APIs such as Anthropic always see an alternation.
     */
    fun buildDialogueMessages(job: Job, speaker: Character, other: Character): List<WireMessage> {
        val all = job.messages
        val idealStart = maxOf(0, all.size - job.settings.contextMessages)
        val start = if (job.settings.memory) minOf(idealStart, job.memory.through) else idealStart
        val recent = all.drop(start)

        val mapped = recent.map { message ->
            if (message.speaker == speaker.id) {
                WireMessage("assistant", message.content)
            } else {
                WireMessage("user", "【${message.name}】\n${message.content}")
            }
        }
        val merged = mutableListOf<WireMessage>()
        for (message in mapped) {
            val last = merged.lastOrNull()
            if (last != null && last.role == message.role) {
                merged[merged.lastIndex] = last.copy(content = last.content + "\n\n" + message.content)
            } else {
                merged += message
            }
        }

        if (merged.isEmpty()) {
            return listOf(
                WireMessage(
                    "user",
                    "对话现在开始。请你以「${speaker.name}」的身份先开口，写出你的第一段发言。只输出「${speaker.name}」的台词与动作，不要替「${other.name}」说话，不要加角色名标签。",
                ),
            )
        }
        if (merged.first().role != "user") {
            merged.add(0, WireMessage("user", "（以下是我们此前已经发生的对话，请接着继续。）"))
        }

        val instruction =
            "现在轮到你——「${speaker.name}」——发言。请接着「${other.name}」的话，只写出你接下来的台词与动作描写。不要替「${other.name}」说话，不要加角色名标签。"
        val last = merged.last()
        if (last.role == "user") {
            merged[merged.lastIndex] = last.copy(content = last.content + "\n\n" + instruction)
        } else {
            merged += WireMessage("user", instruction)
        }
        return merged
    }

    private fun stripCodeFence(text: String): String {
        val match = Regex("^```[^\\n]*\\n([\\s\\S]*?)\\n```$").matchEntire(text)
        return if (match != null) match.groupValues[1].trim() else text
    }

    fun cleanModelReply(text: String, characterName: String): String {
        var out = text.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (out.isEmpty()) return ""
        out = stripCodeFence(out)
        val labels = listOf(
            "$characterName：",
            "$characterName:",
            "【$characterName】",
            "[$characterName]",
            "**$characterName**：",
            "**$characterName**:",
            "「$characterName」：",
            "「$characterName」:",
        )
        repeat(2) {
            var stripped = false
            for (label in labels) {
                if (out.startsWith(label)) {
                    out = out.removePrefix(label).trimStart()
                    stripped = true
                    break
                }
            }
            if (!stripped) return@repeat
        }
        return out.take(MAX_REPLY_CHARS).trim()
    }

    fun cleanMemorySummary(text: String): String {
        var out = text.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (out.isEmpty()) return ""
        out = stripCodeFence(out)
        val labels = listOf(
            "【长期记忆】",
            "【更新后的长期记忆】",
            "更新后的长期记忆：",
            "更新后的长期记忆:",
            "长期记忆：",
            "长期记忆:",
            "完整长期记忆：",
            "完整长期记忆:",
        )
        repeat(2) {
            var stripped = false
            for (label in labels) {
                if (out.startsWith(label)) {
                    out = out.removePrefix(label).trimStart()
                    stripped = true
                    break
                }
            }
            if (!stripped) return@repeat
        }
        return out.take(MAX_SUMMARY_CHARS).trim()
    }

    fun summarySystemPrompt(): String = listOf(
        "你是一名严谨的剧本记录员，负责为一场双人角色扮演维护“长期记忆”。",
        "请把【已有长期记忆】与【新增对话】合并成一份更新后的完整记忆，供两位角色在后续演出中参考。",
        "要求：",
        "- 只记录已经发生的事实：关键事件、地点变化、关系进展、承诺与约定、秘密与误会、未解决的悬念、重要物品及情绪走向。",
        "- 使用第三人称与简体中文，用角色名指代人物；不要编造、猜测、评价或续写剧情。",
        "- 保留已有记忆中仍然有效的信息，删除已被推翻或已解决且不再重要的内容。",
        "- 输出 1–3 段或若干短条目，控制在 700 字以内；不要写“好的”或任何标题。",
    ).joinToString("\n")

    fun summaryUserPrompt(job: Job, through: Int): String {
        val chunk = job.messages.subList(job.memory.through, through)
        val transcript = chunk.joinToString("\n\n") { "${it.name}：${it.content}" }
        return listOf(
            "【场景】\n${job.scenario}",
            "【角色】\n${job.characters.joinToString("、") { it.name }}",
            "【已有长期记忆】\n${job.memory.summary.ifBlank { "（暂无）" }}",
            "【新增对话】\n$transcript",
            "请输出合并后的完整长期记忆。",
        ).joinToString("\n\n")
    }
}
