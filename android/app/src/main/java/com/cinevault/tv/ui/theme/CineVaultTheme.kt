package com.cinevault.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val CineObsidian = Color(0xFF000000)
val CineCard = Color(0xFF141414)
val CineSurface = Color(0xFF1F1F1F)
val CineAccentRed = Color(0xFFE50914)
val CineRedMuted = Color(0x26E50914)
val CineCrispWhite = Color(0xFFFFFFFF)
val CineTextPrimary = Color(0xFFFFFFFF)
val CineTextSecondary = Color(0xFFB3B3B3)
val CineBorder = Color(0x1FFFFFFF)

private val CineVaultDarkScheme = darkColorScheme(
    primary = CineAccentRed,
    onPrimary = CineCrispWhite,
    secondary = CineCrispWhite,
    onSecondary = CineObsidian,
    background = CineObsidian,
    onBackground = CineTextPrimary,
    surface = CineCard,
    onSurface = CineTextPrimary,
    surfaceVariant = CineSurface,
    onSurfaceVariant = CineTextSecondary,
    error = Color(0xFFCF6679)
)

private val CineVaultMaterial3DarkScheme = androidx.compose.material3.darkColorScheme(
    primary = CineAccentRed,
    onPrimary = CineCrispWhite,
    secondary = CineCrispWhite,
    onSecondary = CineObsidian,
    background = CineObsidian,
    onBackground = CineTextPrimary,
    surface = CineCard,
    onSurface = CineTextPrimary,
    surfaceVariant = CineSurface,
    onSurfaceVariant = CineTextSecondary,
    error = Color(0xFFCF6679)
)

@Composable
fun CineVaultTVTheme(content: @Composable () -> Unit) {
    androidx.compose.material3.MaterialTheme(
        colorScheme = CineVaultMaterial3DarkScheme
    ) {
        MaterialTheme(
            colorScheme = CineVaultDarkScheme,
            content = content
        )
    }
}
