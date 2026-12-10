package com.museai.container.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Sistem warna ganda (Dark & Light) MuseColabo — memakai hierarki permukaan arsitektural,
 * garis tepi 1dp presisi, dan kontras WCAG AA+ di kedua mode tanpa dekorasi berlebihan.
 */
object MuseColors {
    var isDark by mutableStateOf(true)
        internal set

    // === Core surfaces ===
    val CanvasBg: Color
        get() = if (isDark) Color(0xFF0A0F15) else Color(0xFFF4F7FA)
    val SurfaceWhite: Color
        get() = if (isDark) Color(0xFF111922) else Color(0xFFFFFFFF)
    val SurfaceSand: Color
        get() = if (isDark) Color(0xFF17222E) else Color(0xFFEEF2F6)
    val SurfaceRaised: Color
        get() = if (isDark) Color(0xFF1D2A39) else Color(0xFFE4EBF3)
    val SurfaceMenu: Color
        get() = if (isDark) Color(0xFF1D2A39) else Color(0xFFFFFFFF)
    val Ink: Color
        get() = if (isDark) Color(0xFFEDF3F8) else Color(0xFF0F172A)

    val TextPrimary: Color
        get() = if (isDark) Color(0xFFEDF3F8) else Color(0xFF0F172A)
    val TextSecondary: Color
        get() = if (isDark) Color(0xFF9AB0C1) else Color(0xFF475569)
    val TextMuted: Color
        get() = if (isDark) Color(0xFF6B8194) else Color(0xFF64748B)

    // === Primary accent: precision teal ===
    val Teal: Color
        get() = if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    val TealDeep: Color
        get() = if (isDark) Color(0xFF14B8A6) else Color(0xFF0F766E)
    val TealSoft: Color
        get() = if (isDark) Color(0xFF153D39) else Color(0xFF99E2DA)
    val TealBg: Color
        get() = if (isDark) Color(0xFF0E2625) else Color(0xFFE6F7F5)
    val TealInk: Color
        get() = if (isDark) Color(0xFF88ECE0) else Color(0xFF0F766E)
    val OnTeal: Color
        get() = if (isDark) Color(0xFF04221E) else Color(0xFFFFFFFF)
    val OnYellow: Color
        get() = if (isDark) Color(0xFF231800) else Color(0xFFFFFFFF)
    val OnAccentAvatar: Color
        get() = if (isDark) Color(0xFF0A0F15) else Color(0xFFFFFFFF)

    // === Semantic warning: muted amber ===
    val Yellow: Color
        get() = if (isDark) Color(0xFFD9A441) else Color(0xFFD97706)
    val YellowSoft: Color
        get() = if (isDark) Color(0xFF332813) else Color(0xFFFCD34D)
    val YellowBg: Color
        get() = if (isDark) Color(0xFF221B0E) else Color(0xFFFEF3C7)
    val YellowInk: Color
        get() = if (isDark) Color(0xFFECC97A) else Color(0xFF92400E)

    // === Semantic danger / offline: desaturated coral ===
    val Pink: Color
        get() = if (isDark) Color(0xFFE5536D) else Color(0xFFE11D48)
    val PinkSoft: Color
        get() = if (isDark) Color(0xFF341A23) else Color(0xFFFECDD6)
    val PinkBg: Color
        get() = if (isDark) Color(0xFF231218) else Color(0xFFFFE4E8)
    val PinkDeep: Color
        get() = if (isDark) Color(0xFFF48DA0) else Color(0xFFBE123C)

    // === Secondary neutral info: cool slate-blue ===
    val Lavender: Color
        get() = if (isDark) Color(0xFF8AA3C4) else Color(0xFF475569)
    val LavenderSoft: Color
        get() = if (isDark) Color(0xFF1E2B3C) else Color(0xFFD5DFEB)
    val LavenderBg: Color
        get() = if (isDark) Color(0xFF15202D) else Color(0xFFEEF2F7)
    val LavenderDeep: Color
        get() = if (isDark) Color(0xFFB9CBE2) else Color(0xFF334155)

    // === Secondary warm accent: sand ===
    val Orange: Color
        get() = if (isDark) Color(0xFFC9995F) else Color(0xFFC27803)
    val OrangeSoft: Color
        get() = if (isDark) Color(0xFF2F2515) else Color(0xFFFDE68A)
    val OrangeBg: Color
        get() = if (isDark) Color(0xFF211A0F) else Color(0xFFFEF3C7)
    val OrangeInk: Color
        get() = if (isDark) Color(0xFFE5BE87) else Color(0xFF92400E)

