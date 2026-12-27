package com.roleplaystudio.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.roleplaystudio.app.AppViewModel
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.SetupDraft
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.domain.Validation
import com.roleplaystudio.app.ui.theme.Ink
import com.roleplaystudio.app.ui.theme.Ink2
import com.roleplaystudio.app.ui.theme.Ink3
import com.roleplaystudio.app.ui.theme.Jade
import com.roleplaystudio.app.ui.theme.JadeDeep
import com.roleplaystudio.app.ui.theme.Line
import com.roleplaystudio.app.ui.theme.Muted
import com.roleplaystudio.app.ui.theme.Paper
import com.roleplaystudio.app.ui.theme.Vermilion
import com.roleplaystudio.app.ui.theme.White
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(viewModel: AppViewModel) {
    val draft by viewModel.setupDraft.collectAsStateWithLifecycle()
    val error by viewModel.setupError.collectAsStateWithLifecycle()
    val busy by viewModel.setupBusy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var pickTarget by remember { mutableStateOf("A") }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var models by remember { mutableStateOf<List<String>?>(null) }
    var showModelPicker by remember { mutableStateOf(false) }
    var newTextTarget by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val target = pickTarget
            scope.launch {
                try {
                    val files = viewModel.readPickedFiles(uris)
                    viewModel.addSetupFiles(target, files)
                } catch (e: Throwable) {
                    viewModel.setSetupError(e.message ?: I18n.t("读取文件失败。"))
                }
            }
        }
    }

    BackHandler(enabled = draft.step > 1) {
        keyboard?.hide()
        viewModel.previousSetupStep()
    }

    Box(Modifier.fillMaxSize().background(White)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding(),
        ) {
            SetupTopBar(step = draft.step)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                    ) {
                        Text(
                            text = I18n.t("准备好你的剧场"),
                            style = MaterialTheme.typography.displaySmall,
                            color = Ink,
                        )
                        Spacer(Modifier.height(14.dp))
                        StepTrack(currentStep = draft.step)
                        Spacer(Modifier.height(24.dp))

                        when (draft.step) {
                            1 -> AccountAndApiStep(
                                draft = draft,
                                onDraft = viewModel::updateSetupDraft,
                                onFormat = { format ->
                                    models = null
                                    fetchError = null
                                    viewModel.setSetupFormat(format)
                                },
                                fetchingModels = fetchingModels,
                                fetchError = fetchError,
                                models = models,
                                onFetchModels = {
                                    keyboard?.hide()
                                    if (!fetchingModels) {
                                        fetchingModels = true
                                        fetchError = null
                                        scope.launch {
                                            try {
                                                val loaded = viewModel.fetchModels(
                                                    draft.format,
                                                    draft.endpoint,
                                                    draft.apiKey,
                                                )
                                                models = loaded
                                                if (loaded.isNotEmpty()) showModelPicker = true
                                            } catch (e: Throwable) {
                                                fetchError = e.message
                                                    ?: I18n.t(
                                                        "读取模型失败：{message}",
                                                        "message" to I18n.t("未知错误"),
                                                    )
                                            } finally {
                                                fetchingModels = false
                                            }
                                        }
                                    }
                                },
                                onOpenPicker = { showModelPicker = true },
                            )
                            2 -> CharacterStep(
                                characterId = "A",
                                draft = draft,
                                onName = { name ->
                                    viewModel.updateSetupDraft {
                                        it.copy(characterA = it.characterA.copy(name = name))
                                    }
                                },
                                onPickFiles = {
                                    pickTarget = "A"
                                    filePicker.launch(arrayOf("*/*"))
                                },
                                onCreateText = { newTextTarget = "A" },
                                onRemoveFile = { index -> viewModel.removeSetupFile("A", index) },
                            )
                            3 -> CharacterStep(
                                characterId = "B",
                                draft = draft,
                                onName = { name ->
                                    viewModel.updateSetupDraft {
                                        it.copy(characterB = it.characterB.copy(name = name))
                                    }
                                },
                                onPickFiles = {
                                    pickTarget = "B"
                                    filePicker.launch(arrayOf("*/*"))
                                },
                                onCreateText = { newTextTarget = "B" },
                                onRemoveFile = { index -> viewModel.removeSetupFile("B", index) },
                            )
                            else -> SetupReview(draft)
                        }
                    }
                }
            }

            if (!error.isNullOrBlank()) {
                InlineError(
                    message = error,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Line),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (draft.step > 1) {
                    OutlineButton(
                        text = I18n.t("返回上一步"),
                        onClick = {
                            keyboard?.hide()
                            viewModel.previousSetupStep()
                        },
                        testTag = "setup-prev",
                    )
                }
                Spacer(Modifier.weight(1f))
                if (draft.step < 4) {
                    PrimaryButton(
                        text = I18n.t("下一步"),
                        onClick = {
                            keyboard?.hide()
                            viewModel.nextSetupStep()
                        },
                        testTag = "setup-next",
                    )
                } else {
                    PrimaryButton(
                        text = I18n.t("完成初始化"),
                        onClick = {
                            keyboard?.hide()
                            viewModel.submitSetup()
                        },
                        loading = busy,
                        testTag = "setup-submit",
                    )
                }
            }
        }
    }

    if (showModelPicker && models != null) {
        ModelPickerDialog(
            models = models.orEmpty(),
            currentModel = draft.model,
            onSelect = { selected ->
                viewModel.updateSetupDraft { it.copy(model = selected) }
                showModelPicker = false
            },
            onDismiss = { showModelPicker = false },
        )
    }

    newTextTarget?.let { target ->
        NewTextFileDialog(
            defaultName = "character-$target.md",
            onDismiss = { newTextTarget = null },
            onCreate = { file ->
                viewModel.addSetupFiles(target, listOf(file))
                newTextTarget = null
            },
        )
    }
}

