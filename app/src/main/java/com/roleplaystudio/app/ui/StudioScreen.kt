package com.roleplaystudio.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.roleplaystudio.app.AppConfig
import com.roleplaystudio.app.AppViewModel
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.Job
import com.roleplaystudio.app.JobStatus
import com.roleplaystudio.app.MAX_SCENARIO_CHARS
import com.roleplaystudio.app.Message
import com.roleplaystudio.app.NewJobDraft
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.domain.Exporter
import com.roleplaystudio.app.ui.theme.CardA
import com.roleplaystudio.app.ui.theme.CardB
import com.roleplaystudio.app.ui.theme.Faint
import com.roleplaystudio.app.ui.theme.Ink
import com.roleplaystudio.app.ui.theme.Ink2
import com.roleplaystudio.app.ui.theme.Ink3
import com.roleplaystudio.app.ui.theme.Jade
import com.roleplaystudio.app.ui.theme.JadeDeep
import com.roleplaystudio.app.ui.theme.JadeSoft
import com.roleplaystudio.app.ui.theme.Line
import com.roleplaystudio.app.ui.theme.LineStrong
import com.roleplaystudio.app.ui.theme.Muted
import com.roleplaystudio.app.ui.theme.Paper
import com.roleplaystudio.app.ui.theme.Vermilion
import com.roleplaystudio.app.ui.theme.VermilionDeep
import com.roleplaystudio.app.ui.theme.VermilionSoft
import com.roleplaystudio.app.ui.theme.Warning
import com.roleplaystudio.app.ui.theme.WarningSoft
import com.roleplaystudio.app.ui.theme.White
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val COMPACT_COMPOSE = "compose"
private const val COMPACT_STAGE = "stage"
private val CONTEXT_WINDOW_PRESETS =
    listOf(4096, 8192, 16384, 32768, 65536, 131072, 200000, 262144, 1048576)

private fun contextWindowLabel(value: String): String {
    val trimmed = value.trim()
    if (trimmed.isEmpty()) return "—"
    val number = trimmed.toIntOrNull() ?: return "$trimmed tokens"
    val label = when (number) {
        4096 -> "4K"
        8192 -> "8K"
        16384 -> "16K"
        32768 -> "32K"
        65536 -> "64K"
        131072 -> "128K"
        200000 -> "200K"
        262144 -> "256K"
        1048576 -> "1M"
        else -> trimmed
    }
    return "$label tokens"
}

private data class PendingExport(
    val content: String,
    val name: String,
)

