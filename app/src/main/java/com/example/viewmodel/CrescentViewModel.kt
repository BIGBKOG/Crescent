package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CrescentPreferencesRepository
import com.example.launcher.CrescentDeviceController
import com.example.launcher.CrescentWidgetHostManager
import com.example.model.CrescentItemKeys
import com.example.model.CrescentOverlay
import com.example.model.CrescentUiState
import com.example.model.CrescentWidgetType
import com.example.model.HomePageData
import com.example.model.HomeWidgetData
import com.example.model.SystemWidgetProviderInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class CrescentViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = CrescentPreferencesRepository(application)
    val deviceController = CrescentDeviceController(application)
    val widgetHostManager = CrescentWidgetHostManager(application)

    private val _state = MutableStateFlow(
        CrescentUiState(
            mediaVolumeFraction = deviceController.getMediaVolumeFraction(),
            hasTorchHardware = deviceController.hasTorchHardware(),
            isDefaultHomeLauncher = deviceController.isDefaultHomeLauncher(),
        )
    )
    val state: StateFlow<CrescentUiState> = _state.asStateFlow()

    private var tiltJob: Job? = null
    private var toastJob: Job? = null

    init {
        observeSettings()
        refreshSystemState()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            var initializedTour = false
            prefsRepo.settingsFlow.collect { settings ->
                _state.update { current ->
                    val safePage = current.activePageIndex.coerceIn(0, (settings.pages.size - 1).coerceAtLeast(0))
                    current.copy(
                        settings = settings,
                        activePageIndex = safePage,
                        showTour = if (!initializedTour) !settings.hasCompletedTour else current.showTour,
                    )
                }
                initializedTour = true
                updateGyroListener(settings.gyroPhysicsEnabled)
            }
        }
    }

    private fun updateGyroListener(enabled: Boolean) {
        if (!enabled) {
            tiltJob?.cancel()
            tiltJob = null
            _state.update { it.copy(tiltX = 0f, tiltY = 0f) }
            return
        }
        if (tiltJob?.isActive == true) return
        tiltJob = viewModelScope.launch {
            deviceController.tiltPhysicsFlow().collect { (tx, ty) ->
                _state.update { it.copy(tiltX = tx, tiltY = ty) }
            }
        }
    }

    fun refreshSystemState() {
        viewModelScope.launch {
            val (pct, charging) = deviceController.readBatteryState()
            val isDefault = deviceController.isDefaultHomeLauncher()
            val vol = deviceController.getMediaVolumeFraction()
            val apps = withContext(Dispatchers.IO) { deviceController.loadInstalledApps() }
            val sysWidgets = withContext(Dispatchers.IO) { widgetHostManager.loadInstalledSystemWidgets() }
            _state.update {
                it.copy(
                    batteryPercent = pct,
                    isCharging = charging,
                    isDefaultHomeLauncher = isDefault,
                    mediaVolumeFraction = vol,
                    installedApps = apps,
                    systemWidgets = sysWidgets,
                )
            }
        }
    }

    fun openOverlay(overlay: CrescentOverlay) {
        _state.update {
            it.copy(
                activeOverlay = overlay,
                isPulsePillExpanded = false,
                selectedActionItemKey = null,
                appSearchQuery = if (overlay == CrescentOverlay.APP_DRAWER) it.appSearchQuery else "",
                systemWidgetSearchQuery = if (overlay == CrescentOverlay.ADD_WIDGET) it.systemWidgetSearchQuery else "",
                isDrawerEditMode = if (overlay == CrescentOverlay.APP_DRAWER) it.isDrawerEditMode else false,
            )
        }
        if (overlay == CrescentOverlay.APP_DRAWER || overlay == CrescentOverlay.QUICK_SHADE || overlay == CrescentOverlay.SETTINGS || overlay == CrescentOverlay.EDIT_DOCK || overlay == CrescentOverlay.ADD_WIDGET) {
            refreshSystemState()
        }
    }

    fun closeOverlay() {
        _state.update {
            it.copy(
                activeOverlay = CrescentOverlay.NONE,
                appSearchQuery = "",
                systemWidgetSearchQuery = "",
                isDrawerEditMode = false,
                selectedActionItemKey = null,
            )
        }
    }

    fun updateSystemWidgetSearchQuery(query: String) {
        _state.update { it.copy(systemWidgetSearchQuery = query) }
    }

    fun setActivePageIndex(index: Int) {
        val maxIdx = (_state.value.settings.pages.size - 1).coerceAtLeast(0)
        val clamped = index.coerceIn(0, maxIdx)
        if (clamped != _state.value.activePageIndex) {
            _state.update { it.copy(activePageIndex = clamped) }
        }
    }

    fun setHomeEditMode(enabled: Boolean) {
        _state.update {
            it.copy(
                isHomeEditMode = enabled,
                isPulsePillExpanded = false,
                selectedActionItemKey = null,
            )
        }
    }

    fun toggleDrawerEditMode() {
        _state.update { it.copy(isDrawerEditMode = !it.isDrawerEditMode) }
    }

    fun openItemActions(itemKey: String) {
        _state.update { it.copy(selectedActionItemKey = itemKey) }
    }

    fun closeItemActions() {
        _state.update { it.copy(selectedActionItemKey = null) }
    }

    // ---- Top Clock & Dynamic Grid ----

    fun setShowTopClock(show: Boolean) {
        val current = _state.value.settings
        val nextRows = if (show) {
            if (current.gridRows == CrescentItemKeys.GRID_ROWS_NO_CLOCK) {
                CrescentItemKeys.GRID_ROWS_WITH_CLOCK
            } else {
                current.gridRows
            }
        } else {
            if (current.gridRows == CrescentItemKeys.GRID_ROWS_WITH_CLOCK) {
                CrescentItemKeys.GRID_ROWS_NO_CLOCK
            } else {
                current.gridRows
            }
        }
        _state.update { it.copy(settings = it.settings.copy(showTopClock = show, gridRows = nextRows)) }
        viewModelScope.launch {
            prefsRepo.setShowTopClock(show)
            prefsRepo.setGridRows(nextRows)
        }
        showToast(if (show) "Top clock shown (${current.gridColumns}×$nextRows grid)" else "Top clock removed (${current.gridColumns}×$nextRows grid)")
    }

    fun setGridColumns(newColsRaw: Int) {
        val newCols = newColsRaw.coerceIn(CrescentItemKeys.MIN_GRID_COLS, CrescentItemKeys.MAX_GRID_COLS)
        val settings = _state.value.settings
        val oldCols = settings.gridColumns
        if (newCols == oldCols) return

        val remappedPages = settings.pages.map { page ->
            val clampedWidgets = page.widgets.map { w ->
                val sc = w.spanCols.coerceIn(1, newCols)
                val c = w.col.coerceIn(0, (newCols - sc).coerceAtLeast(0))
                w.copy(col = c, spanCols = sc)
            }
            val occupied = mutableSetOf<Int>()
            clampedWidgets.forEach { w ->
                for (r in w.row until (w.row + w.spanRows)) {
                    for (c in w.col until (w.col + w.spanCols)) {
                        occupied.add(CrescentItemKeys.colRowToSlot(c, r, newCols))
                    }
                }
            }
            val newSlots = mutableMapOf<Int, String>()
            page.appSlots.entries.sortedBy { it.key }.forEach { (oldSlot, key) ->
                val (oc, or) = CrescentItemKeys.slotToColRow(oldSlot, oldCols)
                val preferred = CrescentItemKeys.colRowToSlot(
                    oc.coerceIn(0, newCols - 1),
                    or.coerceIn(0, settings.gridRows - 1),
                    newCols,
                )
                val chosen = if (preferred !in occupied && preferred !in newSlots) {
                    preferred
                } else {
                    (0 until (newCols * settings.gridRows)).firstOrNull { it !in occupied && it !in newSlots }
                }
                if (chosen != null) newSlots[chosen] = key
            }
            page.copy(appSlots = newSlots, widgets = clampedWidgets)
        }

        _state.update {
            it.copy(
                settings = it.settings.copy(gridColumns = newCols, pages = remappedPages),
            )
        }
        viewModelScope.launch {
            prefsRepo.setGridColumns(newCols)
            prefsRepo.setPages(remappedPages)
        }
    }

    fun setGridRows(newRowsRaw: Int) {
        val newRows = newRowsRaw.coerceIn(CrescentItemKeys.MIN_GRID_ROWS, CrescentItemKeys.MAX_GRID_ROWS)
        if (newRows == _state.value.settings.gridRows) return
        _state.update { it.copy(settings = it.settings.copy(gridRows = newRows)) }
        viewModelScope.launch { prefsRepo.setGridRows(newRows) }
    }

    // ---- Multi-page Home Screen CRUD ----

    fun addHomePage() {
        val pages = _state.value.settings.pages
        if (pages.size >= CrescentItemKeys.MAX_PAGES) {
            showToast("Maximum of ${CrescentItemKeys.MAX_PAGES} home pages")
            return
        }
        val newPage = HomePageData(id = "page_${UUID.randomUUID().toString().take(8)}")
        val updated = pages + newPage
        persistPages(updated, nextActivePage = updated.lastIndex)
        showToast("Created page ${updated.size}")
    }

    fun removeCurrentHomePage() {
        val pages = _state.value.settings.pages
        if (pages.size <= 1) {
            showToast("Keep at least one home screen page")
            return
        }
        val activeIdx = _state.value.activePageIndex.coerceIn(0, pages.lastIndex)
        pages[activeIdx].widgets.forEach { w ->
            w.systemAppWidgetId?.let { widgetHostManager.deleteWidgetId(it) }
        }
        val updated = pages.filterIndexed { idx, _ -> idx != activeIdx }
        val newActive = activeIdx.coerceIn(0, updated.lastIndex)
        persistPages(updated, nextActivePage = newActive)
        showToast("Removed page ${activeIdx + 1}")
    }

    fun toggleHomeScreenItem(itemKey: String) {
        val pages = _state.value.settings.pages
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val existingPageIdx = pages.indexOfFirst { it.appSlots.values.contains(itemKey) }
        val label = resolveItemLabel(itemKey)

        if (existingPageIdx >= 0) {
            val updated = pages.map { page ->
                page.copy(appSlots = page.appSlots.filterValues { it != itemKey })
            }
            persistPages(updated)
            showToast("Removed $label from home screen")
        } else {
            val activeIdx = _state.value.activePageIndex.coerceIn(0, pages.lastIndex)
            val targetPageIdx = findPageWithFreeSlot(pages, activeIdx, totalRows, totalCols)
            val updated = if (targetPageIdx != null) {
                pages.mapIndexed { idx, page ->
                    if (idx != targetPageIdx) page
                    else {
                        val freeSlot = page.findFirstFreeAppSlot(totalRows, totalCols) ?: 0
                        page.copy(appSlots = page.appSlots + (freeSlot to itemKey))
                    }
                }
            } else if (pages.size < CrescentItemKeys.MAX_PAGES) {
                val newPage = HomePageData(
                    id = "page_${UUID.randomUUID().toString().take(8)}",
                    appSlots = mapOf(0 to itemKey),
                )
                pages + newPage
            } else {
                showToast("All home screen pages are full")
                _state.update { it.copy(selectedActionItemKey = null) }
                return
            }
            val destinationIdx = targetPageIdx ?: updated.lastIndex
            persistPages(updated, nextActivePage = destinationIdx)
            showToast("Added $label to page ${destinationIdx + 1}")
        }
    }

    /** Moves an app to another slot on the same page, swapping with another app or rejecting widget overlap. */
    fun moveAppSlot(pageIndex: Int, fromSlot: Int, toSlot: Int) {
        if (fromSlot == toSlot) return
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val limit = totalRows * totalCols
        if (toSlot !in 0 until limit) return

        val pages = _state.value.settings.pages
        val page = pages.getOrNull(pageIndex) ?: return
        val movingKey = page.appSlots[fromSlot] ?: return

        val (targetCol, targetRow) = CrescentItemKeys.slotToColRow(toSlot, totalCols)
        if (page.isCellOccupiedByWidget(targetCol, targetRow)) {
            showToast("Move the widget out of that spot first")
            return
        }

        val mutableSlots = page.appSlots.toMutableMap()
        val occupantKey = mutableSlots[toSlot]
        mutableSlots.remove(fromSlot)
        mutableSlots[toSlot] = movingKey
        if (occupantKey != null) {
            mutableSlots[fromSlot] = occupantKey
        }

        val updated = pages.mapIndexed { idx, p ->
            if (idx == pageIndex) p.copy(appSlots = mutableSlots) else p
        }
        persistPages(updated)
    }

    /** Moves an app to an adjacent page (delta = -1 or +1), creating a page if moving right off the end. */
    fun moveAppToAdjacentPage(itemKey: String, delta: Int) {
        val pages = _state.value.settings.pages
        val totalRows = _state.value.settings.gridRows
        val sourceIdx = pages.indexOfFirst { it.appSlots.values.contains(itemKey) }
        if (sourceIdx < 0) return

        val desiredIdx = sourceIdx + delta
        val label = resolveItemLabel(itemKey)

        val stripped = pages.mapIndexed { idx, p ->
            if (idx == sourceIdx) p.copy(appSlots = p.appSlots.filterValues { it != itemKey }) else p
        }.toMutableList()

        if (desiredIdx < 0) {
            showToast("Already on the first page")
            return
        }

        val targetIdx = if (desiredIdx >= stripped.size) {
            if (stripped.size >= CrescentItemKeys.MAX_PAGES) {
                showToast("Maximum of ${CrescentItemKeys.MAX_PAGES} home pages")
                return
            }
            stripped.add(HomePageData(id = "page_${UUID.randomUUID().toString().take(8)}"))
            stripped.lastIndex
        } else {
            desiredIdx
        }

        val freeSlot = stripped[targetIdx].findFirstFreeAppSlot(totalRows, _state.value.settings.gridColumns)
        if (freeSlot == null) {
            showToast("Page ${targetIdx + 1} is full")
            return
        }
        stripped[targetIdx] = stripped[targetIdx].copy(appSlots = stripped[targetIdx].appSlots + (freeSlot to itemKey))
        persistPages(stripped, nextActivePage = targetIdx)
        showToast("Moved $label to page ${targetIdx + 1}")
    }

    // ---- Grid Widgets CRUD ----

    fun addWidgetToCurrentPage(type: CrescentWidgetType) {
        val pages = _state.value.settings.pages
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val activeIdx = _state.value.activePageIndex.coerceIn(0, pages.lastIndex)
        val curPage = pages[activeIdx]
        val clampedCols = type.defaultSpanCols.coerceIn(1, totalCols)
        val clampedRows = type.defaultSpanRows.coerceIn(1, totalRows)

        val spot = curPage.findFirstFreeWidgetSpot(clampedCols, clampedRows, totalRows, totalCols)
        if (spot != null) {
            val widget = HomeWidgetData(
                id = "w_${UUID.randomUUID().toString().take(8)}",
                type = type,
                col = spot.first,
                row = spot.second,
                spanCols = clampedCols,
                spanRows = clampedRows,
            )
            val updated = pages.mapIndexed { idx, page ->
                if (idx == activeIdx) page.copy(widgets = page.widgets + widget) else page
            }
            persistPages(updated)
            _state.update { it.copy(activeOverlay = CrescentOverlay.NONE) }
            showToast("Added ${type.title} — drag to move anywhere")
        } else if (pages.size < CrescentItemKeys.MAX_PAGES) {
            val widget = HomeWidgetData(
                id = "w_${UUID.randomUUID().toString().take(8)}",
                type = type,
                col = 0,
                row = 0,
                spanCols = type.defaultSpanCols,
                spanRows = type.defaultSpanRows,
            )
            val newPage = HomePageData(
                id = "page_${UUID.randomUUID().toString().take(8)}",
                widgets = listOf(widget),
            )
            val updated = pages + newPage
            persistPages(updated, nextActivePage = updated.lastIndex)
            _state.update { it.copy(activeOverlay = CrescentOverlay.NONE) }
            showToast("Page full — added ${type.title} on page ${updated.size}")
        } else {
            showToast("No empty ${type.defaultSpanCols}×${type.defaultSpanRows} space available")
        }
    }

    fun moveWidgetToGrid(pageIndex: Int, widgetId: String, targetCol: Int, targetRow: Int) {
        val pages = _state.value.settings.pages
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val page = pages.getOrNull(pageIndex) ?: return
        val widget = page.widgets.firstOrNull { it.id == widgetId } ?: return
        if (widget.col == targetCol && widget.row == targetRow) return

        if (!page.canPlaceWidget(targetCol, targetRow, widget.spanCols, widget.spanRows, totalRows, totalCols, ignoreWidgetId = widgetId)) {
            showToast("Space occupied — pick an empty area")
            return
        }

        val updated = pages.mapIndexed { idx, p ->
            if (idx != pageIndex) p
            else p.copy(
                widgets = p.widgets.map { w ->
                    if (w.id == widgetId) w.copy(col = targetCol, row = targetRow) else w
                }
            )
        }
        persistPages(updated)
    }

    fun commitSystemWidget(appWidgetId: Int, info: SystemWidgetProviderInfo) {
        val pages = _state.value.settings.pages
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val activeIdx = _state.value.activePageIndex.coerceIn(0, pages.lastIndex)
        val curPage = pages[activeIdx]

        val clampedCols = info.spanCols.coerceIn(1, totalCols)
        val clampedRows = info.spanRows.coerceIn(1, totalRows)
        val spot = curPage.findFirstFreeWidgetSpot(clampedCols, clampedRows, totalRows, totalCols)

        val newWidget = HomeWidgetData(
            id = "sw_${appWidgetId}",
            type = CrescentWidgetType.DIGITAL_CLOCK,
            col = spot?.first ?: 0,
            row = spot?.second ?: 0,
            spanCols = clampedCols,
            spanRows = clampedRows,
            systemAppWidgetId = appWidgetId,
            systemProviderLabel = info.label,
            systemProviderPackage = info.packageName,
            systemProviderClass = info.provider.className,
        )

        if (spot != null) {
            val updated = pages.mapIndexed { idx, page ->
                if (idx == activeIdx) page.copy(widgets = page.widgets + newWidget) else page
            }
            persistPages(updated)
            _state.update { it.copy(activeOverlay = CrescentOverlay.NONE, systemWidgetSearchQuery = "") }
            showToast("Added ${info.label} — edit home to move or resize")
        } else if (pages.size < CrescentItemKeys.MAX_PAGES) {
            val newPage = HomePageData(
                id = "page_${UUID.randomUUID().toString().take(8)}",
                widgets = listOf(newWidget),
            )
            val updated = pages + newPage
            persistPages(updated, nextActivePage = updated.lastIndex)
            _state.update { it.copy(activeOverlay = CrescentOverlay.NONE, systemWidgetSearchQuery = "") }
            showToast("Page full — added ${info.label} on page ${updated.size}")
        } else {
            widgetHostManager.deleteWidgetId(appWidgetId)
            showToast("No empty ${clampedCols}×${clampedRows} space available")
        }
    }

    fun updateWidgetBounds(
        pageIndex: Int,
        widgetId: String,
        newCol: Int,
        newRow: Int,
        newSpanCols: Int,
        newSpanRows: Int,
    ) {
        val pages = _state.value.settings.pages
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val page = pages.getOrNull(pageIndex) ?: return
        val widget = page.widgets.firstOrNull { it.id == widgetId } ?: return
        val spanC = newSpanCols.coerceIn(1, totalCols)
        val spanR = newSpanRows.coerceIn(1, totalRows)
        val col = newCol.coerceIn(0, (totalCols - spanC).coerceAtLeast(0))
        val row = newRow.coerceIn(0, (totalRows - spanR).coerceAtLeast(0))

        if (widget.col == col && widget.row == row && widget.spanCols == spanC && widget.spanRows == spanR) return

        if (!page.canPlaceWidget(col, row, spanC, spanR, totalRows, totalCols, ignoreWidgetId = widgetId)) {
            showToast("Space occupied — release over free cells")
            return
        }

        val updated = pages.mapIndexed { idx, p ->
            if (idx != pageIndex) p
            else p.copy(
                widgets = p.widgets.map { w ->
                    if (w.id == widgetId) w.copy(col = col, row = row, spanCols = spanC, spanRows = spanR) else w
                }
            )
        }
        persistPages(updated)
    }

    fun removeWidget(pageIndex: Int, widgetId: String) {
        val pages = _state.value.settings.pages
        val target = pages.getOrNull(pageIndex)?.widgets?.firstOrNull { it.id == widgetId }
        target?.systemAppWidgetId?.let { widgetHostManager.deleteWidgetId(it) }
        val updated = pages.mapIndexed { idx, page ->
            if (idx == pageIndex) page.copy(widgets = page.widgets.filterNot { it.id == widgetId }) else page
        }
        persistPages(updated)
        showToast("Removed ${target?.displayTitle ?: "widget"}")
    }

    fun moveWidgetToAdjacentPage(pageIndex: Int, widgetId: String, delta: Int) {
        val pages = _state.value.settings.pages.toMutableList()
        val totalRows = _state.value.settings.gridRows
        val sourcePage = pages.getOrNull(pageIndex) ?: return
        val widget = sourcePage.widgets.firstOrNull { it.id == widgetId } ?: return
        val targetIdx = pageIndex + delta
        if (targetIdx < 0) return

        val finalTargetIdx = if (targetIdx >= pages.size) {
            if (pages.size >= CrescentItemKeys.MAX_PAGES) {
                showToast("Maximum of ${CrescentItemKeys.MAX_PAGES} home pages")
                return
            }
            pages.add(HomePageData(id = "page_${UUID.randomUUID().toString().take(8)}"))
            pages.lastIndex
        } else {
            targetIdx
        }

        val totalCols = _state.value.settings.gridColumns
        val spot = pages[finalTargetIdx].findFirstFreeWidgetSpot(widget.spanCols, widget.spanRows, totalRows, totalCols)
        if (spot == null) {
            showToast("No empty space on page ${finalTargetIdx + 1}")
            return
        }

        pages[pageIndex] = sourcePage.copy(widgets = sourcePage.widgets.filterNot { it.id == widgetId })
        pages[finalTargetIdx] = pages[finalTargetIdx].copy(
            widgets = pages[finalTargetIdx].widgets + widget.copy(col = spot.first, row = spot.second)
        )
        persistPages(pages, nextActivePage = finalTargetIdx)
        showToast("Moved widget to page ${finalTargetIdx + 1}")
    }

    fun updateNoteWidgetText(text: String) {
        _state.update { it.copy(settings = it.settings.copy(noteWidgetText = text)) }
        viewModelScope.launch { prefsRepo.setNoteWidgetText(text) }
    }

    private fun persistPages(updated: List<HomePageData>, nextActivePage: Int? = null) {
        _state.update {
            it.copy(
                settings = it.settings.copy(pages = updated),
                activePageIndex = nextActivePage?.coerceIn(0, updated.lastIndex) ?: it.activePageIndex.coerceIn(0, updated.lastIndex),
                selectedActionItemKey = null,
            )
        }
        viewModelScope.launch { prefsRepo.setPages(updated) }
    }

    private fun findPageWithFreeSlot(pages: List<HomePageData>, preferredIdx: Int, totalRows: Int, totalCols: Int): Int? {
        if (pages[preferredIdx].findFirstFreeAppSlot(totalRows, totalCols) != null) return preferredIdx
        return pages.indexOfFirst { it.findFirstFreeAppSlot(totalRows, totalCols) != null }.takeIf { it >= 0 }
    }

    // ---- Dock CRUD ----

    fun toggleDockItem(itemKey: String) {
        val current = _state.value.settings.dockKeys
        val label = resolveItemLabel(itemKey)
        if (itemKey in current) {
            val updated = current - itemKey
            val note = if (itemKey == CrescentItemKeys.APPS) {
                "Removed Apps (swipe up anytime to open)"
            } else {
                "Removed $label from bottom bar"
            }
            showToast(note)
            _state.update { it.copy(settings = it.settings.copy(dockKeys = updated), selectedActionItemKey = null) }
            viewModelScope.launch { prefsRepo.setDockKeys(updated) }
        } else {
            if (current.size >= CrescentItemKeys.MAX_DOCK_ITEMS) {
                showToast("Bottom bar is full (max ${CrescentItemKeys.MAX_DOCK_ITEMS} items)")
                _state.update { it.copy(selectedActionItemKey = null) }
                return
            }
            val updated = current + itemKey
            showToast("Added $label to bottom bar")
            _state.update { it.copy(settings = it.settings.copy(dockKeys = updated), selectedActionItemKey = null) }
            viewModelScope.launch { prefsRepo.setDockKeys(updated) }
        }
    }

    fun resolveItemLabel(itemKey: String): String = when (itemKey) {
        CrescentItemKeys.SKYLIGHT -> "Skylight"
        CrescentItemKeys.APPS -> "Apps"
        CrescentItemKeys.SHADE -> "Shade"
        CrescentItemKeys.SETTINGS -> "Settings"
        CrescentItemKeys.STOCK_OS -> "Stock OS"
        else -> {
            val pkg = CrescentItemKeys.packageFromKey(itemKey)
            _state.value.installedApps.firstOrNull { it.packageName == pkg }?.label ?: "App"
        }
    }

    fun togglePulsePill() {
        _state.update { it.copy(isPulsePillExpanded = !it.isPulsePillExpanded) }
    }

    fun updateAppSearchQuery(query: String) {
        _state.update { it.copy(appSearchQuery = query) }
    }

    fun launchExternalApp(packageName: String) {
        val ok = deviceController.launchApp(packageName)
        if (ok) {
            closeOverlay()
        } else {
            showToast("Unable to open app")
        }
    }

    fun openStockOs() {
        val ok = deviceController.openStockOsLauncher()
        if (ok) {
            closeOverlay()
        } else {
            showToast("No stock launcher found")
        }
    }

    fun openSystemSettings(action: String) {
        if (!deviceController.openSystemAction(action)) {
            showToast("Settings screen unavailable on this device")
        }
    }

    fun createHomeRoleIntent(): Intent? = deviceController.createHomeRoleRequestIntent()

    fun setBrightness(activity: Activity, fraction: Float) {
        val clamped = fraction.coerceIn(0.05f, 1f)
        _state.update { it.copy(brightnessFraction = clamped) }
        deviceController.applyWindowBrightness(activity, clamped)
    }

    fun setMediaVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        _state.update { it.copy(mediaVolumeFraction = clamped) }
        deviceController.setMediaVolumeFraction(clamped)
    }

    fun toggleTorch() {
        if (!_state.value.hasTorchHardware) {
            showToast("Flashlight unavailable on this device")
            return
        }
        val next = !_state.value.isTorchOn
        val ok = deviceController.setTorchEnabled(next)
        if (ok) {
            _state.update { it.copy(isTorchOn = next) }
        } else {
            showToast("Couldn't toggle flashlight")
        }
    }

    fun setFrostedEnabled(enabled: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(frostedEnabled = enabled)) }
        viewModelScope.launch { prefsRepo.setFrostedEnabled(enabled) }
    }

    fun setGlassBlurDp(blurDp: Float) {
        val clamped = blurDp.coerceIn(0f, 40f)
        _state.update { it.copy(settings = it.settings.copy(glassBlurDp = clamped)) }
        viewModelScope.launch { prefsRepo.setGlassBlurDp(clamped) }
    }

    fun setGlassCornerDp(cornerDp: Float) {
        val clamped = cornerDp.coerceIn(12f, 36f)
        _state.update { it.copy(settings = it.settings.copy(glassCornerDp = clamped)) }
        viewModelScope.launch { prefsRepo.setGlassCornerDp(clamped) }
    }

    fun setWallpaperDim(dim: Float) {
        val clamped = dim.coerceIn(0f, 0.6f)
        _state.update { it.copy(settings = it.settings.copy(wallpaperDim = clamped)) }
        viewModelScope.launch { prefsRepo.setWallpaperDim(clamped) }
    }

    fun setIconScale(scale: Float) {
        val clamped = scale.coerceIn(0.75f, 1.25f)
        _state.update { it.copy(settings = it.settings.copy(iconScale = clamped)) }
        viewModelScope.launch { prefsRepo.setIconScale(clamped) }
    }

    fun setShowHomeLabels(show: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(showHomeLabels = show)) }
        viewModelScope.launch { prefsRepo.setShowHomeLabels(show) }
    }

    fun setDockIconDp(dp: Float) {
        val clamped = dp.coerceIn(32f, 52f)
        _state.update { it.copy(settings = it.settings.copy(dockIconDp = clamped)) }
        viewModelScope.launch { prefsRepo.setDockIconDp(clamped) }
    }

    fun setShowDockLabels(show: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(showDockLabels = show)) }
        viewModelScope.launch { prefsRepo.setShowDockLabels(show) }
    }

    fun setDrawerIconDp(dp: Float) {
        val clamped = dp.coerceIn(44f, 68f)
        _state.update { it.copy(settings = it.settings.copy(drawerIconDp = clamped)) }
        viewModelScope.launch { prefsRepo.setDrawerIconDp(clamped) }
    }

    fun resetAppearanceAndGridDefaults() {
        _state.update {
            it.copy(
                settings = it.settings.copy(
                    frostedEnabled = true,
                    glassBlurDp = 22f,
                    glassCornerDp = 26f,
                    wallpaperDim = 0f,
                    showTopClock = true,
                    gridColumns = CrescentItemKeys.GRID_COLUMNS,
                    gridRows = CrescentItemKeys.GRID_ROWS_WITH_CLOCK,
                    iconScale = 1.0f,
                    showHomeLabels = true,
                    dockIconDp = 42f,
                    showDockLabels = true,
                    drawerIconDp = 56f,
                )
            )
        }
        viewModelScope.launch { prefsRepo.resetAppearanceAndGridDefaults() }
        showToast("Reset layout & look to defaults")
    }

    fun exportBackupJson(): String = prefsRepo.encodeBackupJson(_state.value.settings)

    fun restoreBackupFromJson(rawJson: String) {
        viewModelScope.launch {
            val result = prefsRepo.restoreBackupJson(rawJson)
            result.onSuccess { restored ->
                // Clean up previously bound system widget IDs before replacing pages
                _state.value.settings.pages.forEach { page ->
                    page.widgets.forEach { w ->
                        w.systemAppWidgetId?.let { widgetHostManager.deleteWidgetId(it) }
                    }
                }
                _state.update {
                    it.copy(
                        settings = restored.settings,
                        activePageIndex = 0,
                        isHomeEditMode = false,
                        selectedActionItemKey = null,
                    )
                }
                val pageCount = restored.settings.pages.size
                val baseMsg = "Restored $pageCount ${if (pageCount == 1) "page" else "pages"} & settings"
                if (restored.skippedSystemWidgets > 0) {
                    val s = restored.skippedSystemWidgets
                    showToast("$baseMsg ($s system ${if (s == 1) "widget" else "widgets"} skipped — re-add from Widgets)")
                } else {
                    showToast(baseMsg)
                }
            }.onFailure { err ->
                showToast(err.message ?: "Couldn't read backup file")
            }
        }
    }

    fun setGyroPhysicsEnabled(enabled: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(gyroPhysicsEnabled = enabled)) }
        viewModelScope.launch { prefsRepo.setGyroPhysicsEnabled(enabled) }
    }

    fun setShowStockOsShortcut(show: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(showStockOsShortcut = show)) }
        viewModelScope.launch { prefsRepo.setShowStockOsShortcut(show) }
    }

    fun advanceTour() {
        val next = _state.value.tourStepIndex + 1
        if (next >= TOUR_STEP_COUNT) {
            completeTour()
        } else {
            _state.update { it.copy(tourStepIndex = next) }
        }
    }

    fun completeTour() {
        _state.update { it.copy(showTour = false, tourStepIndex = 0) }
        viewModelScope.launch { prefsRepo.setTourCompleted(true) }
    }

    fun replayTour() {
        _state.update {
            it.copy(
                activeOverlay = CrescentOverlay.NONE,
                showTour = true,
                tourStepIndex = 0,
            )
        }
    }

    fun showToast(message: String) {
        _state.update { it.copy(statusMessage = message) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2200L)
            _state.update { if (it.statusMessage == message) it.copy(statusMessage = null) else it }
        }
    }

    companion object {
        const val TOUR_STEP_COUNT = 4
    }
}
