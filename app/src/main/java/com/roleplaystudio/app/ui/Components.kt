package com.roleplaystudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roleplaystudio.app.FORMAT_ANTHROPIC
import com.roleplaystudio.app.FORMAT_OPENAI
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.data.I18n
import com.roleplaystudio.app.ui.theme.CardA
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
import com.roleplaystudio.app.ui.theme.Success
import com.roleplaystudio.app.ui.theme.Vermilion
import com.roleplaystudio.app.ui.theme.VermilionDeep
import com.roleplaystudio.app.ui.theme.VermilionSoft
import com.roleplaystudio.app.ui.theme.White
import com.roleplaystudio.app.ui.theme.Warning
import com.roleplaystudio.app.ui.theme.WarningSoft

@Composable
fun BrandMark(size: Dp = 34.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Vermilion),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "R",
            color = White,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.43f).sp,
        )
    }
}

@Composable
fun BrandTitle(modifier: Modifier = Modifier) {
    Text(
        text = "Roleplay Studio",
        modifier = modifier,
        color = Ink,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        letterSpacing = 0.1.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun AppTopBar(
    showSettings: Boolean,
    showSettingsLabel: Boolean,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(White)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark()
        Spacer(Modifier.width(10.dp))
        BrandTitle()
        Spacer(Modifier.weight(1f))
        if (showSettings) {
            if (showSettingsLabel) {
                TextButton(
                    onClick = onSettings,
                    modifier = Modifier.testTag("settings-button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = Ink2,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(I18n.t("接口与设定"), color = Ink2, fontSize = 13.sp)
                }
            } else {
                IconButton(
                    onClick = onSettings,
                    modifier = Modifier.testTag("settings-button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = I18n.t("接口与设定"),
                        tint = Ink2,
                    )
                }
            }
        }
        TextButton(onClick = onLogout, modifier = Modifier.testTag("logout-button")) {
            Text(I18n.t("退出"), color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun FieldLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = Ink2,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp,
        )
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

@Composable
fun RpTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
    suffix: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    testTag: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (label != null) {
            FieldLabel(label)
            Spacer(Modifier.height(6.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = (if (testTag != null) Modifier.testTag(testTag) else Modifier).fillMaxWidth(),
            enabled = enabled,
            textStyle = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                color = Ink,
                fontSize = 15.sp,
            ),
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingContent,
            suffix = suffix?.let { { Text(it, color = Muted, fontSize = 12.sp) } },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else minLines,
            maxLines = if (singleLine) 1 else maxLines,
            shape = RoundedCornerShape(12.dp),
            colors = rpTextFieldColors(),
        )
    }
}

@Composable
fun RpPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    RpTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        keyboardOptions = keyboardOptions,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingContent = {
            TextButton(onClick = { visible = !visible }) {
                Text(
                    text = I18n.t(if (visible) "隐藏" else "显示"),
                    color = Muted,
                    fontSize = 12.sp,
                )
            }
        },
        testTag = testTag,
    )
}

@Composable
fun rpTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    disabledTextColor = Muted,
    focusedContainerColor = White,
    unfocusedContainerColor = White,
    disabledContainerColor = Paper,
    cursorColor = Vermilion,
    focusedBorderColor = Vermilion,
    unfocusedBorderColor = LineStrong,
    disabledBorderColor = Line,
    focusedLabelColor = Ink2,
    unfocusedLabelColor = Muted,
)

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    testTag: String? = null,
) {
    Button(
        onClick = onClick,
        modifier = (if (testTag != null) Modifier.testTag(testTag) else Modifier).then(modifier),
        enabled = enabled && !loading,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Vermilion,
            contentColor = White,
            disabledContainerColor = Vermilion.copy(alpha = 0.38f),
            disabledContentColor = White.copy(alpha = 0.8f),
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = White,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = (if (testTag != null) Modifier.testTag(testTag) else Modifier).then(modifier),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, LineStrong),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink2),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = Ink2)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SoftDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Button(
        onClick = onClick,
        modifier = (if (testTag != null) Modifier.testTag(testTag) else Modifier).then(modifier),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = VermilionSoft,
            contentColor = VermilionDeep,
            disabledContainerColor = Paper,
            disabledContentColor = Faint,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun InlineError(message: String?, modifier: Modifier = Modifier) {
    if (message.isNullOrBlank()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VermilionSoft.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = VermilionDeep,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(message, color = VermilionDeep, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
fun InlineSuccess(message: String?, modifier: Modifier = Modifier) {
    if (message.isNullOrBlank()) return
    Text(
        text = message,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(JadeSoft)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        color = JadeDeep,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    )
}

@Composable
fun FormatToggle(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, LineStrong, RoundedCornerShape(12.dp))
            .background(White),
    ) {
        FormatOption(
            label = "OpenAI Chat Completions",
            selected = selected == FORMAT_OPENAI,
            enabled = enabled,
            onClick = { onSelect(FORMAT_OPENAI) },
            modifier = Modifier.weight(1f),
            testTag = "format-openai",
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(46.dp)
                .background(Line),
        )
        FormatOption(
            label = "Anthropic Messages",
            selected = selected == FORMAT_ANTHROPIC,
            enabled = enabled,
            onClick = { onSelect(FORMAT_ANTHROPIC) },
            modifier = Modifier.weight(1f),
            testTag = "format-anthropic",
        )
    }
}

@Composable
private fun FormatOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    Box(
        modifier = modifier
            .background(if (selected) VermilionSoft else White)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                role = Role.RadioButton
                this.selected = selected
            }
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) VermilionDeep else Ink3,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun UploadZone(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Paper)
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(White)
                .border(1.dp, Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = Jade,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Ink2, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(
                text = I18n.t("或点击选择 · 仅支持 .md / .txt · 最多 10 份"),
                color = Muted,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
fun PickedFileList(
    files: List<SettingFile>,
    onRemove: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        files.forEachIndexed { index, file ->
            FileRow(
                name = file.name,
                chars = file.content.length,
                onRemove = { onRemove(index) },
                removeTag = "remove-file-$index",
            )
        }
    }
}

@Composable
fun FileRow(
    name: String,
    chars: Int,
    onRemove: () -> Unit,
    removeTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CardA)
            .border(1.dp, Line, RoundedCornerShape(10.dp))
            .padding(start = 11.dp, end = 2.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(
                text = name,
                color = Ink2,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = I18n.t("{count} 字", "count" to I18n.formatNumber(chars)),
                color = Muted,
                fontSize = 11.sp,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = I18n.t("删除"),
                tint = Muted,
                modifier = Modifier
                    .size(18.dp)
                    .let { if (removeTag != null) it.testTag(removeTag) else it },
            )
        }
    }
}

