package com.roleplaystudio.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF1D1C18)
val Ink2 = Color(0xFF343029)
val Ink3 = Color(0xFF544D42)
val Muted = Color(0xFF81786B)
val Faint = Color(0xFFA69C8C)
val White = Color(0xFFFFFFFF)
val Paper = Color(0xFFFAF6EE)
val Cream = Color(0xFFF6F0E3)
val CardA = Color(0xFFFFFAF2)
val CardB = Color(0xFFEDF4EF)
val Line = Color(0xFFE7E1D6)
val LineStrong = Color(0xFFD4CCBD)
val Pine = Color(0xFF1B2722)
val Vermilion = Color(0xFFB24A30)
val VermilionDeep = Color(0xFF8E3520)
val VermilionSoft = Color(0xFFF8E7DF)
val Jade = Color(0xFF3F6B5D)
val JadeDeep = Color(0xFF2C5448)
val JadeSoft = Color(0xFFE8F0E8)
val Success = Color(0xFF3F6C50)
val Warning = Color(0xFF8A5A1E)
val WarningSoft = Color(0xFFF5EAD7)
val Danger = Color(0xFFA33D2D)

private val RoleplayColors = lightColorScheme(
    primary = Vermilion,
    onPrimary = White,
    primaryContainer = VermilionSoft,
    onPrimaryContainer = VermilionDeep,
    secondary = Jade,
    onSecondary = White,
    secondaryContainer = JadeSoft,
    onSecondaryContainer = JadeDeep,
    background = White,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = Paper,
    onSurfaceVariant = Ink3,
    outline = LineStrong,
    outlineVariant = Line,
    error = Danger,
    onError = White,
    errorContainer = Color(0xFFF8E3DE),
    onErrorContainer = Danger,
    surfaceContainer = Paper,
    surfaceContainerLow = Color(0xFFFFFCF7),
    surfaceContainerHigh = Color(0xFFF4EEE2),
    surfaceContainerHighest = Color(0xFFEFE8DB),
)

private fun serif(weight: FontWeight, size: Int, lineHeight: Int, spacing: Double = 0.0): TextStyle =
    TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = spacing.sp,
        color = Ink,
    )

private val RoleplayTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = FontFamily.Serif),
        displayMedium = serif(FontWeight.SemiBold, 36, 45),
        displaySmall = serif(FontWeight.SemiBold, 30, 39),
        headlineLarge = serif(FontWeight.SemiBold, 30, 38),
        headlineMedium = serif(FontWeight.SemiBold, 25, 33),
        headlineSmall = serif(FontWeight.SemiBold, 21, 29),
        titleLarge = serif(FontWeight.SemiBold, 20, 28),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 15.sp, lineHeight = 24.sp, color = Ink),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp, color = Ink2),
        bodySmall = base.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp, color = Muted),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp),
        labelSmall = base.labelSmall.copy(fontSize = 11.sp),
    )
}

private val RoleplayShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun RoleplayTheme(content: @Composable () -> Unit) {
    // The web app deliberately stays in its light editorial palette.
    @Suppress("UNUSED_VARIABLE")
    val ignoredDarkMode = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = RoleplayColors,
        typography = RoleplayTypography,
        shapes = RoleplayShapes,
        content = content,
    )
}
