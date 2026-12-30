package com.example.model

import android.content.ComponentName
import android.graphics.drawable.Drawable
import android.os.UserHandle
import androidx.compose.runtime.Immutable

object CrescentItemKeys {
    const val SKYLIGHT = "builtin:skylight"
    const val APPS = "builtin:apps"
    const val SHADE = "builtin:shade"
    const val SETTINGS = "builtin:settings"
    const val STOCK_OS = "builtin:stock_os"
    const val PKG_PREFIX = "pkg:"
    const val FOLDER_PREFIX = "folder:"

    val DEFAULT_DOCK_KEYS = listOf(APPS, SHADE, SETTINGS, STOCK_OS)
    const val MAX_DOCK_ITEMS = 5

    const val GRID_COLUMNS = 5
    const val MIN_GRID_COLS = 3
    const val MAX_GRID_COLS = 6
    const val GRID_ROWS_WITH_CLOCK = 6
    const val GRID_ROWS_NO_CLOCK = 8
    const val MIN_GRID_ROWS = 4
    const val MAX_GRID_ROWS = 10
    const val MAX_CELLS_PER_PAGE = MAX_GRID_COLS * MAX_GRID_ROWS // 60 slots max (6x10)
    const val MAX_PAGES = 8
    const val MAX_FOLDER_ITEMS = 24

    fun forPackage(packageName: String): String = "$PKG_PREFIX$packageName"
    fun packageFromKey(key: String): String? =
        key.removePrefix(PKG_PREFIX).takeIf { key.startsWith(PKG_PREFIX) && it.isNotBlank() }

    fun forFolder(folderId: String): String = "$FOLDER_PREFIX$folderId"
    fun folderIdFromKey(key: String): String? =
        key.removePrefix(FOLDER_PREFIX).takeIf { key.startsWith(FOLDER_PREFIX) && it.isNotBlank() }
    fun isFolderKey(key: String): Boolean = key.startsWith(FOLDER_PREFIX)

    fun slotToColRow(slot: Int, cols: Int = GRID_COLUMNS): Pair<Int, Int> {
        val safeCols = cols.coerceAtLeast(1)
        return (slot % safeCols) to (slot / safeCols)
    }

    fun colRowToSlot(col: Int, row: Int, cols: Int = GRID_COLUMNS): Int = row * cols.coerceAtLeast(1) + col
}

enum class CrescentWidgetType(
    val title: String,
    val description: String,
    val defaultSpanCols: Int,
    val defaultSpanRows: Int,
) {
    DIGITAL_CLOCK("Digital Clock", "Clean frosted clock and date (5×1)", 5, 1),
    ANALOG_CLOCK("Analog Clock", "Minimalist dial with moving hands (2×2)", 2, 2),
    BATTERY("Battery Meter", "Live charge percentage and bar (3×1)", 3, 1),
    SEARCH_BAR("Quick Search", "Tap to search your App Drawer (5×1)", 5, 1),
    QUICK_NOTE("Quick Note", "Pinned note right inside the grid (3×2)", 3, 2),
    QUICK_ACTIONS("Quick Actions", "Torch, Wi-Fi, Shade & Settings (5×1)", 5, 1),
    SKYLIGHT_WEATHER("Skylight Weather", "Live city conditions & forecast (3×2)", 3, 2),
}

@Immutable
data class SystemWidgetProviderInfo(
    val provider: ComponentName,
    val label: String,
    val appLabel: String,
    val packageName: String,
    val icon: Drawable? = null,
    val preview: Drawable? = null,
    val spanCols: Int = 2,
    val spanRows: Int = 2,
    val needsConfiguration: Boolean = false,
    val isResizable: Boolean = true,
    val profile: UserHandle? = null,
)

@Immutable
data class HomeWidgetData(
    val id: String,
    val type: CrescentWidgetType = CrescentWidgetType.DIGITAL_CLOCK,
    val col: Int = 0,
    val row: Int = 0,
    val spanCols: Int = type.defaultSpanCols,
    val spanRows: Int = type.defaultSpanRows,
    val systemAppWidgetId: Int? = null,
    val systemProviderLabel: String? = null,
    val systemProviderPackage: String? = null,
    val systemProviderClass: String? = null,
) {
    val isSystemWidget: Boolean
        get() = systemAppWidgetId != null

    val displayTitle: String
        get() = if (isSystemWidget) (systemProviderLabel ?: "System Widget") else type.title

    fun occupies(targetCol: Int, targetRow: Int): Boolean =
        targetCol in col until (col + spanCols) && targetRow in row until (row + spanRows)

    fun overlaps(otherCol: Int, otherRow: Int, otherSpanCols: Int, otherSpanRows: Int): Boolean {
        val xOverlap = col < otherCol + otherSpanCols && col + spanCols > otherCol
        val yOverlap = row < otherRow + otherSpanRows && row + spanRows > otherRow
        return xOverlap && yOverlap
    }
}

@Immutable
data class HomeFolderData(
    val id: String,
    val name: String = "Folder",
    val itemKeys: List<String> = emptyList(),
)

