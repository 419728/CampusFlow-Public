package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CampusSky
import com.example.ui.theme.CampusTeal
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ScoreFailRed
import com.example.ui.theme.TcfshBlueAccent
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon

/**
 * Provides the active [Backdrop] captured behind floating liquid glass chrome
 * (bottom navigation bar, top bars, buttons, overlays).
 */
val LocalAppBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Shared visual variants for [LiquidGlassButton].
 */
enum class LiquidGlassButtonStyle {
    PRIMARY,
    SECONDARY,
    TONAL,
    OUTLINED,
    DANGER
}

/**
 * Ambient layered mesh background designed so Miuix liquid glass surfaces
 * catch subtle cool/warm highlights when refracting and blurring content behind them.
 */
@Composable
fun LiquidGlassAmbientCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val baseColor = MiuixTheme.colorScheme.background
    val orbA = if (isDark) Color(0xFF1E3A8A).copy(alpha = 0.28f) else TcfshBlueAccent.copy(alpha = 0.10f)
    val orbB = if (isDark) Color(0xFF0F766E).copy(alpha = 0.20f) else CampusTeal.copy(alpha = 0.08f)
    val orbC = if (isDark) Color(0xFF4C1D95).copy(alpha = 0.18f) else CampusSky.copy(alpha = 0.09f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbA, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.12f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbB, Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.34f),
                        radius = size.maxDimension * 0.5f
                    ),
                    radius = size.maxDimension * 0.5f,
                    center = Offset(size.width * 0.88f, size.height * 0.34f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbC, Color.Transparent),
                        center = Offset(size.width * 0.35f, size.height * 0.92f),
                        radius = size.maxDimension * 0.52f
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = Offset(size.width * 0.35f, size.height * 0.92f)
                )
            },
        content = content
    )
}

/**
 * Liquid glass capsule button powered by Miuix `Modifier.glass(...)` when a [Backdrop]
 * and runtime shader support are available, with a polished frosted-glass fallback otherwise.
 */
@Composable
fun LiquidGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: LiquidGlassButtonStyle = LiquidGlassButtonStyle.PRIMARY,
    backdrop: Backdrop? = LocalAppBackdrop.current,
    cornerRadius: Dp = 999.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    minHeight: Dp = 48.dp,
    customContainerColor: Color? = null,
    customContentColor: Color? = null,
    content: @Composable RowScope.() -> Unit
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val primary = MiuixTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquidGlassBtnScale"
    )

    val tintColor = customContainerColor ?: when (style) {
        LiquidGlassButtonStyle.PRIMARY -> primary.copy(alpha = if (isDark) 0.78f else 0.88f)
        LiquidGlassButtonStyle.SECONDARY -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.74f)
        LiquidGlassButtonStyle.TONAL -> primary.copy(alpha = if (isDark) 0.24f else 0.14f)
        LiquidGlassButtonStyle.OUTLINED -> if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.56f)
        LiquidGlassButtonStyle.DANGER -> ScoreFailRed.copy(alpha = if (isDark) 0.78f else 0.86f)
    }

    val contentColor = customContentColor ?: when (style) {
        LiquidGlassButtonStyle.PRIMARY -> Color.White
        LiquidGlassButtonStyle.DANGER -> Color.White
        LiquidGlassButtonStyle.TONAL -> if (isDark) Color(0xFF93C5FD) else primary
        LiquidGlassButtonStyle.SECONDARY,
        LiquidGlassButtonStyle.OUTLINED -> MiuixTheme.colorScheme.onBackground
    }

    val effectiveAlpha = if (enabled) 1f else 0.45f
    val useRealGlass = backdrop != null && isRuntimeShaderSupported()
    val pillShape = if (cornerRadius >= 100.dp) rememberSquircleShape(GlassCapsule) else remember(cornerRadius) { GlassShape(cornerRadius) }
    val fallbackShape = RoundedCornerShape(cornerRadius)
    val glassStyle = GlassDefaults.style(isDark)
    val edgeStroke = GlassEdgeStrokes.forTheme(isDark)
    val glassMaterial = remember(isDark, tintColor) {
        GlassMaterials.puredThinGlass(isDark).copy(
            third = GlassColorLayer(tintColor, GlassColorBlendMode.SrcOver)
        )
    }

    val borderBrush = Brush.verticalGradient(
        colors = when (style) {
            LiquidGlassButtonStyle.PRIMARY -> listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.10f)
            )
            LiquidGlassButtonStyle.DANGER -> listOf(
                Color.White.copy(alpha = 0.35f),
                Color.White.copy(alpha = 0.08f)
            )
            else -> if (isDark) {
                listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))
            } else {
                listOf(Color.White.copy(alpha = 0.90f), Color(0xFFCBD5E1).copy(alpha = 0.45f))
            }
        }
    )

    val surfaceModifier = if (useRealGlass && backdrop != null) {
        Modifier.glass(
            backdrop = backdrop,
            shape = pillShape,
            style = glassStyle,
            alpha = effectiveAlpha,
            material = glassMaterial,
            stroke = edgeStroke,
            shading = true
        )
    } else {
        Modifier
            .shadow(
                elevation = if (style == LiquidGlassButtonStyle.PRIMARY || style == LiquidGlassButtonStyle.DANGER) 6.dp else 2.dp,
                shape = fallbackShape,
                ambientColor = tintColor.copy(alpha = 0.25f),
                spotColor = tintColor.copy(alpha = 0.25f)
            )
            .clip(fallbackShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        tintColor.copy(alpha = (tintColor.alpha + 0.08f).coerceAtMost(1f)),
                        tintColor
                    )
                )
            )
            .border(
                border = BorderStroke(
                    width = if (style == LiquidGlassButtonStyle.OUTLINED) 1.dp else 0.75.dp,
                    brush = borderBrush
                ),
                shape = fallbackShape
            )
    }

    CompositionLocalProvider(
        LocalContentColor provides contentColor.copy(alpha = if (enabled) 1f else 0.6f),
        top.yukonga.miuix.kmp.theme.LocalContentColor provides contentColor.copy(alpha = if (enabled) 1f else 0.6f)
    ) {
        Box(
            modifier = modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = effectiveAlpha
                }
                .semantics { role = Role.Button }
                .then(surfaceModifier)
                .clip(fallbackShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
                .defaultMinSize(minHeight = minHeight)
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            ProvideTextStyle(
                value = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor.copy(alpha = if (enabled) 1f else 0.6f)
                )
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}

/**
 * Round liquid glass icon button built on Miuix [GlassIconButton].
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalAppBackdrop.current,
    size: Dp = 42.dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    Box(
        modifier = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.45f },
        contentAlignment = Alignment.Center
    ) {
        GlassIconButton(
            onClick = { if (enabled) onClick() },
            backdrop = backdrop,
            size = size,
            style = GlassDefaults.style(isDark),
            stroke = GlassEdgeStrokes.forTheme(isDark),
            content = content
        )
    }
}

/**
 * Liquid glass floating action button built on Miuix [GlassFloatingActionButton].
 */
@Composable
fun LiquidGlassFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalAppBackdrop.current,
    content: @Composable () -> Unit
) {
    GlassFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        backdrop = backdrop,
        content = content
    )
}

