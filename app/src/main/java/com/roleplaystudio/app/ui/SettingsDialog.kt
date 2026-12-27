package com.roleplaystudio.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.roleplaystudio.app.AppViewModel
import com.roleplaystudio.app.AppConfig
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.domain.Validation
import com.roleplaystudio.app.ui.theme.Ink
import com.roleplaystudio.app.ui.theme.Ink2
import com.roleplaystudio.app.ui.theme.JadeDeep
import com.roleplaystudio.app.ui.theme.JadeSoft
import com.roleplaystudio.app.ui.theme.Muted
import com.roleplaystudio.app.ui.theme.Vermilion
import com.roleplaystudio.app.ui.theme.VermilionDeep
import com.roleplaystudio.app.ui.theme.VermilionSoft
import com.roleplaystudio.app.ui.theme.White
import kotlinx.coroutines.launch

private enum class SettingsTab {
    API,
    CHARACTERS,
    LOCK,
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SettingsDialog(
    viewModel: AppViewModel,
    onDismiss: () -> Unit,
) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val currentConfig = config ?: return
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var tab by remember { mutableStateOf(SettingsTab.API) }

    // API tab state.
    var apiFormat by remember { mutableStateOf(currentConfig.format) }
    var apiEndpoint by remember { mutableStateOf(currentConfig.endpoint) }
    var apiModel by remember { mutableStateOf(currentConfig.model) }
    var apiKeyInput by remember { mutableStateOf("") }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var fetchedModels by remember { mutableStateOf<List<String>?>(null) }
    var showModelPicker by remember { mutableStateOf(false) }
    var apiError by remember { mutableStateOf<String?>(null) }
    var apiSuccess by remember { mutableStateOf<String?>(null) }
    var savingApi by remember { mutableStateOf(false) }

    // Characters tab state.
    var nameA by remember { mutableStateOf(currentConfig.characters.firstOrNull { it.id == "A" }?.name.orEmpty()) }
    var nameB by remember { mutableStateOf(currentConfig.characters.firstOrNull { it.id == "B" }?.name.orEmpty()) }
    var pendingA by remember { mutableStateOf<List<SettingFile>?>(null) }
    var pendingB by remember { mutableStateOf<List<SettingFile>?>(null) }
    var pickTarget by remember { mutableStateOf("A") }
    var newTextTarget by remember { mutableStateOf<String?>(null) }
    var charError by remember { mutableStateOf<String?>(null) }
    var charSuccess by remember { mutableStateOf<String?>(null) }
    var savingCharacters by remember { mutableStateOf(false) }

