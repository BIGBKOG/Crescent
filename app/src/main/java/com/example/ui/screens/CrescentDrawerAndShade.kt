package com.example.ui.screens

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CrescentItemKeys
import com.example.model.CrescentUiState
import com.example.ui.components.CrescentCrossLayerDragState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.HomeFolderData
import com.example.ui.components.CrescentFolderIcon
import com.example.ui.components.CrescentItemIcon
import com.example.ui.components.CrescentMotion
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ResolvedCrescentItem
import com.example.ui.components.crescentPressScale
import com.example.ui.components.resolveCrescentItem
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private sealed interface DrawerGridEntry {
    val key: String
    val label: String

    data class Folder(val folder: HomeFolderData) : DrawerGridEntry {
        override val key: String = CrescentItemKeys.forFolder(folder.id)
        override val label: String = folder.name
    }

    data class App(val item: ResolvedCrescentItem) : DrawerGridEntry {
        override val key: String = item.key
        override val label: String = item.label
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CrescentAppDrawerSheet(
    state: CrescentUiState,
    crossDrag: CrescentCrossLayerDragState,
    onSearchChange: (String) -> Unit,
    onToggleEditMode: () -> Unit,
    onLaunchItem: (String) -> Unit,
    onOpenDrawerFolder: (String) -> Unit,
    onToggleHomeItem: (String) -> Unit,
    onItemLongPress: (String) -> Unit,
    onStartDrawerDrag: (String, Offset) -> Unit,
    onUpdateDrawerDrag: (Offset) -> Unit,
    onEndDrawerDrag: (String, Float, String?, Boolean) -> Unit,
    onCancelDrawerDrag: () -> Unit,
    onClose: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val latestOnStartDrawerDrag by rememberUpdatedState(onStartDrawerDrag)
    val latestOnUpdateDrawerDrag by rememberUpdatedState(onUpdateDrawerDrag)
    val latestOnEndDrawerDrag by rememberUpdatedState(onEndDrawerDrag)
    val latestOnCancelDrawerDrag by rememberUpdatedState(onCancelDrawerDrag)
    val latestOnOpenDrawerFolder by rememberUpdatedState(onOpenDrawerFolder)
    BackHandler { onClose() }
    val s = state.settings
    val query = state.appSearchQuery.trim()
    val editMode = state.isDrawerEditMode

    // Track bounds of each visible drawer entry for drag-to-folder hit testing & top portal zone
    val drawerItemBounds = remember { mutableStateMapOf<String, Rect>() }
    var topPortalBottomY by remember { mutableStateOf(with(density) { 140.dp.toPx() }) }
    var hoveredMergeCandidateKey by remember { mutableStateOf<String?>(null) }
    var armedMergeTargetKey by remember { mutableStateOf<String?>(null) }
    var lastTopHover by remember { mutableStateOf(false) }

    val drawerFolders = remember(s.drawerFolders, query) {
        s.drawerFolders.values
            .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
            .sortedBy { it.name.lowercase() }
    }
    val keysInDrawerFolders = remember(s.drawerFolders) {
        s.drawerFolders.values.flatMap { it.itemKeys }.toSet()
    }

    val drawerEntries = remember(state.installedApps, s.showStockOsShortcut, s.drawerFolders, query) {
        val folderEntries = drawerFolders.map { DrawerGridEntry.Folder(it) }
        val keys = buildList {
            add(CrescentItemKeys.SETTINGS)
            add(CrescentItemKeys.SKYLIGHT)
            if (s.showStockOsShortcut) add(CrescentItemKeys.STOCK_OS)
            addAll(state.installedApps.map { CrescentItemKeys.forPackage(it.packageName) })
        }
        val appEntries = keys
            .filter { query.isNotEmpty() || it !in keysInDrawerFolders }
            .mapNotNull { resolveCrescentItem(it, state.installedApps) }
            .filter { query.isEmpty() || it.label.contains(query, ignoreCase = true) }
            .map { DrawerGridEntry.App(it) }
        folderEntries + appEntries
    }

    // Track hovered merge target & top "Send to Home" portal while dragging inside drawer
    val activeDragKey = if (crossDrag.isActive) crossDrag.itemKey else null
    LaunchedEffect(activeDragKey, crossDrag.pointerInRoot, crossDrag.isHoveringDock, topPortalBottomY) {
        if (activeDragKey == null) {
            hoveredMergeCandidateKey = null
            armedMergeTargetKey = null
            lastTopHover = false
            crossDrag.isHoveringSendToHomeTop = false
            return@LaunchedEffect
        }
        val p = crossDrag.pointerInRoot
        val inTopPortal = !crossDrag.isHoveringDock && p.y in 0f..topPortalBottomY
        if (inTopPortal != lastTopHover) {
            lastTopHover = inTopPortal
            crossDrag.isHoveringSendToHomeTop = inTopPortal
            if (inTopPortal) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        if (inTopPortal || crossDrag.isHoveringDock) {
            hoveredMergeCandidateKey = null
            armedMergeTargetKey = null
            return@LaunchedEffect
        }
        val hit = drawerItemBounds.entries.firstOrNull { (k, rect) ->
            k != activeDragKey && rect.contains(p)
        }?.key
        if (hit != hoveredMergeCandidateKey) {
            hoveredMergeCandidateKey = hit
            armedMergeTargetKey = null
        }
    }

    // 450 ms dwell arms folder creation/merge right inside the App Drawer
    LaunchedEffect(hoveredMergeCandidateKey, activeDragKey) {
        val candidate = hoveredMergeCandidateKey ?: run {
            armedMergeTargetKey = null
            return@LaunchedEffect
        }
        if (activeDragKey == null || candidate == activeDragKey) {
            armedMergeTargetKey = null
            return@LaunchedEffect
        }
        delay(450L)
        if (hoveredMergeCandidateKey == candidate && activeDragKey != null) {
            armedMergeTargetKey = candidate
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val latestArmedMergeTarget by rememberUpdatedState(armedMergeTargetKey)

    // Keep the drawer crisp when merging folders or dragging to the top portal;
    // fade smoothly only when dragging down onto the Bottom Bar so the dock shines through.
    val drawerTargetAlpha = when {
        crossDrag.isActive && crossDrag.isHoveringDock -> 0.14f
        crossDrag.isActive && crossDrag.isHoveringSendToHomeTop -> 0.72f
        else -> 1f
    }
    val drawerAlpha by animateFloatAsState(
        targetValue = drawerTargetAlpha,
        animationSpec = CrescentMotion.fadeSpec(160),
        label = "drawer_drag_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = drawerAlpha }
            .background(Color(0x66030816))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 32.dp,
            baseAlpha = 0.44f,
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .testTag("crescent_app_drawer"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top Header / Live "Send to Home" Drop Portal when dragging
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            topPortalBottomY = coords.boundsInRoot().bottom + with(density) { 40.dp.toPx() }
                        },
                ) {
                    AnimatedContent(
                        targetState = crossDrag.isActive,
                        transitionSpec = {
                            (fadeIn(CrescentMotion.fadeSpec(160)) + scaleIn(initialScale = 0.94f))
                                .togetherWith(fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.94f))
                        },
                        label = "drawer_header_portal",
                    ) { dragging ->
                        if (dragging) {
                            val active = crossDrag.isHoveringSendToHomeTop
                            val accent = if (active) SolarAmber else RainBlue
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(accent.copy(alpha = if (active) 0.28f else 0.14f))
                                    .border(if (active) 2.dp else 1.2.dp, accent, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 16.dp)
                                    .testTag("drawer_send_to_home_portal"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NorthEast,
                                    contentDescription = "Send to Home Screen",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (active) "Release to send to Home Screen" else "Drag up here to send to Home",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = if (active) SolarAmber else OnSkyPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.crescent_app_drawer),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        color = OnSkyPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = onToggleEditMode,
                                        modifier = Modifier.testTag("drawer_edit_toggle"),
                                    ) {
                                        Text(
                                            text = if (editMode) "Done" else "Edit",
                                            color = if (editMode) SolarAmber else RainBlue,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    IconButton(
                                        onClick = onClose,
                                        modifier = Modifier.testTag("drawer_close_button"),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close app drawer", tint = OnSkyPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = editMode && !crossDrag.isActive,
                    enter = fadeIn(CrescentMotion.fadeSpec(200)) + expandVertically(CrescentMotion.fluidSpring()),
                    exit = fadeOut(CrescentMotion.fadeSpec(150)) + shrinkVertically(CrescentMotion.fluidSpring()),
                ) {
                    Text(
                        text = "Tap to toggle Home · Hold apps together for Folders · Drag up for Home",
                        style = MaterialTheme.typography.bodySmall.copy(color = SolarAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SolarAmber.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }

                if (!editMode && !crossDrag.isActive) {
                    Text(
                        text = "Drag up to send Home · Hold on another app for a Folder · Down for Bottom Bar",
                        style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }

                OutlinedTextField(
                    value = state.appSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search apps & folders", color = OnSkyMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = OnSkyMuted) },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = state.appSearchQuery.isNotEmpty(),
                            enter = fadeIn(CrescentMotion.fadeSpec(150)) + scaleIn(initialScale = 0.6f),
                            exit = fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.6f),
                        ) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = OnSkyMuted)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OnSkyPrimary,
                        unfocusedTextColor = OnSkyPrimary,
                        focusedContainerColor = Color.White.copy(alpha = 0.10f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.07f),
                        focusedBorderColor = RainBlue.copy(alpha = 0.65f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_search_input"),
                )

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = (s.drawerIconDp + 28f).dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(drawerEntries, key = { it.key }) { entry ->
                        val isFolder = entry is DrawerGridEntry.Folder
                        val folderData = (entry as? DrawerGridEntry.Folder)?.folder
                        val appItem = (entry as? DrawerGridEntry.App)?.item
                        val isOnHome = !isFolder && entry.key in s.homeScreenKeys
                        val isMergeTarget = armedMergeTargetKey == entry.key && activeDragKey != entry.key
                        val isBeingDragged = activeDragKey == entry.key
                        val interactionSource = remember(entry.key) { MutableInteractionSource() }
                        val badgeColor by animateColorAsState(
                            targetValue = if (isOnHome) RainBlue else Color(0xFF1F2B44),
                            animationSpec = CrescentMotion.fadeSpec(180),
                            label = "drawer_badge_color",
                        )
                        val badgeTint by animateColorAsState(
                            targetValue = if (isOnHome) Color(0xFF041124) else OnSkyPrimary,
                            animationSpec = CrescentMotion.fadeSpec(180),
                            label = "drawer_badge_tint",
                        )
                        var itemRootPos by remember { mutableStateOf(Offset.Zero) }
                        Box(contentAlignment = Alignment.TopCenter) {
                            Column(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = CrescentMotion.fadeSpec(200),
                                        fadeOutSpec = CrescentMotion.fadeSpec(160),
                                        placementSpec = CrescentMotion.offsetSpring(),
                                    )
                                    .onGloballyPositioned { coords ->
                                        val rect = coords.boundsInRoot()
                                        itemRootPos = rect.topLeft
                                        drawerItemBounds[entry.key] = rect
                                        if (folderData != null) {
                                            crossDrag.recordFolderBounds(isDrawer = true, folderId = folderData.id, bounds = rect)
                                        }
                                    }
                                    .graphicsLayer { alpha = if (isBeingDragged) 0.35f else 1f }
                                    .crescentPressScale(interactionSource, pressedScale = 0.89f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .then(
                                        if (isMergeTarget) {
                                            Modifier
                                                .background(SolarAmber.copy(alpha = 0.24f))
                                                .border(2.dp, SolarAmber, RoundedCornerShape(16.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .pointerInput(entry.key) {
                                        var currentRoot = Offset.Zero
                                        var totalDist = 0f
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { startOffset ->
                                                currentRoot = itemRootPos + startOffset
                                                totalDist = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                latestOnStartDrawerDrag(entry.key, currentRoot)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                currentRoot += dragAmount
                                                totalDist += dragAmount.getDistance()
                                                latestOnUpdateDrawerDrag(currentRoot)
                                            },
                                            onDragEnd = {
                                                val dist = totalDist
                                                val mergeTarget = latestArmedMergeTarget
                                                val sendTop = crossDrag.isHoveringSendToHomeTop
                                                totalDist = 0f
                                                hoveredMergeCandidateKey = null
                                                armedMergeTargetKey = null
                                                if (dist < 20f && folderData != null) {
                                                    latestOnCancelDrawerDrag()
                                                    latestOnOpenDrawerFolder(folderData.id)
                                                } else {
                                                    latestOnEndDrawerDrag(entry.key, dist, mergeTarget, sendTop)
                                                }
                                            },
                                            onDragCancel = {
                                                totalDist = 0f
                                                hoveredMergeCandidateKey = null
                                                armedMergeTargetKey = null
                                                latestOnCancelDrawerDrag()
                                            },
                                        )
                                    }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = {
                                            if (folderData != null) {
                                                onOpenDrawerFolder(folderData.id)
                                            } else if (editMode) {
                                                onToggleHomeItem(entry.key)
                                            } else {
                                                onLaunchItem(entry.key)
                                            }
                                        },
                                    )
                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                                    .testTag(if (folderData != null) "drawer_folder_${folderData.id}" else "drawer_item_${entry.key}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    if (folderData != null) {
                                        CrescentFolderIcon(
                                            folder = folderData,
                                            installedApps = state.installedApps,
                                            size = s.drawerIconDp.dp,
                                            cornerRadius = (s.drawerIconDp * 0.30f).dp,
                                        )
                                    } else if (appItem != null) {
                                        CrescentItemIcon(
                                            item = appItem,
                                            size = s.drawerIconDp.dp,
                                            cornerRadius = (s.drawerIconDp * 0.28f).dp,
                                        )
                                    }
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = editMode && !isFolder,
                                        enter = fadeIn(CrescentMotion.fadeSpec(160)) + scaleIn(initialScale = 0.3f, animationSpec = CrescentMotion.snappySpring()),
                                        exit = fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.3f, animationSpec = CrescentMotion.fadeSpec(120)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(badgeColor)
                                                .border(1.5.dp, Color(0xFF0A1426), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AnimatedContent(
                                                targetState = isOnHome,
                                                transitionSpec = {
                                                    (scaleIn(initialScale = 0.5f, animationSpec = CrescentMotion.snappySpring()) + fadeIn())
                                                        .togetherWith(scaleOut(targetScale = 0.5f) + fadeOut())
                                                },
                                                label = "drawer_badge_icon",
                                            ) { onHome ->
                                                Icon(
                                                    imageVector = if (onHome) Icons.Rounded.Check else Icons.Rounded.Add,
                                                    contentDescription = if (onHome) "On home screen" else "Add to home screen",
                                                    tint = badgeTint,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelMedium.copy(color = OnSkyPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            if (isMergeTarget) {
                                Row(
                                    modifier = Modifier
                                        .zIndex(12f)
                                        .offset(y = (-12).dp)
                                        .clip(CircleShape)
                                        .background(Color(0xEE08142A))
                                        .border(1.dp, SolarAmber, CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(11.dp))
                                    Text(
                                        text = if (isFolder || CrescentItemKeys.isFolderKey(activeDragKey ?: "")) "Add to Folder" else "Create Folder",
                                        style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber, fontWeight = FontWeight.Bold, fontSize = 9.sp),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CrescentQuickShadeSheet(
    state: CrescentUiState,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleTorch: () -> Unit,
    onOpenSystemAction: (String) -> Unit,
    onOpenStockOs: () -> Unit,
    onOpenPowerMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    val s = state.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66030816))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 32.dp,
            baseAlpha = 0.50f,
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .testTag("crescent_quick_shade"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.crescent_quick_shade),
                            style = MaterialTheme.typography.titleLarge.copy(color = OnSkyPrimary, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "${state.batteryPercent}%${if (state.isCharging) " · Charging" else ""}",
                            style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("shade_settings_button")) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Crescent Settings", tint = OnSkyPrimary)
                        }
                        IconButton(onClick = onOpenPowerMenu, modifier = Modifier.testTag("shade_power_button")) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power menu", tint = Color(0xFFFF8A8A))
                        }
                        IconButton(onClick = onClose, modifier = Modifier.testTag("shade_close_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close quick shade", tint = OnSkyPrimary)
                        }
                    }
                }

                // Quick tiles row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ShadeToggleChip(
                        icon = Icons.Rounded.Wifi,
                        label = "Wi-Fi",
                        active = false,
                        onClick = { onOpenSystemAction(Settings.ACTION_WIFI_SETTINGS) },
                        modifier = Modifier.weight(1f),
                        testTag = "shade_wifi_tile",
                    )
                    ShadeToggleChip(
                        icon = Icons.Rounded.Bluetooth,
                        label = "Bluetooth",
                        active = false,
                        onClick = { onOpenSystemAction(Settings.ACTION_BLUETOOTH_SETTINGS) },
                        modifier = Modifier.weight(1f),
                        testTag = "shade_bluetooth_tile",
                    )
                    ShadeToggleChip(
                        icon = if (state.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        label = "Torch",
                        active = state.isTorchOn,
                        onClick = onToggleTorch,
                        modifier = Modifier.weight(1f),
                        testTag = "shade_torch_tile",
                    )
                }

                ShadeSliderCard(
                    icon = Icons.Rounded.Brightness6,
                    label = "Brightness",
                    valueText = "${(state.brightnessFraction * 100).roundToInt()}%",
                    value = state.brightnessFraction,
                    onValueChange = onBrightnessChange,
                    testTag = "shade_brightness_slider",
                )

                ShadeSliderCard(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    label = "Media Volume",
                    valueText = "${(state.mediaVolumeFraction * 100).roundToInt()}%",
                    value = state.mediaVolumeFraction,
                    onValueChange = onVolumeChange,
                    testTag = "shade_volume_slider",
                )

                // Bottom quick actions: Stock OS + Power
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onOpenStockOs)
                            .padding(horizontal = 14.dp)
                            .testTag("shade_stock_os_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stock OS", style = MaterialTheme.typography.labelLarge.copy(color = OnSkyPrimary))
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF4A2029).copy(alpha = 0.65f))
                            .clickable(onClick = onOpenPowerMenu)
                            .padding(horizontal = 14.dp)
                            .testTag("shade_power_action_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = Color(0xFFFFB0B0), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Power", style = MaterialTheme.typography.labelLarge.copy(color = Color(0xFFFFD8D8)))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShadeToggleChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (active) RainBlue.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
        animationSpec = CrescentMotion.fadeSpec(200),
        label = "shade_tile_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = Color.White.copy(alpha = if (active) 0.42f else 0.14f),
        animationSpec = CrescentMotion.fadeSpec(200),
        label = "shade_tile_border",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) Color(0xFF041124) else OnSkyPrimary,
        animationSpec = CrescentMotion.fadeSpec(200),
        label = "shade_tile_content",
    )
    val labelColor by animateColorAsState(
        targetValue = if (active) Color(0xFF041124) else OnSkySecondary,
        animationSpec = CrescentMotion.fadeSpec(200),
        label = "shade_tile_label",
    )

    Column(
        modifier = modifier
            .height(68.dp)
            .crescentPressScale(interactionSource, pressedScale = 0.92f)
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = labelColor,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

@Composable
private fun ShadeSliderCard(
    icon: ImageVector,
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary),
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = OnSkyPrimary,
                activeTrackColor = RainBlue,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f),
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