/**
 * Frosted Miuix card with smooth squircle corners and a subtle specular rim border.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.78f)
    val surfaceColor = if (isDark) Color(0xFF152038).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.84f)
    val shape = RoundedCornerShape(cornerRadius)

    GlassCard(
        modifier = modifier.border(0.75.dp, borderColor, shape),
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = GlassCardDefaults.colors().copy(color = surfaceColor),
        onClick = onClick,
        content = content
    )
}

/**
 * Miuix section header title.
 */
@Composable
fun LiquidGlassSectionTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    SmallTitle(
        text = text,
        modifier = modifier,
        textColor = MiuixTheme.colorScheme.onBackgroundVariant
    )
}

/**
 * Liquid glass segmented tab bar using Miuix [GlassSegmentedTabRow] when backed by a live
 * [Backdrop] + shader support, falling back to an animated frosted pill switcher otherwise.
 */
@Composable
fun LiquidGlassSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalAppBackdrop.current,
    icons: List<ImageVector>? = null,
    testTags: List<String>? = null
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val useRealGlass = backdrop != null && isRuntimeShaderSupported() && icons == null && testTags == null

    if (useRealGlass && backdrop != null) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            modifier = modifier
                .fillMaxWidth()
                .height(44.dp),
            style = GlassDefaults.style(isDark),
            stroke = GlassEdgeStrokes.forTheme(isDark)
        )
    } else {
        val trackColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.72f)
        val borderColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.92f)
        val selectedBg = if (isDark) MiuixTheme.colorScheme.primary.copy(alpha = 0.28f) else MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
        val selectedFg = if (isDark) Color(0xFF93C5FD) else MiuixTheme.colorScheme.primary
        val unselectedFg = MiuixTheme.colorScheme.onBackgroundVariant

        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(46.dp)
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(999.dp),
                    ambientColor = Color.Black.copy(alpha = 0.08f),
                    spotColor = Color.Black.copy(alpha = 0.08f)
                )
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
                .border(0.8.dp, borderColor, RoundedCornerShape(999.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (selected) selectedBg else Color.Transparent,
                    label = "segTabBg_$idx"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) selectedFg else unselectedFg,
                    label = "segTabFg_$idx"
                )
                val itemModifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .then(
                        if (selected) {
                            Modifier.border(
                                0.75.dp,
                                if (isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.85f),
                                RoundedCornerShape(999.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(idx) }

                Row(
                    modifier = itemModifier,
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = icons?.getOrNull(idx)
                    if (icon != null) {
                        MiuixIcon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Translucent glass top app bar matching Miuix styling.
 */
@Composable
fun LiquidGlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val barBg = if (isDark) Color(0xFF0B1325).copy(alpha = 0.78f) else Color(0xFFF6F8FC).copy(alpha = 0.82f)
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.06f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (navigationIcon != null) {
                navigationIcon()
                Spacer(modifier = Modifier.width(10.dp))
            } else {
                Spacer(modifier = Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onBackground
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MiuixTheme.colorScheme.onBackgroundVariant
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(dividerColor)
        )
    }
}

/**
 * Compact frosted pill badge for versions, status indicators, and counts.
 */
@Composable
fun LiquidGlassPillBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f),
    contentColor: Color = MiuixTheme.colorScheme.primary
) {
    val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .border(
                width = 0.75.dp,
                color = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.70f),
                shape = CircleShape
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                color = contentColor
            ),
            maxLines = 1
        )
    }
}

/**
 * Standard bottom content padding helper so scrolling lists glide smoothly underneath
 * the floating liquid glass bottom navigation bar.
 */
@Composable
fun liquidGlassBottomBarPadding(extra: Dp = 16.dp): Dp = 88.dp + extra
