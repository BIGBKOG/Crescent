package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CrescentItemKeys
import com.example.model.CrescentSettings
import com.example.model.CrescentWidgetType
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

class CrescentPreferencesRepository(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val pagesListType = Types.newParameterizedType(List::class.java, SerializedPageDto::class.java)
    private val pagesAdapter = moshi.adapter<List<SerializedPageDto>>(pagesListType)

    private object Keys {
        val FROSTED_ENABLED = booleanPreferencesKey("frosted_enabled")
        val GLASS_BLUR_DP = floatPreferencesKey("glass_blur_dp")
        val GYRO_PHYSICS_ENABLED = booleanPreferencesKey("gyro_physics_enabled")
        val SHOW_STOCK_OS = booleanPreferencesKey("show_stock_os_shortcut")
        val SHOW_TOP_CLOCK = booleanPreferencesKey("show_top_clock")
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
        val HOME_SCREEN_KEYS = stringPreferencesKey("home_screen_keys")
        val HOME_PAGES_JSON = stringPreferencesKey("home_pages_json")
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

        CrescentSettings(
            frostedEnabled = prefs[Keys.FROSTED_ENABLED] ?: true,
            glassBlurDp = (prefs[Keys.GLASS_BLUR_DP] ?: 22f).coerceIn(0f, 40f),
            gyroPhysicsEnabled = prefs[Keys.GYRO_PHYSICS_ENABLED] ?: false,
            showStockOsShortcut = prefs[Keys.SHOW_STOCK_OS] ?: true,
            showTopClock = prefs[Keys.SHOW_TOP_CLOCK] ?: true,
            hasCompletedTour = prefs[Keys.HAS_COMPLETED_TOUR] ?: false,
            pages = pages.ifEmpty { listOf(HomePageData(id = "page_1")) },
            dockKeys = dockKeys,
            noteWidgetText = prefs[Keys.NOTE_WIDGET_TEXT].orEmpty(),
        )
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
                val spanCols = w.spanCols.takeIf { it in 1..CrescentItemKeys.GRID_COLUMNS } ?: defaultCols
                val spanRows = w.spanRows.takeIf { it in 1..CrescentItemKeys.GRID_ROWS_NO_CLOCK } ?: defaultRows
                val col = w.col.coerceIn(0, (CrescentItemKeys.GRID_COLUMNS - spanCols).coerceAtLeast(0))
                val row = if (w.spanCols == 0 && w.row == 0) {
                    (idx * spanRows).coerceIn(0, (CrescentItemKeys.GRID_ROWS_NO_CLOCK - spanRows).coerceAtLeast(0))
                } else {
                    w.row.coerceIn(0, (CrescentItemKeys.GRID_ROWS_NO_CLOCK - spanRows).coerceAtLeast(0))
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

    suspend fun setGyroPhysicsEnabled(enabled: Boolean) {
        context.crescentDataStore.edit { it[Keys.GYRO_PHYSICS_ENABLED] = enabled }
    }

    suspend fun setShowStockOsShortcut(show: Boolean) {
        context.crescentDataStore.edit { it[Keys.SHOW_STOCK_OS] = show }
    }

    suspend fun setShowTopClock(show: Boolean) {
        context.crescentDataStore.edit { it[Keys.SHOW_TOP_CLOCK] = show }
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

    suspend fun setDockKeys(keys: List<String>) {
        context.crescentDataStore.edit {
            it[Keys.DOCK_KEYS] = keys.distinct().take(CrescentItemKeys.MAX_DOCK_ITEMS).joinToString("\n")
        }
    }

    suspend fun setNoteWidgetText(text: String) {
        context.crescentDataStore.edit { it[Keys.NOTE_WIDGET_TEXT] = text }
    }
}
