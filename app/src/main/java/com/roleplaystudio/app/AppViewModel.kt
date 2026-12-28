package com.roleplaystudio.app

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roleplaystudio.app.data.AppStore
import com.roleplaystudio.app.data.FileImporter
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.data.PinHasher
import com.roleplaystudio.app.domain.Prompting
import com.roleplaystudio.app.domain.MAX_COMPRESSION_PASSES
import com.roleplaystudio.app.domain.PROMPT_TOO_LARGE_MESSAGE
import com.roleplaystudio.app.domain.REQUEST_OVERHEAD_TOKENS
import com.roleplaystudio.app.domain.Validation
import com.roleplaystudio.app.domain.ValidationException
import com.roleplaystudio.app.domain.WireMessage
import com.roleplaystudio.app.domain.estimatePromptTokens
import com.roleplaystudio.app.domain.estimateTokens
import com.roleplaystudio.app.domain.inputTokenBudget
import com.roleplaystudio.app.domain.promptTokenBudget
import com.roleplaystudio.app.domain.summaryTokenLimit
import com.roleplaystudio.app.network.ModelClient
import com.roleplaystudio.app.network.ModelResult
import com.roleplaystudio.app.network.ProviderException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SetupCharacterDraft(
    val name: String = "",
    val files: List<SettingFile> = emptyList(),
)

data class SetupDraft(
    val step: Int = 1,
    val pin: String = "",
    val pin2: String = "",
    val format: String = FORMAT_OPENAI,
    val endpoint: String = "",
    val model: String = "gpt-4o-mini",
    val apiKey: String = "",
    val characterA: SetupCharacterDraft = SetupCharacterDraft(),
    val characterB: SetupCharacterDraft = SetupCharacterDraft(),
)

data class NewJobDraft(
    val rounds: String = DEFAULT_ROUNDS.toString(),
    val scenario: String = "",
    val advancedExpanded: Boolean = false,
    val temperature: String = "0.9",
    val maxTokens: String = "4096",
    val contextWindow: String = com.roleplaystudio.app.domain.CONTEXT_WINDOW_DEFAULT.toString(),
    val contextWindowCustom: Boolean = false,
    val memory: Boolean = true,
)

private enum class StopMode {
    NONE,
    PAUSE,
    STOP,
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AppStore(application)
    private val importer = FileImporter(application)
    private val client = ModelClient()

    private val _initializing = MutableStateFlow(true)
    val initializing: StateFlow<Boolean> = _initializing.asStateFlow()

    private val _config = MutableStateFlow<AppConfig?>(null)
    val config: StateFlow<AppConfig?> = _config.asStateFlow()

    private val _authenticated = MutableStateFlow(false)
    val authenticated: StateFlow<Boolean> = _authenticated.asStateFlow()

    private val _jobs = MutableStateFlow<List<Job>>(emptyList())
    val jobs: StateFlow<List<Job>> = _jobs.asStateFlow()

    private val _currentJobId = MutableStateFlow<String?>(null)
    val currentJobId: StateFlow<String?> = _currentJobId.asStateFlow()

    private val _activeJobId = MutableStateFlow<String?>(null)
    val activeJobId: StateFlow<String?> = _activeJobId.asStateFlow()

    private val _activity = MutableStateFlow<String?>(null)
    val activity: StateFlow<String?> = _activity.asStateFlow()

    private val _setupDraft = MutableStateFlow(SetupDraft())
    val setupDraft: StateFlow<SetupDraft> = _setupDraft.asStateFlow()

    private val _setupError = MutableStateFlow<String?>(null)
    val setupError: StateFlow<String?> = _setupError.asStateFlow()

    private val _setupBusy = MutableStateFlow(false)
    val setupBusy: StateFlow<Boolean> = _setupBusy.asStateFlow()

    private val _loginBusy = MutableStateFlow(false)
    val loginBusy: StateFlow<Boolean> = _loginBusy.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    private val _startError = MutableStateFlow<String?>(null)
    val startError: StateFlow<String?> = _startError.asStateFlow()

    private val _launching = MutableStateFlow(false)
    val launching: StateFlow<Boolean> = _launching.asStateFlow()

    private val _newJobDraft = MutableStateFlow(NewJobDraft())
    val newJobDraft: StateFlow<NewJobDraft> = _newJobDraft.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private var activeRun: kotlinx.coroutines.Job? = null
    private var stopMode = StopMode.NONE

