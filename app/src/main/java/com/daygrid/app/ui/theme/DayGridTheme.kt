package com.daygrid.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// DayGrid brand palette — mirrors res/values/colors.xml and the website identity.
private val BrandGreen = Color(0xFF157347)
private val BrandGreenDark = Color(0xFF0E5A37)
private val BrandGreenDeep = Color(0xFF10231A)
private val BrandAmber = Color(0xFFE8A33D)
private val Paper = Color(0xFFF8F9F7)
private val Ink = Color(0xFF14201A)
private val InkSoft = Color(0xFF2C3A33)
private val Muted = Color(0xFF5B6B62)
private val Line = Color(0xFFE0E6E1)
private val ErrorRed = Color(0xFFC0362C)

private val LightScheme = lightColorScheme(
    primary = BrandGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4F0E9),
    onPrimaryContainer = BrandGreenDeep,
    secondary = BrandAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFF3E0),
    onSecondaryContainer = Color(0xFF6B4A12),
    tertiary = BrandGreenDark,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF0F2F1),
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Line,
    error = ErrorRed,
    onError = Color.White
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF4CAF82),
    onPrimary = BrandGreenDeep,
    primaryContainer = Color(0xFF1B4332),
    onPrimaryContainer = Color(0xFFD3EDDE),
    secondary = BrandAmber,
    onSecondary = Color(0xFF3A2A08),
    secondaryContainer = Color(0xFF5C4517),
    onSecondaryContainer = Color(0xFFFFE3B3),
    tertiary = Color(0xFF8FD0AB),
    onTertiary = BrandGreenDeep,
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFE6EFE9),
    surface = Color(0xFF17211C),
    onSurface = Color(0xFFE6EFE9),
    surfaceVariant = Color(0xFF223029),
    onSurfaceVariant = Color(0xFF9DB4A6),
    outline = Color(0xFF2C3D34),
    outlineVariant = Color(0xFF2C3D34),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3D0E0A)
)

/**
 * DayGrid theme. [darkTheme] null = follow system. Settings screen writes
 * 0=system, 1=light, 2=dark; MainActivity maps it to this parameter.
 */
@Composable
fun DayGridTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit
) {
    val useDark = darkTheme ?: isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (useDark) DarkScheme else LightScheme,
        content = content
    )
}

val InkColor: Color get() = Ink
val InkSoftColor: Color get() = InkSoft