@Immutable
data class HomePageData(
    val id: String,
    val appSlots: Map<Int, String> = emptyMap(),
    val widgets: List<HomeWidgetData> = emptyList(),
) {
    fun isCellOccupiedByWidget(col: Int, row: Int, ignoreWidgetId: String? = null): Boolean =
        widgets.any { it.id != ignoreWidgetId && it.occupies(col, row) }

    fun canPlaceWidget(
        col: Int,
        row: Int,
        spanCols: Int,
        spanRows: Int,
        totalRows: Int,
        totalCols: Int = CrescentItemKeys.GRID_COLUMNS,
        ignoreWidgetId: String? = null,
    ): Boolean {
        if (col < 0 || row < 0) return false
        if (col + spanCols > totalCols) return false
        if (row + spanRows > totalRows) return false

        // Reject overlap with any other widget
        if (widgets.any { it.id != ignoreWidgetId && it.overlaps(col, row, spanCols, spanRows) }) {
            return false
        }

        // Reject overlap with any app icon
        for (r in row until (row + spanRows)) {
            for (c in col until (col + spanCols)) {
                val slot = CrescentItemKeys.colRowToSlot(c, r, totalCols)
                if (appSlots.containsKey(slot)) return false
            }
        }
        return true
    }

    fun findFirstFreeAppSlot(totalRows: Int, totalCols: Int = CrescentItemKeys.GRID_COLUMNS): Int? {
        val limit = totalRows * totalCols
        for (slot in 0 until limit) {
            val (c, r) = CrescentItemKeys.slotToColRow(slot, totalCols)
            if (!appSlots.containsKey(slot) && !isCellOccupiedByWidget(c, r)) {
                return slot
            }
        }
        return null
    }

    fun findFirstFreeWidgetSpot(
        spanCols: Int,
        spanRows: Int,
        totalRows: Int,
        totalCols: Int = CrescentItemKeys.GRID_COLUMNS,
    ): Pair<Int, Int>? {
        val maxCol = (totalCols - spanCols).coerceAtLeast(0)
        val maxRow = (totalRows - spanRows).coerceAtLeast(0)
        for (r in 0..maxRow) {
            for (c in 0..maxCol) {
                if (canPlaceWidget(c, r, spanCols, spanRows, totalRows, totalCols)) {
                    return c to r
                }
            }
        }
        return null
    }
}

@Immutable
data class CrescentSettings(
    val frostedEnabled: Boolean = true,
    val glassBlurDp: Float = 22f,
    val glassCornerDp: Float = 26f,
    val wallpaperDim: Float = 0f,
    val gyroPhysicsEnabled: Boolean = false,
    val showStockOsShortcut: Boolean = true,
    val showTopClock: Boolean = true,
    val gridColumns: Int = CrescentItemKeys.GRID_COLUMNS,
    val gridRows: Int = CrescentItemKeys.GRID_ROWS_WITH_CLOCK,
    val iconScale: Float = 1.0f,
    val showHomeLabels: Boolean = true,
    val dockIconDp: Float = 42f,
    val showDockLabels: Boolean = true,
    val drawerIconDp: Float = 56f,
    val hasCompletedTour: Boolean = false,
    val pages: List<HomePageData> = listOf(HomePageData(id = "page_1")),
    val folders: Map<String, HomeFolderData> = emptyMap(),
    val drawerFolders: Map<String, HomeFolderData> = emptyMap(),
    val dockKeys: List<String> = CrescentItemKeys.DEFAULT_DOCK_KEYS,
    val noteWidgetText: String = "",
) {
    /** Flattened keys placed on any home page including inside folders (keeps App Drawer badges synced). */
    val homeScreenKeys: Set<String>
        get() = buildSet {
            pages.forEach { page ->
                page.appSlots.values.forEach { key ->
                    val fId = CrescentItemKeys.folderIdFromKey(key)
                    if (fId != null) {
                        folders[fId]?.itemKeys?.let(::addAll)
                    } else {
                        add(key)
                    }
                }
            }
        }
}

@Immutable
data class DeviceAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable? = null,
)

enum class CrescentOverlay {
    NONE,
    APP_DRAWER,
    QUICK_SHADE,
    SETTINGS,
    POWER_MENU,
    EDIT_DOCK,
    ADD_WIDGET,
}

@Immutable
data class CrescentUiState(
    val settings: CrescentSettings = CrescentSettings(),
    val activeOverlay: CrescentOverlay = CrescentOverlay.NONE,
    val activePageIndex: Int = 0,
    val isHomeEditMode: Boolean = false,
    val isPulsePillExpanded: Boolean = false,
    val showTour: Boolean = false,
    val tourStepIndex: Int = 0,
    val installedApps: List<DeviceAppInfo> = emptyList(),
    val systemWidgets: List<SystemWidgetProviderInfo> = emptyList(),
    val systemWidgetSearchQuery: String = "",
    val appSearchQuery: String = "",
    val isDrawerEditMode: Boolean = false,
    val selectedActionItemKey: String? = null,
    val openFolderId: String? = null,
    val openFolderIsDrawer: Boolean = false,
    val isDefaultHomeLauncher: Boolean = false,
    val brightnessFraction: Float = 0.72f,
    val mediaVolumeFraction: Float = 0.5f,
    val isTorchOn: Boolean = false,
    val hasTorchHardware: Boolean = false,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val tiltX: Float = 0f,
    val tiltY: Float = 0f,
    val statusMessage: String? = null,
)
