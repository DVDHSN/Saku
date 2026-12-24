package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SakuTheme

enum class PrimaryDestination(
    val route: String,
    val label: String,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector
) {
    HOME("home", "Home", Icons.Outlined.Home, Icons.Filled.Home),
    ACTIVITY("activity", "Activity", Icons.AutoMirrored.Outlined.ReceiptLong, Icons.Filled.ReceiptLong),
    INSIGHTS("insights", "Insights", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    PLANNING("planning", "Planning", Icons.Outlined.TrackChanges, Icons.Filled.TrackChanges)
}

@Composable
fun SakuBottomNav(
    currentRoute: String,
    onNavigate: (PrimaryDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.7f), thickness = 0.6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryDestination.entries.forEach { dest ->
                    val selected = currentRoute == dest.route ||
                        (dest == PrimaryDestination.INSIGHTS && currentRoute in listOf("insights", "spending", "trends", "forecast")) ||
                        (dest == PrimaryDestination.PLANNING && currentRoute in listOf("planning", "goals", "bills", "subs")) ||
                        (dest == PrimaryDestination.ACTIVITY && currentRoute in listOf("activity", "accounts", "net_worth"))
                    val iconTint = if (selected) MaterialTheme.colorScheme.onBackground else SakuTheme.colors.textSecondary.copy(alpha = 0.72f)
                    val labelTint = if (selected) MaterialTheme.colorScheme.onBackground else SakuTheme.colors.textSecondary.copy(alpha = 0.78f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                role = Role.Tab,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true)
                            ) { onNavigate(dest) }
                            .testTag("nav_${dest.route}")
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.iconFilled else dest.iconOutlined,
                            contentDescription = dest.label,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                letterSpacing = TextUnit(0.15f, TextUnitType.Sp)
                            ),
                            color = labelTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        val animatedDot = animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
                            label = "nav_dot_${dest.route}"
                        ).value
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .graphicsLayer {
                                    scaleX = animatedDot
                                    scaleY = animatedDot
                                    alpha = animatedDot
                                }
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SakuQuickAddFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier
            .size(52.dp)
            .testTag("quick_add_fab"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = "Add transaction",
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Quiet signature dot indicator used across Saku's typographic ledger rows.
 */
@Composable
fun LedgerDot(
    color: Color,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

/**
 * Whisper-flat tonal plane used selectively for focal charts and summary groupings.
 * Replaces heavy Material elevation and thick borders with quiet editorial depth.
 */
@Composable
fun SakuSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    cornerRadius: Dp = 18.dp,
    elevation: Dp = 0.dp,
    contentPadding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val border = BorderStroke(0.6.dp, SakuTheme.colors.hairline.copy(alpha = 0.55f))
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = if (elevation > 0.dp) 0.dp else 0.dp,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 0.dp,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

/**
 * Refined minimal circular icon badge — softer and calmer than rounded-square boxes.
 */
@Composable
fun SakuCategoryBadge(
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    contentDescription: String?,
    size: Dp = 36.dp,
    iconSize: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun EditorialSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = SakuTheme.colors.textSecondary
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Medium
        ),
        color = color,
        letterSpacing = TextUnit(1.1f, TextUnitType.Sp),
        modifier = modifier
    )
}

@Composable
fun LeftAccentCallout(
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(IntrinsicPlaceholder)
                .clip(CircleShape)
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
fun EditorialCalloutBlock(
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(IntrinsicSize.Min)
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(accentColor)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, top = 1.dp, bottom = 1.dp)
        ) {
            content()
        }
    }
}

private val IntrinsicPlaceholder = 32.dp

@Composable
fun BulletPaceGauge(
    progress: Float,
    expectedPace: Float?,
    barColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height + 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val totalWidth = maxWidth
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(SakuTheme.colors.surfaceElevated)
        ) {
            if (clamped > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(barColor)
                )
            }
        }
        if (expectedPace != null && expectedPace in 0.01f..0.99f) {
            val offsetX = totalWidth * expectedPace - 0.75.dp
            Box(
                modifier = Modifier
                    .offset(x = offsetX)
                    .width(1.5.dp)
                    .height(height + 7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f))
            )
        }
    }
}

@Composable
fun HairlineUnderlineTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accentForIndex: (@Composable (Int) -> Color)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                val activeColor = accentForIndex?.invoke(index) ?: MaterialTheme.colorScheme.primary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { onSelect(index) }
                        .testTag("tab_${title.lowercase().replace(" ", "_")}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            letterSpacing = TextUnit(0.1f, TextUnitType.Sp)
                        ),
                        color = if (isSelected) activeColor else SakuTheme.colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 2.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) activeColor else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = SakuTheme.colors.hairline.copy(alpha = 0.7f), thickness = 0.6.dp)
    }
}

@Composable
fun SakuOfflineBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(SakuTheme.colors.accentTint.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(SakuTheme.colors.positive)
        )
        Text(
            text = "OFFLINE",
            style = MaterialTheme.typography.labelSmall,
            color = SakuTheme.colors.onAccentTint,
            letterSpacing = TextUnit(0.9f, TextUnitType.Sp)
        )
    }
}

@Composable
fun SakuHairlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = SakuTheme.colors.hairline,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 0.dp,
        border = BorderStroke(0.7.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
fun SakuPrimaryButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = CircleShape,
        color = if (enabled) MaterialTheme.colorScheme.primary else SakuTheme.colors.surfaceElevated,
        contentColor = if (enabled) MaterialTheme.colorScheme.onPrimary else SakuTheme.colors.textSecondary,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            content = content
        )
    }
}

@Composable
fun SakuAccentStrip(
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(accentColor)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, top = 2.dp, bottom = 2.dp)
        ) {
            content()
        }
    }
}
