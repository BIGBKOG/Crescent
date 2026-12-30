package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.CrescentUiState
import com.example.model.DeviceAppInfo
import com.example.model.HomeFolderData
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.ThermalCoral

/**
 * Glassmorphic 2×2 mini icon preview rendered on the Home Screen grid and inside the App Drawer.
 */
@Composable
fun CrescentFolderIcon(
    folder: HomeFolderData,
    installedApps: List<DeviceAppInfo>,
    size: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val previewItems = remember(folder.itemKeys, installedApps) {
        folder.itemKeys.mapNotNull { resolveCrescentItem(it, installedApps) }.take(4)
    }
    val shape = RoundedCornerShape(cornerRadius)
    val miniGap = (size * 0.06f).coerceAtLeast(2.dp)
    val innerPadding = (size * 0.12f).coerceAtLeast(4.dp)
    val miniSize = ((size - innerPadding * 2 - miniGap) / 2f).coerceAtLeast(8.dp)
    val miniCorner = (miniSize * 0.28f).coerceAtLeast(3.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.11f),
                    )
                )
            )
            .border(0.9.dp, Color.White.copy(alpha = 0.34f), shape)
            .padding(innerPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(miniGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(miniGap)) {
                previewItems.getOrNull(0)?.let {
                    CrescentItemIcon(item = it, size = miniSize, cornerRadius = miniCorner)
                } ?: Box(modifier = Modifier.size(miniSize))
                previewItems.getOrNull(1)?.let {
                    CrescentItemIcon(item = it, size = miniSize, cornerRadius = miniCorner)
                } ?: Box(modifier = Modifier.size(miniSize))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(miniGap)) {
                previewItems.getOrNull(2)?.let {
                    CrescentItemIcon(item = it, size = miniSize, cornerRadius = miniCorner)
                } ?: Box(modifier = Modifier.size(miniSize))
                previewItems.getOrNull(3)?.let {
                    CrescentItemIcon(item = it, size = miniSize, cornerRadius = miniCorner)
                } ?: Box(modifier = Modifier.size(miniSize))
            }
        }
    }
}

/**
 * Origin-anchored liquid-glass spring overlay for both Home Screen and App Drawer folders.
 * Expands fluidly out of the exact tapped folder tile and collapses smoothly back into it on close,
 * keeping the dialog mounted throughout the exit spring so it never abruptly pops away.
 */
