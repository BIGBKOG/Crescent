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
import com.example.model.HomeFolderData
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
        val activeFolderIds = updated.flatMap { p ->
            p.appSlots.values.mapNotNull { CrescentItemKeys.folderIdFromKey(it) }
        }.toSet()
        val cleanedFolders = _state.value.settings.folders.filterKeys { it in activeFolderIds }
        val newActive = activeIdx.coerceIn(0, updated.lastIndex)
        persistPagesAndFolders(updated, cleanedFolders, nextActivePage = newActive)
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

    // ---- Folder CRUD & Merge (Home & App Drawer) ----

    fun openFolder(folderId: String, isDrawer: Boolean = false) {
        val exists = if (isDrawer) {
            _state.value.settings.drawerFolders.containsKey(folderId)
        } else {
            _state.value.settings.folders.containsKey(folderId)
        }
        if (exists) {
            _state.update {
                it.copy(
                    openFolderId = folderId,
                    openFolderIsDrawer = isDrawer,
                    selectedActionItemKey = null,
                )
            }
        }
    }

    fun closeFolder() {
        _state.update { it.copy(openFolderId = null) }
    }

    fun renameFolder(folderId: String, newName: String, isDrawer: Boolean = false) {
        val trimmed = newName.trim().ifEmpty { "Folder" }.take(24)
        if (isDrawer) {
            val current = _state.value.settings.drawerFolders
            val folder = current[folderId] ?: return
            if (trimmed == folder.name) return
            val updated = current + (folderId to folder.copy(name = trimmed))
            _state.update { it.copy(settings = it.settings.copy(drawerFolders = updated)) }
            viewModelScope.launch { prefsRepo.setDrawerFolders(updated) }
        } else {
            val current = _state.value.settings.folders
            val folder = current[folderId] ?: return
            if (trimmed == folder.name) return
            val updatedFolders = current + (folderId to folder.copy(name = trimmed))
            _state.update { it.copy(settings = it.settings.copy(folders = updatedFolders)) }
            viewModelScope.launch { prefsRepo.setFolders(updatedFolders) }
        }
    }

    /**
     * Merges an app or folder inside the App Drawer onto another app or folder.
     * - App + App -> creates a new Drawer Folder containing both
     * - App + Drawer Folder -> adds App into that Drawer Folder
     * - Drawer Folder + App -> adds App into that Drawer Folder
     * - Drawer Folder + Drawer Folder -> merges both Drawer Folders
     */
    fun createOrMergeDrawerFolder(movingKey: String, targetKey: String) {
        if (movingKey == targetKey) return
        val folders = _state.value.settings.drawerFolders.toMutableMap()
        val movingFolderId = CrescentItemKeys.folderIdFromKey(movingKey)
        val targetFolderId = CrescentItemKeys.folderIdFromKey(targetKey)

        when {
            targetFolderId != null && movingFolderId == null -> {
                val folder = folders[targetFolderId] ?: return
                if (folder.itemKeys.size >= CrescentItemKeys.MAX_FOLDER_ITEMS && movingKey !in folder.itemKeys) {
                    showToast("Folder is full (max ${CrescentItemKeys.MAX_FOLDER_ITEMS} apps)")
                    return
                }
                // Remove from any other drawer folder first so an app lives in one drawer folder
                folders.keys.toList().forEach { id ->
                    if (id != targetFolderId) {
                        val other = folders[id] ?: return@forEach
                        if (movingKey in other.itemKeys) {
                            val left = other.itemKeys.filterNot { it == movingKey }
                            if (left.size <= 1) folders.remove(id) else folders[id] = other.copy(itemKeys = left)
                        }
                    }
                }
                val merged = (folder.itemKeys + movingKey).distinct()
                folders[targetFolderId] = folder.copy(itemKeys = merged)
                showToast("Added ${resolveItemLabel(movingKey)} to ${folder.name}")
            }
            movingFolderId != null && targetFolderId == null -> {
                val folder = folders[movingFolderId] ?: return
                if (folder.itemKeys.size >= CrescentItemKeys.MAX_FOLDER_ITEMS && targetKey !in folder.itemKeys) {
                    showToast("Folder is full (max ${CrescentItemKeys.MAX_FOLDER_ITEMS} apps)")
                    return
                }
                val merged = (folder.itemKeys + targetKey).distinct()
                folders[movingFolderId] = folder.copy(itemKeys = merged)
                showToast("Added ${resolveItemLabel(targetKey)} to ${folder.name}")
            }
            movingFolderId != null && targetFolderId != null -> {
                val targetFolder = folders[targetFolderId] ?: return
                val movingFolder = folders[movingFolderId] ?: return
                val merged = (targetFolder.itemKeys + movingFolder.itemKeys)
                    .distinct()
                    .take(CrescentItemKeys.MAX_FOLDER_ITEMS)
                folders[targetFolderId] = targetFolder.copy(itemKeys = merged)
                folders.remove(movingFolderId)
                showToast("Merged into ${targetFolder.name}")
            }
            else -> {
                // Remove both apps from any previous drawer folders
                folders.keys.toList().forEach { id ->
                    val other = folders[id] ?: return@forEach
                    val left = other.itemKeys.filterNot { it == movingKey || it == targetKey }
                    if (left.size != other.itemKeys.size) {
                        if (left.size <= 1) folders.remove(id) else folders[id] = other.copy(itemKeys = left)
                    }
                }
                val newFolderId = "df_${UUID.randomUUID().toString().take(8)}"
                folders[newFolderId] = HomeFolderData(
                    id = newFolderId,
                    name = "Folder",
                    itemKeys = listOf(targetKey, movingKey).distinct(),
                )
                showToast("Created drawer folder")
            }
        }

        _state.update { it.copy(settings = it.settings.copy(drawerFolders = folders)) }
        viewModelScope.launch { prefsRepo.setDrawerFolders(folders) }
    }

    /** Removes an app from a Drawer Folder (auto-dissolves at <= 1 remaining item). */
    fun removeAppFromDrawerFolder(folderId: String, itemKey: String) {
        val folders = _state.value.settings.drawerFolders.toMutableMap()
        val folder = folders[folderId] ?: return
        val remaining = folder.itemKeys.filterNot { it == itemKey }
        val nextOpen = if (remaining.size <= 1) {
            folders.remove(folderId)
            null
        } else {
            folders[folderId] = folder.copy(itemKeys = remaining)
            folderId
        }
        _state.update {
            it.copy(
                settings = it.settings.copy(drawerFolders = folders),
                openFolderId = nextOpen,
            )
        }
        viewModelScope.launch { prefsRepo.setDrawerFolders(folders) }
        showToast("Moved ${resolveItemLabel(itemKey)} out to drawer")
    }

    /**
     * Finds the best free slot on the active Home page (or creates a new page if full)
     * and places an app or cloned drawer folder there. Returns (pageIndex, col, row) for
     * the flying launch-to-Home animation.
     */
    fun sendDrawerItemToHome(itemKey: String): Triple<Int, Int, Int>? {
        val pages = _state.value.settings.pages.toMutableList()
        val homeFolders = _state.value.settings.folders.toMutableMap()
        val drawerFolders = _state.value.settings.drawerFolders
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        val activeIdx = _state.value.activePageIndex.coerceIn(0, pages.lastIndex)

        val drawerFolderId = CrescentItemKeys.folderIdFromKey(itemKey)
        val keyToPlace = if (drawerFolderId != null) {
            val sourceFolder = drawerFolders[drawerFolderId] ?: return null
            val clonedId = "f_${UUID.randomUUID().toString().take(8)}"
            homeFolders[clonedId] = sourceFolder.copy(id = clonedId)
            CrescentItemKeys.forFolder(clonedId)
        } else {
            itemKey
        }

        val targetPageIdx = findPageWithFreeSlot(pages, activeIdx, totalRows, totalCols)
            ?: if (pages.size < CrescentItemKeys.MAX_PAGES) {
                pages.add(HomePageData(id = "page_${UUID.randomUUID().toString().take(8)}"))
                pages.lastIndex
            } else {
                showToast("All home pages are full")
                return null
            }

        val slot = pages[targetPageIdx].findFirstFreeAppSlot(totalRows, totalCols) ?: return null
        val (col, row) = CrescentItemKeys.slotToColRow(slot, totalCols)
        pages[targetPageIdx] = pages[targetPageIdx].copy(
            appSlots = pages[targetPageIdx].appSlots + (slot to keyToPlace),
        )
        persistPagesAndFolders(pages, homeFolders, nextActivePage = targetPageIdx)

        val label = if (drawerFolderId != null) {
            drawerFolders[drawerFolderId]?.name ?: "Folder"
        } else {
            resolveItemLabel(itemKey)
        }
        showToast("Sent $label to page ${targetPageIdx + 1}")
        return Triple(targetPageIdx, col, row)
    }

    /**
     * Merges an app at [fromSlot] onto another app or folder at [toSlot] on [pageIndex].
     * - App + App -> creates a new Folder containing both
     * - App + Folder -> adds App into the existing Folder
     * - Folder + App -> adds App into the moving Folder and moves Folder to [toSlot]
     * - Folder + Folder -> merges items into target Folder
     */
    fun createOrMergeFolder(pageIndex: Int, fromSlot: Int, toSlot: Int) {
        if (fromSlot == toSlot) return
        val pages = _state.value.settings.pages
        val page = pages.getOrNull(pageIndex) ?: return
        val movingKey = page.appSlots[fromSlot] ?: return
        val targetKey = page.appSlots[toSlot] ?: return

        val movingFolderId = CrescentItemKeys.folderIdFromKey(movingKey)
        val targetFolderId = CrescentItemKeys.folderIdFromKey(targetKey)
        val folders = _state.value.settings.folders.toMutableMap()
        val slots = page.appSlots.toMutableMap()

        when {
            targetFolderId != null && movingFolderId == null -> {
                val folder = folders[targetFolderId] ?: return
                if (folder.itemKeys.size >= CrescentItemKeys.MAX_FOLDER_ITEMS && movingKey !in folder.itemKeys) {
                    showToast("Folder is full (max ${CrescentItemKeys.MAX_FOLDER_ITEMS} apps)")
                    return
                }
                val merged = (folder.itemKeys + movingKey).distinct()
                folders[targetFolderId] = folder.copy(itemKeys = merged)
                slots.remove(fromSlot)
                showToast("Added ${resolveItemLabel(movingKey)} to ${folder.name}")
            }
            movingFolderId != null && targetFolderId == null -> {
                val folder = folders[movingFolderId] ?: return
                if (folder.itemKeys.size >= CrescentItemKeys.MAX_FOLDER_ITEMS && targetKey !in folder.itemKeys) {
                    showToast("Folder is full (max ${CrescentItemKeys.MAX_FOLDER_ITEMS} apps)")
                    return
                }
                val merged = (folder.itemKeys + targetKey).distinct()
                folders[movingFolderId] = folder.copy(itemKeys = merged)
                slots.remove(fromSlot)
                slots[toSlot] = movingKey
                showToast("Added ${resolveItemLabel(targetKey)} to ${folder.name}")
            }
            movingFolderId != null && targetFolderId != null -> {
                val targetFolder = folders[targetFolderId] ?: return
                val movingFolder = folders[movingFolderId] ?: return
                val merged = (targetFolder.itemKeys + movingFolder.itemKeys)
                    .distinct()
                    .take(CrescentItemKeys.MAX_FOLDER_ITEMS)
                folders[targetFolderId] = targetFolder.copy(itemKeys = merged)
                folders.remove(movingFolderId)
                slots.remove(fromSlot)
                showToast("Merged into ${targetFolder.name}")
            }
            else -> {
                val newFolderId = "f_${UUID.randomUUID().toString().take(8)}"
                val newFolder = HomeFolderData(
                    id = newFolderId,
                    name = "Folder",
                    itemKeys = listOf(targetKey, movingKey).distinct(),
                )
                folders[newFolderId] = newFolder
                slots.remove(fromSlot)
                slots[toSlot] = CrescentItemKeys.forFolder(newFolderId)
                showToast("Created folder")
            }
        }

        val updatedPages = pages.mapIndexed { idx, p ->
            if (idx == pageIndex) p.copy(appSlots = slots) else p
        }
        persistPagesAndFolders(updatedPages, folders)
    }

    fun removeAppFromFolder(folderId: String, itemKey: String, moveToHome: Boolean) {
        val pages = _state.value.settings.pages.toMutableList()
        val folders = _state.value.settings.folders.toMutableMap()
        val folder = folders[folderId] ?: return
        val folderKey = CrescentItemKeys.forFolder(folderId)
        val remaining = folder.itemKeys.filterNot { it == itemKey }
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns

        val folderPageIdx = pages.indexOfFirst { it.appSlots.values.contains(folderKey) }
        val folderSlot = if (folderPageIdx >= 0) {
            pages[folderPageIdx].appSlots.entries.firstOrNull { it.value == folderKey }?.key
        } else null

        var nextOpenFolderId: String? = folderId

        // Update or auto-dissolve folder if 0 or 1 item left
        when {
            remaining.isEmpty() -> {
                folders.remove(folderId)
                if (folderPageIdx >= 0 && folderSlot != null) {
                    pages[folderPageIdx] = pages[folderPageIdx].copy(
                        appSlots = pages[folderPageIdx].appSlots - folderSlot,
                    )
                }
                nextOpenFolderId = null
            }
            remaining.size == 1 -> {
                folders.remove(folderId)
                if (folderPageIdx >= 0 && folderSlot != null) {
                    pages[folderPageIdx] = pages[folderPageIdx].copy(
                        appSlots = pages[folderPageIdx].appSlots + (folderSlot to remaining.first()),
                    )
                }
                nextOpenFolderId = null
            }
            else -> {
                folders[folderId] = folder.copy(itemKeys = remaining)
            }
        }

        if (moveToHome) {
            val preferredIdx = if (folderPageIdx >= 0) folderPageIdx else _state.value.activePageIndex.coerceIn(0, pages.lastIndex)
            val freePageIdx = findPageWithFreeSlot(pages, preferredIdx, totalRows, totalCols)
            if (freePageIdx != null) {
                val slot = pages[freePageIdx].findFirstFreeAppSlot(totalRows, totalCols) ?: 0
                pages[freePageIdx] = pages[freePageIdx].copy(
                    appSlots = pages[freePageIdx].appSlots + (slot to itemKey),
                )
                showToast("Moved ${resolveItemLabel(itemKey)} to page ${freePageIdx + 1}")
            } else if (pages.size < CrescentItemKeys.MAX_PAGES) {
                pages.add(
                    HomePageData(
                        id = "page_${UUID.randomUUID().toString().take(8)}",
                        appSlots = mapOf(0 to itemKey),
                    )
                )
                showToast("Moved ${resolveItemLabel(itemKey)} to new page ${pages.size}")
            } else {
                showToast("No free space on home screen")
            }
        } else {
            showToast("Removed ${resolveItemLabel(itemKey)} from folder")
        }

        _state.update { it.copy(openFolderId = nextOpenFolderId) }
        persistPagesAndFolders(pages, folders)
    }

    /**
     * Places an app or cloned drawer folder dragged directly from the App Drawer onto a Home page slot.
     * Supports creating/merging folders if dropped and held over another app or folder.
     */
    fun placeAppFromDrawerOnHome(
        itemKey: String,
        pageIndex: Int,
        targetCol: Int,
        targetRow: Int,
        mergeIntoFolder: Boolean,
    ) {
        val pages = _state.value.settings.pages.toMutableList()
        val folders = _state.value.settings.folders.toMutableMap()
        val drawerFolders = _state.value.settings.drawerFolders
        val totalRows = _state.value.settings.gridRows
        val totalCols = _state.value.settings.gridColumns
        if (pageIndex !in pages.indices) return
        val page = pages[pageIndex]
        val clampedCol = targetCol.coerceIn(0, totalCols - 1)
        val clampedRow = targetRow.coerceIn(0, totalRows - 1)
        val targetSlot = CrescentItemKeys.colRowToSlot(clampedCol, clampedRow, totalCols)

        val drawerFolderId = CrescentItemKeys.folderIdFromKey(itemKey)
        val isMovingDrawerFolder = drawerFolderId != null
        val sourceDrawerFolder = drawerFolderId?.let { drawerFolders[it] }
        if (isMovingDrawerFolder && sourceDrawerFolder == null) return

        val keyToPlace = if (isMovingDrawerFolder && sourceDrawerFolder != null) {
            val clonedId = "f_${UUID.randomUUID().toString().take(8)}"
            folders[clonedId] = sourceDrawerFolder.copy(id = clonedId)
            CrescentItemKeys.forFolder(clonedId)
        } else {
            itemKey
        }
        val label = if (isMovingDrawerFolder && sourceDrawerFolder != null) {
            sourceDrawerFolder.name
        } else {
            resolveItemLabel(itemKey)
        }

        // If hovering over a widget, fall back to first free slot on the page.
        if (page.isCellOccupiedByWidget(clampedCol, clampedRow)) {
            val freeSlot = page.findFirstFreeAppSlot(totalRows, totalCols)
            if (freeSlot != null) {
                pages[pageIndex] = page.copy(appSlots = page.appSlots + (freeSlot to keyToPlace))
                persistPagesAndFolders(pages, folders, nextActivePage = pageIndex)
                showToast("Added $label to page ${pageIndex + 1}")
            } else {
                showToast("Move the widget out of that spot first")
            }
            return
        }

        val occupant = page.appSlots[targetSlot]
        if (occupant != null) {
            val occupantFolderId = CrescentItemKeys.folderIdFromKey(occupant)
            when {
                occupantFolderId != null && !isMovingDrawerFolder -> {
                    val folder = folders[occupantFolderId] ?: return
                    if (itemKey in folder.itemKeys) {
                        showToast("$label is already in ${folder.name}")
                        return
                    }
                    if (folder.itemKeys.size >= CrescentItemKeys.MAX_FOLDER_ITEMS) {
                        showToast("Folder is full (max ${CrescentItemKeys.MAX_FOLDER_ITEMS} apps)")
                        return
                    }
                    folders[occupantFolderId] = folder.copy(itemKeys = folder.itemKeys + itemKey)
                    persistPagesAndFolders(pages, folders, nextActivePage = pageIndex)
                    showToast("Added $label to ${folder.name}")
                    return
                }
                occupantFolderId != null && isMovingDrawerFolder && sourceDrawerFolder != null -> {
                    val folder = folders[occupantFolderId] ?: return
                    // Remove unused cloned id if merging into existing home folder
                    CrescentItemKeys.folderIdFromKey(keyToPlace)?.let { folders.remove(it) }
                    val merged = (folder.itemKeys + sourceDrawerFolder.itemKeys)
                        .distinct()
                        .take(CrescentItemKeys.MAX_FOLDER_ITEMS)
                    folders[occupantFolderId] = folder.copy(itemKeys = merged)
                    persistPagesAndFolders(pages, folders, nextActivePage = pageIndex)
                    showToast("Merged $label into ${folder.name}")
                    return
                }
                mergeIntoFolder && !isMovingDrawerFolder && occupant != itemKey -> {
                    val newFolderId = "f_${UUID.randomUUID().toString().take(8)}"
                    folders[newFolderId] = HomeFolderData(
                        id = newFolderId,
                        name = "Folder",
                        itemKeys = listOf(occupant, itemKey),
                    )
                    pages[pageIndex] = page.copy(
                        appSlots = page.appSlots + (targetSlot to CrescentItemKeys.forFolder(newFolderId)),
                    )
                    persistPagesAndFolders(pages, folders, nextActivePage = pageIndex)
                    showToast("Created folder")
                    return
                }
                else -> {
                    val freeSlot = page.findFirstFreeAppSlot(totalRows, totalCols)
                    if (freeSlot != null) {
                        pages[pageIndex] = page.copy(appSlots = page.appSlots + (freeSlot to keyToPlace))
                        persistPagesAndFolders(pages, folders, nextActivePage = pageIndex)
                        showToast("Added $label to page ${pageIndex + 1}")
                    } else if (pages.size < CrescentItemKeys.MAX_PAGES) {
                        pages.add(
                            HomePageData(
                                id = "page_${UUID.randomUUID().toString().take(8)}",
                                appSlots = mapOf(0 to keyToPlace),
                            )
                        )
                        persistPagesAndFolders(pages, folders, nextActivePage = pages.lastIndex)
                        showToast("Added $label to new page ${pages.size}")
                    } else {
                        showToast("Page ${pageIndex + 1} is full")
                    }
                    return
                }
            }
        }

        pages[pageIndex] = page.copy(appSlots = page.appSlots + (targetSlot to keyToPlace))
        persistPagesAndFolders(pages, folders, nextActivePage = pageIndex)
        showToast("Added $label to page ${pageIndex + 1}")
    }

    /** Creates an empty new home page (if under MAX_PAGES) and returns its index, or null. */
    fun createNewPageForDrag(): Int? {
        val pages = _state.value.settings.pages
        if (pages.size >= CrescentItemKeys.MAX_PAGES) {
            showToast("Maximum of ${CrescentItemKeys.MAX_PAGES} home pages")
            return null
        }
        val newPage = HomePageData(id = "page_${UUID.randomUUID().toString().take(8)}")
        val updated = pages + newPage
        persistPages(updated, nextActivePage = updated.lastIndex)
        showToast("Created page ${updated.size}")
        return updated.lastIndex
    }

    /** Adds an app directly to the Bottom Bar from drag-and-drop without going through menus. */
    fun addAppToDockDirect(itemKey: String) {
        if (CrescentItemKeys.isFolderKey(itemKey)) {
            showToast("Folders stay on the home grid")
            return
        }
        val current = _state.value.settings.dockKeys
        val label = resolveItemLabel(itemKey)
        if (itemKey in current) {
            showToast("$label is already in the bottom bar")
            return
        }
        if (current.size >= CrescentItemKeys.MAX_DOCK_ITEMS) {
            showToast("Bottom bar is full (max ${CrescentItemKeys.MAX_DOCK_ITEMS} items)")
            return
        }
        val updated = current + itemKey
        _state.update { it.copy(settings = it.settings.copy(dockKeys = updated), selectedActionItemKey = null) }
        viewModelScope.launch { prefsRepo.setDockKeys(updated) }
        showToast("Added $label to bottom bar")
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

    private fun persistPagesAndFolders(
        updatedPages: List<HomePageData>,
        updatedFolders: Map<String, HomeFolderData>,
        nextActivePage: Int? = null,
    ) {
        _state.update {
            it.copy(
                settings = it.settings.copy(pages = updatedPages, folders = updatedFolders),
                activePageIndex = nextActivePage?.coerceIn(0, updatedPages.lastIndex) ?: it.activePageIndex.coerceIn(0, updatedPages.lastIndex),
                selectedActionItemKey = null,
            )
        }
        viewModelScope.launch { prefsRepo.setPagesAndFolders(updatedPages, updatedFolders) }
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
            val folderId = CrescentItemKeys.folderIdFromKey(itemKey)
            if (folderId != null) {
                _state.value.settings.folders[folderId]?.name
                    ?: _state.value.settings.drawerFolders[folderId]?.name
                    ?: "Folder"
            } else {
                val pkg = CrescentItemKeys.packageFromKey(itemKey)
                _state.value.installedApps.firstOrNull { it.packageName == pkg }?.label ?: "App"
            }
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