    val BorderSubtle: Color
        get() = if (isDark) Color(0xFF1F2D3D) else Color(0xFFDCE4EC)
    val BorderStrong: Color
        get() = if (isDark) Color(0xFF2E4257) else Color(0xFFC2CFDC)

    // === WebView workspace floating HUD ===
    val ObsidianBg: Color
        get() = if (isDark) Color(0xFF070B10) else Color(0xFFF4F7FA)
    val SurfaceGlass: Color
        get() = if (isDark) Color(0xF2101822) else Color(0xF5FFFFFF)
    val SurfaceElevated: Color
        get() = if (isDark) Color(0xFF182432) else Color(0xFFF1F5F9)
    val MintPrimary: Color
        get() = Teal
    val MintBright: Color
        get() = TealInk
    val InkOnMint: Color
        get() = OnTeal
    val WorkspaceTextPrimary: Color
        get() = TextPrimary
    val WorkspaceTextSecondary: Color
        get() = TextSecondary
    val WorkspaceTextMuted: Color
        get() = TextMuted
    val WorkspaceBorder: Color
        get() = if (isDark) Color(0x382DD4BF) else Color(0xFFC8D6E4)

    val StatusActive: Color
        get() = Teal
    val StatusNew: Color
        get() = Yellow
    val DangerRed: Color
        get() = if (isDark) Color(0xFFE5536D) else Color(0xFFE11D48)
    val DangerInk: Color
        get() = if (isDark) Color(0xFFFF96A8) else Color(0xFFBE123C)
}

private val MuseDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF04221E),
    primaryContainer = Color(0xFF0E2625),
    onPrimaryContainer = Color(0xFF88ECE0),
    secondary = Color(0xFFB9CBE2),
    onSecondary = Color(0xFF0A0F15),
    secondaryContainer = Color(0xFF17222E),
    onSecondaryContainer = Color(0xFFEDF3F8),
    background = Color(0xFF0A0F15),
    onBackground = Color(0xFFEDF3F8),
    surface = Color(0xFF111922),
    onSurface = Color(0xFFEDF3F8),
    surfaceVariant = Color(0xFF17222E),
    onSurfaceVariant = Color(0xFF9AB0C1),
    outline = Color(0xFF1F2D3D),
    outlineVariant = Color(0xFF2E4257),
    error = Color(0xFFE5536D),
    onError = Color.White
)

private val MuseLightColorScheme = lightColorScheme(
    primary = Color(0xFF0D9488),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6F7F5),
    onPrimaryContainer = Color(0xFF0F766E),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEEF2F6),
    onSecondaryContainer = Color(0xFF0F172A),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFDCE4EC),
    outlineVariant = Color(0xFFC2CFDC),
    error = Color(0xFFE11D48),
    onError = Color.White
)

object MuseShapes {
    val cardLarge = RoundedCornerShape(16.dp)
    val cardMedium = RoundedCornerShape(12.dp)
    val cardSmall = RoundedCornerShape(10.dp)
    val chip = RoundedCornerShape(8.dp)
    val pill = CircleShape
    val sheetTop = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
}

val MuseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.7).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.35).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun MuseVaultTheme(
    darkTheme: Boolean = MuseColors.isDark,
    content: @Composable () -> Unit
) {
    MuseColors.isDark = darkTheme
    SideEffect {
        MuseColors.isDark = darkTheme
    }
    MaterialTheme(
        colorScheme = if (darkTheme) MuseDarkColorScheme else MuseLightColorScheme,
        typography = MuseTypography,
        content = content
    )
}

val LocalMuseWallpaper = compositionLocalOf<Pair<WallpaperState, ImageBitmap?>> {
    WallpaperState() to null
}

