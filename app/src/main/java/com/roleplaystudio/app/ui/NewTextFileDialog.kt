package com.roleplaystudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.domain.Validation
import com.roleplaystudio.app.domain.ValidationException
import com.roleplaystudio.app.ui.theme.Ink
import com.roleplaystudio.app.ui.theme.Ink3
import com.roleplaystudio.app.ui.theme.Muted
import com.roleplaystudio.app.ui.theme.White

/**
 * Mobile-friendly alternative to the document picker: create a .md/.txt
 * setting file directly from pasted or typed text.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NewTextFileDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onCreate: (SettingFile) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(defaultName) }
    var content by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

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
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .fillMaxWidth()
                    .heightIn(max = 800.dp),
                shape = RoundedCornerShape(22.dp),
                color = White,
                tonalElevation = 0.dp,
                shadowElevation = 14.dp,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = I18n.t("新建设定文件"),
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = I18n.t("关闭设置"),
                                tint = Muted,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                    ) {
                        RpTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                error = null
                            },
                            label = I18n.t("文件名"),
                            testTag = "new-file-name",
                        )
                        Spacer(Modifier.height(12.dp))
                        FieldLabel(
                            text = I18n.t("设定文件内容"),
                            trailing = {
                                Text(
                                    text = I18n.formatNumber(content.length),
                                    color = Muted,
                                    fontSize = 11.sp,
                                )
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        RpTextField(
                            value = content,
                            onValueChange = {
                                content = it
                                error = null
                            },
                            singleLine = false,
                            minLines = 6,
                            maxLines = 14,
                            testTag = "new-file-content",
                        )
                        if (!error.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            InlineError(error)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                keyboard?.hide()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("new-file-cancel"),
                        ) {
                            Text(I18n.t("取消"), color = Ink3)
                        }
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        PrimaryButton(
                            text = I18n.t("添加"),
                            onClick = {
                                try {
                                    val file = Validation.validatePickedFile(name, content)
                                    keyboard?.hide()
                                    onCreate(file)
                                } catch (validation: ValidationException) {
                                    error = validation.message
                                }
                            },
                            testTag = "new-file-confirm",
                        )
                    }
                }
            }
        }
    }
}
