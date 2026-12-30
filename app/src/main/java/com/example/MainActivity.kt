package com.example

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.example.launcher.CrescentWidgetHostManager
import com.example.model.CrescentItemKeys
import com.example.model.CrescentOverlay
import com.example.model.SystemWidgetProviderInfo
import com.example.ui.components.AnimatedCrescentFolderOverlay
import com.example.ui.components.CrescentCrossLayerDragState
import com.example.ui.components.CrescentFolderIcon
import com.example.ui.components.CrescentItemIcon
import com.example.ui.components.CrescentMotion
import com.example.ui.components.SendToHomeFlight
import com.example.ui.components.SendToHomeFlightOverlay
import com.example.ui.components.resolveCrescentItem
import com.example.ui.screens.CrescentAppDrawerSheet
import com.example.ui.screens.CrescentEditDockSheet
import com.example.ui.screens.CrescentHomeScreen
import com.example.ui.screens.CrescentItemActionDialog
import com.example.ui.screens.CrescentPowerMenuSheet
import com.example.ui.screens.CrescentQuickShadeSheet
import com.example.ui.screens.CrescentSettingsSheet
import com.example.ui.screens.CrescentTourOverlay
import com.example.ui.screens.CrescentWidgetPickerSheet
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SkylightTheme
import com.example.ui.theme.SolarAmber
import com.example.viewmodel.CrescentViewModel