@Composable
fun MonitorCanvasBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val (wallpaperState, customBitmap) = LocalMuseWallpaper.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MuseColors.CanvasBg)
    ) {
        WallpaperBackdropLayer(
            wallpaperState = wallpaperState,
            customBitmap = customBitmap,
            isDark = MuseColors.isDark
        )
        content()
    }
}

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MusePageHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    telemetry: HomeTelemetry? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val adaptive = LocalMuseAdaptive.current
    val pulseAlpha by animateFloatAsState(
        targetValue = if (telemetry?.isProbing == true) 1f else 0.78f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "header_status_alpha"
    )

    val statusDotColor = when {
        telemetry == null -> null
        telemetry.isProbing -> MuseColors.Yellow
        telemetry.museOnline == true && telemetry.proxyFallbackDirect -> MuseColors.Yellow
        telemetry.museOnline == true -> MuseColors.Teal
        telemetry.museOnline == false -> MuseColors.DangerRed
        else -> MuseColors.TextMuted
    }

    val statusLabel = when {
        telemetry == null -> null
        telemetry.isProbing -> "Menyinkronkan…"
        telemetry.museOnline == true && telemetry.proxyFallbackDirect -> "Online · Direct (Proxy gagal)"
        telemetry.museOnline == true -> telemetry.museLatencyMs?.let { "Online · ${it} ms" } ?: "Online"
        telemetry.museOnline == false -> "Offline"
        else -> null
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = if (adaptive.isSmallPhone) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                    color = MuseColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (statusDotColor != null && statusLabel != null) {
                    Surface(
                        shape = MuseShapes.pill,
                        color = MuseColors.SurfaceWhite,
                        border = BorderStroke(1.dp, MuseColors.BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .graphicsLayer { alpha = pulseAlpha }
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MuseColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (telemetry != null && (telemetry.publicIp != null || telemetry.isProbing)) {
                Surface(
                    shape = MuseShapes.pill,
                    color = if (telemetry.isUsingProxy) MuseColors.TealBg else MuseColors.SurfaceWhite,
                    border = BorderStroke(
                        1.dp,
                        if (telemetry.isUsingProxy) MuseColors.TealSoft else MuseColors.BorderSubtle
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val ip = telemetry.publicIp
                        if (ip != null) {
                            val flag = countryCodeToFlagEmoji(telemetry.publicCountryCode)
                            val countryText = formatCountryDisplay(
                                telemetry.publicCountry,
                                telemetry.publicCountryCode
                            )
                            Text(
                                text = flag,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                text = "IP $ip",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MuseColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (countryText != null) {
                                Text(
                                    text = "· $countryText",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MuseColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (telemetry.isUsingProxy) {
                                Text(
                                    text = "· Proxy",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MuseColors.TealInk,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = "🌐 Memuat IP publik & negara…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MuseColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MuseColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions
        )
    }
}

@Composable
fun MuseActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    compact: Boolean = LocalMuseAdaptive.current.isSmallPhone
) {
    val bg = when {
        !enabled -> MuseColors.SurfaceSand
        isPrimary -> MuseColors.Teal
        else -> MuseColors.SurfaceWhite
    }
    val fg = when {
        !enabled -> MuseColors.TextMuted
        isPrimary -> MuseColors.OnTeal
        else -> MuseColors.TextPrimary
    }
    val border = if (isPrimary || !enabled) {
        null
    } else {
        BorderStroke(1.dp, MuseColors.BorderStrong)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = MuseShapes.cardSmall,
        color = bg,
        border = border
    ) {
        Row(
            modifier = Modifier
                .height(if (compact) 36.dp else 38.dp)
                .padding(horizontal = if (compact) 11.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MuseIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color = if (active) MuseColors.Teal else MuseColors.TextSecondary
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(38.dp),
        shape = MuseShapes.cardSmall,
        color = if (active) MuseColors.TealBg else MuseColors.SurfaceWhite,
        border = BorderStroke(
            1.dp,
            if (active) MuseColors.TealSoft else MuseColors.BorderSubtle
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun MuseStatusTag(
    text: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    containerColor: Color = MuseColors.SurfaceSand,
    contentColor: Color = MuseColors.TextSecondary,
    borderColor: Color? = null
) {
    Surface(
        modifier = modifier,
        shape = MuseShapes.chip,
        color = containerColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun museTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MuseColors.Teal,
    unfocusedBorderColor = MuseColors.BorderStrong,
    errorBorderColor = MuseColors.DangerRed,
    focusedContainerColor = MuseColors.SurfaceSand.copy(alpha = 0.65f),
    unfocusedContainerColor = MuseColors.SurfaceSand.copy(alpha = 0.45f),
    errorContainerColor = MuseColors.PinkBg,
    focusedTextColor = MuseColors.TextPrimary,
    unfocusedTextColor = MuseColors.TextPrimary,
    errorTextColor = MuseColors.TextPrimary,
    focusedLabelColor = MuseColors.Teal,
    unfocusedLabelColor = MuseColors.TextSecondary,
    focusedPlaceholderColor = MuseColors.TextMuted,
    unfocusedPlaceholderColor = MuseColors.TextMuted,
    cursorColor = MuseColors.Teal
)

@Composable
fun museSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = MuseColors.OnTeal,
    checkedTrackColor = MuseColors.Teal,
    checkedBorderColor = MuseColors.Teal,
    uncheckedThumbColor = MuseColors.TextSecondary,
    uncheckedTrackColor = MuseColors.SurfaceSand,
    uncheckedBorderColor = MuseColors.BorderStrong
)
