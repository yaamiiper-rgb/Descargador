package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SleekColorScheme = lightColorScheme(
    primary = SleekPurplePrimary,
    onPrimary = Color.White,
    secondary = SleekDarkPurpleText,
    onSecondary = Color.White,
    background = SleekBg,
    onBackground = SleekTextPrimary,
    surface = SleekPurpleLightBg,
    onSurface = SleekTextPrimary,
    outline = SleekLightGreyBorder,
    error = ErrorRed,
    onError = Color.White
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false, // Sleek interface is light theme by default as specified in design html
    content: @Composable () -> Unit
) {
    // We apply our premium light-first Sleek style
    val colorScheme = SleekColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
