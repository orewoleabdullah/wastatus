package com.abdullah.wastatus.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val WhatsAppDarkColorScheme = darkColorScheme(
    primary = WhatsAppGreen,
    onPrimary = DarkBackground,
    primaryContainer = DarkHeaderSurface,
    onPrimaryContainer = DarkTextPrimary,
    secondary = WhatsAppTealDark,
    onSecondary = DarkTextPrimary,
    tertiary = WhatsAppCheckBlue,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkHeaderSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkDivider
)

private val WhatsAppLightColorScheme = lightColorScheme(
    primary = WhatsAppHeaderTealLight,
    onPrimary = LightBackground,
    primaryContainer = WhatsAppHeaderTealLight,
    onPrimaryContainer = LightBackground,
    secondary = WhatsAppTealAccent,
    onSecondary = LightBackground,
    tertiary = WhatsAppGreen,
    background = LightSurfaceVariant,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightWarmCard,
    onSurfaceVariant = LightTextSecondary,
    outline = LightDivider
)

@Composable
fun WaStatusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) WhatsAppDarkColorScheme else WhatsAppLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