@Composable
fun CharacterFilesCount(
    files: List<SettingFile>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = I18n.t(
                "{count} 份设定文件 · 共 {chars} 字",
                "count" to files.size,
                "chars" to I18n.formatNumber(files.sumOf { it.content.length }),
            ),
            color = Muted,
            fontSize = 11.5.sp,
        )
    }
}

@Composable
fun StatusPill(status: String) {
    val bg = when (status) {
        "running" -> VermilionSoft
        "completed" -> JadeSoft
        "paused" -> WarningSoft
        else -> Paper
    }
    val fg = when (status) {
        "running" -> VermilionDeep
        "completed" -> Success
        "paused" -> Warning
        else -> Ink3
    }
    val label = I18n.t(
        when (status) {
            "running" -> "生成中"
            "completed" -> "已完成"
            "paused" -> "已暂停"
            else -> "已停止"
        },
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(fg),
        )
        Spacer(Modifier.width(6.dp))
        Text(label, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun StatusDot(status: String) {
    val color = when (status) {
        "running" -> Vermilion
        "completed" -> Success
        "paused" -> Warning
        else -> Faint
    }
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun DeleteIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = if (testTag != null) modifier.testTag(testTag) else modifier,
    ) {
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = contentDescription,
            tint = if (enabled) Muted else Line,
            modifier = Modifier.size(18.dp),
        )
    }
}
