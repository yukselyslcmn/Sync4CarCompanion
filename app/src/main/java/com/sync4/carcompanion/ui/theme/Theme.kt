package com.sync4.carcompanion.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Obsidian Carbon, Electric Copper ve Cyber Emerald modern kokpit renk şeması
private val Sync4DarkColors = darkColorScheme(
    primary = Color(0xFFFF6B35),
    onPrimary = Color(0xFF1A0900),
    primaryContainer = Color(0xFF3A1D12),
    onPrimaryContainer = Color(0xFFFFDDD0),
    secondary = Color(0xFF10D9A3),
    onSecondary = Color(0xFF00241A),
    secondaryContainer = Color(0xFF0E2F28),
    onSecondaryContainer = Color(0xFFC2FBEF),
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF1C0E3E),
    background = Color(0xFF0A0B0F),
    onBackground = Color(0xFFF3F5F9),
    surface = Color(0xFF13161E),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B202C),
    onSurfaceVariant = Color(0xFF94A0B8),
    outline = Color(0xFF333B4D),
    outlineVariant = Color(0xFF232936),
    error = Color(0xFFFF4D6D),
    onError = Color.White
)

private val Sync4LightColors = lightColorScheme(
    primary = Color(0xFFE0521F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5DA),
    onPrimaryContainer = Color(0xFF3D1200),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF022C22),
    tertiary = Color(0xFF7C3AED),
    background = Color(0xFFF7F8FB),
    onBackground = Color(0xFF0F131A),
    surface = Color.White,
    onSurface = Color(0xFF0F131A),
    surfaceVariant = Color(0xFFE8ECF4),
    onSurfaceVariant = Color(0xFF4B5568),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

@Composable
fun Sync4CarCompanionTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) Sync4DarkColors else Sync4LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
