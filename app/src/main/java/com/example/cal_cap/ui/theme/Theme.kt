package com.example.cal_cap.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = lightColorScheme(
    primary = Green,
    inversePrimary = GreenLight, // 안내 창의 "실행 취소"
    onPrimary = Color.White,
    primaryContainer = GreenLight,
    onPrimaryContainer = GreenDark,
    secondary = Green,
    secondaryContainer = GreenLight,
    onSecondaryContainer = GreenDark,
    background = Background,
    surface = Background,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    surfaceVariant = Color(0xFFE6EDE9),
    onSurfaceVariant = Color(0xFF55635C),
    error = Over,
)

@Composable
fun Cal_capTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Typography, content = content)
}
