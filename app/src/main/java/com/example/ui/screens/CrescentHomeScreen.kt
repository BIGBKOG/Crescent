package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.R
import com.example.launcher.CrescentWidgetHostManager
import com.example.model.CrescentItemKeys
import com.example.model.CrescentUiState
import com.example.model.HomePageData
import com.example.ui.components.CrescentCrossLayerDragState
import com.example.ui.components.CrescentFolderIcon
import com.example.ui.components.CrescentHomeWidgetCard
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
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CrescentHomeScreen(
    state: CrescentUiState,
    widgetHostManager: CrescentWidgetHostManager,
    crossDrag: CrescentCrossLayerDragState,
    onPageChanged: (Int) -> Unit,
    onTogglePulsePill: () -> Unit,
    onToggleHomeEditMode: (Boolean) -> Unit,
    onToggleTopClock: (Boolean) -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onCreateNewPageForDrag: () -> Int?,
    onOpenAppDrawer: () -> Unit,
    onOpenQuickShade: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenSystemAction: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onUpdateWidgetBounds: (Int, String, Int, Int, Int, Int) -> Unit,
    onRemoveWidget: (Int, String) -> Unit,
    onMoveWidgetToGrid: (Int, String, Int, Int) -> Unit,
    onMoveWidgetPage: (Int, String, Int) -> Unit,
    onMoveAppSlot: (Int, Int, Int) -> Unit,
    onMoveAppToAdjacentPage: (String, Int) -> Unit,
    onCreateOrMergeFolder: (Int, Int, Int) -> Unit,
    onOpenFolder: (String) -> Unit,
    onAddAppToDockDirect: (String) -> Unit,
    onLaunchItem: (String) -> Unit,
    onItemLongPress: (String) -> Unit,
    onEditDock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    val pages = s.pages.ifEmpty { listOf(HomePageData(id = "page_1")) }
    val haptic = LocalHapticFeedback.current
    val pagerState = rememberPagerState(
        initialPage = state.activePageIndex.coerceIn(0, pages.lastIndex),
        pageCount = { pages.size },
    )

    var localHomeEdgeDir by remember { mutableIntStateOf(0) }
    var localHomeEdgeCreatesPage by remember { mutableStateOf(false) }
    var localHomeHoverDock by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }
    LaunchedEffect(state.activePageIndex, pages.size) {
        val target = state.activePageIndex.coerceIn(0, pages.lastIndex)
        if (pagerState.currentPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    if (state.isHomeEditMode) {
        BackHandler { onToggleHomeEditMode(false) }
    }

    var dragAccum by remember { mutableFloatStateOf(0f) }

    val dockItems = remember(s.dockKeys, s.showStockOsShortcut, state.installedApps) {
        s.dockKeys
            .filter { it != CrescentItemKeys.STOCK_OS || s.showStockOsShortcut }
            .mapNotNull { resolveCrescentItem(it, state.installedApps) }
    }
    val dockDropActive = crossDrag.isHoveringDock || localHomeHoverDock
    val activeEdgeDir = localHomeEdgeDir
    val activeEdgeCreatesPage = localHomeEdgeCreatesPage

    val wallpaperPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_crescent_wallpaper_1798427472727)
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060C1C))
            .onGloballyPositioned { coords -> crossDrag.rootSize = coords.size }
            .pointerInput(state.isHomeEditMode) {
                if (!state.isHomeEditMode) {
                    detectVerticalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                        onDragEnd = {
                            if (dragAccum > 120f) onOpenQuickShade()
                            else if (dragAccum < -120f) onOpenAppDrawer()
                            dragAccum = 0f
                        },
                    )
                }
            },
    ) {
        val pagePosition = pagerState.currentPage + pagerState.currentPageOffsetFraction
        val overlayOpen = state.activeOverlay != com.example.model.CrescentOverlay.NONE || state.selectedActionItemKey != null
        val backdropScale by animateFloatAsState(
            targetValue = if (overlayOpen) 1.05f else 1.09f,
            animationSpec = CrescentMotion.gentleSpring(),
            label = "wallpaper_overlay_scale",
        )
        val dimAlpha by animateFloatAsState(
            targetValue = if (overlayOpen) maxOf(s.wallpaperDim, 0.36f) else s.wallpaperDim,
            animationSpec = CrescentMotion.fadeSpec(220),
            label = "wallpaper_dim_alpha",
        )

        AsyncImage(
            model = R.drawable.img_crescent_wallpaper_1798427472727,
            contentDescription = "Crescent wallpaper",
            placeholder = wallpaperPreviewPainter,
            error = wallpaperPreviewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = backdropScale
                    scaleY = backdropScale
                    // Smooth horizontal parallax across home pages
                    val maxShift = (pages.size - 1).coerceAtLeast(1)
                    val normalized = (pagePosition / maxShift.toFloat()) - 0.5f
                    translationX = -normalized * 48f * density
                },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x4D050A17),
                            Color(0x18050A17),
                            Color(0x70050A17),
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = dimAlpha))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: smoothly morph between Pulse Pill and Home Edit toolbar
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = state.isHomeEditMode,
                    transitionSpec = {
                        (fadeIn(CrescentMotion.fadeSpec(200)) +
                            slideInVertically(CrescentMotion.snappySpring()) { if (targetState) -it / 2 else it / 2 } +
                            scaleIn(initialScale = 0.92f, animationSpec = CrescentMotion.snappySpring()))
                            .togetherWith(
                                fadeOut(CrescentMotion.fadeSpec(150)) +
                                    scaleOut(targetScale = 0.94f, animationSpec = CrescentMotion.fadeSpec(150))
                            )
                    },
                    label = "top_bar_morph",
                ) { editMode ->
                    if (editMode) {
                        HomeEditToolbar(
                            pageNumber = pagerState.currentPage + 1,
                            pageCount = pages.size,
                            showTopClock = s.showTopClock,
                            frostedEnabled = s.frostedEnabled,
                            blurDp = s.glassBlurDp,
                            onAddWidget = onOpenWidgetPicker,
                            onToggleClock = { onToggleTopClock(!s.showTopClock) },
                            onAddPage = onAddPage,
                            onRemovePage = onRemoveCurrentPage,
                            onDone = { onToggleHomeEditMode(false) },
                        )
                    } else {
                        PulsePillHeader(
                            state = state,
                            onToggle = onTogglePulsePill,
                            onOpenShade = onOpenQuickShade,
                            onOpenDrawer = onOpenAppDrawer,
                        )
                    }
                }
            }

            // Combined 8-row canvas: smoothly glide between 2-row Top Clock + 5×6 grid and full 5×8 grid
            val clockWeight by animateFloatAsState(
                targetValue = if (s.showTopClock) 2f else 0.001f,
                animationSpec = CrescentMotion.fluidSpring(),
                label = "top_clock_weight",
            )
            val clockAlpha = ((clockWeight - 0.1f) / 1.9f).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (clockWeight > 0.02f) {
                    TopClockHeader(
                        isEditMode = state.isHomeEditMode,
                        onEnterEditMode = { onToggleHomeEditMode(true) },
                        onRemoveClock = { onToggleTopClock(false) },
                        modifier = Modifier
                            .weight(clockWeight)
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                alpha = clockAlpha
                                scaleX = 0.92f + 0.08f * clockAlpha
                                scaleY = 0.92f + 0.08f * clockAlpha
                            },
                    )
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight((8f - clockWeight).coerceAtLeast(6f))
                        .fillMaxWidth()
                        .testTag("crescent_home_pager"),
                ) { pageIndex ->
                    val page = pages[pageIndex]
                    val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val sVal = 1f - absOffset * 0.06f
                                scaleX = sVal
                                scaleY = sVal
                                alpha = 1f - absOffset * 0.35f
                            }
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { onToggleHomeEditMode(true) },
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        UnifiedHomeGrid(
                            page = page,
                            pageIndex = pageIndex,
                            pageCount = pages.size,
                            isActivePage = pageIndex == pagerState.currentPage,
                            state = state,
                            widgetHostManager = widgetHostManager,
                            crossDrag = crossDrag,
                            isEditMode = state.isHomeEditMode,
                            onOpenSearch = onOpenAppDrawer,
                            onToggleTorch = onToggleTorch,
                            onOpenSystemAction = onOpenSystemAction,
                            onOpenShade = onOpenQuickShade,
                            onOpenSettings = onOpenSettings,
                            onNoteChange = onNoteChange,
                            onUpdateWidgetBounds = { wId, col, row, spanC, spanR ->
                                onUpdateWidgetBounds(pageIndex, wId, col, row, spanC, spanR)
                            },
                            onRemoveWidget = { wId -> onRemoveWidget(pageIndex, wId) },
                            onMoveWidgetToGrid = { wId, col, row ->
                                onMoveWidgetToGrid(pageIndex, wId, col, row)
                            },
                            onMoveWidgetPage = { wId, delta -> onMoveWidgetPage(pageIndex, wId, delta) },
                            onMoveAppSlot = { from, to -> onMoveAppSlot(pageIndex, from, to) },
                            onMoveAppToAdjacentPage = onMoveAppToAdjacentPage,
                            onCreateOrMergeFolder = { from, to -> onCreateOrMergeFolder(pageIndex, from, to) },
                            onOpenFolder = onOpenFolder,
                            onAddAppToDockDirect = onAddAppToDockDirect,
                            onLocalEdgeStateChange = { dir, creates ->
                                localHomeEdgeDir = dir
                                localHomeEdgeCreatesPage = creates
                            },
                            onLocalHoverDockChange = { hovering -> localHomeHoverDock = hovering },
                            onLaunchItem = onLaunchItem,
                            onItemLongPress = onItemLongPress,
                            modifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxSize(),
                        )
                    }
                }
            }

            // Page indicator dots + hint
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AnimatedContent(
                    targetState = pages.size > 1 || state.isHomeEditMode,
                    transitionSpec = {
                        fadeIn(CrescentMotion.fadeSpec(200)).togetherWith(fadeOut(CrescentMotion.fadeSpec(150)))
                    },
                    label = "page_indicator_swap",
                ) { showDots ->
                    if (showDots) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("home_page_indicators"),
                        ) {
                            pages.indices.forEach { idx ->
                                val isActive = idx == pagerState.currentPage
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isActive) 20.dp else 6.dp,
                                    animationSpec = CrescentMotion.snappySpring(),
                                    label = "dot_width",
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = if (isActive) RainBlue else Color.White.copy(alpha = 0.34f),
                                    animationSpec = CrescentMotion.fadeSpec(200),
                                    label = "dot_color",
                                )
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(dotWidth)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                            AnimatedVisibility(
                                visible = state.isHomeEditMode,
                                enter = fadeIn(CrescentMotion.fadeSpec(180)) + scaleIn(initialScale = 0.7f),
                                exit = fadeOut(CrescentMotion.fadeSpec(140)) + scaleOut(targetScale = 0.7f),
                            ) {
                                Row {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${s.gridColumns}×${s.gridRows}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = SolarAmber,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Long-press home to edit · ${s.gridColumns}×${s.gridRows} grid · Swipe up for apps",
                            style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Drop hint pill floating right above Bottom Bar during drag
                AnimatedVisibility(
                    visible = dockDropActive,
                    enter = fadeIn(CrescentMotion.fadeSpec(150)) + scaleIn(initialScale = 0.85f),
                    exit = fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.85f),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xE608142A))
                            .border(1.dp, RainBlue, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Drop in Bottom Bar",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = RainBlue,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                // Customizable Frosted Bottom Bar
                val dockCorner by animateDpAsState(
                    targetValue = s.glassCornerDp.dp,
                    animationSpec = CrescentMotion.dpSpring(),
                    label = "dock_corner_radius",
                )
                val dockIconSize by animateDpAsState(
                    targetValue = s.dockIconDp.dp,
                    animationSpec = CrescentMotion.dpSpring(),
                    label = "dock_icon_size",
                )
                val dockBorderColor by animateColorAsState(
                    targetValue = if (dockDropActive) RainBlue else Color.Transparent,
                    animationSpec = CrescentMotion.fadeSpec(150),
                    label = "dock_drop_border",
                )
                val dockScale by animateFloatAsState(
                    targetValue = if (dockDropActive) 1.035f else 1f,
                    animationSpec = CrescentMotion.snappySpring(),
                    label = "dock_drop_scale",
                )
                LiquidGlassSurface(
                    frostedEnabled = s.frostedEnabled,
                    blurDp = s.glassBlurDp,
                    tiltX = state.tiltX,
                    tiltY = state.tiltY,
                    gyroEnabled = s.gyroPhysicsEnabled,
                    cornerRadius = dockCorner,
                    baseAlpha = if (dockDropActive) 0.52f else 0.36f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords -> crossDrag.dockBounds = coords.boundsInRoot() }
                        .graphicsLayer {
                            scaleX = dockScale
                            scaleY = dockScale
                        }
                        .border(
                            width = if (dockDropActive) 2.dp else 0.dp,
                            color = dockBorderColor,
                            shape = RoundedCornerShape(dockCorner),
                        )
                        .animateContentSize(animationSpec = CrescentMotion.fluidSpring())
                        .combinedClickable(
                            onClick = { if (dockItems.isEmpty()) onEditDock() },
                            onLongClick = onEditDock,
                        )
                        .testTag("crescent_home_dock"),
                ) {
                    if (dockItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Bottom bar empty · Tap to add apps",
                                style = MaterialTheme.typography.labelLarge.copy(color = RainBlue),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            dockItems.forEach { item ->
                                val interactionSource = remember { MutableInteractionSource() }
                                Column(
                                    modifier = Modifier
                                        .crescentPressScale(interactionSource, pressedScale = 0.88f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .combinedClickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                            onClick = { onLaunchItem(item.key) },
                                            onLongClick = { onItemLongPress(item.key) },
                                        )
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .testTag("dock_item_${item.key}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    CrescentItemIcon(
                                        item = item,
                                        size = dockIconSize,
                                        cornerRadius = (dockIconSize * 0.31f).coerceIn(10.dp, 18.dp),
                                    )
                                    if (s.showDockLabels) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall.copy(color = OnSkySecondary),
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
        }

        // Edge-drag glowing page-switch / "+ New Page" indicators on screen sides
        AnimatedVisibility(
            visible = activeEdgeDir < 0,
            enter = fadeIn(CrescentMotion.fadeSpec(140)),
            exit = fadeOut(CrescentMotion.fadeSpec(120)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .zIndex(25f),
        ) {
            EdgePageIndicatorPill(
                label = "Page ${pagerState.currentPage.coerceAtLeast(1)}",
                isLeft = true,
                createsNewPage = false,
            )
        }
        AnimatedVisibility(
            visible = activeEdgeDir > 0,
            enter = fadeIn(CrescentMotion.fadeSpec(140)),
            exit = fadeOut(CrescentMotion.fadeSpec(120)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .zIndex(25f),
        ) {
            EdgePageIndicatorPill(
                label = if (activeEdgeCreatesPage) "New Page" else "Page ${(pagerState.currentPage + 2).coerceAtMost(pages.size)}",
                isLeft = false,
                createsNewPage = activeEdgeCreatesPage,
            )
        }
    }
}

@Composable
private fun EdgePageIndicatorPill(
    label: String,
    isLeft: Boolean,
    createsNewPage: Boolean,
) {
    val accent = if (createsNewPage) SolarAmber else RainBlue
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xE0071226))
            .border(1.5.dp, accent, RoundedCornerShape(22.dp))
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = when {
                createsNewPage -> Icons.Rounded.Add
                isLeft -> Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                else -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
            },
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = OnSkyPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopClockHeader(
    isEditMode: Boolean,
    onEnterEditMode: () -> Unit,
    onRemoveClock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var timeText by remember { mutableStateOf(formatClock()) }
    var dateText by remember { mutableStateOf(formatDate()) }
    LaunchedEffect(Unit) {
        while (true) {
            timeText = formatClock()
            dateText = formatDate()
            delay(15_000L)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .then(
                if (isEditMode) {
                    Modifier
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = {},
                onLongClick = onEnterEditMode,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            )
            .testTag("home_top_clock_header"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    color = OnSkyPrimary,
                    fontSize = 62.sp,
                    fontWeight = FontWeight.Thin,
                    letterSpacing = (-2).sp,
                ),
                maxLines = 1,
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = OnSkySecondary,
                    fontWeight = FontWeight.Normal,
                ),
                maxLines = 1,
            )
        }

        if (isEditMode) {
            IconButton(
                onClick = onRemoveClock,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .testTag("remove_top_clock_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC3A1B24))
                        .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove top clock to unlock 5x8 grid",
                        tint = Color(0xFFFF9A9A),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = "Tap × to unlock 5×8",
                style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun HomeEditToolbar(
    pageNumber: Int,
    pageCount: Int,
    showTopClock: Boolean,
    frostedEnabled: Boolean,
    blurDp: Float,
    onAddWidget: () -> Unit,
    onToggleClock: () -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: () -> Unit,
    onDone: () -> Unit,
) {
    LiquidGlassSurface(
        frostedEnabled = frostedEnabled,
        blurDp = blurDp,
        cornerRadius = 999.dp,
        baseAlpha = 0.56f,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_edit_toolbar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ToolbarChip(
                    icon = Icons.Rounded.Widgets,
                    label = "Widget",
                    onClick = onAddWidget,
                    testTag = "home_add_widget_button",
                )
                ToolbarChip(
                    icon = Icons.Rounded.AccessTime,
                    label = if (showTopClock) "5×6" else "5×8",
                    tint = if (showTopClock) OnSkyPrimary else SolarAmber,
                    onClick = onToggleClock,
                    testTag = "home_toggle_clock_button",
                )
                ToolbarChip(
                    icon = Icons.Rounded.NoteAdd,
                    label = "Page",
                    onClick = onAddPage,
                    testTag = "home_add_page_button",
                )
                if (pageCount > 1) {
                    ToolbarChip(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "P$pageNumber",
                        tint = Color(0xFFFF9A9A),
                        onClick = onRemovePage,
                        testTag = "home_delete_page_button",
                    )
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(RainBlue)
                    .clickable(onClick = onDone)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("home_edit_done_button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color(0xFF041124),
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun ToolbarChip(
    icon: ImageVector,
    label: String,
    tint: Color = OnSkyPrimary,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = tint,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun PulsePillHeader(
    state: CrescentUiState,
    onToggle: () -> Unit,
    onOpenShade: () -> Unit,
    onOpenDrawer: () -> Unit,
) {
    val s = state.settings
    val cornerRadius by animateDpAsState(
        targetValue = if (state.isPulsePillExpanded) 26.dp else 999.dp,
        animationSpec = CrescentMotion.dpSpring(),
        label = "pulse_pill_corner",
    )
    val verticalPad by animateDpAsState(
        targetValue = if (state.isPulsePillExpanded) 12.dp else 8.dp,
        animationSpec = CrescentMotion.dpSpring(),
        label = "pulse_pill_pad",
    )
    val moonRotation by animateFloatAsState(
        targetValue = if (state.isPulsePillExpanded) -22f else 0f,
        animationSpec = CrescentMotion.snappySpring(),
        label = "pulse_moon_rot",
    )
    val interactionSource = remember { MutableInteractionSource() }

    LiquidGlassSurface(
        frostedEnabled = s.frostedEnabled,
        blurDp = s.glassBlurDp,
        tiltX = state.tiltX,
        tiltY = state.tiltY,
        gyroEnabled = s.gyroPhysicsEnabled,
        cornerRadius = cornerRadius,
        baseAlpha = 0.42f,
        modifier = Modifier
            .crescentPressScale(interactionSource, pressedScale = 0.96f)
            .animateContentSize(animationSpec = CrescentMotion.fluidSpring())
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle,
            )
            .testTag("crescent_pulse_pill"),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = verticalPad,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = stringResource(R.string.crescent_pulse_pill),
                    tint = SolarAmber,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = moonRotation },
                )
                Text(
                    text = "Crescent",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Text(text = "·", color = OnSkyMuted)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = if (state.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = OnSkySecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${state.batteryPercent}%",
                        style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                    )
                }
            }

            AnimatedVisibility(
                visible = state.isPulsePillExpanded,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (state.isCharging) "Charging · ${state.batteryPercent}%" else "Battery · ${state.batteryPercent}%",
                        style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = "Quick Shade",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = RainBlue,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.clickable(onClick = onOpenShade),
                        )
                        Text(
                            text = "Apps",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Medium,
                            ),
                            modifier = Modifier.clickable(onClick = onOpenDrawer),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnifiedHomeGrid(
    page: HomePageData,
    pageIndex: Int,
    pageCount: Int,
    isActivePage: Boolean,
    state: CrescentUiState,
    widgetHostManager: CrescentWidgetHostManager,
    crossDrag: CrescentCrossLayerDragState,
    isEditMode: Boolean,
    onOpenSearch: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenSystemAction: (String) -> Unit,
    onOpenShade: () -> Unit,
    onOpenSettings: () -> Unit,
    onNoteChange: (String) -> Unit,
    onUpdateWidgetBounds: (String, Int, Int, Int, Int) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onMoveWidgetToGrid: (String, Int, Int) -> Unit,
    onMoveWidgetPage: (String, Int) -> Unit,
    onMoveAppSlot: (Int, Int) -> Unit,
    onMoveAppToAdjacentPage: (String, Int) -> Unit,
    onCreateOrMergeFolder: (Int, Int) -> Unit,
    onOpenFolder: (String) -> Unit,
    onAddAppToDockDirect: (String) -> Unit,
    onLocalEdgeStateChange: (Int, Boolean) -> Unit,
    onLocalHoverDockChange: (Boolean) -> Unit,
    onLaunchItem: (String) -> Unit,
    onItemLongPress: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cols = state.settings.gridColumns
    val totalRows = state.settings.gridRows
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val edgeZonePx = with(density) { 36.dp.toPx() }

    val latestPage by rememberUpdatedState(page)
    val latestTotalRows by rememberUpdatedState(totalRows)
    val latestCols by rememberUpdatedState(cols)
    val latestPageCount by rememberUpdatedState(pageCount)
    val latestRootWidth by rememberUpdatedState(crossDrag.rootSize.width.toFloat())
    val latestDockBounds by rememberUpdatedState(crossDrag.dockBounds)

    var gridRootBounds by remember { mutableStateOf(Rect.Zero) }
    var draggingAppSlot by remember { mutableIntStateOf(-1) }
    var draggingAppKey by remember { mutableStateOf<String?>(null) }
    var draggingWidgetId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragTouchStartInItem by remember { mutableStateOf(Offset.Zero) }
    var hoverCol by remember { mutableIntStateOf(-1) }
    var hoverRow by remember { mutableIntStateOf(-1) }
    var localFolderMergeArmed by remember { mutableStateOf(false) }
    var localHoverDock by remember { mutableStateOf(false) }
    var localEdgeDir by remember { mutableIntStateOf(0) }
    var localEdgeCreatesPage by remember { mutableStateOf(false) }

    // Tactile spring bounce & velocity tilt driven by grid-cell crossings
    val cellCrossBounce = remember { Animatable(1f) }
    var lastBouncedCol by remember { mutableIntStateOf(-1) }
    var lastBouncedRow by remember { mutableIntStateOf(-1) }
    var dragTiltTarget by remember { mutableFloatStateOf(0f) }
    val smoothDragTilt by animateFloatAsState(
        targetValue = dragTiltTarget,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
        label = "drag_velocity_tilt",
    )
    var settledDropCell by remember { mutableStateOf<String?>(null) }

    // 4-corner widget resize state
    var resizingWidgetId by remember { mutableStateOf<String?>(null) }
    var resizingCorner by remember { mutableStateOf<ResizeCorner?>(null) }
    var resizeAccum by remember { mutableStateOf(Offset.Zero) }
    var previewCol by remember { mutableIntStateOf(0) }
    var previewRow by remember { mutableIntStateOf(0) }
    var previewSpanCols by remember { mutableIntStateOf(1) }
    var previewSpanRows by remember { mutableIntStateOf(1) }

    fun resetLocalDrag() {
        draggingAppSlot = -1
        draggingAppKey = null
        draggingWidgetId = null
        dragOffset = Offset.Zero
        dragTouchStartInItem = Offset.Zero
        hoverCol = -1
        hoverRow = -1
        lastBouncedCol = -1
        lastBouncedRow = -1
        dragTiltTarget = 0f
        localFolderMergeArmed = false
        localHoverDock = false
        localEdgeDir = 0
        localEdgeCreatesPage = false
        onLocalHoverDockChange(false)
        onLocalEdgeStateChange(0, false)
    }

    // Spring bounce + light haptic tick on every new grid cell crossed while dragging
    LaunchedEffect(draggingAppSlot, draggingWidgetId, hoverCol, hoverRow, localHoverDock) {
        val draggingLocal = draggingAppSlot >= 0 || draggingWidgetId != null
        if (!draggingLocal || localHoverDock || hoverCol !in 0 until cols || hoverRow !in 0 until totalRows) {
            return@LaunchedEffect
        }
        if (lastBouncedCol == -1 && lastBouncedRow == -1) {
            // Seed initial cell without extra bounce
            lastBouncedCol = hoverCol
            lastBouncedRow = hoverRow
            return@LaunchedEffect
        }
        if (hoverCol != lastBouncedCol || hoverRow != lastBouncedRow) {
            lastBouncedCol = hoverCol
            lastBouncedRow = hoverRow
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            cellCrossBounce.snapTo(1.14f)
            cellCrossBounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.46f, stiffness = 560f),
            )
        }
    }

    // Smoothly auto-clear the drop-settle bounce ring
    LaunchedEffect(settledDropCell) {
        if (settledDropCell != null) {
            delay(360L)
            settledDropCell = null
        }
    }

    // Smoothly ease drag velocity tilt back toward neutral
    LaunchedEffect(dragTiltTarget) {
        if (dragTiltTarget != 0f) {
            delay(75L)
            dragTiltTarget = 0f
        }
    }

    // Slide-and-hold folder creation/merge dwell (450 ms over another app or folder)
    LaunchedEffect(draggingAppSlot, hoverCol, hoverRow, localHoverDock, localEdgeDir, page.appSlots) {
        if (draggingAppSlot < 0 || localHoverDock || localEdgeDir != 0 || hoverCol !in 0 until cols || hoverRow !in 0 until totalRows) {
            localFolderMergeArmed = false
            return@LaunchedEffect
        }
        val targetSlot = CrescentItemKeys.colRowToSlot(hoverCol, hoverRow, cols)
        val hasMergeTarget = targetSlot != draggingAppSlot &&
            page.appSlots.containsKey(targetSlot) &&
            !page.isCellOccupiedByWidget(hoverCol, hoverRow)
        if (!hasMergeTarget) {
            localFolderMergeArmed = false
            return@LaunchedEffect
        }
        delay(450L)
        localFolderMergeArmed = true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Edge-drag dwell for local Home app/folder/widget: moves to adjacent page or creates a new page
    LaunchedEffect(draggingAppKey, draggingWidgetId, localEdgeDir) {
        val dir = localEdgeDir
        val appKey = draggingAppKey
        val widgetId = draggingWidgetId
        if (dir == 0 || (appKey == null && widgetId == null)) return@LaunchedEffect
        delay(550L)
        if (localEdgeDir != dir) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        when {
            widgetId != null -> onMoveWidgetPage(widgetId, dir)
            appKey != null -> onMoveAppToAdjacentPage(appKey, dir)
        }
        resetLocalDrag()
    }

    val isCrossDraggingHere = isActivePage && crossDrag.isActive
    val isDraggingAnything = draggingAppSlot >= 0 || draggingWidgetId != null || resizingWidgetId != null || isCrossDraggingHere
    val visibleWidgets = remember(page.widgets, totalRows, cols) {
        page.widgets.filter { it.row + it.spanRows <= totalRows && it.col + it.spanCols <= cols }
    }
    val visibleAppEntries = remember(page.appSlots, totalRows, cols, state.settings.showStockOsShortcut, state.settings.folders) {
        page.appSlots.entries.filter { (slot, itemKey) ->
            val (c, r) = CrescentItemKeys.slotToColRow(slot, cols)
            val folderId = CrescentItemKeys.folderIdFromKey(itemKey)
            val validFolder = folderId == null || state.settings.folders.containsKey(folderId)
            c < cols && r < totalRows && validFolder && (itemKey != CrescentItemKeys.STOCK_OS || state.settings.showStockOsShortcut)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                gridRootBounds = bounds
                if (isActivePage) crossDrag.homeGridBounds = bounds
            }
            .testTag("home_draggable_grid_${page.id}"),
    ) {
        val cellWidthDp = maxWidth / cols
        val cellHeightDp = maxHeight / totalRows
        val cellWidthPx = with(density) { cellWidthDp.toPx() }
        val cellHeightPx = with(density) { cellHeightDp.toPx() }
        val baseIconDp = (min(cellWidthDp, cellHeightDp) * 0.62f).coerceIn(32.dp, 54.dp)
        val iconSizeDp by animateDpAsState(
            targetValue = (baseIconDp * state.settings.iconScale).coerceIn(28.dp, min(cellWidthDp, cellHeightDp) * 0.84f),
            animationSpec = CrescentMotion.dpSpring(),
            label = "home_icon_scale",
        )

        // Subtle empty hint on secondary blank pages
        if (visibleWidgets.isEmpty() && visibleAppEntries.isEmpty() && !isEditMode) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text(
                    text = if (pageIndex == 0) "${cols}×$totalRows Grid Ready" else "Page ${pageIndex + 1}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = OnSkyPrimary.copy(alpha = 0.8f),
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Swipe up for apps or long-press for widgets",
                    style = MaterialTheme.typography.bodySmall.copy(color = OnSkyMuted),
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Faint 5×6 / 5×8 cell guides when editing or dragging
        if (isEditMode || isDraggingAnything) {
            for (r in 0 until totalRows) {
                for (c in 0 until cols) {
                    Box(
                        modifier = Modifier
                            .offset(x = cellWidthDp * c, y = cellHeightDp * r)
                            .size(width = cellWidthDp, height = cellHeightDp)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.035f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(14.dp)),
                    )
                }
            }
        }

        // Live drop / corner-resize footprint highlight
        if (resizingWidgetId != null) {
            val isValid = page.canPlaceWidget(
                col = previewCol,
                row = previewRow,
                spanCols = previewSpanCols,
                spanRows = previewSpanRows,
                totalRows = totalRows,
                totalCols = cols,
                ignoreWidgetId = resizingWidgetId,
            )
            val hlColor = if (isValid) RainBlue else Color(0xFFFF6B6B)
            Box(
                modifier = Modifier
                    .zIndex(15f)
                    .offset(x = cellWidthDp * previewCol, y = cellHeightDp * previewRow)
                    .size(width = cellWidthDp * previewSpanCols, height = cellHeightDp * previewSpanRows)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(hlColor.copy(alpha = 0.24f))
                    .border(2.dp, hlColor, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xD9081327))
                        .border(0.8.dp, hlColor, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${previewSpanCols}×${previewSpanRows}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = hlColor,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        } else if (isCrossDraggingHere && crossDrag.hoverCol >= 0 && crossDrag.hoverRow >= 0 && !crossDrag.isHoveringDock) {
            val dCol = crossDrag.hoverCol.coerceIn(0, cols - 1)
            val dRow = crossDrag.hoverRow.coerceIn(0, totalRows - 1)
            val dSlot = CrescentItemKeys.colRowToSlot(dCol, dRow, cols)
            val occupantKey = page.appSlots[dSlot]
            val occupiedByWidget = page.isCellOccupiedByWidget(dCol, dRow)
            val isFolderTarget = occupantKey != null && CrescentItemKeys.isFolderKey(occupantKey)
            val mergeArmed = crossDrag.isFolderMergeArmed && !occupiedByWidget && occupantKey != null
            val hlColor = when {
                mergeArmed -> SolarAmber
                occupiedByWidget -> Color(0xFFFF6B6B)
                else -> RainBlue
            }
            Box(
                modifier = Modifier
                    .zIndex(if (mergeArmed) 16f else 1f)
                    .offset(x = cellWidthDp * dCol, y = cellHeightDp * dRow)
                    .size(width = cellWidthDp, height = cellHeightDp)
                    .padding(if (mergeArmed) 1.dp else 3.dp)
                    .clip(RoundedCornerShape(if (mergeArmed) 22.dp else 18.dp))
                    .background(hlColor.copy(alpha = if (mergeArmed) 0.28f else 0.22f))
                    .border(if (mergeArmed) 2.2.dp else 1.6.dp, hlColor, RoundedCornerShape(if (mergeArmed) 22.dp else 18.dp)),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (mergeArmed) {
                    Row(
                        modifier = Modifier
                            .offset(y = (-14).dp)
                            .clip(CircleShape)
                            .background(Color(0xEE08142A))
                            .border(1.dp, SolarAmber, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(12.dp))
                        Text(
                            text = if (isFolderTarget) "Add to Folder" else "Create Folder",
                            style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber, fontWeight = FontWeight.Bold, fontSize = 9.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        } else if (isDraggingAnything && !localHoverDock && hoverCol >= 0 && hoverRow >= 0) {
            val activeWidget = draggingWidgetId?.let { id -> visibleWidgets.find { it.id == id } }
            val hlCols = activeWidget?.spanCols ?: 1
            val hlRows = activeWidget?.spanRows ?: 1
            val targetSlot = CrescentItemKeys.colRowToSlot(hoverCol, hoverRow, cols)
            val targetOccupantKey = page.appSlots[targetSlot]
            val mergeArmed = activeWidget == null && localFolderMergeArmed && targetSlot != draggingAppSlot && targetOccupantKey != null && !page.isCellOccupiedByWidget(hoverCol, hoverRow)
            val isFolderMerge = mergeArmed && (CrescentItemKeys.isFolderKey(targetOccupantKey) || CrescentItemKeys.isFolderKey(draggingAppKey ?: ""))
            val isValid = if (activeWidget != null) {
                page.canPlaceWidget(
                    col = hoverCol,
                    row = hoverRow,
                    spanCols = activeWidget.spanCols,
                    spanRows = activeWidget.spanRows,
                    totalRows = totalRows,
                    totalCols = cols,
                    ignoreWidgetId = activeWidget.id,
                )
            } else {
                !page.isCellOccupiedByWidget(hoverCol, hoverRow)
            }
            val hlColor by animateColorAsState(
                targetValue = when {
                    mergeArmed -> SolarAmber
                    isValid -> RainBlue
                    else -> Color(0xFFFF6B6B)
                },
                animationSpec = CrescentMotion.fadeSpec(120),
                label = "grid_drop_hl_color",
            )
            val animHlX by animateDpAsState(
                targetValue = cellWidthDp * hoverCol,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                label = "grid_drop_hl_x",
            )
            val animHlY by animateDpAsState(
                targetValue = cellHeightDp * hoverRow,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                label = "grid_drop_hl_y",
            )
            val mergeSwell by animateFloatAsState(
                targetValue = if (mergeArmed) 1.07f else 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 440f),
                label = "grid_merge_swell",
            )
            val hlScale = cellCrossBounce.value * mergeSwell
            Box(
                modifier = Modifier
                    .zIndex(if (mergeArmed) 16f else 1f)
                    .offset(x = animHlX, y = animHlY)
                    .size(width = cellWidthDp * hlCols, height = cellHeightDp * hlRows)
                    .graphicsLayer {
                        scaleX = hlScale
                        scaleY = hlScale
                    }
                    .padding(if (mergeArmed) 1.dp else 3.dp)
                    .clip(RoundedCornerShape(if (mergeArmed) 22.dp else 18.dp))
                    .background(hlColor.copy(alpha = if (mergeArmed) 0.28f else 0.24f))
                    .border(if (mergeArmed) 2.2.dp else 1.6.dp, hlColor, RoundedCornerShape(if (mergeArmed) 22.dp else 18.dp)),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (mergeArmed) {
                    Row(
                        modifier = Modifier
                            .offset(y = (-16).dp)
                            .clip(CircleShape)
                            .background(Color(0xEE08142A))
                            .border(1.dp, SolarAmber, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(12.dp))
                        Text(
                            text = if (isFolderMerge) "Add to Folder" else "Create Folder",
                            style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber, fontWeight = FontWeight.Bold, fontSize = 9.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Widgets living directly inside the unified 5×6 / 5×8 grid
        visibleWidgets.forEach { widget ->
            val isDragging = draggingWidgetId == widget.id
            val tx = if (isDragging) dragOffset.x else 0f
            val ty = if (isDragging) dragOffset.y else 0f

            val canDragWidget = !widget.isSystemWidget || isEditMode
            val dragModifier = if (canDragWidget) {
                Modifier.pointerInput(
                    widget.id,
                    widget.col,
                    widget.row,
                    widget.spanCols,
                    widget.spanRows,
                    totalRows,
                    page.id,
                    cellWidthPx,
                    cellHeightPx,
                ) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggingWidgetId = widget.id
                            draggingAppSlot = -1
                            draggingAppKey = null
                            dragOffset = Offset.Zero
                            dragTouchStartInItem = startOffset
                            hoverCol = widget.col
                            hoverRow = widget.row
                            lastBouncedCol = widget.col
                            lastBouncedRow = widget.row
                            localFolderMergeArmed = false
                            localHoverDock = false
                            onLocalHoverDockChange(false)
                        },
                        onDragCancel = {
                            resetLocalDrag()
                        },
                        onDragEnd = {
                            val targetCol = hoverCol
                            val targetRow = hoverRow
                            val moved = targetCol != widget.col || targetRow != widget.row
                            if (localEdgeDir == 0 && moved && latestPage.canPlaceWidget(
                                    col = targetCol,
                                    row = targetRow,
                                    spanCols = widget.spanCols,
                                    spanRows = widget.spanRows,
                                    totalRows = latestTotalRows,
                                    totalCols = latestCols,
                                    ignoreWidgetId = widget.id,
                                )
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onMoveWidgetToGrid(widget.id, targetCol, targetRow)
                            }
                            resetLocalDrag()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffset += dragAmount
                            dragTiltTarget = (dragAmount.x * 0.22f).coerceIn(-3.5f, 3.5f)
                            val originX = widget.col * cellWidthPx
                            val originY = widget.row * cellHeightPx
                            val maxCol = (latestCols - widget.spanCols).coerceAtLeast(0)
                            val maxRow = (latestTotalRows - widget.spanRows).coerceAtLeast(0)
                            hoverCol = ((originX + dragOffset.x) / cellWidthPx).roundToInt().coerceIn(0, maxCol)
                            hoverRow = ((originY + dragOffset.y) / cellHeightPx).roundToInt().coerceIn(0, maxRow)

                            val fingerRootX = gridRootBounds.left + originX + dragTouchStartInItem.x + dragOffset.x
                            val rootW = latestRootWidth
                            val pCount = latestPageCount
                            val (nextEdgeDir, nextCreates) = when {
                                rootW > 0f && fingerRootX < edgeZonePx && pageIndex > 0 -> -1 to false
                                rootW > 0f && fingerRootX > rootW - edgeZonePx && pageIndex < pCount - 1 -> 1 to false
                                rootW > 0f && fingerRootX > rootW - edgeZonePx && pageIndex == pCount - 1 && pCount < CrescentItemKeys.MAX_PAGES -> 1 to true
                                else -> 0 to false
                            }
                            if (nextEdgeDir != localEdgeDir || nextCreates != localEdgeCreatesPage) {
                                if (nextEdgeDir != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                localEdgeDir = nextEdgeDir
                                localEdgeCreatesPage = nextCreates
                                onLocalEdgeStateChange(nextEdgeDir, nextCreates)
                            }
                        },
                    )
                }
            } else {
                Modifier
            }

            val widgetTargetX = cellWidthDp * widget.col
            val widgetTargetY = cellHeightDp * widget.row
            val widgetTargetW = cellWidthDp * widget.spanCols
            val widgetTargetH = cellHeightDp * widget.spanRows
            val animX by animateDpAsState(targetValue = widgetTargetX, animationSpec = CrescentMotion.dpSpring(), label = "w_x_${widget.id}")
            val animY by animateDpAsState(targetValue = widgetTargetY, animationSpec = CrescentMotion.dpSpring(), label = "w_y_${widget.id}")
            val animW by animateDpAsState(targetValue = widgetTargetW, animationSpec = CrescentMotion.dpSpring(), label = "w_w_${widget.id}")
            val animH by animateDpAsState(targetValue = widgetTargetH, animationSpec = CrescentMotion.dpSpring(), label = "w_h_${widget.id}")
            val widgetScale by animateFloatAsState(
                targetValue = if (isDragging) 1.045f else 1f,
                animationSpec = CrescentMotion.snappySpring(),
                label = "w_scale_${widget.id}",
            )
            val widgetAlpha by animateFloatAsState(
                targetValue = if (isDragging) 0.90f else 1f,
                animationSpec = CrescentMotion.fadeSpec(160),
                label = "w_alpha_${widget.id}",
            )

            CrescentHomeWidgetCard(
                widget = widget,
                state = state,
                widgetHostManager = widgetHostManager,
                pageIndex = pageIndex,
                isEditMode = isEditMode,
                onOpenSearch = onOpenSearch,
                onToggleTorch = onToggleTorch,
                onOpenSystemAction = onOpenSystemAction,
                onOpenShade = onOpenShade,
                onOpenSettings = onOpenSettings,
                onOpenSkylight = { onLaunchItem(CrescentItemKeys.SKYLIGHT) },
                onNoteChange = onNoteChange,
                onMovePage = { delta -> onMoveWidgetPage(widget.id, delta) },
                onRemove = { onRemoveWidget(widget.id) },
                modifier = Modifier
                    .zIndex(if (isDragging) 12f else 2f)
                    .offset(
                        x = if (isDragging) widgetTargetX else animX,
                        y = if (isDragging) widgetTargetY else animY,
                    )
                    .offset { IntOffset(tx.roundToInt(), ty.roundToInt()) }
                    .size(width = animW, height = animH)
                    .padding(4.dp)
                    .graphicsLayer {
                        val bounceFactor = if (isDragging) 1f + (cellCrossBounce.value - 1f) * 0.4f else 1f
                        scaleX = widgetScale * bounceFactor
                        scaleY = widgetScale * bounceFactor
                        alpha = widgetAlpha
                        rotationZ = if (isDragging) smoothDragTilt else 0f
                    }
                    .then(dragModifier),
            )

            // 4 draggable corner resize handles in Home Edit Mode
            if (isEditMode && !isDragging) {
                val leftDp = animX
                val topDp = animY
                val rightDp = animX + animW
                val bottomDp = animY + animH
                val handleHitSize = 48.dp
                val halfHit = handleHitSize / 2

                ResizeCorner.entries.forEach { corner ->
                    val isThisCornerActive = resizingWidgetId == widget.id && resizingCorner == corner
                    val cxDp = when (corner) {
                        ResizeCorner.TOP_START, ResizeCorner.BOTTOM_START -> leftDp + 6.dp
                        ResizeCorner.TOP_END, ResizeCorner.BOTTOM_END -> rightDp - 6.dp
                    }
                    val cyDp = when (corner) {
                        ResizeCorner.TOP_START, ResizeCorner.TOP_END -> topDp + 6.dp
                        ResizeCorner.BOTTOM_START, ResizeCorner.BOTTOM_END -> bottomDp - 6.dp
                    }

                    CornerResizeHandle(
                        corner = corner,
                        active = isThisCornerActive,
                        widgetId = widget.id,
                        modifier = Modifier
                            .zIndex(if (isThisCornerActive) 18f else 6f)
                            .offset(x = cxDp - halfHit, y = cyDp - halfHit)
                            .size(handleHitSize)
                            .pointerInput(
                                widget.id,
                                widget.col,
                                widget.row,
                                widget.spanCols,
                                widget.spanRows,
                                totalRows,
                                cellWidthPx,
                                cellHeightPx,
                                corner,
                            ) {
                                detectDragGestures(
                                    onDragStart = {
                                        resizingWidgetId = widget.id
                                        resizingCorner = corner
                                        resizeAccum = Offset.Zero
                                        draggingAppSlot = -1
                                        draggingWidgetId = null
                                        previewCol = widget.col
                                        previewRow = widget.row
                                        previewSpanCols = widget.spanCols
                                        previewSpanRows = widget.spanRows
                                    },
                                    onDragCancel = {
                                        resizingWidgetId = null
                                        resizingCorner = null
                                        resizeAccum = Offset.Zero
                                    },
                                    onDragEnd = {
                                        onUpdateWidgetBounds(
                                            widget.id,
                                            previewCol,
                                            previewRow,
                                            previewSpanCols,
                                            previewSpanRows,
                                        )
                                        resizingWidgetId = null
                                        resizingCorner = null
                                        resizeAccum = Offset.Zero
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        resizeAccum += dragAmount
                                        val dCols = (resizeAccum.x / cellWidthPx).roundToInt()
                                        val dRows = (resizeAccum.y / cellHeightPx).roundToInt()
                                        val origRight = widget.col + widget.spanCols
                                        val origBottom = widget.row + widget.spanRows
                                        val maxRowsNow = latestTotalRows

                                        when (corner) {
                                            ResizeCorner.TOP_START -> {
                                                val nc = (widget.col + dCols).coerceIn(0, origRight - 1)
                                                val nr = (widget.row + dRows).coerceIn(0, origBottom - 1)
                                                previewCol = nc
                                                previewRow = nr
                                                previewSpanCols = origRight - nc
                                                previewSpanRows = origBottom - nr
                                            }
                                            ResizeCorner.TOP_END -> {
                                                val newRight = (origRight + dCols).coerceIn(widget.col + 1, cols)
                                                val nr = (widget.row + dRows).coerceIn(0, origBottom - 1)
                                                previewCol = widget.col
                                                previewRow = nr
                                                previewSpanCols = newRight - widget.col
                                                previewSpanRows = origBottom - nr
                                            }
                                            ResizeCorner.BOTTOM_START -> {
                                                val nc = (widget.col + dCols).coerceIn(0, origRight - 1)
                                                val newBottom = (origBottom + dRows).coerceIn(widget.row + 1, maxRowsNow)
                                                previewCol = nc
                                                previewRow = widget.row
                                                previewSpanCols = origRight - nc
                                                previewSpanRows = newBottom - widget.row
                                            }
                                            ResizeCorner.BOTTOM_END -> {
                                                val newRight = (origRight + dCols).coerceIn(widget.col + 1, cols)
                                                val newBottom = (origBottom + dRows).coerceIn(widget.row + 1, maxRowsNow)
                                                previewCol = widget.col
                                                previewRow = widget.row
                                                previewSpanCols = newRight - widget.col
                                                previewSpanRows = newBottom - widget.row
                                            }
                                        }
                                    },
                                )
                            },
                    )
                }
            }
        }

        // Gentle edit-mode wiggle animation on app icons (GPU rotation only)
        val wiggleAngle = if (isEditMode) {
            val inf = rememberInfiniteTransition(label = "edit_wiggle")
            inf.animateFloat(
                initialValue = -1.4f,
                targetValue = 1.4f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 155, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "wiggle_deg",
            ).value
        } else 0f

        // Apps & Folders living inside the exact same 5×6 / 5×8 grid
        visibleAppEntries.forEach { (slot, itemKey) ->
            val folderId = CrescentItemKeys.folderIdFromKey(itemKey)
            val folder = folderId?.let { state.settings.folders[it] }
            val resolvedItem = if (folder == null) resolveCrescentItem(itemKey, state.installedApps) else null
            if (folder == null && resolvedItem == null) return@forEach
            val displayLabel = folder?.name ?: resolvedItem?.label.orEmpty()
            val isFolder = folder != null

            val (c, r) = CrescentItemKeys.slotToColRow(slot, cols)
            val isDragging = draggingAppSlot == slot
            val tx = if (isDragging) dragOffset.x else 0f
            val ty = if (isDragging) dragOffset.y else 0f
            val interactionSource = remember(itemKey) { MutableInteractionSource() }

            val targetX = cellWidthDp * c
            val targetY = cellHeightDp * r
            val animAppX by animateDpAsState(targetValue = targetX, animationSpec = CrescentMotion.dpSpring(), label = "app_x_$itemKey")
            val animAppY by animateDpAsState(targetValue = targetY, animationSpec = CrescentMotion.dpSpring(), label = "app_y_$itemKey")
            val isLandedPulse = crossDrag.landedPulseCell == "$pageIndex:$c:$r" || settledDropCell == "$pageIndex:$c:$r"
            val isHoveredByOtherApp = draggingAppSlot >= 0 && !isDragging && !localHoverDock && hoverCol == c && hoverRow == r
            val isMergeTargetHere = isHoveredByOtherApp && localFolderMergeArmed
            val landedScale by animateFloatAsState(
                targetValue = when {
                    isLandedPulse -> 1.16f
                    isMergeTargetHere -> 1.12f
                    isHoveredByOtherApp -> 0.88f
                    else -> 1f
                },
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
                label = "landed_pulse_scale_$itemKey",
            )
            val dragScale by animateFloatAsState(
                targetValue = if (isDragging) 1.15f else landedScale,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 500f),
                label = "app_drag_scale_$itemKey",
            )
            val phaseSign = if ((c + r) % 2 == 0) 1f else -1f

            Box(
                modifier = Modifier
                    .zIndex(if (isDragging) 14f else if (isLandedPulse || isMergeTargetHere) 10f else 3f)
                    .offset(
                        x = if (isDragging) targetX else animAppX,
                        y = if (isDragging) targetY else animAppY,
                    )
                    .offset { IntOffset(tx.roundToInt(), ty.roundToInt()) }
                    .size(width = cellWidthDp, height = cellHeightDp)
                    .onGloballyPositioned { coords ->
                        if (folderId != null) {
                            crossDrag.recordFolderBounds(
                                isDrawer = false,
                                folderId = folderId,
                                bounds = coords.boundsInRoot(),
                            )
                        }
                    }
                    .then(
                        if (isLandedPulse) {
                            Modifier
                                .padding(2.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(RainBlue.copy(alpha = 0.24f))
                                .border(2.dp, RainBlue.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        } else {
                            Modifier
                        }
                    )
                    .crescentPressScale(interactionSource, pressedScale = 0.88f)
                    .graphicsLayer {
                        val bounceFactor = if (isDragging) 1f + (cellCrossBounce.value - 1f) * 0.65f else 1f
                        scaleX = dragScale * bounceFactor
                        scaleY = dragScale * bounceFactor
                        alpha = if (isDragging) 0.92f else 1f
                        rotationZ = when {
                            isDragging -> smoothDragTilt
                            isEditMode -> wiggleAngle * phaseSign
                            else -> 0f
                        }
                    }
                    .pointerInput(slot, itemKey, totalRows, page.id, cellWidthPx, cellHeightPx) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                draggingAppSlot = slot
                                draggingAppKey = itemKey
                                draggingWidgetId = null
                                dragOffset = Offset.Zero
                                dragTouchStartInItem = startOffset
                                hoverCol = c
                                hoverRow = r
                                lastBouncedCol = c
                                lastBouncedRow = r
                                dragTiltTarget = 0f
                                localFolderMergeArmed = false
                                localHoverDock = false
                                localEdgeDir = 0
                                localEdgeCreatesPage = false
                                onLocalHoverDockChange(false)
                                onLocalEdgeStateChange(0, false)
                            },
                            onDragCancel = {
                                resetLocalDrag()
                            },
                            onDragEnd = {
                                val dist = abs(dragOffset.x) + abs(dragOffset.y)
                                val tCol = hoverCol
                                val tRow = hoverRow
                                val mergeNow = localFolderMergeArmed
                                val dropOnDock = localHoverDock && !isFolder
                                when {
                                    dropOnDock -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onAddAppToDockDirect(itemKey)
                                    }
                                    dist < 24f -> {
                                        if (folderId != null) onOpenFolder(folderId)
                                        else onItemLongPress(itemKey)
                                    }
                                    localEdgeDir == 0 && tCol in 0 until latestCols && tRow in 0 until latestTotalRows -> {
                                        val targetSlot = CrescentItemKeys.colRowToSlot(tCol, tRow, latestCols)
                                        if (targetSlot != slot && !latestPage.isCellOccupiedByWidget(tCol, tRow)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            settledDropCell = "$pageIndex:$tCol:$tRow"
                                            if (mergeNow && latestPage.appSlots.containsKey(targetSlot)) {
                                                onCreateOrMergeFolder(slot, targetSlot)
                                            } else {
                                                onMoveAppSlot(slot, targetSlot)
                                            }
                                        }
                                    }
                                }
                                resetLocalDrag()
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount
                                dragTiltTarget = (dragAmount.x * 0.36f).coerceIn(-6.5f, 6.5f)
                                val curX = c * cellWidthPx + cellWidthPx / 2f + dragOffset.x
                                val curY = r * cellHeightPx + cellHeightPx / 2f + dragOffset.y
                                val fingerRootX = gridRootBounds.left + c * cellWidthPx + dragTouchStartInItem.x + dragOffset.x
                                val fingerRootY = gridRootBounds.top + r * cellHeightPx + dragTouchStartInItem.y + dragOffset.y
                                val dock = latestDockBounds
                                val dockHit = !isFolder && dock != Rect.Zero &&
                                    fingerRootX in (dock.left - 16f)..(dock.right + 16f) &&
                                    fingerRootY in (dock.top - 24f)..(dock.bottom + 24f)
                                if (dockHit != localHoverDock) {
                                    localHoverDock = dockHit
                                    onLocalHoverDockChange(dockHit)
                                    if (dockHit) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }

                                if (dockHit) {
                                    hoverCol = -1
                                    hoverRow = -1
                                    localFolderMergeArmed = false
                                    if (localEdgeDir != 0) {
                                        localEdgeDir = 0
                                        localEdgeCreatesPage = false
                                        onLocalEdgeStateChange(0, false)
                                    }
                                } else {
                                    val nextCol = (curX / cellWidthPx).toInt().coerceIn(0, latestCols - 1)
                                    val nextRow = (curY / cellHeightPx).toInt().coerceIn(0, latestTotalRows - 1)
                                    if (nextCol != hoverCol || nextRow != hoverRow) {
                                        hoverCol = nextCol
                                        hoverRow = nextRow
                                        localFolderMergeArmed = false
                                    }
                                    val rootW = latestRootWidth
                                    val pCount = latestPageCount
                                    val (nextEdgeDir, nextCreates) = when {
                                        rootW > 0f && fingerRootX < edgeZonePx && pageIndex > 0 -> -1 to false
                                        rootW > 0f && fingerRootX > rootW - edgeZonePx && pageIndex < pCount - 1 -> 1 to false
                                        rootW > 0f && fingerRootX > rootW - edgeZonePx && pageIndex == pCount - 1 && pCount < CrescentItemKeys.MAX_PAGES -> 1 to true
                                        else -> 0 to false
                                    }
                                    if (nextEdgeDir != localEdgeDir || nextCreates != localEdgeCreatesPage) {
                                        if (nextEdgeDir != 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        localEdgeDir = nextEdgeDir
                                        localEdgeCreatesPage = nextCreates
                                        onLocalEdgeStateChange(nextEdgeDir, nextCreates)
                                    }
                                }
                            },
                        )
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        if (folderId != null) {
                            onOpenFolder(folderId)
                        } else if (isEditMode) {
                            onItemLongPress(itemKey)
                        } else {
                            onLaunchItem(itemKey)
                        }
                    }
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                    .testTag(if (isFolder) "home_folder_${folderId}" else "home_app_${itemKey}"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        if (folder != null) {
                            CrescentFolderIcon(
                                folder = folder,
                                installedApps = state.installedApps,
                                size = iconSizeDp,
                                cornerRadius = 15.dp,
                            )
                        } else if (resolvedItem != null) {
                            CrescentItemIcon(item = resolvedItem, size = iconSizeDp, cornerRadius = 13.dp)
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isEditMode && !isFolder,
                            enter = fadeIn(CrescentMotion.fadeSpec(160)) + scaleIn(initialScale = 0.4f, animationSpec = CrescentMotion.snappySpring()),
                            exit = fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.4f, animationSpec = CrescentMotion.fadeSpec(120)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF28344E))
                                    .border(0.9.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Edit $displayLabel",
                                    tint = OnSkyPrimary,
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        }
                    }
                    if (state.settings.showHomeLabels) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = OnSkyPrimary,
                                fontSize = 10.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

private enum class ResizeCorner {
    TOP_START,
    TOP_END,
    BOTTOM_START,
    BOTTOM_END,
}

@Composable
private fun CornerResizeHandle(
    corner: ResizeCorner,
    active: Boolean,
    widgetId: String,
    modifier: Modifier = Modifier,
) {
    val strokeColor by animateColorAsState(
        targetValue = if (active) RainBlue else SolarAmber,
        animationSpec = CrescentMotion.fadeSpec(160),
        label = "corner_color",
    )
    val handleScale by animateFloatAsState(
        targetValue = if (active) 1.32f else 1f,
        animationSpec = CrescentMotion.snappySpring(),
        label = "corner_scale",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = handleScale
                scaleY = handleScale
            }
            .testTag("widget_corner_${corner.name.lowercase()}_$widgetId"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val pad = 4.dp.toPx()
            val len = 10.dp.toPx()
            val w = size.width
            val h = size.height
            val path = Path().apply {
                when (corner) {
                    ResizeCorner.TOP_START -> {
                        moveTo(pad, pad + len)
                        lineTo(pad, pad)
                        lineTo(pad + len, pad)
                    }
                    ResizeCorner.TOP_END -> {
                        moveTo(w - pad - len, pad)
                        lineTo(w - pad, pad)
                        lineTo(w - pad, pad + len)
                    }
                    ResizeCorner.BOTTOM_START -> {
                        moveTo(pad, h - pad - len)
                        lineTo(pad, h - pad)
                        lineTo(pad + len, h - pad)
                    }
                    ResizeCorner.BOTTOM_END -> {
                        moveTo(w - pad - len, h - pad)
                        lineTo(w - pad, h - pad)
                        lineTo(w - pad, h - pad - len)
                    }
                }
            }
            // Subtle dark halo for contrast on bright system widgets
            drawPath(
                path = path,
                color = Color(0xAA061024),
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

private fun formatClock(): String = SimpleDateFormat("h:mm", Locale.getDefault()).format(Date())

private fun formatDate(): String = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