    // App-lock tab state.
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var pinSuccess by remember { mutableStateOf<String?>(null) }
    var savingPin by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val target = pickTarget
            scope.launch {
                try {
                    val files = viewModel.readPickedFiles(uris)
                    if (target == "A") pendingA = files else pendingB = files
                    charError = null
                    charSuccess = null
                } catch (error: Throwable) {
                    charError = error.message ?: I18n.t("读取文件失败。")
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.38f))
                .semantics { testTagsAsResourceId = true }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 940.dp)
                    .fillMaxWidth()
                    .heightIn(max = 820.dp)
                    .fillMaxHeight(0.94f),
                shape = RoundedCornerShape(22.dp),
                color = White,
                tonalElevation = 0.dp,
                shadowElevation = 16.dp,
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = I18n.t("接口与设定"),
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                keyboard?.hide()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("settings-close"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = I18n.t("关闭设置"),
                                tint = Muted,
                            )
                        }
                    }
                    TabRow(
                        selectedTabIndex = tab.ordinal,
                        containerColor = White,
                        contentColor = VermilionDeep,
                    ) {
                        SettingsTab.entries.forEach { item ->
                            Tab(
                                selected = tab == item,
                                onClick = {
                                    keyboard?.hide()
                                    tab = item
                                },
                                text = {
                                    Text(
                                        text = I18n.t(
                                            when (item) {
                                                SettingsTab.API -> "模型接口"
                                                SettingsTab.CHARACTERS -> "角色设定"
                                                SettingsTab.LOCK -> "应用锁"
                                            },
                                        ),
                                        fontSize = 13.sp,
                                        fontWeight = if (tab == item) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                modifier = Modifier.testTag(
                                    when (item) {
                                        SettingsTab.API -> "settings-tab-api"
                                        SettingsTab.CHARACTERS -> "settings-tab-characters"
                                        SettingsTab.LOCK -> "settings-tab-lock"
                                    },
                                ),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                    ) {
                        when (tab) {
                            SettingsTab.API -> ApiSettingsPanel(
                                config = currentConfig,
                                format = apiFormat,
                                endpoint = apiEndpoint,
                                model = apiModel,
                                apiKeyInput = apiKeyInput,
                                fetchingModels = fetchingModels,
                                fetchError = fetchError,
                                models = fetchedModels,
                                saving = savingApi,
                                error = apiError,
                                success = apiSuccess,
                                onFormat = { newFormat ->
                                    val previousFormat = apiFormat
                                    val previousDefault = AppViewModel.defaultModelFor(previousFormat)
                                    val nextDefault = AppViewModel.defaultModelFor(newFormat)
                                    val convertedEndpoint = Validation.convertEndpointFormat(
                                        apiEndpoint,
                                        previousFormat,
                                        newFormat,
                                    )
                                    apiFormat = newFormat
                                    if (apiEndpoint.isNotBlank()) {
                                        apiEndpoint = convertedEndpoint
                                    }
                                    fetchedModels = null
                                    fetchError = null
                                    if (apiModel.isBlank() || apiModel == previousDefault || apiModel == nextDefault) {
                                        apiModel = nextDefault
                                    }
                                },
                                onEndpoint = {
                                    apiEndpoint = it
                                    apiError = null
                                    apiSuccess = null
                                },
                                onModel = {
                                    apiModel = it
                                    apiError = null
                                    apiSuccess = null
                                },
                                onKey = {
                                    apiKeyInput = it
                                    apiError = null
                                    apiSuccess = null
                                },
                                onFetch = {
                                    keyboard?.hide()
                                    if (!fetchingModels) {
                                        fetchingModels = true
                                        fetchError = null
                                        scope.launch {
                                            try {
                                                val models = viewModel.fetchModels(
                                                    apiFormat,
                                                    apiEndpoint,
                                                    apiKeyInput,
                                                )
                                                fetchedModels = models
                                                if (models.isNotEmpty()) showModelPicker = true
                                            } catch (error: Throwable) {
                                                fetchError = error.message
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
                                onPickModel = { showModelPicker = true },
                                onSave = {
                                    keyboard?.hide()
                                    if (!savingApi) {
                                        savingApi = true
                                        apiError = null
                                        apiSuccess = null
                                        scope.launch {
                                            val error = viewModel.saveApiSettings(
                                                apiFormat,
                                                apiEndpoint,
                                                apiModel,
                                                apiKeyInput,
                                            )
                                            if (error != null) {
                                                apiError = error
                                            } else {
                                                apiSuccess = I18n.t("接口设置已保存。")
                                                apiKeyInput = ""
                                            }
                                            savingApi = false
                                        }
                                    }
                                },
                            )

                            SettingsTab.CHARACTERS -> {
                                CharacterSettingsPanel(
                                    config = currentConfig,
                                    nameA = nameA,
                                    nameB = nameB,
                                    pendingA = pendingA,
                                    pendingB = pendingB,
                                    error = charError,
                                    success = charSuccess,
                                    saving = savingCharacters,
                                    onNameA = {
                                        nameA = it
                                        charError = null
                                        charSuccess = null
                                    },
                                    onNameB = {
                                        nameB = it
                                        charError = null
                                        charSuccess = null
                                    },
                                    onPickA = {
                                        pickTarget = "A"
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    onPickB = {
                                        pickTarget = "B"
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                    onCreateTextA = { newTextTarget = "A" },
                                    onCreateTextB = { newTextTarget = "B" },
                                    onRemovePendingA = { index ->
                                        pendingA = pendingA?.let { files ->
                                            files.toMutableList().also { list ->
                                                if (index in list.indices) list.removeAt(index)
                                            }
                                        }
                                    },
                                    onRemovePendingB = { index ->
                                        pendingB = pendingB?.let { files ->
                                            files.toMutableList().also { list ->
                                                if (index in list.indices) list.removeAt(index)
                                            }
                                        }
                                    },
                                    onSave = {
                                        keyboard?.hide()
                                        if (!savingCharacters) {
                                            savingCharacters = true
                                            charError = null
                                            charSuccess = null
                                            scope.launch {
                                                val error = viewModel.saveCharacterSettings(
                                                    nameA,
                                                    pendingA,
                                                    nameB,
                                                    pendingB,
                                                )
                                                if (error != null) {
                                                    charError = error
                                                } else {
                                                    charSuccess = I18n.t(
                                                        "角色设定已保存，将用于之后新建的对话。",
                                                    )
                                                    pendingA = null
                                                    pendingB = null
                                                }
                                                savingCharacters = false
                                            }
                                        }
                                    },
                                )
                            }

                            SettingsTab.LOCK -> LockSettingsPanel(
                                currentPin = currentPin,
                                newPin = newPin,
                                confirmPin = confirmPin,
                                error = pinError,
                                success = pinSuccess,
                                saving = savingPin,
                                onCurrentPin = { value ->
                                    currentPin = value.filter { it.isDigit() }.take(6)
                                    pinError = null
                                    pinSuccess = null
                                },
                                onNewPin = { value ->
                                    newPin = value.filter { it.isDigit() }.take(6)
                                    pinError = null
                                    pinSuccess = null
                                },
                                onConfirmPin = { value ->
                                    confirmPin = value.filter { it.isDigit() }.take(6)
                                    pinError = null
                                    pinSuccess = null
                                },
                                onUpdatePin = {
                                    keyboard?.hide()
                                    if (!savingPin) {
                                        savingPin = true
                                        pinError = null
                                        pinSuccess = null
                                        scope.launch {
                                            val error = viewModel.updatePin(
                                                currentPin,
                                                newPin,
                                                confirmPin,
                                            )
                                            if (error != null) {
                                                pinError = error
                                            } else {
                                                pinSuccess = I18n.t("PIN 已更新。")
                                                currentPin = ""
                                                newPin = ""
                                                confirmPin = ""
                                            }
                                            savingPin = false
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showModelPicker && fetchedModels != null) {
        ModelPickerDialog(
            models = fetchedModels.orEmpty(),
            currentModel = apiModel,
            onSelect = { selected ->
                apiModel = selected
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
                if (target == "A") {
                    pendingA = (pendingA ?: emptyList()) + file
                } else {
                    pendingB = (pendingB ?: emptyList()) + file
                }
                charError = null
                charSuccess = null
                newTextTarget = null
            },
        )
    }
}

@Composable
private fun ApiSettingsPanel(
    config: AppConfig,
    format: String,
    endpoint: String,
    model: String,
    apiKeyInput: String,
    fetchingModels: Boolean,
    fetchError: String?,
    models: List<String>?,
    saving: Boolean,
    error: String?,
    success: String?,
    onFormat: (String) -> Unit,
    onEndpoint: (String) -> Unit,
    onModel: (String) -> Unit,
    onKey: (String) -> Unit,
    onFetch: () -> Unit,
    onPickModel: () -> Unit,
    onSave: () -> Unit,
) {
    val resolvedEndpoint = Validation.resolveEndpoint(format, endpoint)
    Column(Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
        Text(
            text = I18n.t(
                "保存后立即用于之后的对话请求。API Key 不会回显；留空表示保留当前密钥。 正在进行中的对话会从下一次调用起使用新接口。",
            ),
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(16.dp))
        FieldLabel(I18n.t("API 兼容格式"))
        Spacer(Modifier.height(6.dp))
        FormatToggle(selected = format, onSelect = onFormat)
        Spacer(Modifier.height(14.dp))
        RpTextField(
            value = endpoint,
            onValueChange = onEndpoint,
            label = I18n.t("API 端点"),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
            ),
            testTag = "settings-endpoint",
        )
        if (!endpoint.isBlank() && resolvedEndpoint != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = I18n.t("最终请求地址：{url}", "url" to resolvedEndpoint),
                color = JadeDeep,
                fontSize = 11.5.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        RpPasswordField(
            value = apiKeyInput,
            onValueChange = onKey,
            label = "API Key",
            testTag = "settings-apikey",
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                autoCorrectEnabled = false,
            ),
        )
        if (config.apiKey.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = I18n.t("API Key 已填写并隐藏保存"),
                color = Muted,
                fontSize = 11.5.sp,
            )
        }
        Spacer(Modifier.height(14.dp))
        FieldLabel(I18n.t("模型名称"))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                RpTextField(
                    value = model,
                    onValueChange = onModel,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        autoCorrectEnabled = false,
                    ),
                    testTag = "settings-model",
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlineButton(
                text = I18n.t("获取模型"),
                onClick = onFetch,
                enabled = !fetchingModels,
                testTag = "settings-fetch-models",
            )
        }
        if (models != null && models.isNotEmpty()) {
            TextButton(
                onClick = onPickModel,
                modifier = Modifier.testTag("settings-open-model-picker"),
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
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            InlineError(error)
        }
        if (!success.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            InlineSuccess(success)
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = I18n.t("保存接口设置"),
            onClick = onSave,
            loading = saving,
            testTag = "settings-save-api",
        )
    }
}

@Composable
private fun CharacterSettingsPanel(
    config: AppConfig,
    nameA: String,
    nameB: String,
    pendingA: List<SettingFile>?,
    pendingB: List<SettingFile>?,
    error: String?,
    success: String?,
    saving: Boolean,
    onNameA: (String) -> Unit,
    onNameB: (String) -> Unit,
    onPickA: () -> Unit,
    onPickB: () -> Unit,
    onCreateTextA: () -> Unit,
    onCreateTextB: () -> Unit,
    onRemovePendingA: (Int) -> Unit,
    onRemovePendingB: (Int) -> Unit,
    onSave: () -> Unit,
) {
    val currentA = config.characters.firstOrNull { it.id == "A" }
    val currentB = config.characters.firstOrNull { it.id == "B" }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = I18n.t(
                "只修改角色名时，原有设定文件会保留。若重新选择文件，将整体替换该角色的全部文件（至少 1 份、最多 10 份）。 修改后的角色设定用于之后新建的对话；已保存的剧本继续沿用原来的角色设定。",
            ),
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 680.dp) {
                Row(Modifier.fillMaxWidth()) {
                    CharacterEditor(
                        characterId = "A",
                        name = nameA,
                        onName = onNameA,
                        currentFiles = currentA?.files.orEmpty(),
                        pending = pendingA,
                        onPick = onPickA,
                        onCreateText = onCreateTextA,
                        onRemovePending = onRemovePendingA,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(22.dp))
                    CharacterEditor(
                        characterId = "B",
                        name = nameB,
                        onName = onNameB,
                        currentFiles = currentB?.files.orEmpty(),
                        pending = pendingB,
                        onPick = onPickB,
                        onCreateText = onCreateTextB,
                        onRemovePending = onRemovePendingB,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    CharacterEditor(
                        characterId = "A",
                        name = nameA,
                        onName = onNameA,
                        currentFiles = currentA?.files.orEmpty(),
                        pending = pendingA,
                        onPick = onPickA,
                        onCreateText = onCreateTextA,
                        onRemovePending = onRemovePendingA,
                    )
                    Spacer(Modifier.height(20.dp))
                    CharacterEditor(
                        characterId = "B",
                        name = nameB,
                        onName = onNameB,
                        currentFiles = currentB?.files.orEmpty(),
                        pending = pendingB,
                        onPick = onPickB,
                        onCreateText = onCreateTextB,
                        onRemovePending = onRemovePendingB,
                    )
                }
            }
        }
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            InlineError(error)
        }
        if (!success.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            InlineSuccess(success)
        }
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            text = I18n.t("保存角色设定"),
            onClick = onSave,
            loading = saving,
            testTag = "settings-save-characters",
        )
    }
}

@Composable
private fun CharacterEditor(
    characterId: String,
    name: String,
    onName: (String) -> Unit,
    currentFiles: List<SettingFile>,
    pending: List<SettingFile>?,
    onPick: () -> Unit,
    onCreateText: () -> Unit,
    onRemovePending: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (characterId == "A") VermilionSoft else JadeSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = characterId,
                    color = if (characterId == "A") VermilionDeep else JadeDeep,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = I18n.t(if (characterId == "A") "角色 A" else "角色 B"),
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
        }
        Spacer(Modifier.height(8.dp))
        RpTextField(
            value = name,
            onValueChange = onName,
            label = I18n.t("角色名"),
            testTag = "settings-name-$characterId",
        )
        Spacer(Modifier.height(10.dp))
        FieldLabel(I18n.t("当前设定文件"))
        Spacer(Modifier.height(5.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            currentFiles.forEach { file ->
                Text(
                    text = file.name,
                    color = Ink2,
                    fontSize = 12.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        UploadZone(
            label = I18n.t(
                if (characterId == "A") "选择替换角色 A 的设定文件" else "选择替换角色 B 的设定文件",
            ),
            onClick = onPick,
            testTag = "settings-upload-$characterId",
        )
        androidx.compose.material3.TextButton(
            onClick = onCreateText,
            modifier = Modifier.testTag("settings-new-text-$characterId"),
        ) {
            Text(
                text = I18n.t("新建设定文件"),
                color = JadeDeep,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = if (pending == null) {
                I18n.t(
                    "未选择新文件，保存时保留当前 {current} 份设定。",
                    "current" to currentFiles.size,
                )
            } else {
                I18n.t(
                    "将整体替换当前 {current} 份设定文件为这 {pending} 份新文件。",
                    "current" to currentFiles.size,
                    "pending" to pending.size,
                )
            },
            color = if (pending == null) Muted else JadeDeep,
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
        )
        if (pending != null) {
            Spacer(Modifier.height(7.dp))
            CharacterFilesCount(pending)
            Spacer(Modifier.height(6.dp))
            PickedFileList(
                files = pending,
                onRemove = onRemovePending,
            )
        }
    }
}

@Composable
private fun LockSettingsPanel(
    currentPin: String,
    newPin: String,
    confirmPin: String,
    error: String?,
    success: String?,
    saving: Boolean,
    onCurrentPin: (String) -> Unit,
    onNewPin: (String) -> Unit,
    onConfirmPin: (String) -> Unit,
    onUpdatePin: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().widthIn(max = 520.dp)) {
        Text(
            text = I18n.t("应用锁"),
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = I18n.t("应用启动时需要输入六位数 PIN。"),
            color = Muted,
            fontSize = 12.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(16.dp))
        RpPasswordField(
            value = currentPin,
            onValueChange = onCurrentPin,
            label = I18n.t("当前 PIN"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            testTag = "settings-current-pin",
        )
        Spacer(Modifier.height(12.dp))
        RpPasswordField(
            value = newPin,
            onValueChange = onNewPin,
            label = I18n.t("新 PIN"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            testTag = "settings-new-pin",
        )
        Spacer(Modifier.height(12.dp))
        RpPasswordField(
            value = confirmPin,
            onValueChange = onConfirmPin,
            label = I18n.t("确认新 PIN"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            testTag = "settings-confirm-pin",
        )
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            InlineError(error)
        }
        if (!success.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            InlineSuccess(success)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = I18n.t("更新 PIN"),
            onClick = onUpdatePin,
            loading = saving,
            testTag = "settings-save-pin",
        )
    }
}