    init {
        viewModelScope.launch { loadInitial() }
    }

    private suspend fun loadInitial() {
        try {
            val savedConfig = withContext(Dispatchers.IO) { store.loadConfig() }
            val loadedJobs = withContext(Dispatchers.IO) { store.loadJobs() }

            val now = I18n.nowIso()
            val interrupted = mutableListOf<Job>()
            val normalized = loadedJobs.map { job ->
                if (job.status == JobStatus.RUNNING) {
                    job.copy(
                        status = JobStatus.PAUSED,
                        pauseReason = I18n.t("应用关闭导致生成中断，对话记录已安全保存。点击「继续生成」可从断点接着写。"),
                        finishedAt = now,
                        updatedAt = now,
                    ).also { interrupted += it }
                } else {
                    job
                }
            }
            if (interrupted.isNotEmpty()) {
                withContext(Dispatchers.IO) { interrupted.forEach { store.saveJob(it) } }
            }

            _config.value = savedConfig
            _jobs.value = normalized.sortedByDescending { it.updatedAt }
            // A cold start always asks for the six-digit PIN.
            _authenticated.value = false
            _currentJobId.value = null
            if (savedConfig == null) {
                _setupDraft.value = SetupDraft()
            }
        } catch (error: Throwable) {
            _setupError.value = error.message ?: I18n.t("未知错误")
        } finally {
            _initializing.value = false
        }
    }

    /* ---------------------------------------------------------------- setup */

    fun updateSetupDraft(transform: (SetupDraft) -> SetupDraft) {
        _setupDraft.update(transform)
        _setupError.value = null
    }

    fun setSetupFormat(format: String) {
        val previous = _setupDraft.value.format
        updateSetupDraft { draft ->
            val currentModel = draft.model
            val nextDefault = defaultModelFor(format)
            val previousDefault = defaultModelFor(previous)
            val model = if (
                currentModel.isBlank() || currentModel == previousDefault || currentModel == nextDefault
            ) {
                nextDefault
            } else {
                currentModel
            }
            val endpoint = Validation.convertEndpointFormat(draft.endpoint, previous, format)
            draft.copy(format = format, model = model, endpoint = endpoint)
        }
    }

    fun nextSetupStep() {
        val draft = _setupDraft.value
        try {
            validateSetupStep(draft, draft.step)
        } catch (error: ValidationException) {
            _setupError.value = error.message
            return
        }
        _setupError.value = null
        if (draft.step < 4) {
            _setupDraft.update { it.copy(step = it.step + 1) }
        }
    }

    fun previousSetupStep() {
        _setupError.value = null
        _setupDraft.update { draft ->
            draft.copy(step = (draft.step - 1).coerceAtLeast(1))
        }
    }

    fun addSetupFiles(characterId: String, files: List<SettingFile>) {
        if (files.isEmpty()) return
        val draft = _setupDraft.value
        val current = if (characterId == "A") draft.characterA.files else draft.characterB.files
        try {
            val merged = Validation.validateSettingFiles(current + files, characterId)
            _setupDraft.update {
                if (characterId == "A") {
                    it.copy(characterA = it.characterA.copy(files = merged))
                } else {
                    it.copy(characterB = it.characterB.copy(files = merged))
                }
            }
            _setupError.value = null
        } catch (error: ValidationException) {
            _setupError.value = error.message
        }
    }

    fun removeSetupFile(characterId: String, index: Int) {
        _setupError.value = null
        _setupDraft.update { draft ->
            if (characterId == "A") {
                val files = draft.characterA.files.toMutableList()
                if (index in files.indices) {
                    files.removeAt(index)
                    draft.copy(characterA = draft.characterA.copy(files = files))
                } else {
                    draft
                }
            } else {
                val files = draft.characterB.files.toMutableList()
                if (index in files.indices) {
                    files.removeAt(index)
                    draft.copy(characterB = draft.characterB.copy(files = files))
                } else {
                    draft
                }
            }
        }
    }

    fun setSetupError(message: String?) {
        _setupError.value = message
    }

