package com.pulseaudio.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object PulseColors {
    val Background = Color(0xFF090C12)
    val Surface = Color(0xFF111622)
    val SurfaceElevated = Color(0xFF182032)
    val SurfaceCard = Color(0xFF151C2B)
    val Accent = Color(0xFF2DD4BF)       // Electric Teal
    val AccentSecondary = Color(0xFF38BDF8) // Sky Cyan
    val AccentSoft = Color(0x1F2DD4BF)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val Divider = Color(0x1FFFFFFF)
    val Danger = Color(0xFFF87171)
    val Favorite = Color(0xFFFB7185)
}

private val PulseDarkColorScheme = darkColorScheme(
    primary = PulseColors.Accent,
    onPrimary = Color(0xFF042F2E),
    secondary = PulseColors.AccentSecondary,
    onSecondary = Color(0xFF082F49),
    background = PulseColors.Background,
    onBackground = PulseColors.TextPrimary,
    surface = PulseColors.Surface,
    onSurface = PulseColors.TextPrimary,
    surfaceVariant = PulseColors.SurfaceElevated,
    onSurfaceVariant = PulseColors.TextSecondary,
    outline = PulseColors.Divider,
    error = PulseColors.Danger
)

private val PulseTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = PulseColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
        color = PulseColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = PulseColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = PulseColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = PulseColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        color = PulseColors.TextMuted
    )
)

@Composable
fun PulseAudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PulseDarkColorScheme,
        typography = PulseTypography,
        content = content
    )
}
