package com.example.comexempletvremote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RemoteDarkColorScheme = darkColorScheme(
    primary = RemoteColors.Accent,
    background = RemoteColors.Background,
    surface = RemoteColors.Card,
    error = RemoteColors.Red,
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun TvRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RemoteDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
