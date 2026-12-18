package com.daygrid.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F4F1),
    surfaceContainer = Color(0xFFE4F0E9),
    surfaceContainerHigh = Color(0xFFDCE9E0),
    surfaceContainerHighest = Color(0xFFCFE0D4),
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
    surfaceContainerLowest = Color(0xFF0A0F0C),
    surfaceContainerLow = Color(0xFF141B17),
    surfaceContainer = Color(0xFF1B2620),
    surfaceContainerHigh = Color(0xFF233129),
    surfaceContainerHighest = Color(0xFF2C3D34),
    outline = Color(0xFF2C3D34),
    outlineVariant = Color(0xFF2C3D34),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3D0E0A)
)

/** DayGrid typography: tightened headlines, roomy body copy. */
private val DayGridTypography = Typography(
    displayMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold, fontSize = 44.sp,
        lineHeight = 48.sp, letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold, fontSize = 28.sp,
        lineHeight = 34.sp, letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold, fontSize = 22.sp,
        lineHeight = 28.sp, letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp
    ),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

/** DayGrid shape scale: consistent corner radii across components. */
private val DayGridShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/** Spacing tokens (dp) — use via MaterialTheme-adjacent constants. */
object DayGridSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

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
        typography = DayGridTypography,
        shapes = DayGridShapes,
        content = content
    )
}

val InkColor: Color get() = Ink
val InkSoftColor: Color get() = InkSoft
