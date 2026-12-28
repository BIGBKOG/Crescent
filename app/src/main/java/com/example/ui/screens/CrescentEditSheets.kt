package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CrescentItemKeys
import com.example.model.CrescentUiState
import com.example.ui.components.CrescentItemIcon
import com.example.ui.components.CrescentMotion
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.crescentPressScale
import com.example.ui.components.resolveCrescentItem
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber

/**
 * Action dialog shown on long-press (or in Edit mode) for any app in the App Drawer,
 * on the Home Screen, or in the Bottom Bar.
 */
@Composable
fun CrescentItemActionDialog(
    itemKey: String,
    state: CrescentUiState,
    onOpen: () -> Unit,
    onToggleHome: () -> Unit,
    onMovePage: (Int) -> Unit,
    onToggleDock: () -> Unit,
    onEditDock: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }
    val item = resolveCrescentItem(itemKey, state.installedApps) ?: return
    val homePageIdx = state.settings.pages.indexOfFirst { it.appSlots.values.contains(itemKey) }
    val isOnHome = homePageIdx >= 0
    val isOnDock = itemKey in state.settings.dockKeys
    val dockFull = state.settings.dockKeys.size >= CrescentItemKeys.MAX_DOCK_ITEMS && !isOnDock
    val s = state.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99020612))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 28.dp,
            baseAlpha = 0.62f,
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .testTag("crescent_item_action_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    CrescentItemIcon(item = item, size = 48.dp, cornerRadius = 14.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildList {
                                if (isOnHome) add("On Home")
                                if (isOnDock) add("In Bottom Bar")
                            }.ifEmpty { listOf("In App Drawer") }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = OnSkySecondary)
                    }
                }

                ActionOptionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "Open ${item.label}",
                    tint = OnSkyPrimary,
                    onClick = onOpen,
                    testTag = "action_open_item",
                )

                ActionOptionRow(
                    icon = Icons.Rounded.Home,
                    label = if (isOnHome) "Remove from Home Screen" else "Add to Home Screen",
                    tint = if (isOnHome) Color(0xFFFF9A9A) else RainBlue,
                    onClick = onToggleHome,
                    testTag = "action_toggle_home_item",
                )

                if (isOnHome) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (homePageIdx > 0) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { onMovePage(-1) }
                                    .padding(horizontal = 12.dp)
                                    .testTag("action_move_prev_page"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Page ${homePageIdx}", style = MaterialTheme.typography.labelLarge.copy(color = OnSkyPrimary))
                            }
                        }
                        if (homePageIdx < CrescentItemKeys.MAX_PAGES - 1) {
                            val nextNum = homePageIdx + 2
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { onMovePage(1) }
                                    .padding(horizontal = 12.dp)
                                    .testTag("action_move_next_page"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = if (homePageIdx == state.settings.pages.lastIndex) "New Page" else "Page $nextNum",
                                    style = MaterialTheme.typography.labelLarge.copy(color = OnSkyPrimary),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                ActionOptionRow(
                    icon = if (isOnDock) Icons.Rounded.RemoveCircleOutline else Icons.Rounded.AddCircleOutline,
                    label = when {
                        isOnDock -> "Remove from Bottom Bar"
                        dockFull -> "Bottom Bar Full (max ${CrescentItemKeys.MAX_DOCK_ITEMS})"
                        else -> "Add to Bottom Bar"
                    },
                    tint = when {
                        isOnDock -> Color(0xFFFF9A9A)
                        dockFull -> OnSkyMuted
                        else -> SolarAmber
                    },
                    onClick = onToggleDock,
                    testTag = "action_toggle_dock_item",
                )

                ActionOptionRow(
                    icon = Icons.Rounded.ViewAgenda,
                    label = "Customize Bottom Bar…",
                    tint = OnSkySecondary,
                    onClick = onEditDock,
                    testTag = "action_edit_dock_sheet",
                )
            }
        }
    }
}

