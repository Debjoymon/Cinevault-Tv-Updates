package com.cinevault.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val CineObsidian = Color(0xFF07070A)
val CineCard = Color(0xFF0E0E13)
val CineSurface = Color(0xFF15151C)
val CineGold = Color(0xFFD4AF63)
val CineGoldMuted = Color(0x26D4AF63)
val CineTextPrimary = Color(0xFFF4F1EA)
val CineTextSecondary = Color(0xFFA6A095)
val CineBorder = Color(0x14FFFFFF)

private val CineVaultDarkScheme = darkColorScheme(
    primary = CineGold,
    onPrimary = CineObsidian,
    secondary = CineGold,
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
        colorScheme = androidx.compose.material3.darkColorScheme(
            primary = CineGold,
            onPrimary = CineObsidian,
            secondary = CineGold,
            onSecondary = CineObsidian,
            background = CineObsidian,
            onBackground = CineTextPrimary,
            surface = CineCard,
            onSurface = CineTextPrimary,
            surfaceVariant = CineSurface,
            onSurfaceVariant = CineTextSecondary,
            error = Color(0xFFCF6679)
        )
    ) {
        MaterialTheme(
            colorScheme = CineVaultDarkScheme,
            content = content
        )
    }
}
