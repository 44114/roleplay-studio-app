package com.roleplaystudio.app.domain

import com.roleplaystudio.app.AdvancedSettings
import com.roleplaystudio.app.Character
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.FORMAT_OPENAI
import com.roleplaystudio.app.Job
import com.roleplaystudio.app.JobApi
import com.roleplaystudio.app.Message
import com.roleplaystudio.app.SettingFile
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
            "https://api.openai.com/v1/chat/completions",
            Validation.resolveEndpoint(FORMAT_OPENAI, "https://api.openai.com/v1"),
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            Validation.resolveEndpoint(FORMAT_OPENAI, "https://api.openai.com/v1/chat/completions"),
        )
        assertNull(Validation.resolveEndpoint(FORMAT_OPENAI, "https://api.openai.com/v1/completions"))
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
        assertFalse(Validation.isLocalEndpoint("https://api.openai.com/v1"))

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
                "https://api.openai.com/v1",
                "gpt-4o-mini",
                "",
            )
        } catch (_: ValidationException) {
            remoteRejected = true
        }
        assertTrue(remoteRejected)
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
