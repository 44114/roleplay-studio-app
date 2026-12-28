package com.roleplaystudio.app.domain

import com.roleplaystudio.app.AdvancedSettings
import com.roleplaystudio.app.Message
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Approximate token accounting for model prompts.
 *
 * No tokenizer is bundled. These estimates intentionally err on the high side:
 * ASCII is counted at roughly one token per 3.3 characters, CJK at slightly
 * more than one token per character, and every message/request adds overhead.
 */
const val CONTEXT_BUDGET_RATIO = 0.70
const val CONTEXT_WINDOW_MIN = 1_024
const val CONTEXT_WINDOW_MAX = 2_000_000
const val CONTEXT_WINDOW_DEFAULT = 32_768
const val CONTEXT_SAFETY_TOKENS = 256
const val MIN_INPUT_BUDGET_TOKENS = 256
const val REQUEST_OVERHEAD_TOKENS = 64
const val COMPRESSION_KEEP_RATIO = 0.5
const val MAX_COMPRESSION_PASSES = 8
const val PROMPT_TOO_LARGE_MESSAGE =
    "上下文窗口不足：角色设定、场景和系统指令已超出预算，请增大上下文窗口、减少设定文件或降低单条回复上限。"

private fun isCjkCodePoint(cp: Int): Boolean =
    (cp in 0x2e80..0x2fff) ||
        (cp in 0x3000..0x30ff) ||
        (cp in 0x3400..0x4dbf) ||
        (cp in 0x4e00..0x9fff) ||
        (cp in 0xac00..0xd7af) ||
        (cp in 0xf900..0xfaff) ||
        (cp in 0xfe30..0xfe4f) ||
        (cp in 0xff00..0xffef) ||
        (cp in 0x20000..0x2fa1f)

/** Approximate token count for one string. */
fun estimateTokens(text: String?): Int {
    val value = text.orEmpty()
    var ascii = 0
    var cjk = 0
    var other = 0
    var index = 0
    while (index < value.length) {
        val cp = value.codePointAt(index)
        index += Character.charCount(cp)
        when {
            cp <= 0x7f -> ascii += 1
            isCjkCodePoint(cp) -> cjk += 1
            else -> other += 1
        }
    }
    return ceil(ascii * 0.30 + cjk * 1.10 + other * 0.90).toInt()
}

/** Pessimistic token cost for one transcript line as it appears in a prompt. */
fun estimateMessageTokens(content: String, name: String = ""): Int =
    estimateTokens(content) + estimateTokens(name) + 12

fun estimateMessageTokens(message: Message): Int =
    estimateMessageTokens(message.content, message.name)

/** Approximate token cost of alternating wire messages. */
fun estimateWireMessagesTokens(messages: List<WireMessage>): Int =
    messages.sumOf { estimateTokens(it.role) + estimateTokens(it.content) + 8 }

/** Estimated total input size for a system prompt plus wire messages. */
fun estimatePromptTokens(system: String, messages: List<WireMessage>): Int =
    estimateTokens(system) + REQUEST_OVERHEAD_TOKENS + estimateWireMessagesTokens(messages)

/**
 * Input budget for one request: at most 70% of the model context window, and
 * always leaving room for the requested output plus a small safety margin.
 */
fun inputTokenBudget(contextWindow: Int, outputTokens: Int): Int {
    val window = max(0, contextWindow)
    val output = max(0, outputTokens)
    val seventyPercent = floor(window * CONTEXT_BUDGET_RATIO).toInt()
    val headroom = window - output - CONTEXT_SAFETY_TOKENS
    return max(0, min(seventyPercent, headroom))
}

fun promptTokenBudget(settings: AdvancedSettings): Int =
    inputTokenBudget(settings.contextWindow, settings.maxTokens)

fun summaryTokenLimit(settings: AdvancedSettings): Int =
    min(1000, max(256, settings.maxTokens))