@Composable
fun StudioScreen(viewModel: AppViewModel) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val currentId by viewModel.currentJobId.collectAsStateWithLifecycle()
    val activeId by viewModel.activeJobId.collectAsStateWithLifecycle()
    val activity by viewModel.activity.collectAsStateWithLifecycle()
    val newJobDraft by viewModel.newJobDraft.collectAsStateWithLifecycle()
    val launching by viewModel.launching.collectAsStateWithLifecycle()
    val startError by viewModel.startError.collectAsStateWithLifecycle()

    val cfg = config ?: return
    val current = jobs.firstOrNull { it.id == currentId }

    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var compactTab by rememberSaveable {
        mutableStateOf(if (current != null) COMPACT_STAGE else COMPACT_COMPOSE)
    }
    var pendingDelete by remember { mutableStateOf<Job?>(null) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(White),
    ) {
        val wide = maxWidth >= 760.dp

        BackHandler(enabled = !wide && compactTab == COMPACT_STAGE) {
            compactTab = COMPACT_COMPOSE
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            AppTopBar(
                showSettings = true,
                showSettingsLabel = wide,
                onSettings = { settingsOpen = true },
                onLogout = {
                    settingsOpen = false
                    viewModel.logout()
                },
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line),
            )

            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    ComposerPanel(
                        viewModel = viewModel,
                        config = cfg,
                        jobs = jobs,
                        currentId = currentId,
                        activeId = activeId,
                        draft = newJobDraft,
                        launching = launching,
                        startError = startError,
                        onOpenSettings = { settingsOpen = true },
                        onDeleteRequest = { pendingDelete = it },
                        onStarted = {},
                        modifier = Modifier.width(388.dp).fillMaxHeight(),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(Line),
                    )
                    StagePanel(
                        viewModel = viewModel,
                        job = current,
                        config = cfg,
                        activity = activity,
                        launching = launching,
                        compact = false,
                        onOpenComposer = {},
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (compactTab == COMPACT_COMPOSE) {
                        ComposerPanel(
                            viewModel = viewModel,
                            config = cfg,
                            jobs = jobs,
                            currentId = currentId,
                            activeId = activeId,
                            draft = newJobDraft,
                            launching = launching,
                            startError = startError,
                            onOpenSettings = { settingsOpen = true },
                            onDeleteRequest = { pendingDelete = it },
                            onStarted = { compactTab = COMPACT_STAGE },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        StagePanel(
                            viewModel = viewModel,
                            job = current,
                            config = cfg,
                            activity = activity,
                            launching = launching,
                            compact = true,
                            onOpenComposer = { compactTab = COMPACT_COMPOSE },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Line),
                )
                NavigationBar(
                    containerColor = White,
                    tonalElevation = 0.dp,
                ) {
                    NavigationBarItem(
                        selected = compactTab == COMPACT_COMPOSE,
                        onClick = { compactTab = COMPACT_COMPOSE },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                            )
                        },
                        label = {
                            Text(I18n.t("新对话"), fontSize = 11.sp)
                        },
                        colors = compactNavColors(),
                        modifier = Modifier.testTag("tab-compose"),
                    )
                    NavigationBarItem(
                        selected = compactTab == COMPACT_STAGE,
                        onClick = { compactTab = COMPACT_STAGE },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = null,
                            )
                        },
                        label = {
                            Text(I18n.t("角色对话"), fontSize = 11.sp)
                        },
                        colors = compactNavColors(),
                        modifier = Modifier.testTag("tab-dialogue"),
                    )
                }
            }
        }

        if (settingsOpen) {
            SettingsDialog(
                viewModel = viewModel,
                onDismiss = { settingsOpen = false },
            )
        }

        pendingDelete?.let { job ->
            DeleteConfirmationDialog(
                job = job,
                onDismiss = { pendingDelete = null },
                onConfirm = {
                    viewModel.deleteJob(job.id)
                    pendingDelete = null
                },
            )
        }
    }
}

@Composable
private fun compactNavColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = Vermilion,
    selectedTextColor = VermilionDeep,
    indicatorColor = VermilionSoft,
    unselectedIconColor = Muted,
    unselectedTextColor = Muted,
)

