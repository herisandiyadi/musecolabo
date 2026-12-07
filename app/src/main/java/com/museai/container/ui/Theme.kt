package com.museai.container.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Palet gelap Stack (v1.8.1): tema yang sama dengan Stack v1.1.3+ —
 * navy gelap (#0E1821), kartu #16222E, aksen teal terang #10E0C0.
 * Menggantikan palet terang Neo-Bento (Canvas Cream) sebelumnya.
 *
 * Dark-only by design (R-21): multi-tabbed container untuk WebView
 * dengan sesi panjang. Mata user sudah di layar lama, dark = less fatigue.
 * Alternatif light tidak ditawarkan karena tidak sesuai use case.
 */
object MuseColors {
    // === Core surfaces: premium navy / charcoal base ===
    val CanvasBg = Color(0xFF0B1118)
    val SurfaceWhite = Color(0xFF141E2A)
    val SurfaceSand = Color(0xFF1A2635)
    val SurfaceRaised = Color(0xFF1F2C3C)
    val Ink = Color(0xFFECF3F7)

    val TextPrimary = Color(0xFFECF3F7)
    val TextSecondary = Color(0xFF9FB4C2)
    val TextMuted = Color(0xFF6E8596)

    // === Primary accent: restrained teal ===
    val Teal = Color(0xFF2DD4BF)
    val TealDeep = Color(0xFF14B8A6)
    val TealSoft = Color(0xFF123F3A)
    val TealBg = Color(0xFF0D2A28)
    val TealInk = Color(0xFF7FE7D7)
    /** Dark ink readable on top of bright teal. */
    val OnTeal = Color(0xFF052723)
    /** Dark ink readable on amber warning surfaces. */
    val OnYellow = Color(0xFF2A1F00)

    // === Warning / highlight: muted amber, used sparingly ===
    val Yellow = Color(0xFFD4A24A)
    val YellowSoft = Color(0xFF2F2614)
    val YellowBg = Color(0xFF231C0F)
    val YellowInk = Color(0xFFE8C77E)

    // === Danger / offline: desaturated coral ===
    val Pink = Color(0xFFE5506A)
    val PinkSoft = Color(0xFF2D1821)
    val PinkBg = Color(0xFF221319)
    val PinkDeep = Color(0xFFF08199)

    // === Info / neutral accent: cool steel-blue (replaces saturated violet) ===
    val Lavender = Color(0xFF8AA3C4)
    val LavenderSoft = Color(0xFF1C2838)
    val LavenderBg = Color(0xFF17212F)
    val LavenderDeep = Color(0xFFB4C6DF)

    // === Secondary accent: warm sand (replaces saturated orange) ===
    val Orange = Color(0xFFC9995F)
    val OrangeSoft = Color(0xFF2B2314)
    val OrangeBg = Color(0xFF221B10)
    val OrangeInk = Color(0xFFE5BE87)

    val BorderSubtle = Color(0xFF223040)
    val BorderStrong = Color(0xFF2F4256)

    // Workspace controls share the same navy / teal design language.
    val ObsidianBg = Color(0xFF070C12)
    val SurfaceGlass = Color(0xF2111924)
    val SurfaceElevated = Color(0xFF182330)
    val MintPrimary = Teal
    val MintBright = TealInk
    val InkOnMint = OnTeal
    val WorkspaceTextPrimary = TextPrimary
    val WorkspaceTextSecondary = TextSecondary
    val WorkspaceTextMuted = TextMuted
    val WorkspaceBorder = Color(0x332DD4BF)

    val StatusActive = Teal
    val StatusNew = Yellow
    val DangerRed = Color(0xFFE5506A)
    val DangerInk = Color(0xFFFF8FA3)
}

private val MuseDarkColorScheme = darkColorScheme(
    primary = MuseColors.Teal,
    onPrimary = MuseColors.OnTeal,
    primaryContainer = MuseColors.TealBg,
    onPrimaryContainer = MuseColors.TealInk,
    secondary = MuseColors.Yellow,
    onSecondary = MuseColors.OnYellow,
    background = MuseColors.CanvasBg,
    onBackground = MuseColors.TextPrimary,
    surface = MuseColors.SurfaceWhite,
    onSurface = MuseColors.TextPrimary,
    surfaceVariant = MuseColors.SurfaceSand,
    onSurfaceVariant = MuseColors.TextSecondary,
    outline = MuseColors.BorderSubtle,
    error = MuseColors.DangerRed,
    onError = Color.White
)

/**
 * Design system shapes — gunakan token ini, jangan hardcode radius (R-11).
 */
object MuseShapes {
    val cardLarge = RoundedCornerShape(20.dp)
    val cardMedium = RoundedCornerShape(14.dp)
    val cardSmall = RoundedCornerShape(10.dp)
    val chip = RoundedCornerShape(8.dp)
    // CircleShape untuk pill/FAB — import dari foundation.shape
}

val MuseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.8).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun MuseVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MuseDarkColorScheme,
        typography = MuseTypography,
        content = content
    )
}

@Composable
fun MonitorCanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg),
        content = content
    )
}

/**
 * Card utama — flat by default (R-12). Gunakan shadowElevation hanya
 * untuk focal point: header card, modal, FAB. Hierarki via border + tone.
 */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    shape: Shape = MuseShapes.cardLarge,
    containerColor: Color = MuseColors.SurfaceWhite,
    borderColor: Color = MuseColors.BorderSubtle,
    borderWidth: Dp = 1.dp,
    shadowElevation: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = shadowElevation,
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = shadowElevation,
            content = content
        )
    }
}