    fun submitSetup() {
        if (_setupBusy.value) return
        val draft = _setupDraft.value
        val prepared = try {
            validateFullSetup(draft)
        } catch (error: ValidationException) {
            _setupError.value = error.message
            return
        }
        _setupError.value = null
        _setupBusy.value = true
        viewModelScope.launch {
            try {
                val pin = withContext(Dispatchers.Default) { PinHasher.create(prepared.pin) }
                val config = AppConfig(
                    format = prepared.api.format,
                    endpoint = prepared.api.endpoint,
                    model = prepared.api.model,
                    apiKey = prepared.api.apiKey,
                    characters = prepared.characters,
                    pin = pin,
                )
                withContext(Dispatchers.IO) { store.saveConfig(config) }
                _config.value = config
                _authenticated.value = true
                _setupDraft.value = SetupDraft()
                selectInitialJobLocked()
                _toasts.tryEmit(I18n.t("初始化完成。"))
            } catch (error: Throwable) {
                _setupError.value = error.message ?: I18n.t("未知错误")
            } finally {
                _setupBusy.value = false
            }
        }
    }

    private data class PreparedSetup(
        val pin: String,
        val api: ApiConfig,
        val characters: List<Character>,
    )

    private fun validateSetupStep(draft: SetupDraft, step: Int) {
        when (step) {
            1 -> {
                Validation.validatePin(draft.pin)
                if (draft.pin != draft.pin2) {
                    throw ValidationException(I18n.t("两次输入的 PIN 不一致。"))
                }
                Validation.validateApiConfig(
                    draft.format,
                    draft.endpoint,
                    draft.model,
                    draft.apiKey,
                )
            }
            2 -> {
                Validation.validateCharacterName(draft.characterA.name)
                Validation.validateSettingFiles(draft.characterA.files, "A")
            }
            3 -> {
                Validation.validateCharacters(
                    draft.characterA.name,
                    draft.characterA.files,
                    draft.characterB.name,
                    draft.characterB.files,
                )
            }
            else -> Unit
        }
    }

    private fun validateFullSetup(draft: SetupDraft): PreparedSetup {
        val pin = Validation.validatePin(draft.pin)
        if (draft.pin != draft.pin2) {
            throw ValidationException(I18n.t("两次输入的 PIN 不一致。"))
        }
        val api = Validation.validateApiConfig(
            draft.format,
            draft.endpoint,
            draft.model,
            draft.apiKey,
        )
        val characters = Validation.validateCharacters(
            draft.characterA.name,
            draft.characterA.files,
            draft.characterB.name,
            draft.characterB.files,
        )
        return PreparedSetup(pin, api, characters)
    }

    /* ---------------------------------------------------------------- login */

    fun login(pinInput: String) {
        if (_loginBusy.value) return
        _loginError.value = null
        val cfg = _config.value
        if (cfg == null) {
            _loginError.value = I18n.t("应用尚未初始化，请先完成初始设置。")
            return
        }
        _loginBusy.value = true
        viewModelScope.launch {
            try {
                val pin = Validation.validatePin(pinInput)
                val matched = withContext(Dispatchers.Default) {
                    PinHasher.verify(pin, cfg.pin)
                }
                if (!matched) {
                    _loginError.value = I18n.t("PIN 不正确。")
                    return@launch
                }
                _authenticated.value = true
                _loginError.value = null
                selectInitialJobLocked()
            } catch (error: ValidationException) {
                _loginError.value = error.message
            } catch (error: Throwable) {
                _loginError.value = error.message ?: I18n.t("未知错误")
            } finally {
                _loginBusy.value = false
            }
        }
    }

    fun clearLoginError() {
        _loginError.value = null
    }

    fun logout() {
        if (_activeJobId.value != null) {
            pauseGeneration()
        }
        _authenticated.value = false
        _currentJobId.value = null
    }

    /* --------------------------------------------------------------- studio */

    fun updateNewJobDraft(transform: (NewJobDraft) -> NewJobDraft) {
        _newJobDraft.update(transform)
        _startError.value = null
    }

    fun clearStartError() {
        _startError.value = null
    }

    fun selectJob(id: String?) {
        if (id == null) {
            _currentJobId.value = null
            return
        }
        if (_jobs.value.any { it.id == id }) {
            _currentJobId.value = id
            _startError.value = null
        }
    }

    private fun selectInitialJobLocked() {
        if (_jobs.value.none { it.id == _currentJobId.value }) {
            _currentJobId.value = _jobs.value.firstOrNull { it.status == JobStatus.RUNNING }?.id
                ?: _jobs.value.firstOrNull()?.id
        }
    }