@Composable
fun AnimatedCrescentFolderOverlay(
    state: CrescentUiState,
    crossDrag: CrescentCrossLayerDragState,
    onLaunchItem: (String) -> Unit,
    onRenameFolder: (String, String, Boolean) -> Unit,
    onMoveAppOut: (String, String, Boolean) -> Unit,
    onRemoveAppFromFolder: (String, String, Boolean) -> Unit,
    onSendItemToHome: (String, Offset) -> Unit,
    onClose: () -> Unit,
) {
    val targetFolderId = state.openFolderId
    val targetIsDrawer = state.openFolderIsDrawer
    val liveTargetFolder = targetFolderId?.let { id ->
        if (targetIsDrawer) state.settings.drawerFolders[id] else state.settings.folders[id]
    }

    var cachedFolder by remember { mutableStateOf<HomeFolderData?>(null) }
    var cachedIsDrawer by remember { mutableStateOf(false) }
    var cachedOriginBounds by remember { mutableStateOf<Rect?>(null) }
    val progress = remember { Animatable(0f) }

    // Keep cached folder synced while open, and drive silky spring open/close transitions
    LaunchedEffect(targetFolderId, targetIsDrawer, liveTargetFolder) {
        if (liveTargetFolder != null) {
            cachedFolder = liveTargetFolder
            cachedIsDrawer = targetIsDrawer
            cachedOriginBounds = crossDrag.getFolderBounds(targetIsDrawer, liveTargetFolder.id)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = 300f,
                    visibilityThreshold = 0.002f,
                ),
            )
        } else if (cachedFolder != null) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 430f,
                    visibilityThreshold = 0.005f,
                ),
            )
            cachedFolder = null
        }
    }

    val folderToRender = liveTargetFolder ?: cachedFolder
    if (folderToRender != null && (liveTargetFolder != null || progress.value > 0.008f)) {
        val rawP = progress.value
        val clampedP = rawP.coerceIn(0f, 1f)
        val isDrawerFolder = if (liveTargetFolder != null) targetIsDrawer else cachedIsDrawer
        val origin = cachedOriginBounds
        val rootCenterX = crossDrag.rootSize.width / 2f
        val rootCenterY = crossDrag.rootSize.height / 2f
        val offsetX = if (origin != null && rootCenterX > 0f) (origin.center.x - rootCenterX) * (1f - rawP) else 0f
        val offsetY = if (origin != null && rootCenterY > 0f) (origin.center.y - rootCenterY) * (1f - rawP) else 0f

        BackHandler(enabled = liveTargetFolder != null) { onClose() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(40f)
                .background(Color(0xFF020714).copy(alpha = 0.58f * clampedP))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = liveTargetFolder != null,
                    onClick = onClose,
                )
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .testTag("crescent_folder_backdrop"),
            contentAlignment = Alignment.Center,
        ) {
            val dynamicCornerDp = (18f + 12f * clampedP).dp
            CrescentFolderDialogCard(
                folder = folderToRender,
                isDrawerFolder = isDrawerFolder,
                state = state,
                expansionProgress = rawP,
                cornerRadius = dynamicCornerDp,
                onLaunchItem = onLaunchItem,
                onRenameFolder = { newName -> onRenameFolder(folderToRender.id, newName, isDrawerFolder) },
                onMoveAppOut = { itemKey -> onMoveAppOut(folderToRender.id, itemKey, isDrawerFolder) },
                onRemoveAppFromFolder = { itemKey -> onRemoveAppFromFolder(folderToRender.id, itemKey, isDrawerFolder) },
                onSendItemToHome = { itemKey ->
                    val startCenter = origin?.center ?: Offset(rootCenterX, rootCenterY)
                    onClose()
                    onSendItemToHome(itemKey, startCenter)
                },
                onClose = onClose,
                modifier = Modifier
                    .graphicsLayer {
                        translationX = offsetX
                        translationY = offsetY
                        scaleX = (0.24f + 0.76f * rawP).coerceAtLeast(0.18f)
                        scaleY = (0.20f + 0.80f * rawP).coerceAtLeast(0.18f)
                        alpha = (rawP * 1.55f).coerceIn(0f, 1f)
                        shadowElevation = 28f * clampedP
                    },
            )
        }
    }
}