/**
 * Crescent Launcher: primary entry point.
 * Launches FIRST and lists the standalone private Skylight app inside its App Drawer.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: CrescentViewModel by viewModels()
    private var pendingWidgetBind: Pair<Int, SystemWidgetProviderInfo>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CrescentRoot(
                viewModel = viewModel,
                onOpenSkylight = {
                    val standaloneIntent = packageManager.getLaunchIntentForPackage("com.aistudio.skylight.wxapp")
                    if (standaloneIntent != null) {
                        startActivity(standaloneIntent)
                    } else {
                        startActivity(Intent(this, SkylightActivity::class.java))
                    }
                },
                onRequestBindSystemWidget = ::beginSystemWidgetBind,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.widgetHostManager.startListening()
    }

    override fun onStop() {
        viewModel.widgetHostManager.stopListening()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemState()
    }

    override fun onDestroy() {
        viewModel.widgetHostManager.clearViewCache()
        super.onDestroy()
    }

    private fun beginSystemWidgetBind(info: SystemWidgetProviderInfo) {
        val host = viewModel.widgetHostManager
        val appWidgetId = host.allocateWidgetId()
        if (appWidgetId == null) {
            viewModel.showToast("Unable to allocate system widget ID")
            return
        }
        pendingWidgetBind = appWidgetId to info
        if (host.tryBindWidget(appWidgetId, info.provider, info.profile)) {
            continueAfterBind(appWidgetId, info)
        } else {
            val intent = host.createBindIntent(appWidgetId, info.provider, info.profile)
            runCatching {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQUEST_BIND_APPWIDGET)
            }.onFailure {
                cancelPendingWidget()
                viewModel.showToast("Unable to bind ${info.label}")
            }
        }
    }

    private fun continueAfterBind(appWidgetId: Int, info: SystemWidgetProviderInfo) {
        if (info.needsConfiguration) {
            val started = viewModel.widgetHostManager.startConfigureActivity(
                activity = this,
                appWidgetId = appWidgetId,
                requestCode = CrescentWidgetHostManager.REQUEST_CONFIGURE_APPWIDGET,
            )
            if (!started) {
                pendingWidgetBind = null
                viewModel.commitSystemWidget(appWidgetId, info)
            }
        } else {
            pendingWidgetBind = null
            viewModel.commitSystemWidget(appWidgetId, info)
        }
    }

    private fun cancelPendingWidget() {
        pendingWidgetBind?.first?.let { viewModel.widgetHostManager.deleteWidgetId(it) }
        pendingWidgetBind = null
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult and ACTION_APPWIDGET_BIND")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val pending = pendingWidgetBind ?: return
        val (appWidgetId, info) = pending
        when (requestCode) {
            REQUEST_BIND_APPWIDGET -> {
                if (resultCode == Activity.RESULT_OK) {
                    continueAfterBind(appWidgetId, info)
                } else {
                    cancelPendingWidget()
                    viewModel.showToast("Widget permission cancelled")
                }
            }
            CrescentWidgetHostManager.REQUEST_CONFIGURE_APPWIDGET -> {
                pendingWidgetBind = null
                if (resultCode == Activity.RESULT_OK) {
                    viewModel.commitSystemWidget(appWidgetId, info)
                } else {
                    viewModel.widgetHostManager.deleteWidgetId(appWidgetId)
                    viewModel.showToast("Widget setup cancelled")
                }
            }
        }
    }

    companion object {
        private const val REQUEST_BIND_APPWIDGET = 9041
    }
}

@Composable
private fun CrescentRoot(
    viewModel: CrescentViewModel,
    onOpenSkylight: () -> Unit,
    onRequestBindSystemWidget: (SystemWidgetProviderInfo) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val context = LocalContext.current
    val activity = context as? Activity
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val edgeZonePx = with(density) { 36.dp.toPx() }
    val crossDrag = remember { CrescentCrossLayerDragState() }

    val coroutineScope = rememberCoroutineScope()

    // Auto-clear brief arrival glow ring after a flying app/folder lands on its Home cell
    LaunchedEffect(crossDrag.landedPulseCell) {
        if (crossDrag.landedPulseCell != null) {
            delay(760L)
            crossDrag.landedPulseCell = null
        }
    }

    // Slide-and-hold folder creation/merge dwell disabled while drawer stays visible
    LaunchedEffect(crossDrag.isActive, crossDrag.isHoveringSendToHomeTop, crossDrag.isHoveringDock) {
        if (crossDrag.isHoveringSendToHomeTop || crossDrag.isHoveringDock || !crossDrag.isActive) {
            crossDrag.isFolderMergeArmed = false
        }
    }

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshSystemState()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = viewModel.exportBackupJson()
        coroutineScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } != null
                }.getOrDefault(false)
            }
            viewModel.showToast(if (ok) "Saved homescreen backup" else "Couldn't save backup file")
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val contentResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = stream.readBytes()
                        if (bytes.size > 2 * 1024 * 1024) {
                            error("Backup file is too large")
                        }
                        bytes.toString(Charsets.UTF_8)
                    } ?: error("Couldn't open selected file")
                }
            }
            contentResult
                .onSuccess { viewModel.restoreBackupFromJson(it) }
                .onFailure { viewModel.showToast(it.message ?: "Couldn't read backup file") }
        }
    }

    fun launchItemByKey(itemKey: String) {
        val folderId = CrescentItemKeys.folderIdFromKey(itemKey)
        if (folderId != null) {
            viewModel.openFolder(folderId)
            return
        }
        when (itemKey) {
            CrescentItemKeys.SKYLIGHT -> {
                viewModel.closeOverlay()
                onOpenSkylight()
            }
            CrescentItemKeys.APPS -> viewModel.openOverlay(CrescentOverlay.APP_DRAWER)
            CrescentItemKeys.SHADE -> viewModel.openOverlay(CrescentOverlay.QUICK_SHADE)
            CrescentItemKeys.SETTINGS -> viewModel.openOverlay(CrescentOverlay.SETTINGS)
            CrescentItemKeys.STOCK_OS -> viewModel.openStockOs()
            else -> {
                val pkg = CrescentItemKeys.packageFromKey(itemKey) ?: return
                viewModel.launchExternalApp(pkg)
            }
        }
    }

    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    SkylightTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            CrescentHomeScreen(
                state = state,
                widgetHostManager = viewModel.widgetHostManager,
                crossDrag = crossDrag,
                onPageChanged = viewModel::setActivePageIndex,
                onTogglePulsePill = viewModel::togglePulsePill,
                onToggleHomeEditMode = viewModel::setHomeEditMode,
                onToggleTopClock = viewModel::setShowTopClock,
                onOpenWidgetPicker = { viewModel.openOverlay(CrescentOverlay.ADD_WIDGET) },
                onAddPage = viewModel::addHomePage,
                onRemoveCurrentPage = viewModel::removeCurrentHomePage,
                onCreateNewPageForDrag = viewModel::createNewPageForDrag,
                onOpenAppDrawer = { viewModel.openOverlay(CrescentOverlay.APP_DRAWER) },
                onOpenQuickShade = { viewModel.openOverlay(CrescentOverlay.QUICK_SHADE) },
                onOpenSettings = { viewModel.openOverlay(CrescentOverlay.SETTINGS) },
                onToggleTorch = viewModel::toggleTorch,
                onOpenSystemAction = viewModel::openSystemSettings,
                onNoteChange = viewModel::updateNoteWidgetText,
                onUpdateWidgetBounds = viewModel::updateWidgetBounds,
                onRemoveWidget = viewModel::removeWidget,
                onMoveWidgetToGrid = viewModel::moveWidgetToGrid,
                onMoveWidgetPage = viewModel::moveWidgetToAdjacentPage,
                onMoveAppSlot = viewModel::moveAppSlot,
                onMoveAppToAdjacentPage = viewModel::moveAppToAdjacentPage,
                onCreateOrMergeFolder = viewModel::createOrMergeFolder,
                onOpenFolder = { folderId -> viewModel.openFolder(folderId, isDrawer = false) },
                onAddAppToDockDirect = viewModel::addAppToDockDirect,
                onLaunchItem = ::launchItemByKey,
                onItemLongPress = viewModel::openItemActions,
                onEditDock = { viewModel.openOverlay(CrescentOverlay.EDIT_DOCK) },
            )

            // Frosted App Drawer (kept mounted while crossDrag.isActive so drag gesture persists across drop)
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.APP_DRAWER || crossDrag.isActive,
                enter = fadeIn(CrescentMotion.fadeSpec(220)) +
                    slideInVertically(CrescentMotion.fluidSpring()) { it / 4 } +
                    scaleIn(initialScale = 0.94f, animationSpec = CrescentMotion.fluidSpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(180)) +
                    slideOutVertically(CrescentMotion.fadeSpec(200)) { it / 5 } +
                    scaleOut(targetScale = 0.96f, animationSpec = CrescentMotion.fadeSpec(180)),
            ) {
                CrescentAppDrawerSheet(
                    state = state,
                    crossDrag = crossDrag,
                    onSearchChange = viewModel::updateAppSearchQuery,
                    onToggleEditMode = viewModel::toggleDrawerEditMode,
                    onLaunchItem = ::launchItemByKey,
                    onOpenDrawerFolder = { folderId -> viewModel.openFolder(folderId, isDrawer = true) },
                    onToggleHomeItem = viewModel::toggleHomeScreenItem,
                    onItemLongPress = viewModel::openItemActions,
                    onStartDrawerDrag = { key, rootOffset ->
                        crossDrag.startFromDrawer(key, rootOffset)
                        crossDrag.updatePointer(
                            rootOffset = rootOffset,
                            gridCols = state.settings.gridColumns,
                            gridRows = state.settings.gridRows,
                            edgeZonePx = edgeZonePx,
                            currentPage = state.activePageIndex,
                            pageCount = state.settings.pages.size,
                            maxPages = CrescentItemKeys.MAX_PAGES,
                        )
                    },
                    onUpdateDrawerDrag = { rootOffset ->
                        crossDrag.updatePointer(
                            rootOffset = rootOffset,
                            gridCols = state.settings.gridColumns,
                            gridRows = state.settings.gridRows,
                            edgeZonePx = edgeZonePx,
                            currentPage = state.activePageIndex,
                            pageCount = state.settings.pages.size,
                            maxPages = CrescentItemKeys.MAX_PAGES,
                        )
                    },
                    onEndDrawerDrag = { key, movedDistancePx, mergeTargetKey, sendToHomeTop ->
                        val releaseOffset = crossDrag.pointerInRoot
                        val droppedOnDock = crossDrag.isHoveringDock
                        crossDrag.end()
                        when {
                            movedDistancePx < 20f -> {
                                val fId = CrescentItemKeys.folderIdFromKey(key)
                                if (fId != null) viewModel.openFolder(fId, isDrawer = true)
                                else viewModel.openItemActions(key)
                            }
                            sendToHomeTop -> {
                                val folderSnapshot = CrescentItemKeys.folderIdFromKey(key)
                                    ?.let { state.settings.drawerFolders[it] }
                                val target = viewModel.sendDrawerItemToHome(key)
                                if (target != null) {
                                    viewModel.closeOverlay()
                                    crossDrag.activeFlight = SendToHomeFlight(
                                        id = System.nanoTime(),
                                        itemKey = key,
                                        folderSnapshot = folderSnapshot,
                                        startRootOffset = releaseOffset,
                                        targetPageIndex = target.first,
                                        targetCol = target.second,
                                        targetRow = target.third,
                                    )
                                }
                            }
                            mergeTargetKey != null -> {
                                viewModel.createOrMergeDrawerFolder(key, mergeTargetKey)
                            }
                            droppedOnDock -> {
                                viewModel.addAppToDockDirect(key)
                                viewModel.closeOverlay()
                            }
                        }
                    },
                    onCancelDrawerDrag = { crossDrag.end() },
                    onClose = viewModel::closeOverlay,
                )
            }

            // Frosted Quick Shade
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.QUICK_SHADE,
                enter = fadeIn(CrescentMotion.fadeSpec(220)) +
                    slideInVertically(CrescentMotion.fluidSpring()) { -it / 3 } +
                    scaleIn(initialScale = 0.96f, animationSpec = CrescentMotion.fluidSpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(180)) +
                    slideOutVertically(CrescentMotion.fadeSpec(200)) { -it / 4 },
            ) {
                CrescentQuickShadeSheet(
                    state = state,
                    onBrightnessChange = { value ->
                        if (activity != null) viewModel.setBrightness(activity, value)
                    },
                    onVolumeChange = viewModel::setMediaVolume,
                    onToggleTorch = viewModel::toggleTorch,
                    onOpenSystemAction = viewModel::openSystemSettings,
                    onOpenStockOs = viewModel::openStockOs,
                    onOpenPowerMenu = { viewModel.openOverlay(CrescentOverlay.POWER_MENU) },
                    onOpenSettings = { viewModel.openOverlay(CrescentOverlay.SETTINGS) },
                    onClose = viewModel::closeOverlay,
                )
            }

            // Crescent Settings Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.SETTINGS,
                enter = fadeIn(CrescentMotion.fadeSpec(220)) +
                    slideInVertically(CrescentMotion.fluidSpring()) { it / 6 } +
                    scaleIn(initialScale = 0.93f, animationSpec = CrescentMotion.fluidSpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(180)) +
                    scaleOut(targetScale = 0.95f, animationSpec = CrescentMotion.fadeSpec(180)),
            ) {
                CrescentSettingsSheet(
                    state = state,
                    onSetDefaultLauncher = {
                        val intent = viewModel.createHomeRoleIntent()
                        if (intent != null) {
                            runCatching { homeRoleLauncher.launch(intent) }
                                .onFailure { viewModel.openSystemSettings(Settings.ACTION_HOME_SETTINGS) }
                        }
                    },
                    onToggleFrosted = viewModel::setFrostedEnabled,
                    onBlurChange = viewModel::setGlassBlurDp,
                    onCornerRadiusChange = viewModel::setGlassCornerDp,
                    onWallpaperDimChange = viewModel::setWallpaperDim,
                    onToggleGyro = viewModel::setGyroPhysicsEnabled,
                    onToggleShowStockOs = viewModel::setShowStockOsShortcut,
                    onToggleTopClock = viewModel::setShowTopClock,
                    onGridColumnsChange = viewModel::setGridColumns,
                    onGridRowsChange = viewModel::setGridRows,
                    onIconScaleChange = viewModel::setIconScale,
                    onToggleHomeLabels = viewModel::setShowHomeLabels,
                    onDockIconDpChange = viewModel::setDockIconDp,
                    onToggleDockLabels = viewModel::setShowDockLabels,
                    onDrawerIconDpChange = viewModel::setDrawerIconDp,
                    onEditDock = { viewModel.openOverlay(CrescentOverlay.EDIT_DOCK) },
                    onAddWidget = { viewModel.openOverlay(CrescentOverlay.ADD_WIDGET) },
                    onAddPage = {
                        viewModel.closeOverlay()
                        viewModel.addHomePage()
                    },
                    onExportBackup = {
                        exportBackupLauncher.launch("crescent-homescreen-backup.json")
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onResetDefaults = viewModel::resetAppearanceAndGridDefaults,
                    onReplayTour = viewModel::replayTour,
                    onClose = viewModel::closeOverlay,
                )
            }

            // Add Widget Picker Sheet (System Widgets + Crescent Widgets)
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.ADD_WIDGET,
                enter = fadeIn(CrescentMotion.fadeSpec(220)) +
                    slideInVertically(CrescentMotion.fluidSpring()) { it / 5 } +
                    scaleIn(initialScale = 0.93f, animationSpec = CrescentMotion.fluidSpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(180)) +
                    slideOutVertically(CrescentMotion.fadeSpec(180)) { it / 6 } +
                    scaleOut(targetScale = 0.95f, animationSpec = CrescentMotion.fadeSpec(180)),
            ) {
                CrescentWidgetPickerSheet(
                    state = state,
                    onSearchChange = viewModel::updateSystemWidgetSearchQuery,
                    onAddCrescentWidget = viewModel::addWidgetToCurrentPage,
                    onAddSystemWidget = onRequestBindSystemWidget,
                    onClose = viewModel::closeOverlay,
                )
            }

            // Customize Bottom Bar Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.EDIT_DOCK,
                enter = fadeIn(CrescentMotion.fadeSpec(220)) +
                    slideInVertically(CrescentMotion.fluidSpring()) { it / 5 } +
                    scaleIn(initialScale = 0.93f, animationSpec = CrescentMotion.fluidSpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(180)) +
                    scaleOut(targetScale = 0.95f, animationSpec = CrescentMotion.fadeSpec(180)),
            ) {
                CrescentEditDockSheet(
                    state = state,
                    onToggleDockItem = viewModel::toggleDockItem,
                    onClose = viewModel::closeOverlay,
                )
            }

            // Power & OS Options Sheet
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.POWER_MENU,
                enter = fadeIn(CrescentMotion.fadeSpec(200)) +
                    scaleIn(initialScale = 0.88f, animationSpec = CrescentMotion.snappySpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(160)) +
                    scaleOut(targetScale = 0.92f, animationSpec = CrescentMotion.fadeSpec(160)),
            ) {
                CrescentPowerMenuSheet(
                    state = state,
                    onOpenStockOs = viewModel::openStockOs,
                    onOpenDisplaySettings = { viewModel.openSystemSettings(Settings.ACTION_DISPLAY_SETTINGS) },
                    onOpenHomeSettings = { viewModel.openSystemSettings(Settings.ACTION_HOME_SETTINGS) },
                    onClose = viewModel::closeOverlay,
                )
            }

            // Long-press Item Action Dialog (Open / Add-Remove Home / Move Page / Add-Remove Bottom Bar)
            AnimatedVisibility(
                visible = state.selectedActionItemKey != null,
                enter = fadeIn(CrescentMotion.fadeSpec(180)) +
                    scaleIn(initialScale = 0.88f, animationSpec = CrescentMotion.snappySpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(150)) +
                    scaleOut(targetScale = 0.92f, animationSpec = CrescentMotion.fadeSpec(150)),
            ) {
                state.selectedActionItemKey?.let { key ->
                    CrescentItemActionDialog(
                        itemKey = key,
                        state = state,
                        onOpen = {
                            viewModel.closeItemActions()
                            launchItemByKey(key)
                        },
                        onToggleHome = { viewModel.toggleHomeScreenItem(key) },
                        onMovePage = { delta -> viewModel.moveAppToAdjacentPage(key, delta) },
                        onToggleDock = { viewModel.toggleDockItem(key) },
                        onEditDock = { viewModel.openOverlay(CrescentOverlay.EDIT_DOCK) },
                        onDismiss = viewModel::closeItemActions,
                    )
                }
            }

            // Origin-anchored fluid glass spring Folder Modal (Home & App Drawer folders)
            AnimatedCrescentFolderOverlay(
                state = state,
                crossDrag = crossDrag,
                onLaunchItem = ::launchItemByKey,
                onRenameFolder = { folderId, newName, isDrawer ->
                    viewModel.renameFolder(folderId, newName, isDrawer = isDrawer)
                },
                onMoveAppOut = { folderId, itemKey, isDrawer ->
                    if (isDrawer) viewModel.removeAppFromDrawerFolder(folderId, itemKey)
                    else viewModel.removeAppFromFolder(folderId, itemKey, moveToHome = true)
                },
                onRemoveAppFromFolder = { folderId, itemKey, isDrawer ->
                    if (isDrawer) viewModel.removeAppFromDrawerFolder(folderId, itemKey)
                    else viewModel.removeAppFromFolder(folderId, itemKey, moveToHome = false)
                },
                onSendItemToHome = { itemKey, startCenter ->
                    val target = viewModel.sendDrawerItemToHome(itemKey)
                    if (target != null) {
                        viewModel.closeOverlay()
                        crossDrag.activeFlight = SendToHomeFlight(
                            id = System.nanoTime(),
                            itemKey = itemKey,
                            folderSnapshot = null,
                            startRootOffset = startCenter,
                            targetPageIndex = target.first,
                            targetCol = target.second,
                            targetRow = target.third,
                        )
                    }
                },
                onClose = viewModel::closeFolder,
            )

            // Floating drag ghost when dragging an app or folder inside/out of the App Drawer
            val ghostKey = crossDrag.itemKey
            if (crossDrag.isActive && ghostKey != null) {
                val ghostFolder = CrescentItemKeys.folderIdFromKey(ghostKey)
                    ?.let { state.settings.drawerFolders[it] }
                val ghostItem = if (ghostFolder == null) resolveCrescentItem(ghostKey, state.installedApps) else null
                if (ghostFolder != null || ghostItem != null) {
                    val iconHalfPx = with(density) { 28.dp.toPx() }
                    val ghostBadgeText = when {
                        crossDrag.isHoveringSendToHomeTop -> "Send to Home"
                        crossDrag.isHoveringDock -> "Bottom Bar"
                        else -> null
                    }
                    val badgeColor = if (crossDrag.isHoveringSendToHomeTop) SolarAmber else RainBlue
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .zIndex(50f)
                            .offset {
                                IntOffset(
                                    x = (crossDrag.pointerInRoot.x - iconHalfPx).roundToInt(),
                                    y = (crossDrag.pointerInRoot.y - iconHalfPx - 24f).roundToInt(),
                                )
                            }
                            .graphicsLayer {
                                scaleX = if (crossDrag.isHoveringSendToHomeTop) 1.24f else 1.14f
                                scaleY = if (crossDrag.isHoveringSendToHomeTop) 1.24f else 1.14f
                                shadowElevation = 18f
                            },
                    ) {
                        if (ghostBadgeText != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xEE08142A))
                                    .border(1.dp, badgeColor, CircleShape)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = ghostBadgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = badgeColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                        if (ghostFolder != null) {
                            CrescentFolderIcon(
                                folder = ghostFolder,
                                installedApps = state.installedApps,
                                size = 56.dp,
                                cornerRadius = 15.dp,
                            )
                        } else if (ghostItem != null) {
                            CrescentItemIcon(
                                item = ghostItem,
                                size = 56.dp,
                                cornerRadius = 15.dp,
                            )
                        }
                    }
                }
            }

            // Curved flight animation sending an app or folder from the App Drawer onto the Home Screen
            val activeFlight = crossDrag.activeFlight
            if (activeFlight != null) {
                SendToHomeFlightOverlay(
                    flight = activeFlight,
                    state = state,
                    crossDrag = crossDrag,
                    onFlightLanded = { landed ->
                        crossDrag.activeFlight = null
                        crossDrag.landedPulseCell = "${landed.targetPageIndex}:${landed.targetCol}:${landed.targetRow}"
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                )
            }

            // First-launch guided tour
            AnimatedVisibility(
                visible = state.showTour && state.activeOverlay == CrescentOverlay.NONE,
                enter = fadeIn(CrescentMotion.fadeSpec(280)) +
                    slideInVertically(CrescentMotion.gentleSpring()) { it / 6 },
                exit = fadeOut(CrescentMotion.fadeSpec(220)) +
                    slideOutVertically(CrescentMotion.fadeSpec(200)) { it / 8 },
            ) {
                CrescentTourOverlay(
                    stepIndex = state.tourStepIndex,
                    frostedEnabled = state.settings.frostedEnabled,
                    blurDp = state.settings.glassBlurDp,
                    onNext = viewModel::advanceTour,
                    onSkip = viewModel::completeTour,
                )
            }

            // Subtle Status Toast
            AnimatedVisibility(
                visible = state.statusMessage != null,
                enter = fadeIn(CrescentMotion.fadeSpec(180)) +
                    slideInVertically(CrescentMotion.snappySpring()) { it } +
                    scaleIn(initialScale = 0.86f, animationSpec = CrescentMotion.snappySpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(160)) +
                    slideOutVertically(CrescentMotion.fadeSpec(180)) { it / 2 } +
                    scaleOut(targetScale = 0.90f, animationSpec = CrescentMotion.fadeSpec(160)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 112.dp),
            ) {
                state.statusMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF10203C).copy(alpha = 0.92f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge.copy(color = OnSkyPrimary),
                        )
                    }
                }
            }
        }
    }
}
