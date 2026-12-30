package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CrescentItemKeys
import com.example.model.CrescentSettings
import com.example.model.CrescentWidgetType
import com.example.model.HomeFolderData
import com.example.model.HomePageData
import com.example.model.HomeWidgetData
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.crescentDataStore by preferencesDataStore(name = "crescent_prefs")

private data class SerializedWidgetDto(
    val id: String = "",
    val type: String = CrescentWidgetType.DIGITAL_CLOCK.name,
    val col: Int = 0,
    val row: Int = 0,
    val spanCols: Int = 0,
    val spanRows: Int = 0,
    val systemAppWidgetId: Int? = null,
    val systemProviderLabel: String? = null,
    val systemProviderPackage: String? = null,
    val systemProviderClass: String? = null,
)

private data class SerializedPageDto(
    val id: String = "page_1",
    val slots: Map<String, String> = emptyMap(),
    val widgets: List<SerializedWidgetDto> = emptyList(),
)

private data class SerializedFolderDto(
    val id: String = "",
    val name: String = "Folder",
    val itemKeys: List<String> = emptyList(),
)

private data class CrescentBackupDto(
    val app: String = "Crescent",
    val backupVersion: Int = 1,
    val exportedAtMs: Long = 0L,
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
    val dockKeys: List<String> = CrescentItemKeys.DEFAULT_DOCK_KEYS,
    val noteWidgetText: String = "",
    val pages: List<SerializedPageDto> = emptyList(),
    val folders: List<SerializedFolderDto> = emptyList(),
    val drawerFolders: List<SerializedFolderDto> = emptyList(),
)

data class CrescentBackupRestoreResult(
    val settings: CrescentSettings,
    val skippedSystemWidgets: Int,
)

