package com.zenkit.clock.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ColorOS-inspired big-radius shapes. */
val ClockCardShape = RoundedCornerShape(26.dp)
val ClockLargeShape = RoundedCornerShape(30.dp)
val ClockSmallShape = RoundedCornerShape(16.dp)
val ClockPillShape = RoundedCornerShape(percent = 50)

/**
 * Extra semantic colors that Material 3's [androidx.compose.material3.ColorScheme] has no slot for
 * (canvas gradient, card border, nav capsule, progress track, dial face tint ...).
 */
@Immutable
data class ClockPalette(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val card: Color,
    val cardBorder: Color,
    val mutedText: Color,
    val divider: Color,
    val track: Color,
    val navContainer: Color,
    val navBorder: Color,
    val navSelectedContainer: Color,
    val navShadow: Color,
    val dialFaceEdge: Color,
    val dialHalo: Color,
    val editorField: Color,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E6BE6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE1EBFF),
    onPrimaryContainer = Color(0xFF0D2C6B),
    secondary = Color(0xFF4C82F0),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F3F6),
    onBackground = Color(0xFF121418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121418),
    surfaceVariant = Color(0xFFF2F4F7),
    onSurfaceVariant = Color(0xFF6C7280),
    outline = Color(0xFFD9DCE3),
    outlineVariant = Color(0xFFEAECF0),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
    // Explicit surface roles so no Material default (baseline purple-grey) leaks into any widget.
    surfaceTint = Color(0xFF2E6BE6),
    inverseSurface = Color(0xFF2B2F37),
    inverseOnSurface = Color(0xFFF2F3F6),
    inversePrimary = Color(0xFF79A2FF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE6E8EE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFBFC),
    surfaceContainer = Color(0xFFF5F6F9),
    surfaceContainerHigh = Color(0xFFEFF1F5),
    surfaceContainerHighest = Color(0xFFE9ECF1),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF79A2FF),
    onPrimary = Color(0xFF0A1B3F),
    primaryContainer = Color(0xFF1C3059),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = Color(0xFF8FB0FF),
    onSecondary = Color(0xFF0A1B3F),
    background = Color(0xFF0D0F13),
    onBackground = Color(0xFFF2F3F6),
    surface = Color(0xFF17191F),
    onSurface = Color(0xFFF2F3F6),
    surfaceVariant = Color(0xFF22252D),
    onSurfaceVariant = Color(0xFF9AA0AC),
    outline = Color(0xFF3A3F4B),
    outlineVariant = Color(0xFF262A33),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
    surfaceTint = Color(0xFF79A2FF),
    inverseSurface = Color(0xFFE6E8EE),
    inverseOnSurface = Color(0xFF17191F),
    inversePrimary = Color(0xFF2E6BE6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A2E38),
    surfaceDim = Color(0xFF0B0D11),
    surfaceContainerLowest = Color(0xFF0A0C10),
    surfaceContainerLow = Color(0xFF14161B),
    surfaceContainer = Color(0xFF17191F),
    surfaceContainerHigh = Color(0xFF1E2128),
    surfaceContainerHighest = Color(0xFF262A33),
)

private val LightPalette = ClockPalette(
    isDark = false,
    backgroundTop = Color(0xFFF7F8FA),
    backgroundBottom = Color(0xFFEDEFF3),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0x00000000),
    mutedText = Color(0x99121418),
    divider = Color(0xFFEDEFF3),
    track = Color(0x14121418),
    navContainer = Color(0xFFFFFFFF),
    navBorder = Color(0x00000000),
    navSelectedContainer = Color(0x1F2E6BE6),
    navShadow = Color(0x1A0B1B3F),
    dialFaceEdge = Color(0xFFE9F0FE),
    dialHalo = Color(0x0F2E6BE6),
    editorField = Color(0xFFF5F6F9),
)

private val DarkPalette = ClockPalette(
    isDark = true,
    backgroundTop = Color(0xFF101217),
    backgroundBottom = Color(0xFF08090C),
    card = Color(0xFF17191F),
    cardBorder = Color(0xFF262A33),
    mutedText = Color(0x99A3A9B5),
    divider = Color(0xFF242831),
    track = Color(0x1FFFFFFF),
    navContainer = Color(0xFF1B1E25),
    navBorder = Color(0xFF2A2E38),
    navSelectedContainer = Color(0x3379A2FF),
    navShadow = Color(0x00000000),
    dialFaceEdge = Color(0xFF17243F),
    dialHalo = Color(0x1479A2FF),
    editorField = Color(0xFF1E2128),
)

/** Type scale tuned for Chinese UI copy; big clock digits use [com.zenkit.clock.ui.clockDigitsStyle]. */
private val ClockTypography = Typography(
    headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.5.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium),
)

private val ClockShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = ClockCardShape,
    extraLarge = ClockLargeShape,
)

/** App-wide Material 3 theme: soft gray-blue canvas, white large-radius cards, blue accent. */
@Composable
fun ClockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        darkTheme && pureBlack -> PureBlackColors
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    val palette = when {
        darkTheme && pureBlack -> PureBlackPalette
        darkTheme -> DarkPalette
        else -> LightPalette
    }
    CompositionLocalProvider(LocalClockPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = ClockShapes,
            typography = ClockTypography,
            content = content,
        )
    }
}

private val PureBlackColors = DarkColors.copy(
    background = Color.Black,
    surface = Color(0xFF0A0A0A),
    surfaceDim = Color.Black,
    surfaceBright = Color(0xFF1A1A1A),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF060606),
    surfaceContainer = Color(0xFF0A0A0A),
    surfaceContainerHigh = Color(0xFF101010),
    surfaceContainerHighest = Color(0xFF161616),
    surfaceVariant = Color(0xFF121212),
    outlineVariant = Color(0xFF1E1E1E),
)

private val PureBlackPalette = DarkPalette.copy(
    backgroundTop = Color.Black,
    backgroundBottom = Color.Black,
    card = Color(0xFF0C0C0C),
    cardBorder = Color(0xFF1C1C1C),
    divider = Color(0xFF1A1A1A),
    navContainer = Color(0xFF0E0E0E),
    navBorder = Color(0xFF222222),
    editorField = Color(0xFF121212),
    dialFaceEdge = Color(0xFF101010),
)

val LocalClockPalette = staticCompositionLocalOf { LightPalette }

/** Access point for the extra [ClockPalette] tokens: `ClockDesign.palette.track`. */
object ClockDesign {
    val palette: ClockPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalClockPalette.current
}
