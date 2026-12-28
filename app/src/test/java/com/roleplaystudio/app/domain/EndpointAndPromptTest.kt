package com.roleplaystudio.app.domain

import com.roleplaystudio.app.AdvancedSettings
import com.roleplaystudio.app.Character
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.FORMAT_OPENAI
import com.roleplaystudio.app.Job
import com.roleplaystudio.app.JobApi
import com.roleplaystudio.app.Message
import com.roleplaystudio.app.MemoryState
import com.roleplaystudio.app.SavedConfig
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.SetupDraft
import com.roleplaystudio.app.network.ModelClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointAndPromptTest {
    @Test
    fun openAiBaseEndpointGetsChatCompletionsPath() {
        assertEquals(
            "https://gateway.example.com/v1/chat/completions",
            Validation.resolveEndpoint(FORMAT_OPENAI, "https://gateway.example.com/v1"),
        )
        assertEquals(
            "https://gateway.example.com/v1/chat/completions",
            Validation.resolveEndpoint(FORMAT_OPENAI, "https://gateway.example.com/v1/chat/completions"),
        )
        assertNull(Validation.resolveEndpoint(FORMAT_OPENAI, "https://gateway.example.com/v1/completions"))
    }

    @Test
    fun anthropicEndpointAndModelListAreNormalized() {
        assertEquals(
            "http://127.0.0.1:11434/v1/messages",
            Validation.resolveEndpoint(FORMAT_ANTHROPIC, "http://127.0.0.1:11434/v1"),
        )
        assertEquals(
            "http://127.0.0.1:11434/v1/models",
            Validation.resolveModelsEndpoint(
                FORMAT_OPENAI,
                "http://127.0.0.1:11434/v1",
            ),
        )
    }

    @Test
    fun protocolSwitchKeepsSameBaseWithoutDuplicatingPaths() {
        assertEquals(
            "http://127.0.0.1:11434/v1/messages",
            Validation.convertEndpointFormat(
                "http://127.0.0.1:11434/v1/chat/completions",
                FORMAT_OPENAI,
                FORMAT_ANTHROPIC,
            ),
        )
        assertEquals(
            "http://127.0.0.1:11434/v1/chat/completions",
            Validation.convertEndpointFormat(
                "http://127.0.0.1:11434/v1/messages",
                FORMAT_ANTHROPIC,
                FORMAT_OPENAI,
            ),
        )
    }

    @Test
    fun localEndpointsAllowBlankApiKeysButPublicEndpointsDoNot() {
        assertTrue(Validation.isLocalEndpoint("http://127.0.0.1:11434/v1"))
        assertTrue(Validation.isLocalEndpoint("http://192.168.1.8:8080/v1"))
        assertTrue(Validation.isLocalEndpoint("http://ollama.local:11434/v1"))
        assertFalse(Validation.isLocalEndpoint("https://gateway.example.com/v1"))

        val local = Validation.validateApiConfig(
            FORMAT_OPENAI,
            "http://127.0.0.1:11434/v1",
            "qwen3:4b",
            "",
        )
        assertEquals("", local.apiKey)

        var remoteRejected = false
        try {
            Validation.validateApiConfig(
                FORMAT_OPENAI,
                "https://gateway.example.com/v1",
                "test-model",
                "",
            )
        } catch (_: ValidationException) {
            remoteRejected = true
        }
        assertTrue(remoteRejected)
    }

    @Test
    fun setupAndLegacyConfigDoNotPrefillAProviderModel() {
        assertTrue(SetupDraft().model.isEmpty())
        assertTrue(SetupDraft().endpoint.isEmpty())
        assertTrue(SavedConfig().model.isEmpty())
    }

    @Test
    fun pinValidationAcceptsOnlySixDigits() {
        assertEquals("135724", Validation.validatePin("135724"))
        var rejected = false
        try {
            Validation.validatePin("12345")
        } catch (_: ValidationException) {
            rejected = true
        }
        assertTrue(rejected)
    }

    @Test
    fun modelReplyCleaningRemovesSpeakerLabelsAndCodeFences() {
        assertEquals(
            "The rain taps the glass.",
            Prompting.cleanModelReply("```\nThe rain taps the glass.\n```", "Aria"),
        )
        assertEquals(
            "one line",
            Prompting.cleanModelReply("【Bram】\nBram: one line", "Bram"),
        )
    }

    @Test
    fun firstDialogueRequestStartsWithUserInstruction() {
        val job = sampleJob()
        val speaker = job.characters.first { it.id == "A" }
        val other = job.characters.first { it.id == "B" }
        val messages = Prompting.buildDialogueMessages(job, speaker, other)
        assertEquals(1, messages.size)
        assertEquals("user", messages.single().role)
        assertTrue(messages.single().content.contains("Aria"))
    }

    @Test
    fun systemPromptIncludesCharacterFilesAndMemory() {
        val job = sampleJob().copy(
            memory = com.roleplaystudio.app.MemoryState(
                summary = "They met in the rain.",
                through = 2,
            ),
        )
        val prompt = Prompting.buildCharacterSystemPrompt(
            job,
            job.characters.first { it.id == "A" },
            job.characters.first { it.id == "B" },
        )
        assertTrue(prompt.contains("Aria is an archivist."))
        assertTrue(prompt.contains("They met in the rain."))
        assertTrue(prompt.contains("Bram"))
    }

    @Test
    fun httpClientNeverFollowsRedirectsOrRetriesImplicitly() {
        val client = ModelClient.defaultClient()
        assertFalse(client.followRedirects)
        assertFalse(client.followSslRedirects)
        assertFalse(client.retryOnConnectionFailure)
    }

    @Test
    fun tokenBudgetUsesSeventyPercentAndSafetyHeadroom() {
        assertEquals(0.70, CONTEXT_BUDGET_RATIO, 0.0)
        assertEquals(32_768, AdvancedSettings().contextWindow)
        assertEquals(22_937, inputTokenBudget(32_768, 4_096))
        assertEquals(70_000, inputTokenBudget(100_000, 1_000))
        assertEquals(2_867, inputTokenBudget(4_096, 800))
        assertEquals(0, inputTokenBudget(4_096, 5_000))
        assertEquals(6, estimateTokens("雨夜旧书店"))
        assertEquals(2, estimateTokens("hello"))
    }

    @Test
    fun tokenContextWindowIsValidatedAgainstOutputReserve() {
        val parsed = Validation.parseAdvanced("0.9", "4096", "32768", true)
        assertEquals(32_768, parsed.contextWindow)
        assertTrue(parsed.memory)

        var rejected = false
        try {
            Validation.parseAdvanced("0.9", "4096", "1023", true)
        } catch (error: ValidationException) {
            rejected = true
            assertTrue(error.message.orEmpty().contains("1024"))
        }
        assertTrue(rejected)

        rejected = false
        try {
            Validation.parseAdvanced("0.9", "4096", "4096", true)
        } catch (error: ValidationException) {
            rejected = true
            assertTrue(error.message.orEmpty().contains("上下文窗口过小"))
        }
        assertTrue(rejected)
    }

    @Test
    fun tokenBudgetTrimsDialogueHistoryAndKeepsAlternation() {
        val messages = (0 until 20).map { i ->
            Message(
                seq = i + 1,
                round = i / 2 + 1,
                speaker = if (i % 2 == 0) "A" else "B",
                name = if (i % 2 == 0) "Aria" else "Bram",
                content = "第${i + 1}句：" + "雨".repeat(120),
                createdAt = "2026-01-01T00:00:00Z",
            )
        }
        val job = sampleJob().copy(
            messages = messages,
            memory = MemoryState(summary = "旧摘要", through = 0),
            settings = AdvancedSettings(maxTokens = 256, contextWindow = 4096, memory = true),
        )
        val speaker = job.characters.first { it.id == "A" }
        val other = job.characters.first { it.id == "B" }
        val built = Prompting.buildDialogueMessages(job, speaker, other, start = 0, tokenBudget = 600)
        assertTrue(built.isNotEmpty())
        assertTrue(estimateWireMessagesTokens(built) <= 600)
        assertEquals("user", built.first().role)
        assertEquals("user", built.last().role)
        built.forEachIndexed { index, message ->
            assertEquals(if (index % 2 == 0) "user" else "assistant", message.role)
        }
        assertTrue(built.any { it.content.contains("第20句") })
        assertFalse(built.any { it.content.contains("第1句") })
        assertTrue(built.last().content.contains("现在轮到你——「Aria」——发言"))

        val cut = Prompting.findCompressionCut(job, 600)
        assertTrue(cut in 1..19)
        val end = Prompting.chooseSummaryEnd(job, cut, 2000)
        assertTrue(end in 1..cut)
    }

    private fun sampleJob(): Job {
        val now = "2026-12-27T00:00:00Z"
        return Job(
            id = "job_test",
            createdAt = now,
            updatedAt = now,
            rounds = 1,
            scenario = "A quiet station at midnight.",
            settings = AdvancedSettings(maxTokens = 4096),
            messages = emptyList<Message>(),
            characters = listOf(
                Character(
                    id = "A",
                    name = "Aria",
                    files = listOf(SettingFile("Aria.txt", "Aria is an archivist.")),
                ),
                Character(
                    id = "B",
                    name = "Bram",
                    files = listOf(SettingFile("Bram.md", "Bram is a stationmaster.")),
                ),
            ),
            api = JobApi(FORMAT_OPENAI, "http://127.0.0.1:11434/v1/chat/completions", "qwen3:4b"),
        )
    }
}