class CrescentPreferencesRepository(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val pagesListType = Types.newParameterizedType(List::class.java, SerializedPageDto::class.java)
    private val pagesAdapter = moshi.adapter<List<SerializedPageDto>>(pagesListType)
    private val foldersListType = Types.newParameterizedType(List::class.java, SerializedFolderDto::class.java)
    private val foldersAdapter = moshi.adapter<List<SerializedFolderDto>>(foldersListType)
    private val backupAdapter = moshi.adapter(CrescentBackupDto::class.java).indent("  ")

    private object Keys {
        val FROSTED_ENABLED = booleanPreferencesKey("frosted_enabled")
        val GLASS_BLUR_DP = floatPreferencesKey("glass_blur_dp")
        val GLASS_CORNER_DP = floatPreferencesKey("glass_corner_dp")
        val WALLPAPER_DIM = floatPreferencesKey("wallpaper_dim")
        val GYRO_PHYSICS_ENABLED = booleanPreferencesKey("gyro_physics_enabled")
        val SHOW_STOCK_OS = booleanPreferencesKey("show_stock_os_shortcut")
        val SHOW_TOP_CLOCK = booleanPreferencesKey("show_top_clock")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val ICON_SCALE = floatPreferencesKey("icon_scale")
        val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
        val DOCK_ICON_DP = floatPreferencesKey("dock_icon_dp")
        val SHOW_DOCK_LABELS = booleanPreferencesKey("show_dock_labels")
        val DRAWER_ICON_DP = floatPreferencesKey("drawer_icon_dp")
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val HOME_SCREEN_KEYS = stringPreferencesKey("home_screen_keys")
        val HOME_PAGES_JSON = stringPreferencesKey("home_pages_json")
        val HOME_FOLDERS_JSON = stringPreferencesKey("home_folders_json")
        val DRAWER_FOLDERS_JSON = stringPreferencesKey("drawer_folders_json")
        val DOCK_KEYS = stringPreferencesKey("dock_keys")
        val NOTE_WIDGET_TEXT = stringPreferencesKey("note_widget_text")
    }

    val settingsFlow: Flow<CrescentSettings> = context.crescentDataStore.data.map { prefs ->
        val rawPagesJson = prefs[Keys.HOME_PAGES_JSON]
        val pages: List<HomePageData> = if (!rawPagesJson.isNullOrBlank()) {
            decodePages(rawPagesJson)
        } else {
            val legacyKeys = prefs[Keys.HOME_SCREEN_KEYS]
                .orEmpty()
                .split("\n")
                .filter { it.isNotBlank() }
                .distinct()
                .take(CrescentItemKeys.MAX_CELLS_PER_PAGE)
            val slots = legacyKeys.mapIndexed { idx, key -> idx to key }.toMap()
            listOf(HomePageData(id = "page_1", appSlots = slots))
        }

        val dockKeys = if (prefs.contains(Keys.DOCK_KEYS)) {
            prefs[Keys.DOCK_KEYS]
                .orEmpty()
                .split("\n")
                .filter { it.isNotBlank() }
                .distinct()
                .take(CrescentItemKeys.MAX_DOCK_ITEMS)
        } else {
            CrescentItemKeys.DEFAULT_DOCK_KEYS
        }

        val showTopClock = prefs[Keys.SHOW_TOP_CLOCK] ?: true
        val defaultRows = if (showTopClock) CrescentItemKeys.GRID_ROWS_WITH_CLOCK else CrescentItemKeys.GRID_ROWS_NO_CLOCK

        val folders = prefs[Keys.HOME_FOLDERS_JSON]
            ?.takeIf { it.isNotBlank() }
            ?.let(::decodeFolders)
            .orEmpty()

        val drawerFolders = prefs[Keys.DRAWER_FOLDERS_JSON]
            ?.takeIf { it.isNotBlank() }
            ?.let(::decodeFolders)
            .orEmpty()

        CrescentSettings(
            frostedEnabled = prefs[Keys.FROSTED_ENABLED] ?: true,
            glassBlurDp = (prefs[Keys.GLASS_BLUR_DP] ?: 22f).coerceIn(0f, 40f),
            glassCornerDp = (prefs[Keys.GLASS_CORNER_DP] ?: 26f).coerceIn(12f, 36f),
            wallpaperDim = (prefs[Keys.WALLPAPER_DIM] ?: 0f).coerceIn(0f, 0.6f),
            gyroPhysicsEnabled = prefs[Keys.GYRO_PHYSICS_ENABLED] ?: false,
            showStockOsShortcut = prefs[Keys.SHOW_STOCK_OS] ?: true,
            showTopClock = showTopClock,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: CrescentItemKeys.GRID_COLUMNS)
                .coerceIn(CrescentItemKeys.MIN_GRID_COLS, CrescentItemKeys.MAX_GRID_COLS),
            gridRows = (prefs[Keys.GRID_ROWS] ?: defaultRows)
                .coerceIn(CrescentItemKeys.MIN_GRID_ROWS, CrescentItemKeys.MAX_GRID_ROWS),
            iconScale = (prefs[Keys.ICON_SCALE] ?: 1.0f).coerceIn(0.75f, 1.25f),
            showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: true,
            dockIconDp = (prefs[Keys.DOCK_ICON_DP] ?: 42f).coerceIn(32f, 52f),
            showDockLabels = prefs[Keys.SHOW_DOCK_LABELS] ?: true,
            drawerIconDp = (prefs[Keys.DRAWER_ICON_DP] ?: 56f).coerceIn(44f, 68f),
            hasCompletedTour = prefs[Keys.HAS_COMPLETED_TOUR] ?: false,
            pages = pages.ifEmpty { listOf(HomePageData(id = "page_1")) },
            folders = folders,
            drawerFolders = drawerFolders,
            dockKeys = dockKeys,
            noteWidgetText = prefs[Keys.NOTE_WIDGET_TEXT].orEmpty(),
        )
    }

    private fun decodeFolders(json: String): Map<String, HomeFolderData> {
        val dtos = runCatching { foldersAdapter.fromJson(json) }.getOrNull().orEmpty()
        return dtos.mapNotNull { dto ->
            if (dto.id.isBlank()) return@mapNotNull null
            val cleanKeys = dto.itemKeys
                .filter { it.isNotBlank() && !CrescentItemKeys.isFolderKey(it) }
                .distinct()
                .take(CrescentItemKeys.MAX_FOLDER_ITEMS)
            if (cleanKeys.isEmpty()) return@mapNotNull null
            dto.id to HomeFolderData(
                id = dto.id,
                name = dto.name.trim().ifEmpty { "Folder" }.take(24),
                itemKeys = cleanKeys,
            )
        }.toMap()
    }

    private fun decodePages(json: String): List<HomePageData> {
        val dtos = runCatching { pagesAdapter.fromJson(json) }.getOrNull().orEmpty()
        return dtos.mapNotNull { dto ->
            if (dto.id.isBlank()) return@mapNotNull null
            val slots = dto.slots.mapNotNull { (k, v) ->
                val idx = k.toIntOrNull() ?: return@mapNotNull null
                if (idx !in 0 until CrescentItemKeys.MAX_CELLS_PER_PAGE || v.isBlank()) null else idx to v
            }.toMap()

            val widgets = dto.widgets.mapIndexedNotNull { idx, w ->
                val isSystem = w.systemAppWidgetId != null
                val type = runCatching { CrescentWidgetType.valueOf(w.type) }.getOrNull()
                    ?: if (isSystem) CrescentWidgetType.DIGITAL_CLOCK else return@mapIndexedNotNull null
                val defaultCols = if (isSystem) 2 else type.defaultSpanCols
                val defaultRows = if (isSystem) 2 else type.defaultSpanRows
                val spanCols = w.spanCols.takeIf { it in 1..CrescentItemKeys.MAX_GRID_COLS } ?: defaultCols
                val spanRows = w.spanRows.takeIf { it in 1..CrescentItemKeys.MAX_GRID_ROWS } ?: defaultRows
                val col = w.col.coerceIn(0, (CrescentItemKeys.MAX_GRID_COLS - spanCols).coerceAtLeast(0))
                val row = if (w.spanCols == 0 && w.row == 0) {
                    (idx * spanRows).coerceIn(0, (CrescentItemKeys.MAX_GRID_ROWS - spanRows).coerceAtLeast(0))
                } else {
                    w.row.coerceIn(0, (CrescentItemKeys.MAX_GRID_ROWS - spanRows).coerceAtLeast(0))
                }
                HomeWidgetData(
                    id = w.id.ifBlank { "w_${System.nanoTime()}" },
                    type = type,
                    col = col,
                    row = row,
                    spanCols = spanCols,
                    spanRows = spanRows,
                    systemAppWidgetId = w.systemAppWidgetId,
                    systemProviderLabel = w.systemProviderLabel,
                    systemProviderPackage = w.systemProviderPackage,
                    systemProviderClass = w.systemProviderClass,
                )
            }
            HomePageData(id = dto.id, appSlots = slots, widgets = widgets)
        }.ifEmpty { listOf(HomePageData(id = "page_1")) }
    }

    suspend fun setFrostedEnabled(enabled: Boolean) {
        context.crescentDataStore.edit { it[Keys.FROSTED_ENABLED] = enabled }
    }

    suspend fun setGlassBlurDp(blurDp: Float) {
        context.crescentDataStore.edit { it[Keys.GLASS_BLUR_DP] = blurDp.coerceIn(0f, 40f) }
    }

    suspend fun setGlassCornerDp(cornerDp: Float) {
        context.crescentDataStore.edit { it[Keys.GLASS_CORNER_DP] = cornerDp.coerceIn(12f, 36f) }
    }

    suspend fun setWallpaperDim(dim: Float) {
        context.crescentDataStore.edit { it[Keys.WALLPAPER_DIM] = dim.coerceIn(0f, 0.6f) }
    }

    suspend fun setGyroPhysicsEnabled(enabled: Boolean) {
        context.crescentDataStore.edit { it[Keys.GYRO_PHYSICS_ENABLED] = enabled }
    }

    suspend fun setShowStockOsShortcut(show: Boolean) {
        context.crescentDataStore.edit { it[Keys.SHOW_STOCK_OS] = show }
    }

    suspend fun setShowTopClock(show: Boolean) {
        context.crescentDataStore.edit { it[Keys.SHOW_TOP_CLOCK] = show }
    }

    suspend fun setGridColumns(cols: Int) {
        context.crescentDataStore.edit {
            it[Keys.GRID_COLUMNS] = cols.coerceIn(CrescentItemKeys.MIN_GRID_COLS, CrescentItemKeys.MAX_GRID_COLS)
        }
    }

    suspend fun setGridRows(rows: Int) {
        context.crescentDataStore.edit {
            it[Keys.GRID_ROWS] = rows.coerceIn(CrescentItemKeys.MIN_GRID_ROWS, CrescentItemKeys.MAX_GRID_ROWS)
        }
    }

    suspend fun setIconScale(scale: Float) {
        context.crescentDataStore.edit { it[Keys.ICON_SCALE] = scale.coerceIn(0.75f, 1.25f) }
    }

    suspend fun setShowHomeLabels(show: Boolean) {
        context.crescentDataStore.edit { it[Keys.SHOW_HOME_LABELS] = show }
    }

    suspend fun setDockIconDp(dp: Float) {
        context.crescentDataStore.edit { it[Keys.DOCK_ICON_DP] = dp.coerceIn(32f, 52f) }
    }

    suspend fun setShowDockLabels(show: Boolean) {
        context.crescentDataStore.edit { it[Keys.SHOW_DOCK_LABELS] = show }
    }

    suspend fun setDrawerIconDp(dp: Float) {
        context.crescentDataStore.edit { it[Keys.DRAWER_ICON_DP] = dp.coerceIn(44f, 68f) }
    }

    suspend fun resetAppearanceAndGridDefaults() {
        context.crescentDataStore.edit {
            it[Keys.FROSTED_ENABLED] = true
            it[Keys.GLASS_BLUR_DP] = 22f
            it[Keys.GLASS_CORNER_DP] = 26f
            it[Keys.WALLPAPER_DIM] = 0f
            it[Keys.SHOW_TOP_CLOCK] = true
            it[Keys.GRID_COLUMNS] = CrescentItemKeys.GRID_COLUMNS
            it[Keys.GRID_ROWS] = CrescentItemKeys.GRID_ROWS_WITH_CLOCK
            it[Keys.ICON_SCALE] = 1.0f
            it[Keys.SHOW_HOME_LABELS] = true
            it[Keys.DOCK_ICON_DP] = 42f
            it[Keys.SHOW_DOCK_LABELS] = true
            it[Keys.DRAWER_ICON_DP] = 56f
        }
    }

    suspend fun setTourCompleted(completed: Boolean) {
        context.crescentDataStore.edit { it[Keys.HAS_COMPLETED_TOUR] = completed }
    }

    suspend fun setPages(pages: List<HomePageData>) {
        val dtos = pages.map { page ->
            SerializedPageDto(
                id = page.id,
                slots = page.appSlots.mapKeys { it.key.toString() },
                widgets = page.widgets.map {
                    SerializedWidgetDto(
                        id = it.id,
                        type = it.type.name,
                        col = it.col,
                        row = it.row,
                        spanCols = it.spanCols,
                        spanRows = it.spanRows,
                        systemAppWidgetId = it.systemAppWidgetId,
                        systemProviderLabel = it.systemProviderLabel,
                        systemProviderPackage = it.systemProviderPackage,
                        systemProviderClass = it.systemProviderClass,
                    )
                },
            )
        }
        val json = pagesAdapter.toJson(dtos)
        context.crescentDataStore.edit { it[Keys.HOME_PAGES_JSON] = json }
    }

    suspend fun setPagesAndFolders(pages: List<HomePageData>, folders: Map<String, HomeFolderData>) {
        val pageDtos = pages.map { page ->
            SerializedPageDto(
                id = page.id,
                slots = page.appSlots.mapKeys { it.key.toString() },
                widgets = page.widgets.map {
                    SerializedWidgetDto(
                        id = it.id,
                        type = it.type.name,
                        col = it.col,
                        row = it.row,
                        spanCols = it.spanCols,
                        spanRows = it.spanRows,
                        systemAppWidgetId = it.systemAppWidgetId,
                        systemProviderLabel = it.systemProviderLabel,
                        systemProviderPackage = it.systemProviderPackage,
                        systemProviderClass = it.systemProviderClass,
                    )
                },
            )
        }
        val folderDtos = folders.values.map {
            SerializedFolderDto(
                id = it.id,
                name = it.name,
                itemKeys = it.itemKeys,
            )
        }
        val pagesJson = pagesAdapter.toJson(pageDtos)
        val foldersJson = foldersAdapter.toJson(folderDtos)
        context.crescentDataStore.edit {
            it[Keys.HOME_PAGES_JSON] = pagesJson
            it[Keys.HOME_FOLDERS_JSON] = foldersJson
        }
    }

    suspend fun setFolders(folders: Map<String, HomeFolderData>) {
        val folderDtos = folders.values.map {
            SerializedFolderDto(
                id = it.id,
                name = it.name,
                itemKeys = it.itemKeys,
            )
        }
        val json = foldersAdapter.toJson(folderDtos)
        context.crescentDataStore.edit { it[Keys.HOME_FOLDERS_JSON] = json }
    }

    suspend fun setDrawerFolders(folders: Map<String, HomeFolderData>) {
        val folderDtos = folders.values.map {
            SerializedFolderDto(
                id = it.id,
                name = it.name,
                itemKeys = it.itemKeys,
            )
        }
        val json = foldersAdapter.toJson(folderDtos)
        context.crescentDataStore.edit { it[Keys.DRAWER_FOLDERS_JSON] = json }
    }

    suspend fun setDockKeys(keys: List<String>) {
        context.crescentDataStore.edit {
            it[Keys.DOCK_KEYS] = keys.distinct().take(CrescentItemKeys.MAX_DOCK_ITEMS).joinToString("\n")
        }
    }

    suspend fun setNoteWidgetText(text: String) {
        context.crescentDataStore.edit { it[Keys.NOTE_WIDGET_TEXT] = text }
    }

    fun encodeBackupJson(settings: CrescentSettings): String {
        val dto = CrescentBackupDto(
            app = "Crescent",
            backupVersion = 1,
            exportedAtMs = System.currentTimeMillis(),
            frostedEnabled = settings.frostedEnabled,
            glassBlurDp = settings.glassBlurDp,
            glassCornerDp = settings.glassCornerDp,
            wallpaperDim = settings.wallpaperDim,
            gyroPhysicsEnabled = settings.gyroPhysicsEnabled,
            showStockOsShortcut = settings.showStockOsShortcut,
            showTopClock = settings.showTopClock,
            gridColumns = settings.gridColumns,
            gridRows = settings.gridRows,
            iconScale = settings.iconScale,
            showHomeLabels = settings.showHomeLabels,
            dockIconDp = settings.dockIconDp,
            showDockLabels = settings.showDockLabels,
            drawerIconDp = settings.drawerIconDp,
            dockKeys = settings.dockKeys.distinct().take(CrescentItemKeys.MAX_DOCK_ITEMS),
            noteWidgetText = settings.noteWidgetText,
            pages = settings.pages.map { page ->
                SerializedPageDto(
                    id = page.id,
                    slots = page.appSlots.mapKeys { it.key.toString() },
                    widgets = page.widgets.map {
                        SerializedWidgetDto(
                            id = it.id,
                            type = it.type.name,
                            col = it.col,
                            row = it.row,
                            spanCols = it.spanCols,
                            spanRows = it.spanRows,
                            systemAppWidgetId = it.systemAppWidgetId,
                            systemProviderLabel = it.systemProviderLabel,
                            systemProviderPackage = it.systemProviderPackage,
                            systemProviderClass = it.systemProviderClass,
                        )
                    },
                )
            },
            folders = settings.folders.values.map {
                SerializedFolderDto(
                    id = it.id,
                    name = it.name,
                    itemKeys = it.itemKeys,
                )
            },
            drawerFolders = settings.drawerFolders.values.map {
                SerializedFolderDto(
                    id = it.id,
                    name = it.name,
                    itemKeys = it.itemKeys,
                )
            },
        )
        return backupAdapter.toJson(dto)
    }

    suspend fun restoreBackupJson(rawJson: String): Result<CrescentBackupRestoreResult> {
        val dto = runCatching { backupAdapter.fromJson(rawJson) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Invalid JSON backup file"))
        if (dto.app.isNotBlank() && !dto.app.equals("Crescent", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Not a Crescent homescreen backup"))
        }

        val cols = dto.gridColumns.coerceIn(CrescentItemKeys.MIN_GRID_COLS, CrescentItemKeys.MAX_GRID_COLS)
        val rows = dto.gridRows.coerceIn(CrescentItemKeys.MIN_GRID_ROWS, CrescentItemKeys.MAX_GRID_ROWS)
        var skippedSystemWidgets = 0

        val restoredPages = dto.pages.take(CrescentItemKeys.MAX_PAGES).mapIndexedNotNull { pageIdx, p ->
            val safePageId = p.id.ifBlank { "page_${pageIdx + 1}" }
            val slots = p.slots.mapNotNull { (k, v) ->
                val idx = k.toIntOrNull() ?: return@mapNotNull null
                if (idx !in 0 until (cols * rows) || v.isBlank()) null else idx to v
            }.toMap()

            val widgets = p.widgets.mapNotNull { w ->
                if (w.systemAppWidgetId != null || !w.systemProviderPackage.isNullOrBlank()) {
                    skippedSystemWidgets += 1
                    return@mapNotNull null
                }
                val type = runCatching { CrescentWidgetType.valueOf(w.type) }.getOrNull()
                    ?: return@mapNotNull null
                val spanCols = w.spanCols.takeIf { it in 1..cols } ?: type.defaultSpanCols.coerceIn(1, cols)
                val spanRows = w.spanRows.takeIf { it in 1..rows } ?: type.defaultSpanRows.coerceIn(1, rows)
                val col = w.col.coerceIn(0, (cols - spanCols).coerceAtLeast(0))
                val row = w.row.coerceIn(0, (rows - spanRows).coerceAtLeast(0))
                HomeWidgetData(
                    id = w.id.ifBlank { "w_${System.nanoTime()}" },
                    type = type,
                    col = col,
                    row = row,
                    spanCols = spanCols,
                    spanRows = spanRows,
                )
            }
            HomePageData(id = safePageId, appSlots = slots, widgets = widgets)
        }.ifEmpty { listOf(HomePageData(id = "page_1")) }

        val dockKeys = dto.dockKeys
            .filter { it.isNotBlank() }
            .distinct()
            .take(CrescentItemKeys.MAX_DOCK_ITEMS)

        val restoredFolders = dto.folders.mapNotNull { f ->
            if (f.id.isBlank()) return@mapNotNull null
            val cleanKeys = f.itemKeys
                .filter { it.isNotBlank() && !CrescentItemKeys.isFolderKey(it) }
                .distinct()
                .take(CrescentItemKeys.MAX_FOLDER_ITEMS)
            if (cleanKeys.isEmpty()) return@mapNotNull null
            f.id to HomeFolderData(
                id = f.id,
                name = f.name.trim().ifEmpty { "Folder" }.take(24),
                itemKeys = cleanKeys,
            )
        }.toMap()

        val restoredDrawerFolders = dto.drawerFolders.mapNotNull { f ->
            if (f.id.isBlank()) return@mapNotNull null
            val cleanKeys = f.itemKeys
                .filter { it.isNotBlank() && !CrescentItemKeys.isFolderKey(it) }
                .distinct()
                .take(CrescentItemKeys.MAX_FOLDER_ITEMS)
            if (cleanKeys.isEmpty()) return@mapNotNull null
            f.id to HomeFolderData(
                id = f.id,
                name = f.name.trim().ifEmpty { "Folder" }.take(24),
                itemKeys = cleanKeys,
            )
        }.toMap()

        val restoredSettings = CrescentSettings(
            frostedEnabled = dto.frostedEnabled,
            glassBlurDp = dto.glassBlurDp.coerceIn(0f, 40f),
            glassCornerDp = dto.glassCornerDp.coerceIn(12f, 36f),
            wallpaperDim = dto.wallpaperDim.coerceIn(0f, 0.6f),
            gyroPhysicsEnabled = dto.gyroPhysicsEnabled,
            showStockOsShortcut = dto.showStockOsShortcut,
            showTopClock = dto.showTopClock,
            gridColumns = cols,
            gridRows = rows,
            iconScale = dto.iconScale.coerceIn(0.75f, 1.25f),
            showHomeLabels = dto.showHomeLabels,
            dockIconDp = dto.dockIconDp.coerceIn(32f, 52f),
            showDockLabels = dto.showDockLabels,
            drawerIconDp = dto.drawerIconDp.coerceIn(44f, 68f),
            hasCompletedTour = true,
            pages = restoredPages,
            folders = restoredFolders,
            drawerFolders = restoredDrawerFolders,
            dockKeys = dockKeys,
            noteWidgetText = dto.noteWidgetText,
        )

        val pagesJson = pagesAdapter.toJson(
            restoredPages.map { page ->
                SerializedPageDto(
                    id = page.id,
                    slots = page.appSlots.mapKeys { it.key.toString() },
                    widgets = page.widgets.map {
                        SerializedWidgetDto(
                            id = it.id,
                            type = it.type.name,
                            col = it.col,
                            row = it.row,
                            spanCols = it.spanCols,
                            spanRows = it.spanRows,
                        )
                    },
                )
            }
        )
        val foldersJson = foldersAdapter.toJson(
            restoredFolders.values.map {
                SerializedFolderDto(
                    id = it.id,
                    name = it.name,
                    itemKeys = it.itemKeys,
                )
            }
        )
        val drawerFoldersJson = foldersAdapter.toJson(
            restoredDrawerFolders.values.map {
                SerializedFolderDto(
                    id = it.id,
                    name = it.name,
                    itemKeys = it.itemKeys,
                )
            }
        )

        context.crescentDataStore.edit {
            it[Keys.FROSTED_ENABLED] = restoredSettings.frostedEnabled
            it[Keys.GLASS_BLUR_DP] = restoredSettings.glassBlurDp
            it[Keys.GLASS_CORNER_DP] = restoredSettings.glassCornerDp
            it[Keys.WALLPAPER_DIM] = restoredSettings.wallpaperDim
            it[Keys.GYRO_PHYSICS_ENABLED] = restoredSettings.gyroPhysicsEnabled
            it[Keys.SHOW_STOCK_OS] = restoredSettings.showStockOsShortcut
            it[Keys.SHOW_TOP_CLOCK] = restoredSettings.showTopClock
            it[Keys.GRID_COLUMNS] = restoredSettings.gridColumns
            it[Keys.GRID_ROWS] = restoredSettings.gridRows
            it[Keys.ICON_SCALE] = restoredSettings.iconScale
            it[Keys.SHOW_HOME_LABELS] = restoredSettings.showHomeLabels
            it[Keys.DOCK_ICON_DP] = restoredSettings.dockIconDp
            it[Keys.SHOW_DOCK_LABELS] = restoredSettings.showDockLabels
            it[Keys.DRAWER_ICON_DP] = restoredSettings.drawerIconDp
            it[Keys.HAS_COMPLETED_TOUR] = true
            it[Keys.HOME_PAGES_JSON] = pagesJson
            it[Keys.HOME_FOLDERS_JSON] = foldersJson
            it[Keys.DRAWER_FOLDERS_JSON] = drawerFoldersJson
            it[Keys.DOCK_KEYS] = dockKeys.joinToString("\n")
            it[Keys.NOTE_WIDGET_TEXT] = restoredSettings.noteWidgetText
        }

        return Result.success(
            CrescentBackupRestoreResult(
                settings = restoredSettings,
                skippedSystemWidgets = skippedSystemWidgets,
            )
        )
    }
}