@Composable
private fun SetupTopBar(step: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark()
        Spacer(Modifier.width(10.dp))
        BrandTitle()
        Spacer(Modifier.weight(1f))
        Text(
            text = "$step / 4",
            color = Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun StepTrack(currentStep: Int) {
    val labels = listOf(
        I18n.t("PIN 与接口"),
        I18n.t("角色 A"),
        I18n.t("角色 B"),
        I18n.t("完成"),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val number = index + 1
            val active = number == currentStep
            val done = number < currentStep
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            when {
                                active -> Vermilion
                                done -> Jade
                                else -> Paper
                            },
                        )
                        .border(
                            1.dp,
                            when {
                                active -> Vermilion
                                done -> Jade
                                else -> Line
                            },
                            CircleShape,
                        )
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "0$number",
                        color = if (active || done) White else Muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = label,
                    color = if (active) Ink else Muted,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AccountAndApiStep(
    draft: SetupDraft,
    onDraft: ((SetupDraft) -> SetupDraft) -> Unit,
    onFormat: (String) -> Unit,
    fetchingModels: Boolean,
    fetchError: String?,
    models: List<String>?,
    onFetchModels: () -> Unit,
    onOpenPicker: () -> Unit,
) {
    val resolvedEndpoint = Validation.resolveEndpoint(draft.format, draft.endpoint)
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = I18n.t("PIN 与模型接口"),
            style = MaterialTheme.typography.headlineSmall,
            color = Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = I18n.t("这组信息用于保护你的剧场，并连接对话模型。之后可随时在设置中修改。"),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(18.dp))

        RpPasswordField(
            value = draft.pin,
            onValueChange = { value ->
                onDraft { it.copy(pin = value.filter { ch -> ch.isDigit() }.take(6)) }
            },
            label = I18n.t("六位数 PIN"),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
            ),
            testTag = "setup-pin",
        )
        Spacer(Modifier.height(12.dp))
        RpPasswordField(
            value = draft.pin2,
            onValueChange = { value ->
                onDraft { it.copy(pin2 = value.filter { ch -> ch.isDigit() }.take(6)) }
            },
            label = I18n.t("确认 PIN"),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
            ),
            testTag = "setup-pin2",
        )

        Spacer(Modifier.height(18.dp))
        FieldLabel(I18n.t("API 兼容格式"))
        Spacer(Modifier.height(6.dp))
        FormatToggle(
            selected = draft.format,
            onSelect = onFormat,
        )

        Spacer(Modifier.height(14.dp))
        RpTextField(
            value = draft.endpoint,
            onValueChange = { value -> onDraft { it.copy(endpoint = value) } },
            label = I18n.t("API 端点"),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
            ),
            testTag = "setup-endpoint",
        )
        if (!draft.endpoint.isBlank() && resolvedEndpoint != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = I18n.t("最终请求地址：{url}", "url" to resolvedEndpoint),
                color = JadeDeep,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }

        Spacer(Modifier.height(14.dp))
        RpPasswordField(
            value = draft.apiKey,
            onValueChange = { value -> onDraft { it.copy(apiKey = value) } },
            label = "API Key",
            testTag = "setup-apikey",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
            ),
        )

        Spacer(Modifier.height(14.dp))
        FieldLabel(I18n.t("模型名称"))
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                RpTextField(
                    value = draft.model,
                    onValueChange = { value -> onDraft { it.copy(model = value) } },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        autoCorrectEnabled = false,
                    ),
                    testTag = "setup-model",
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlineButton(
                text = I18n.t("获取模型"),
                onClick = onFetchModels,
                enabled = !fetchingModels,
                testTag = "setup-fetch-models",
            )
        }
        if (models != null && models.isNotEmpty()) {
            androidx.compose.material3.TextButton(
                onClick = onOpenPicker,
                modifier = Modifier.testTag("setup-open-model-picker"),
            ) {
                Text(
                    text = I18n.t("选择模型") + " (${models.size})",
                    color = JadeDeep,
                    fontSize = 12.sp,
                )
            }
        }
        if (fetchingModels) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = Vermilion,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = I18n.t("正在向接口读取模型列表…"),
                    color = Muted,
                    fontSize = 11.5.sp,
                )
            }
        }
        if (!fetchError.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            InlineError(fetchError)
        }
    }
}