    fun startJob(): Boolean {
        _startError.value = null
        val activeId = _activeJobId.value
        if (activeId != null) {
            val names = _jobs.value.firstOrNull { it.id == activeId }?.names ?: I18n.t("两个角色")
            _startError.value = I18n.t(
                "「{names}」正在对话中，请等待本场结束或先停止它。",
                "names" to names,
            )
            return false
        }
        if (_launching.value) return false
        val cfg = _config.value
        if (cfg == null) {
            _startError.value = I18n.t("应用尚未初始化，请先完成初始设置。")
            return false
        }
        val draft = _newJobDraft.value
        val rounds: Int
        val scenario: String
        val advanced: AdvancedSettings
        try {
            rounds = Validation.parseRounds(draft.rounds)
            scenario = Validation.validateScenario(draft.scenario)
            advanced = Validation.parseAdvanced(
                draft.temperature,
                draft.maxTokens,
                draft.contextWindow,
                draft.memory,
            )
        } catch (error: ValidationException) {
            _startError.value = error.message
            return false
        }
        val now = I18n.nowIso()
        val job = Job(
            id = newJobId(),
            createdAt = now,
            updatedAt = now,
            finishedAt = null,
            status = JobStatus.RUNNING,
            pauseReason = null,
            rounds = rounds,
            scenario = scenario,
            settings = advanced,
            messages = emptyList(),
            characters = cfg.characters,
            api = JobApi(cfg.format, cfg.endpoint, cfg.model),
        )
        _launching.value = true
        activeRun = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { store.saveJob(job) }
                _launching.value = false
                if (!_authenticated.value) {
                    val paused = job.copy(
                        status = JobStatus.PAUSED,
                        finishedAt = I18n.nowIso(),
                        updatedAt = I18n.nowIso(),
                    )
                    withContext(Dispatchers.IO) { store.saveJob(paused) }
                    publishJob(paused)
                    return@launch
                }
                _newJobDraft.update { it.copy(scenario = "") }
                publishJob(job)
                _currentJobId.value = job.id
                _activeJobId.value = job.id
                stopMode = StopMode.NONE
                executeGeneration(job)
            } catch (cancelled: CancellationException) {
                _launching.value = false
                throw cancelled
            } catch (error: Throwable) {
                _launching.value = false
                val message = I18n.t(
                    "无法保存新的对话：{message}",
                    "message" to (error.message ?: I18n.t("未知错误")),
                )
                _startError.value = message
                _toasts.tryEmit(message)
            }
        }
        return true
    }

    fun resumeJob(id: String): Boolean {
        _startError.value = null
        val activeId = _activeJobId.value
        if (activeId != null) {
            val names = _jobs.value.firstOrNull { it.id == activeId }?.names ?: I18n.t("两个角色")
            _startError.value = I18n.t(
                "「{names}」正在对话中，请等待本场结束或先停止它。",
                "names" to names,
            )
            return false
        }
        if (_launching.value) return false
        val job = _jobs.value.firstOrNull { it.id == id } ?: return false
        if (job.status == JobStatus.RUNNING) {
            _startError.value = I18n.t("这场对话已经在进行中。")
            return false
        }
        if (job.status == JobStatus.COMPLETED) {
            _startError.value = I18n.t("这场对话已经完成，不需要继续生成。")
            return false
        }
        val cfg = _config.value
        if (cfg == null) {
            _startError.value = I18n.t("应用尚未初始化，请先完成初始设置。")
            return false
        }
        if (job.messages.size >= job.totalMessages) {
            val completed = job.copy(
                status = JobStatus.COMPLETED,
                pauseReason = null,
                finishedAt = I18n.nowIso(),
                updatedAt = I18n.nowIso(),
            )
            _launching.value = true
            viewModelScope.launch {
                try {
                    withContext(Dispatchers.IO) { store.saveJob(completed) }
                    publishJob(completed)
                } finally {
                    _launching.value = false
                }
            }
            return true
        }

        val updated = job.copy(
            status = JobStatus.RUNNING,
            pauseReason = null,
            finishedAt = null,
            updatedAt = I18n.nowIso(),
            api = JobApi(cfg.format, cfg.endpoint, cfg.model),
        )
        _launching.value = true
        _currentJobId.value = id
        activeRun = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { store.saveJob(updated) }
                _launching.value = false
                if (!_authenticated.value) {
                    val paused = updated.copy(
                        status = JobStatus.PAUSED,
                        finishedAt = I18n.nowIso(),
                        updatedAt = I18n.nowIso(),
                    )
                    withContext(Dispatchers.IO) { store.saveJob(paused) }
                    publishJob(paused)
                    return@launch
                }
                publishJob(updated)
                _activeJobId.value = updated.id
                stopMode = StopMode.NONE
                executeGeneration(updated)
            } catch (cancelled: CancellationException) {
                _launching.value = false
                throw cancelled
            } catch (error: Throwable) {
                _launching.value = false
                val message = I18n.t(
                    "无法继续这场对话：{message}",
                    "message" to (error.message ?: I18n.t("未知错误")),
                )
                _startError.value = message
                _toasts.tryEmit(message)
            }
        }
        return true
    }

    fun pauseGeneration() {
        if (_activeJobId.value == null) return
        stopMode = StopMode.PAUSE
        activeRun?.cancel()
    }

    fun stopGeneration() {
        if (_activeJobId.value == null) return
        stopMode = StopMode.STOP
        activeRun?.cancel()
    }

    private suspend fun executeGeneration(initialJob: Job) {
        var job = initialJob
        try {
            while (job.messages.size < job.totalMessages) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val speakerId = if (job.messages.size % 2 == 0) "A" else "B"
                val speaker = job.characters.firstOrNull { it.id == speakerId }
                    ?: throw ValidationException(I18n.t("角色设定缺失，无法继续生成。"))
                val other = job.characters.firstOrNull { it.id != speakerId }
                    ?: throw ValidationException(I18n.t("角色设定缺失，无法继续生成。"))
                val round = job.messages.size / 2 + 1
                val cfg = _config.value
                    ?: throw ValidationException(I18n.t("应用尚未初始化，请先完成初始设置。"))
                val api = cfg.api()
                val budget = promptTokenBudget(job.settings)
                if (budget <= 0) {
                    throw ValidationException(I18n.t(PROMPT_TOO_LARGE_MESSAGE))
                }
                _activity.value = I18n.t("{name} 正在思考…", "name" to speaker.name)

                if (job.settings.memory) {
                    job = autoCompressIfNeeded(job, speaker, other, api, budget)
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    _activity.value = I18n.t("{name} 正在思考…", "name" to speaker.name)
                }

                val system = Prompting.buildCharacterSystemPrompt(job, speaker, other)
                val historyBudget = budget - estimateTokens(system) - REQUEST_OVERHEAD_TOKENS
                if (historyBudget <= 0) {
                    throw ValidationException(I18n.t(PROMPT_TOO_LARGE_MESSAGE))
                }
                val messages = Prompting.buildDialogueMessages(
                    job = job,
                    speaker = speaker,
                    other = other,
                    start = if (job.settings.memory) job.memory.through else 0,
                    tokenBudget = historyBudget,
                )
                if (estimatePromptTokens(system, messages) > budget) {
                    throw ValidationException(I18n.t(PROMPT_TOO_LARGE_MESSAGE))
                }
                val result = client.callModel(
                    api = api,
                    system = system,
                    messages = messages,
                    temperature = job.settings.temperature,
                    maxTokens = job.settings.maxTokens,
                )
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val content = Prompting.cleanModelReply(result.text, speaker.name)
                if (content.isEmpty()) {
                    throw ProviderException(I18n.t("模型返回了空内容，请检查模型与接口配置。"))
                }
                val now = I18n.nowIso()
                val next = job.copy(
                    messages = job.messages + Message(
                        seq = job.messages.size + 1,
                        round = round,
                        speaker = speakerId,
                        name = speaker.name,
                        content = content,
                        createdAt = now,
                    ),
                    usage = job.usage.copy(
                        calls = job.usage.calls + 1,
                        inputTokens = job.usage.inputTokens + result.inputTokens,
                        outputTokens = job.usage.outputTokens + result.outputTokens,
                    ),
                    updatedAt = now,
                )
                persistAndPublish(next)
                job = next
                _activity.value = null

                if (job.messages.size >= job.totalMessages) {
                    finalizeJob(job, JobStatus.COMPLETED, null)
                    return
                }
            }
            finalizeJob(job, JobStatus.COMPLETED, null)
        } catch (cancelled: CancellationException) {
            val status = if (stopMode == StopMode.STOP) JobStatus.CANCELLED else JobStatus.PAUSED
            finalizeJob(job, status, null)
            throw cancelled
        } catch (error: Throwable) {
            val message = (error.message ?: I18n.t("未知错误")).take(3000)
            finalizeJob(job, JobStatus.PAUSED, message)
        } finally {
            if (_activeJobId.value == job.id) {
                _activeJobId.value = null
                _activity.value = null
                activeRun = null
                stopMode = StopMode.NONE
            }
        }
    }

    private suspend fun autoCompressIfNeeded(
        initial: Job,
        speaker: Character,
        other: Character,
        api: ApiConfig,
        budget: Int,
    ): Job {
        var job = initial
        var announced = false
        try {
            for (pass in 0 until MAX_COMPRESSION_PASSES) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (!job.settings.memory) return job
                val system = Prompting.buildCharacterSystemPrompt(job, speaker, other)
                val fullMessages = Prompting.buildDialogueMessages(
                    job = job,
                    speaker = speaker,
                    other = other,
                    start = job.memory.through,
                )
                if (estimatePromptTokens(system, fullMessages) <= budget) break

                val availableHistory = budget - estimateTokens(system) - REQUEST_OVERHEAD_TOKENS
                if (availableHistory <= 0) break
                val cut = Prompting.findCompressionCut(job, availableHistory)
                if (cut <= job.memory.through) break
                val summaryBudget =
                    inputTokenBudget(job.settings.contextWindow, summaryTokenLimit(job.settings))
                val end = Prompting.chooseSummaryEnd(job, cut, summaryBudget)
                if (end <= job.memory.through) break

                if (!announced) {
                    announced = true
                    _activity.value = I18n.t("正在整理长期记忆…")
                }
                val summaryResult = try {
                    client.callModel(
                        api = api,
                        system = Prompting.summarySystemPrompt(),
                        messages = listOf(
                            WireMessage("user", Prompting.summaryUserPrompt(job, end)),
                        ),
                        temperature = 0.2,
                        maxTokens = summaryTokenLimit(job.settings),
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Log.w("RoleplayStudio", "自动压缩失败，将按预算裁剪当前上下文", error)
                    break
                }
                val cleaned = Prompting.cleanMemorySummary(summaryResult.text)
                if (cleaned.isEmpty()) break
                job = job.copy(
                    memory = job.memory.copy(summary = cleaned, through = end),
                    usage = job.usage.copy(
                        calls = job.usage.calls + 1,
                        inputTokens = job.usage.inputTokens + summaryResult.inputTokens,
                        outputTokens = job.usage.outputTokens + summaryResult.outputTokens,
                    ),
                    updatedAt = I18n.nowIso(),
                )
                persistAndPublish(job)
            }
        } finally {
            if (announced) _activity.value = null
        }
        return job
    }

    private suspend fun persistAndPublish(job: Job) {
        withContext(Dispatchers.IO) { store.saveJob(job) }
        publishJob(job)
    }

    private fun publishJob(job: Job) {
        _jobs.value = (_jobs.value.filterNot { it.id == job.id } + job)
            .sortedByDescending { it.updatedAt }
    }

    private suspend fun finalizeJob(job: Job, status: JobStatus, reason: String?) {
        val now = I18n.nowIso()
        val final = job.copy(
            status = status,
            pauseReason = reason,
            finishedAt = now,
            updatedAt = now,
        )
        withContext(NonCancellable) {
            try {
                withContext(Dispatchers.IO) { store.saveJob(final) }
            } catch (_: Throwable) {
                // Keep the in-memory transcript visible even if the final save fails.
            }
            _jobs.value = (_jobs.value.filterNot { it.id == final.id } + final)
                .sortedByDescending { it.updatedAt }
            _activity.value = null
        }
    }

    fun deleteJob(id: String) {
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        if (job.status == JobStatus.RUNNING || _activeJobId.value == id) {
            _toasts.tryEmit(I18n.t("请先停止这场正在进行的对话，再删除它。"))
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { store.deleteJob(id) }
                _jobs.value = _jobs.value.filterNot { it.id == id }
                if (_currentJobId.value == id) {
                    val next = _jobs.value.firstOrNull()
                    _currentJobId.value = next?.id
                }
                _toasts.tryEmit(I18n.t("对话已删除。"))
            } catch (error: Throwable) {
                _toasts.tryEmit(
                    I18n.t("删除失败：{message}", "message" to (error.message ?: I18n.t("未知错误"))),
                )
            }
        }
    }

    /* ------------------------------------------------------------- settings */

    suspend fun saveApiSettings(
        format: String,
        endpoint: String,
        model: String,
        apiKeyInput: String,
    ): String? {
        val current = _config.value ?: return I18n.t("应用尚未初始化，请先完成初始设置。")
        return try {
            val api = Validation.validateApiConfig(
                format = format,
                endpointRaw = endpoint,
                modelRaw = model,
                apiKeyRaw = apiKeyInput,
                existingKey = current.apiKey,
            )
            val updated = current.copy(
                format = api.format,
                endpoint = api.endpoint,
                model = api.model,
                apiKey = api.apiKey,
            )
            withContext(Dispatchers.IO) { store.saveConfig(updated) }
            _config.value = updated
            null
        } catch (error: Throwable) {
            error.message ?: I18n.t("未知错误")
        }
    }

    suspend fun fetchModels(
        format: String,
        endpointInput: String,
        apiKeyInput: String,
    ): List<String> {
        Validation.validateFormat(format)
        val endpoint = Validation.validateEndpoint(format, endpointInput)
        val key = if (apiKeyInput.isNotBlank()) {
            Validation.validateApiKey(apiKeyInput)
        } else {
            _config.value?.apiKey.orEmpty()
        }
        if (key.isBlank() && !Validation.isLocalEndpoint(endpoint)) {
            throw ValidationException(I18n.t("请填写 API Key。"))
        }
        return client.fetchModels(ApiConfig(format, endpoint, "", key))
    }

    suspend fun saveCharacterSettings(
        nameA: String,
        replacementA: List<SettingFile>?,
        nameB: String,
        replacementB: List<SettingFile>?,
    ): String? {
        val current = _config.value ?: return I18n.t("应用尚未初始化，请先完成初始设置。")
        return try {
            val filesA = current.characters.firstOrNull { it.id == "A" }?.files.orEmpty()
            val filesB = current.characters.firstOrNull { it.id == "B" }?.files.orEmpty()
            val characters = Validation.validateCharacterUpdate(
                nameA = nameA,
                replacementA = replacementA,
                currentFilesA = filesA,
                nameB = nameB,
                replacementB = replacementB,
                currentFilesB = filesB,
            )
            val updated = current.copy(characters = characters)
            withContext(Dispatchers.IO) { store.saveConfig(updated) }
            _config.value = updated
            null
        } catch (error: Throwable) {
            error.message ?: I18n.t("未知错误")
        }
    }

    suspend fun updatePin(
        currentPin: String,
        newPin: String,
        confirmPin: String,
    ): String? {
        val current = _config.value ?: return I18n.t("应用尚未初始化，请先完成初始设置。")
        return try {
            val verified = withContext(Dispatchers.Default) {
                PinHasher.verify(currentPin, current.pin)
            }
            if (!verified) throw ValidationException(I18n.t("当前 PIN 不正确。"))
            val nextPin = Validation.validatePin(newPin)
            if (nextPin != confirmPin.trim()) {
                throw ValidationException(I18n.t("两次输入的 PIN 不一致。"))
            }
            val record = withContext(Dispatchers.Default) { PinHasher.create(nextPin) }
            val updated = current.copy(pin = record)
            withContext(Dispatchers.IO) { store.saveConfig(updated) }
            _config.value = updated
            null
        } catch (error: Throwable) {
            error.message ?: I18n.t("未知错误")
        }
    }

    fun emitToast(message: String) {
        _toasts.tryEmit(message)
    }

    suspend fun readPickedFiles(uris: List<Uri>): List<SettingFile> = importer.read(uris)

    companion object {
        const val DEFAULT_MODEL_OPENAI = "gpt-4o-mini"
        const val DEFAULT_MODEL_ANTHROPIC = "claude-sonnet-4-5"

        fun defaultModelFor(format: String): String =
            if (format == FORMAT_ANTHROPIC) DEFAULT_MODEL_ANTHROPIC else DEFAULT_MODEL_OPENAI
    }
}