@Composable
private fun ActionOptionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .crescentPressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Full frosted editor to add/remove items from Crescent's Bottom Bar (up to 5 slots).
 */
@Composable
fun CrescentEditDockSheet(
    state: CrescentUiState,
    onToggleDockItem: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    val s = state.settings
    val dockKeys = s.dockKeys

    val builtInKeys = buildList {
        add(CrescentItemKeys.APPS)
        add(CrescentItemKeys.SHADE)
        add(CrescentItemKeys.SETTINGS)
        add(CrescentItemKeys.SKYLIGHT)
        if (s.showStockOsShortcut) add(CrescentItemKeys.STOCK_OS)
    }
    val allItems = (builtInKeys + state.installedApps.map { CrescentItemKeys.forPackage(it.packageName) })
        .mapNotNull { resolveCrescentItem(it, state.installedApps) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88030816))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 30.dp,
            baseAlpha = 0.58f,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .clickable(enabled = false) {}
                .testTag("crescent_edit_dock_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Bottom Bar",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "${dockKeys.size} / ${CrescentItemKeys.MAX_DOCK_ITEMS} items selected",
                            style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                        )
                    }
                    TextButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("edit_dock_done_button"),
                    ) {
                        Text("Done", color = RainBlue, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Live bottom bar preview strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = CrescentMotion.fluidSpring())
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (dockKeys.isEmpty()) {
                        Text(
                            text = "Bottom bar empty — tap items below to add",
                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkyMuted),
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    } else {
                        dockKeys.mapNotNull { resolveCrescentItem(it, state.installedApps) }.forEach { item ->
                            val previewInteraction = remember(item.key) { MutableInteractionSource() }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .crescentPressScale(previewInteraction, pressedScale = 0.88f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(
                                        interactionSource = previewInteraction,
                                        indication = LocalIndication.current,
                                        onClick = { onToggleDockItem(item.key) },
                                    )
                                    .padding(4.dp),
                            ) {
                                CrescentItemIcon(item = item, size = 40.dp, cornerRadius = 12.dp)
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(color = OnSkySecondary),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(allItems, key = { it.key }) { item ->
                        val selected = item.key in dockKeys
                        val rowInteraction = remember(item.key) { MutableInteractionSource() }
                        val rowBg by animateColorAsState(
                            targetValue = if (selected) RainBlue.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                            animationSpec = CrescentMotion.fadeSpec(200),
                            label = "dock_row_bg",
                        )
                        val rowBorder by animateColorAsState(
                            targetValue = if (selected) RainBlue.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                            animationSpec = CrescentMotion.fadeSpec(200),
                            label = "dock_row_border",
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (selected) RainBlue else OnSkyMuted,
                            animationSpec = CrescentMotion.fadeSpec(180),
                            label = "dock_row_tint",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = CrescentMotion.fadeSpec(200),
                                    fadeOutSpec = CrescentMotion.fadeSpec(150),
                                    placementSpec = CrescentMotion.offsetSpring(),
                                )
                                .crescentPressScale(rowInteraction, pressedScale = 0.97f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(rowBg)
                                .border(0.8.dp, rowBorder, RoundedCornerShape(18.dp))
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = LocalIndication.current,
                                    onClick = { onToggleDockItem(item.key) },
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("edit_dock_item_${item.key}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                CrescentItemIcon(item = item, size = 42.dp, cornerRadius = 12.dp)
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = OnSkyPrimary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            AnimatedContent(
                                targetState = selected,
                                transitionSpec = {
                                    (scaleIn(initialScale = 0.55f, animationSpec = CrescentMotion.snappySpring()) + fadeIn(CrescentMotion.fadeSpec(160)))
                                        .togetherWith(scaleOut(targetScale = 0.55f, animationSpec = CrescentMotion.fadeSpec(120)) + fadeOut(CrescentMotion.fadeSpec(120)))
                                },
                                label = "dock_item_check",
                            ) { isSelected ->
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                                    contentDescription = if (isSelected) "Remove from bottom bar" else "Add to bottom bar",
                                    tint = iconTint,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