@Composable
private fun CharacterStep(
    characterId: String,
    draft: SetupDraft,
    onName: (String) -> Unit,
    onPickFiles: () -> Unit,
    onCreateText: () -> Unit,
    onRemoveFile: (Int) -> Unit,
) {
    val character = if (characterId == "A") draft.characterA else draft.characterB
    val label = I18n.t(if (characterId == "A") "角色 A" else "角色 B")
    val headingKey = if (characterId == "A") "角色 A 的设定" else "角色 B 的设定"
    val descriptionKey = if (characterId == "A") {
        "角色 A 会先开口。它的设定越具体，语气与行为就越稳定。"
    } else {
        "角色 B 会接住角色 A 的话。给它独立、完整的设定，让对戏更有张力。"
    }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = I18n.t(headingKey),
            style = MaterialTheme.typography.headlineSmall,
            color = Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = I18n.t(descriptionKey),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(18.dp))
        RpTextField(
            value = character.name,
            onValueChange = onName,
            label = I18n.t("角色名"),
            testTag = "setup-name-$characterId",
        )
        Spacer(Modifier.height(14.dp))
        UploadZone(
            label = I18n.t(if (characterId == "A") "上传角色 A 的设定文件" else "上传角色 B 的设定文件"),
            onClick = onPickFiles,
            testTag = "setup-files-$characterId",
        )
        androidx.compose.material3.TextButton(
            onClick = onCreateText,
            modifier = Modifier.testTag("setup-new-text-$characterId"),
        ) {
            Text(
                text = I18n.t("新建设定文件"),
                color = JadeDeep,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        CharacterFilesCount(character.files)
        if (character.files.isEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = I18n.t(
                    "{characterLabel}至少需要上传 {min} 份设定文件。",
                    "characterLabel" to label,
                    "min" to 1,
                ),
                color = Muted,
                fontSize = 11.5.sp,
            )
        } else {
            Spacer(Modifier.height(8.dp))
            PickedFileList(
                files = character.files,
                onRemove = onRemoveFile,
            )
        }
    }
}

@Composable
private fun SetupReview(draft: SetupDraft) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = I18n.t("检查并完成初始化"),
            style = MaterialTheme.typography.headlineSmall,
            color = Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = I18n.t("确认下面的配置无误。初始化完成后会自动登录，并进入你的剧场面板。"),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Paper,
            border = androidx.compose.foundation.BorderStroke(1.dp, Line),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                ReviewRow("PIN", "••••••")
                ReviewRow(
                    I18n.t("API 兼容格式"),
                    if (draft.format == FORMAT_ANTHROPIC) "Anthropic Messages" else "OpenAI Chat Completions",
                )
                ReviewRow(I18n.t("模型名称"), draft.model)
                ReviewRow(I18n.t("API 端点"), Validation.resolveEndpoint(draft.format, draft.endpoint).orEmpty())
                ReviewRow("API Key", if (draft.apiKey.isBlank()) I18n.t("（未填写）") else I18n.t("API Key 已填写并隐藏保存"))
                ReviewRow(
                    I18n.t("角色 A"),
                    "${draft.characterA.name} · " + filesSummary(draft.characterA.files),
                )
                ReviewRow(
                    I18n.t("角色 B"),
                    "${draft.characterB.name} · " + filesSummary(draft.characterB.files),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Paper,
        ) {
            Text(
                text = I18n.t(
                    "对话开始后，每轮会依次调用角色 A 与角色 B 各一次。1000 轮约产生 2000 次模型调用， 开始前请确认 API 额度。PIN、接口与角色设定可随时在「接口与设定」里修改。",
                ),
                modifier = Modifier.padding(14.dp),
                color = Ink3,
                fontSize = 12.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            color = Muted,
            fontSize = 12.sp,
            modifier = Modifier.width(96.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = Ink2,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun filesSummary(files: List<SettingFile>): String =
    I18n.t(
        "{count} 份设定文件 · 共 {chars} 字",
        "count" to files.size,
        "chars" to I18n.formatNumber(files.sumOf { it.content.length }),
    )