@Composable
private fun ComposerPanel(
    viewModel: AppViewModel,
    config: AppConfig,
    jobs: List<Job>,
    currentId: String?,
    activeId: String?,
    draft: NewJobDraft,
    launching: Boolean,
    startError: String?,
    onOpenSettings: () -> Unit,
    onDeleteRequest: (Job) -> Unit,
    onStarted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val active = jobs.firstOrNull { it.id == activeId }
    val startHint = when {
        launching -> I18n.t("正在创建新的对话…")
        active != null -> {
            if (currentId == activeId) {
                I18n.t(
                    "「{names}」正在对话中，结束或停止后可开启新场。",
                    "names" to active.names,
                )
            } else {
                I18n.t(
                    "另一场「{names}」正在对话中，结束后可开启新场。",
                    "names" to active.names,
                )
            }
        }
        config.characters.size >= 2 -> I18n.t(
            "将由「{first}」先开口，与「{second}」对戏。",
            "first" to config.characters[0].name,
            "second" to config.characters[1].name,
        )
        else -> ""
    }

    LazyColumn(
        modifier = modifier.fillMaxHeight().background(White),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
    ) {
        item(key = "composer") {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = I18n.t("开启一场新对话"),
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
                Spacer(Modifier.height(14.dp))

                FieldLabel(
                    text = I18n.t("对话轮数"),
                )
                Spacer(Modifier.height(6.dp))
                Box(Modifier.width(176.dp)) {
                    RpTextField(
                        value = draft.rounds,
                        onValueChange = { value ->
                            viewModel.updateNewJobDraft { it.copy(rounds = value) }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        suffix = I18n.t("轮"),
                        testTag = "new-rounds",
                    )
                }

                Spacer(Modifier.height(12.dp))
                FieldLabel(
                    text = I18n.t("场景与开场"),
                    trailing = {
                        Text(
                            text = "${draft.scenario.length} / $MAX_SCENARIO_CHARS",
                            color = Muted,
                            fontSize = 11.sp,
                        )
                    },
                )
                Spacer(Modifier.height(6.dp))
                RpTextField(
                    value = draft.scenario,
                    onValueChange = { value ->
                        if (value.length <= MAX_SCENARIO_CHARS) {
                            viewModel.updateNewJobDraft { it.copy(scenario = value) }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                    testTag = "new-scenario",
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            viewModel.updateNewJobDraft {
                                it.copy(advancedExpanded = !it.advancedExpanded)
                            }
                        }
                        .padding(vertical = 8.dp, horizontal = 2.dp)
                        .testTag("new-advanced-toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = I18n.t("高级设置"),
                        color = Ink2,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (draft.advancedExpanded) "−" else "+",
                        color = Muted,
                        fontSize = 19.sp,
                        lineHeight = 19.sp,
                    )
                }
                AnimatedVisibility(visible = draft.advancedExpanded) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                FieldLabel(I18n.t("创意度"))
                                Spacer(Modifier.height(5.dp))
                                RpTextField(
                                    value = draft.temperature,
                                    onValueChange = { value ->
                                        viewModel.updateNewJobDraft { it.copy(temperature = value) }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    testTag = "new-temperature",
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                FieldLabel(I18n.t("单条回复上限"))
                                Spacer(Modifier.height(5.dp))
                                RpTextField(
                                    value = draft.maxTokens,
                                    onValueChange = { value ->
                                        viewModel.updateNewJobDraft { it.copy(maxTokens = value) }
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    suffix = "tokens",
                                    testTag = "new-max-tokens",
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FieldLabel(I18n.t("上下文窗口"))
                        Spacer(Modifier.height(5.dp))
                        var contextMenuExpanded by rememberSaveable { mutableStateOf(false) }
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, LineStrong, RoundedCornerShape(12.dp))
                                    .background(White)
                                    .clickable { contextMenuExpanded = true }
                                    .padding(horizontal = 14.dp, vertical = 13.dp)
                                    .testTag("new-context-select"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = contextWindowLabel(draft.contextWindow),
                                    color = Ink,
                                    fontSize = 15.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Muted,
                                )
                            }
                            DropdownMenu(
                                expanded = contextMenuExpanded,
                                onDismissRequest = { contextMenuExpanded = false },
                            ) {
                                CONTEXT_WINDOW_PRESETS.forEach { value ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = contextWindowLabel(value.toString()),
                                                color = Ink,
                                                fontSize = 14.sp,
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNewJobDraft {
                                                it.copy(
                                                    contextWindow = value.toString(),
                                                    contextWindowCustom = false,
                                                )
                                            }
                                            contextMenuExpanded = false
                                        },
                                        modifier = Modifier.testTag("new-context-option-$value"),
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = I18n.t("自定义…"),
                                            color = Ink,
                                            fontSize = 14.sp,
                                        )
                                    },
                                    onClick = {
                                        viewModel.updateNewJobDraft { it.copy(contextWindowCustom = true) }
                                        contextMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("new-context-option-custom"),
                                )
                            }
                        }
                        if (draft.contextWindowCustom) {
                            Spacer(Modifier.height(6.dp))
                            RpTextField(
                                value = draft.contextWindow,
                                onValueChange = { value ->
                                    viewModel.updateNewJobDraft { it.copy(contextWindow = value) }
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                suffix = "tokens",
                                testTag = "new-context",
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.updateNewJobDraft { it.copy(memory = !it.memory) }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = draft.memory,
                                onCheckedChange = { checked ->
                                    viewModel.updateNewJobDraft { it.copy(memory = checked) }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = Vermilion,
                                    uncheckedColor = Muted,
                                ),
                                modifier = Modifier.testTag("new-memory"),
                            )
                            Text(
                                text = I18n.t("长期记忆摘要"),
                                color = Ink2,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = I18n.t("开启长期记忆后，当上下文达到约 70% 时会自动压缩较早的对话。"),
                            color = Muted,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }

                if (!startError.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    InlineError(startError)
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = I18n.t("开始对话"),
                    onClick = {
                        keyboard?.hide()
                        if (viewModel.startJob()) onStarted()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = activeId == null && !launching,
                    loading = launching,
                    testTag = "start-button",
                )
                if (startHint.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = startHint,
                        color = Muted,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Line),
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = I18n.t("往期剧本"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Paper,
                    ) {
                        Text(
                            text = I18n.formatNumber(jobs.size),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            color = Ink3,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                if (jobs.isEmpty()) {
                    Text(
                        text = I18n.t("还没有剧本。写下场景，开始第一场对话吧。"),
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }

        itemsIndexed(jobs, key = { _, job -> job.id }) { index, job ->
            HistoryItem(
                job = job,
                selected = job.id == currentId,
                activeId = activeId,
                index = index,
                onClick = {
                    viewModel.selectJob(job.id)
                    if (activeId != null) {
                        // Selection only; the active generation keeps running.
                    }
                },
                onOpen = onStarted,
                onDelete = { onDeleteRequest(job) },
            )
        }

        item(key = "api-footer") {
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = I18n.t("当前接口"),
                        color = Muted,
                        fontSize = 10.5.sp,
                    )
                    Text(
                        text = formatLabel(config.format) + " · " + config.model,
                        color = Ink3,
                        fontSize = 11.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("edit-api-link"),
                ) {
                    Text(I18n.t("修改"), color = VermilionDeep, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(
    job: Job,
    selected: Boolean,
    activeId: String?,
    index: Int,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val status = job.status.wireValue
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Paper else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) Line else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable {
                onClick()
                onOpen()
            }
            .testTag("history-$index"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.padding(top = 5.dp)) {
                StatusDot(status)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = snippet(job.scenario.ifBlank { I18n.t("无场景") }, 44),
                    color = Ink2,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = I18n.t(
                        "{status} · {completed}/{rounds} 轮",
                        "status" to statusLabel(status),
                        "completed" to job.roundsCompleted,
                        "rounds" to job.rounds,
                    ),
                    color = Muted,
                    fontSize = 11.sp,
                )
            }
        }
        DeleteIconButton(
            contentDescription = I18n.t("删除这场对话"),
            onClick = onDelete,
            enabled = status != "running" && activeId != job.id,
            testTag = "history-delete-$index",
        )
    }
}

@Composable
private fun StagePanel(
    viewModel: AppViewModel,
    job: Job?,
    config: AppConfig,
    activity: String?,
    launching: Boolean,
    compact: Boolean,
    onOpenComposer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val pending = pendingExport
        pendingExport = null
        if (uri != null && pending != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(pending.content.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("No output stream")
                    }
                    viewModel.emitToast(I18n.t("对话已导出。"))
                } catch (error: Throwable) {
                    viewModel.emitToast(
                        I18n.t(
                            "导出失败：{message}",
                            "message" to (error.message ?: I18n.t("未知错误")),
                        ),
                    )
                }
            }
        }
    }

    if (job == null) {
        Column(
            modifier = modifier.fillMaxSize().background(White).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BrandMark(size = 42.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = I18n.t("好戏尚未开场"),
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = I18n.t("写下场景与开场，设置轮数，然后让两个角色开口。"),
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                modifier = Modifier.widthIn(max = 360.dp),
            )
            if (compact) {
                Spacer(Modifier.height(18.dp))
                PrimaryButton(
                    text = I18n.t("开启一场新对话"),
                    onClick = onOpenComposer,
                    testTag = "empty-open-composer",
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize().background(White)) {
        StageHeader(job = job)
        ProgressRow(job = job)
        val messages = job.messages
        val listState = rememberLazyListState()
        var openedJobId by remember { mutableStateOf<String?>(null) }
        val atBottom by remember {
            derivedStateOf {
                val info = listState.layoutInfo
                val total = info.totalItemsCount
                if (total == 0) return@derivedStateOf true
                val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= total - 2
            }
        }

        LaunchedEffect(job.id) {
            openedJobId = job.id
            listState.scrollToItem(messages.size + 1)
        }
        LaunchedEffect(job.id, messages.size) {
            if (
                job.status == JobStatus.RUNNING &&
                openedJobId == job.id &&
                atBottom
            ) {
                listState.animateScrollToItem(messages.size + 1)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1040.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
                ) {
                    item(key = "scene") {
                        SceneCard(job.scenario)
                        Spacer(Modifier.height(10.dp))
                    }
                    if (messages.isEmpty()) {
                        item(key = "empty-messages") {
                            Text(
                                text = if (job.status == JobStatus.RUNNING) {
                                    I18n.t("正在翻开剧本…")
                                } else {
                                    I18n.t("（尚无发言）")
                                },
                                color = Faint,
                                fontSize = 12.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                    itemsIndexed(
                        items = messages,
                        key = { _, message -> "${job.id}-${message.seq}" },
                    ) { _, message ->
                        MessageItem(message = message)
                    }
                    item(key = "bottom-space") {
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
            if (!atBottom && messages.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            scope.launch { listState.animateScrollToItem(messages.size + 1) }
                        },
                    shape = RoundedCornerShape(999.dp),
                    color = White.copy(alpha = 0.96f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = I18n.t("回到最新"),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        color = Ink2,
                        fontSize = 11.5.sp,
                    )
                }
            }
        }

        PauseNotice(job = job)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (job.status == JobStatus.RUNNING) {
                if (activity != null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = Vermilion,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = activity ?: if (launching) I18n.t("正在创建新的对话…") else I18n.t("正在翻开剧本…"),
                    color = Muted,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Line),
        )
        StageFooter(
            viewModel = viewModel,
            job = job,
            compact = compact,
            onExport = { format ->
                val export = Exporter.build(job, format)
                pendingExport = PendingExport(export, "roleplay-${job.id}.$format")
                exportLauncher.launch("roleplay-${job.id}.$format")
            },
        )
    }
}

@Composable
private fun StageHeader(job: Job) {
    val status = job.status.wireValue
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = I18n.formatUiDate(job.createdAt) + " · " + I18n.t("对话记录"),
                    color = Faint,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = I18n.t("角色对话"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${job.names} · ${formatLabel(job.api.format)} · ${job.api.model}",
                    color = Muted,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            StatusPill(status)
        }
    }
}

@Composable
private fun ProgressRow(job: Job) {
    val fraction = if (job.totalMessages > 0) {
        job.messages.size.toFloat() / job.totalMessages.toFloat()
    } else {
        0f
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Paper),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(Vermilion),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "${job.roundsCompleted} / ${job.rounds} ${I18n.t("轮")} · ${I18n.formatNumber(job.messages.size)} ${I18n.t("条发言")}",
            color = Muted,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun SceneCard(scenario: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Paper,
        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
    ) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
            Text(
                text = I18n.t("场景"),
                color = JadeDeep,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = scenario,
                color = Ink2,
                fontFamily = FontFamily.Serif,
                fontSize = 15.sp,
                lineHeight = 27.sp,
            )
        }
    }
}

@Composable
private fun MessageItem(message: Message) {
    val isA = message.speaker == "A"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = if (isA) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 760.dp),
            horizontalAlignment = if (isA) Alignment.Start else Alignment.End,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isA) Arrangement.Start else Arrangement.End,
            ) {
                if (isA) {
                    MessageAvatar(message.name, isA)
                    Spacer(Modifier.width(8.dp))
                    MessageMeta(message)
                } else {
                    MessageMeta(message)
                    Spacer(Modifier.width(8.dp))
                    MessageAvatar(message.name, isA)
                }
            }
            Spacer(Modifier.height(5.dp))
            Surface(
                shape = if (isA) {
                    RoundedCornerShape(topStart = 5.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                } else {
                    RoundedCornerShape(topStart = 16.dp, topEnd = 5.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                },
                color = if (isA) CardA else CardB,
                border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                shadowElevation = 1.dp,
            ) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        text = message.content,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = Ink,
                        fontFamily = FontFamily.Serif,
                        fontSize = 15.sp,
                        lineHeight = 27.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageAvatar(name: String, isA: Boolean) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (isA) VermilionSoft else JadeSoft)
            .border(1.dp, if (isA) Vermilion.copy(alpha = 0.18f) else Jade.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).ifEmpty { "·" },
            color = if (isA) VermilionDeep else JadeDeep,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun MessageMeta(message: Message) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = message.name,
            color = Ink2,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = I18n.t("第 {round} 轮", "round" to message.round),
            color = Faint,
            fontSize = 10.5.sp,
        )
    }
}

@Composable
private fun PauseNotice(job: Job) {
    val background: Color
    val foreground: Color
    val text: String
    when (job.status) {
        JobStatus.PAUSED -> {
            val detail = job.pauseReason.orEmpty().trim().trimEnd('。', '.', ' ')
            background = WarningSoft
            foreground = Warning
            text = if (detail.isBlank()) {
                I18n.t("生成已暂停。")
            } else {
                I18n.t("已暂停：{detail}。", "detail" to detail)
            }
        }
        JobStatus.CANCELLED -> {
            val remaining = job.totalMessages - job.messages.size
            background = Paper
            foreground = Ink3
            text = if (remaining > 0) {
                I18n.t(
                    "已停止生成，还有 {remaining} 条发言待完成。点击「继续生成」可从断点接着写。",
                    "remaining" to remaining,
                )
            } else {
                I18n.t("已停止生成。")
            }
        }
        else -> return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            color = foreground,
            fontSize = 11.5.sp,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun StageFooter(
    viewModel: AppViewModel,
    job: Job,
    compact: Boolean,
    onExport: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 18.dp, top = 8.dp, bottom = 9.dp),
    ) {
        val actions: @Composable () -> Unit = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (job.status) {
                    JobStatus.RUNNING -> {
                        OutlineButton(
                            text = I18n.t("暂停"),
                            onClick = viewModel::pauseGeneration,
                            testTag = "pause-button",
                        )
                        SoftDangerButton(
                            text = I18n.t("停止生成"),
                            onClick = viewModel::stopGeneration,
                            testTag = "stop-button",
                        )
                    }
                    JobStatus.PAUSED, JobStatus.CANCELLED -> {
                        PrimaryButton(
                            text = I18n.t("继续生成"),
                            onClick = {
                                if (!viewModel.resumeJob(job.id)) {
                                    viewModel.startError.value?.let(viewModel::emitToast)
                                }
                            },
                            testTag = "resume-button",
                        )
                    }
                    JobStatus.COMPLETED -> Unit
                }
            }
        }
        val exportGroup: @Composable () -> Unit = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = I18n.t("导出"),
                    color = Muted,
                    fontSize = 11.5.sp,
                )
                Spacer(Modifier.width(4.dp))
                ExportButton("Markdown", "export-md", onExport)
                ExportButton("TXT", "export-txt", onExport)
                ExportButton("JSON", "export-json", onExport)
            }
        }
        if (compact) {
            Column(Modifier.fillMaxWidth()) {
                actions()
                Spacer(Modifier.height(2.dp))
                exportGroup()
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 600.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { actions() }
                        exportGroup()
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        actions()
                        Spacer(Modifier.height(2.dp))
                        exportGroup()
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportButton(label: String, testTag: String, onExport: (String) -> Unit) {
    val format = when (label) {
        "Markdown" -> "md"
        "TXT" -> "txt"
        else -> "json"
    }
    TextButton(
        onClick = { onExport(format) },
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
        modifier = Modifier.testTag(testTag),
    ) {
        Text(label, color = Ink3, fontSize = 11.5.sp)
    }
}

@Composable
private fun DeleteConfirmationDialog(
    job: Job,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = I18n.t("删除这场对话？"),
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
            )
        },
        text = {
            Text(
                text = I18n.t(
                    "「{scene}」的 {count} 条发言记录与长期记忆将被永久删除，无法恢复。",
                    "scene" to snippet(job.scenario.ifBlank { I18n.t("无场景") }, 40),
                    "count" to job.messages.size,
                ),
                color = Ink3,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("delete-confirm"),
            ) {
                Text(I18n.t("删除"), color = VermilionDeep, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("delete-cancel")) {
                Text(I18n.t("取消"), color = Ink3)
            }
        },
    )
}

private val JobStatus.wireValue: String
    get() = when (this) {
        JobStatus.RUNNING -> "running"
        JobStatus.COMPLETED -> "completed"
        JobStatus.PAUSED -> "paused"
        JobStatus.CANCELLED -> "cancelled"
    }

private fun statusLabel(status: String): String = I18n.t(
    when (status) {
        "running" -> "生成中"
        "completed" -> "已完成"
        "paused" -> "已暂停"
        else -> "已停止"
    },
)

private fun formatLabel(format: String): String = when (format) {
    FORMAT_ANTHROPIC -> "Anthropic Messages"
    else -> "OpenAI Chat Completions"
}

private fun snippet(text: String, max: Int): String {
    val flat = text.replace(Regex("\\s+"), " ").trim()
    return if (flat.length <= max) flat else flat.take(max) + "…"
}
