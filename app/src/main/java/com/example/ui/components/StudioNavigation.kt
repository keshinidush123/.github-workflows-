package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppTab

private val EDIT_ACCENT = Color(0xFFFF3B9A)

/**
 * Lightweight floating bottom navigation bar with a spring-animated sliding active pill capsule
 * across the 4 tabs: Record, Edit FX, Compress, Library.
 */
@Composable
fun ClipShrinkSlidingNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    isRecordingLive: Boolean,
    modifier: Modifier = Modifier,
) {
    val tabs = AppTab.entries
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)
    val activeAccent by animateColorAsState(
        targetValue = when (activeTab) {
            AppTab.RECORD -> MaterialTheme.colorScheme.primary
            AppTab.EDIT -> EDIT_ACCENT
            AppTab.COMPRESS -> MaterialTheme.colorScheme.secondary
            AppTab.LIBRARY -> MaterialTheme.colorScheme.secondary
        },
        animationSpec = tween(240),
        label = "nav_accent",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val itemWidth = maxWidth / tabs.size
                val indicatorOffset by animateDpAsState(
                    targetValue = itemWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "nav_pill_offset",
                )

                // Sliding active pill background
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(activeAccent.copy(alpha = 0.16f)),
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEach { tab ->
                        val isSelected = tab == activeTab
                        val itemColor by animateColorAsState(
                            targetValue = if (isSelected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200),
                            label = "tab_item_color",
                        )
                        val interaction = remember { MutableInteractionSource() }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("nav_${tab.name.lowercase()}")
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = ripple(bounded = true, color = activeAccent),
                                    onClick = { onSelectTab(tab) },
                                ),
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = when (tab) {
                                        AppTab.RECORD -> if (isSelected) Icons.Rounded.FiberManualRecord else Icons.Outlined.FiberManualRecord
                                        AppTab.EDIT -> if (isSelected) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh
                                        AppTab.COMPRESS -> if (isSelected) Icons.Rounded.Compress else Icons.Outlined.Compress
                                        AppTab.LIBRARY -> if (isSelected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
                                    },
                                    contentDescription = navTabLabel(tab),
                                    tint = itemColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (tab == AppTab.RECORD && isRecordingLive) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = navTabLabel(tab),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = itemColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun navTabLabel(tab: AppTab): String = when (tab) {
    AppTab.RECORD -> stringResource(R.string.nav_record)
    AppTab.EDIT -> stringResource(R.string.nav_edit)
    AppTab.COMPRESS -> stringResource(R.string.nav_compress)
    AppTab.LIBRARY -> stringResource(R.string.nav_library)
}
