package com.hamed.hamedos.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** HamedOS identity colours (hamedos-identity/05-design-system). */
object HosColors {
    val Primary = Color(0xFF25C7B7)
    val PrimaryMuted = Color(0xFF164A45)
    val Background = Color(0xFF0B1014)
    val Surface = Color(0xFF121B21)
    val SurfaceElevated = Color(0xFF18242C)
    val TextPrimary = Color(0xFFF2F6F7)
    val TextSecondary = Color(0xFF9FB0B8)
    val Border = Color(0xFF22313B)
    // Status colours from design/DESIGN_SYSTEM.md (not in the identity package).
    val Warning = Color(0xFFF2B85B)
    val Error = Color(0xFFF16D72)
    val Success = Color(0xFF55C995)
}

/** Identity dimensions (dimens.xml). */
object HosDimens {
    val RadiusCard = 16.dp
    val RadiusPill = 12.dp
    val ScreenPadding = 20.dp
    val TouchMin = 48.dp
}

private val HosColorScheme = darkColorScheme(
    primary = HosColors.Primary,
    onPrimary = HosColors.Background,
    primaryContainer = HosColors.PrimaryMuted,
    onPrimaryContainer = HosColors.TextPrimary,
    secondaryContainer = HosColors.PrimaryMuted,
    onSecondaryContainer = HosColors.TextPrimary,
    background = HosColors.Background,
    onBackground = HosColors.TextPrimary,
    surface = HosColors.Surface,
    onSurface = HosColors.TextPrimary,
    surfaceVariant = HosColors.SurfaceElevated,
    onSurfaceVariant = HosColors.TextSecondary,
    surfaceContainer = HosColors.Surface,
    outline = HosColors.Border,
    outlineVariant = HosColors.Border,
    error = HosColors.Error,
    onError = HosColors.Background,
)

private val HosShapes = Shapes(
    small = RoundedCornerShape(HosDimens.RadiusPill),
    medium = RoundedCornerShape(HosDimens.RadiusPill),
    large = RoundedCornerShape(HosDimens.RadiusCard),
)

@Composable
fun HamedOSTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = HosColorScheme, shapes = HosShapes, content = content)
}
