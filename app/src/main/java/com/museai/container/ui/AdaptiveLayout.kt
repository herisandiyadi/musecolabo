package com.museai.container.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class MuseWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Immutable
data class MuseAdaptiveSpec(
    val width: Dp = 390.dp,
    val height: Dp = 844.dp,
    val widthClass: MuseWidthClass = MuseWidthClass.COMPACT,
    val isSmallPhone: Boolean = false,
    val isCompactHeight: Boolean = false,
    val useNavigationRail: Boolean = false,
    val useExpandedRail: Boolean = false,
    val useTwoPaneGroups: Boolean = false,
    val useTwoColumnDashboard: Boolean = false,
    val accountColumns: Int = 1,
    val telemetryColumns: Int = 2,
    val horizontalPadding: Dp = 16.dp,
    val verticalPadding: Dp = 12.dp,
    val sectionSpacing: Dp = 14.dp,
    val cardPadding: Dp = 16.dp,
    val maxContentWidth: Dp = 1240.dp
)

val LocalMuseAdaptive = staticCompositionLocalOf { MuseAdaptiveSpec() }

fun computeAdaptiveSpec(width: Dp, height: Dp): MuseAdaptiveSpec {
    val widthClass = when {
        width < 600.dp -> MuseWidthClass.COMPACT
        width < 840.dp -> MuseWidthClass.MEDIUM
        else -> MuseWidthClass.EXPANDED
    }
    val isSmallPhone = width < 360.dp
    val isCompactHeight = height < 480.dp
    val isLandscapeCompact = width > height && height < 500.dp
    val useNavigationRail = width >= 600.dp || isLandscapeCompact
    val useExpandedRail = width >= 1024.dp && height >= 520.dp

    // Lebar konten efektif sesudah dikurangi rail bila aktif
    val railWidth = when {
        useExpandedRail -> 204.dp
        useNavigationRail -> 76.dp
        else -> 0.dp
    }
    val contentWidth = (width - railWidth).coerceAtLeast(280.dp)

    val accountColumns = when {
        contentWidth < 540.dp -> 1
        contentWidth < 880.dp -> 2
        contentWidth < 1200.dp -> 3
        else -> 4
    }

    val telemetryColumns = when {
        contentWidth < 310.dp -> 1
        contentWidth < 820.dp -> 2
        else -> 4
    }

    val horizontalPadding = when {
        contentWidth < 360.dp -> 12.dp
        contentWidth < 600.dp -> 16.dp
        contentWidth < 900.dp -> 22.dp
        else -> 28.dp
    }

    val verticalPadding = if (isCompactHeight) 10.dp else 14.dp
    val sectionSpacing = when {
        isSmallPhone || isCompactHeight -> 10.dp
        contentWidth >= 840.dp -> 16.dp
        else -> 13.dp
    }
    val cardPadding = when {
        isSmallPhone -> 13.dp
        contentWidth >= 840.dp -> 18.dp
        else -> 16.dp
    }

    return MuseAdaptiveSpec(
        width = width,
        height = height,
        widthClass = widthClass,
        isSmallPhone = isSmallPhone,
        isCompactHeight = isCompactHeight,
        useNavigationRail = useNavigationRail,
        useExpandedRail = useExpandedRail,
        useTwoPaneGroups = contentWidth >= 700.dp,
        useTwoColumnDashboard = contentWidth >= 640.dp,
        accountColumns = accountColumns,
        telemetryColumns = telemetryColumns,
        horizontalPadding = horizontalPadding,
        verticalPadding = verticalPadding,
        sectionSpacing = sectionSpacing,
        cardPadding = cardPadding,
        maxContentWidth = 1240.dp
    )
}

@Composable
fun MuseAdaptiveRoot(
    modifier: Modifier = Modifier,
    content: @Composable (MuseAdaptiveSpec) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spec = remember(maxWidth, maxHeight) {
            computeAdaptiveSpec(width = maxWidth, height = maxHeight)
        }
        CompositionLocalProvider(LocalMuseAdaptive provides spec) {
            content(spec)
        }
    }
}

@Composable
fun MuseCenteredViewport(
    modifier: Modifier = Modifier,
    maxWidth: Dp = LocalMuseAdaptive.current.maxContentWidth,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
            content = content
        )
    }
}
