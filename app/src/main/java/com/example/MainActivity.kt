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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.launcher.CrescentWidgetHostManager
import com.example.model.CrescentItemKeys
import com.example.model.CrescentOverlay
import com.example.model.SystemWidgetProviderInfo
import com.example.ui.components.CrescentMotion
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
import com.example.ui.theme.SkylightTheme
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
        if (host.tryBindWidget(appWidgetId, info.provider)) {
            continueAfterBind(appWidgetId, info)
        } else {
            val intent = host.createBindIntent(appWidgetId, info.provider)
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

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshSystemState()
    }

    fun launchItemByKey(itemKey: String) {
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
                onPageChanged = viewModel::setActivePageIndex,
                onTogglePulsePill = viewModel::togglePulsePill,
                onToggleHomeEditMode = viewModel::setHomeEditMode,
                onToggleTopClock = viewModel::setShowTopClock,
                onOpenWidgetPicker = { viewModel.openOverlay(CrescentOverlay.ADD_WIDGET) },
                onAddPage = viewModel::addHomePage,
                onRemoveCurrentPage = viewModel::removeCurrentHomePage,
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
                onLaunchItem = ::launchItemByKey,
                onItemLongPress = viewModel::openItemActions,
                onEditDock = { viewModel.openOverlay(CrescentOverlay.EDIT_DOCK) },
            )

            // Frosted App Drawer
            AnimatedVisibility(
                visible = state.activeOverlay == CrescentOverlay.APP_DRAWER,
                enter = fadeIn(CrescentMotion.fadeSpec(220)) +
                    slideInVertically(CrescentMotion.fluidSpring()) { it / 4 } +
                    scaleIn(initialScale = 0.94f, animationSpec = CrescentMotion.fluidSpring()),
                exit = fadeOut(CrescentMotion.fadeSpec(180)) +
                    slideOutVertically(CrescentMotion.fadeSpec(200)) { it / 5 } +
                    scaleOut(targetScale = 0.96f, animationSpec = CrescentMotion.fadeSpec(180)),
            ) {
                CrescentAppDrawerSheet(
                    state = state,
                    onSearchChange = viewModel::updateAppSearchQuery,
                    onToggleEditMode = viewModel::toggleDrawerEditMode,
                    onLaunchItem = ::launchItemByKey,
                    onToggleHomeItem = viewModel::toggleHomeScreenItem,
                    onItemLongPress = viewModel::openItemActions,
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
                    onToggleGyro = viewModel::setGyroPhysicsEnabled,
                    onToggleShowStockOs = viewModel::setShowStockOsShortcut,
                    onToggleTopClock = viewModel::setShowTopClock,
                    onEditDock = { viewModel.openOverlay(CrescentOverlay.EDIT_DOCK) },
                    onAddWidget = { viewModel.openOverlay(CrescentOverlay.ADD_WIDGET) },
                    onAddPage = {
                        viewModel.closeOverlay()
                        viewModel.addHomePage()
                    },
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
