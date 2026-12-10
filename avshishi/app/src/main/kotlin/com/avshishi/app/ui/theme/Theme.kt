package com.avshishi.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

object AvColors {
    val Background = Color(0xFF070B14)
    val Surface = Color(0xFF0F1624)
    val SurfaceHigh = Color(0xFF162033)
    val Outline = Color(0xFF26324A)
    val Accent = Color(0xFF4FD8EB)
    val AccentDim = Color(0xFF1C5763)
    val Approval = Color(0xFFF2B84B)
    val Danger = Color(0xFFFF6B6B)
    val Ok = Color(0xFF5BD68A)
    val Text = Color(0xFFE6EDF7)
    val TextDim = Color(0xFF8D9AB3)
}

private val scheme = darkColorScheme(
    primary = AvColors.Accent,
    onPrimary = Color(0xFF00242B),
    primaryContainer = AvColors.AccentDim,
    onPrimaryContainer = AvColors.Text,
    secondary = AvColors.Approval,
    onSecondary = Color(0xFF2B1D00),
    background = AvColors.Background,
    onBackground = AvColors.Text,
    surface = AvColors.Surface,
    onSurface = AvColors.Text,
    surfaceVariant = AvColors.SurfaceHigh,
    onSurfaceVariant = AvColors.TextDim,
    surfaceContainer = AvColors.Surface,
    surfaceContainerHigh = AvColors.SurfaceHigh,
    surfaceContainerHighest = AvColors.SurfaceHigh,
    outline = AvColors.Outline,
    outlineVariant = AvColors.Outline,
    error = AvColors.Danger,
)

private val typography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
)

/** Hebrew first: the whole app is laid out right-to-left. */
@Composable
fun AvshishiTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