@Composable
private fun CrescentFolderDialogCard(
    folder: HomeFolderData,
    isDrawerFolder: Boolean,
    state: CrescentUiState,
    expansionProgress: Float,
    cornerRadius: Dp,
    onLaunchItem: (String) -> Unit,
    onRenameFolder: (String) -> Unit,
    onMoveAppOut: (String) -> Unit,
    onRemoveAppFromFolder: (String) -> Unit,
    onSendItemToHome: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    var isRenaming by remember(folder.id) { mutableStateOf(false) }
    var nameDraft by remember(folder.id, folder.name) { mutableStateOf(folder.name) }
    var selectedItemKey by remember(folder.id) { mutableStateOf<String?>(null) }
    val clampedP = expansionProgress.coerceIn(0f, 1f)

    val resolvedItems = remember(folder.itemKeys, state.installedApps) {
        folder.itemKeys.mapNotNull { resolveCrescentItem(it, state.installedApps) }
    }

    LaunchedEffect(folder.itemKeys) {
        if (selectedItemKey != null && selectedItemKey !in folder.itemKeys) {
            selectedItemKey = null
        }
    }

    LiquidGlassSurface(
        frostedEnabled = s.frostedEnabled,
        blurDp = s.glassBlurDp * (0.55f + 0.45f * clampedP),
        tiltX = state.tiltX,
        tiltY = state.tiltY,
        gyroEnabled = s.gyroPhysicsEnabled,
        cornerRadius = cornerRadius,
        baseAlpha = 0.56f,
        modifier = modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .border(
                width = (0.7f + 0.5f * clampedP).dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.36f * clampedP),
                        RainBlue.copy(alpha = 0.16f * clampedP),
                        Color.White.copy(alpha = 0.14f * clampedP),
                    )
                ),
                shape = RoundedCornerShape(cornerRadius),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .testTag("crescent_folder_dialog"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Folder Title / Rename Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val headerP = ((expansionProgress - 0.10f) / 0.65f).coerceIn(0f, 1f)
                        alpha = headerP
                        translationY = (1f - headerP) * 14f
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isRenaming) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.9.dp, RainBlue.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = nameDraft,
                            onValueChange = { if (it.length <= 24) nameDraft = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            cursorBrush = SolidColor(RainBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onRenameFolder(nameDraft.trim().ifEmpty { "Folder" })
                                    isRenaming = false
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("folder_name_input"),
                        )
                    }
                    IconButton(
                        onClick = {
                            onRenameFolder(nameDraft.trim().ifEmpty { "Folder" })
                            isRenaming = false
                        },
                        modifier = Modifier.testTag("folder_rename_save_button"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = "Save folder name", tint = RainBlue)
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                nameDraft = folder.name
                                isRenaming = true
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("folder_title_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename folder",
                            tint = OnSkySecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("folder_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close folder", tint = OnSkyPrimary)
                    }
                }
            }

            // Apps inside folder with fluid staggered spring pop-in
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 100.dp, max = 320.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(resolvedItems, key = { _, item -> item.key }) { idx, item ->
                    val isSelected = selectedItemKey == item.key
                    val interactionSource = remember(item.key) { MutableInteractionSource() }
                    val itemDelay = 0.08f + (idx.coerceAtMost(10) * 0.025f)
                    val itemP = ((expansionProgress - itemDelay) / 0.58f).coerceIn(0f, 1.12f)
                    val itemAlpha = itemP.coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .graphicsLayer {
                                val sVal = 0.72f + 0.28f * itemP
                                scaleX = sVal
                                scaleY = sVal
                                alpha = itemAlpha
                                translationY = (1f - itemAlpha) * 20f
                            }
                            .crescentPressScale(interactionSource, pressedScale = 0.88f)
                            .clip(RoundedCornerShape(14.dp))
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(RainBlue.copy(alpha = 0.18f))
                                        .border(1.dp, RainBlue.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                },
                            )
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (selectedItemKey != null) {
                                        selectedItemKey = if (isSelected) null else item.key
                                    } else {
                                        onClose()
                                        onLaunchItem(item.key)
                                    }
                                },
                                onLongClick = {
                                    selectedItemKey = if (isSelected) null else item.key
                                },
                            )
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("folder_item_${item.key}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        CrescentItemIcon(
                            item = item,
                            size = 50.dp,
                            cornerRadius = 14.dp,
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = OnSkyPrimary,
                                fontSize = 11.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Inline quick-actions strip when user long-presses an app inside the folder
            AnimatedVisibility(
                visible = selectedItemKey != null,
                enter = fadeIn(CrescentMotion.fadeSpec(160)) + scaleIn(initialScale = 0.94f),
                exit = fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.94f),
            ) {
                val activeKey = selectedItemKey
                if (activeKey != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        if (isDrawerFolder) {
                            TextButton(
                                onClick = {
                                    onSendItemToHome(activeKey)
                                    selectedItemKey = null
                                },
                                modifier = Modifier.testTag("folder_send_home_button"),
                            ) {
                                Icon(Icons.Rounded.NorthEast, contentDescription = null, tint = RainBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("To Home", color = OnSkyPrimary, maxLines = 1)
                            }
                            TextButton(
                                onClick = {
                                    onMoveAppOut(activeKey)
                                    selectedItemKey = null
                                },
                                modifier = Modifier.testTag("folder_move_out_drawer_button"),
                            ) {
                                Icon(Icons.Rounded.DriveFileMove, contentDescription = null, tint = OnSkySecondary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("To Drawer", color = OnSkyPrimary, maxLines = 1)
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    onMoveAppOut(activeKey)
                                    selectedItemKey = null
                                },
                                modifier = Modifier.testTag("folder_move_out_button"),
                            ) {
                                Icon(Icons.Rounded.DriveFileMove, contentDescription = null, tint = RainBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("To Home", color = OnSkyPrimary, maxLines = 1)
                            }
                            TextButton(
                                onClick = {
                                    onRemoveAppFromFolder(activeKey)
                                    selectedItemKey = null
                                },
                                modifier = Modifier.testTag("folder_remove_app_button"),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = ThermalCoral, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Remove", color = ThermalCoral, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (selectedItemKey == null) {
                Text(
                    text = if (isDrawerFolder) {
                        "Long-press an app to send Home or take out · Tap title to rename"
                    } else {
                        "Long-press an app to move it out · Tap title to rename"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = clampedP },
                )
            }
        }
    }
}
