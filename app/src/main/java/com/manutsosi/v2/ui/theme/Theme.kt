package com.manutsosi.v2.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ChartUp = Color(0xFF22D65B)
val ChartDown = Color(0xFFFF4141)
val ChartLevel = Color(0xFF5EC8FF)
val ChartTarget = Color(0xFF63E68B)
val ChartStop = Color(0xFFFF5A5A)
val FrameGray = Color(0xFF343434)
val MutedGray = Color(0xFFA8A8A8)
val PanelBlack = Color(0xFF0A0A0A)

private val AppColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    secondary = Color(0xFFCDCDCD),
    onSecondary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = PanelBlack,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF151515),
    onSurfaceVariant = Color(0xFFE2E2E2),
    outline = Color(0xFF666666),
    error = ChartDown,
    onError = Color.Black
)

private val MonoTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 28.sp, letterSpacing = 1.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 24.sp, letterSpacing = 0.8.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 19.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 0.4.sp)
)

@Composable
fun ManutSosiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColors,
        typography = MonoTypography,
        content = content
    )
}
