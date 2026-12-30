package com.example.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.example.model.HomeFolderData

enum class DragSource {
    NONE,
    DRAWER,
}

@Immutable
data class SendToHomeFlight(
    val id: Long,
    val itemKey: String,
    val folderSnapshot: HomeFolderData? = null,
    val startRootOffset: Offset,
    val targetPageIndex: Int,
    val targetCol: Int,
    val targetRow: Int,
)

/**
 * Shared root-window coordinate drag & transition state allowing:
 * - App Drawer → Home Screen grid / folders / adjacent & new pages / Bottom Bar drags
 * - App Drawer drag-to-top flight animation to a target Home cell
 * - Origin-aware fluid glass spring open/close transitions for Home & Drawer folders
 */
@Stable
class CrescentCrossLayerDragState {
    var source by mutableStateOf(DragSource.NONE)
    var itemKey by mutableStateOf<String?>(null)
    var pointerInRoot by mutableStateOf(Offset.Zero)
    var rootSize by mutableStateOf(IntSize.Zero)

    /** Live root bounds of the currently visible Home grid and Bottom Dock. */
    var homeGridBounds by mutableStateOf(Rect.Zero)
    var dockBounds by mutableStateOf(Rect.Zero)

    /** Live root bounds of Home & Drawer folder tiles, keyed as "home:<id>" or "drawer:<id>". */
    var folderBounds by mutableStateOf<Map<String, Rect>>(emptyMap())

    /** Current grid cell hover when dragging over the Home grid (-1 when outside). */
    var hoverCol by mutableIntStateOf(-1)
    var hoverRow by mutableIntStateOf(-1)
    var isHoveringDock by mutableStateOf(false)
    var isHoveringSendToHomeTop by mutableStateOf(false)
    var isFolderMergeArmed by mutableStateOf(false)

    /** Edge dwell indicator (-1 = left edge, +1 = right edge, 0 = none). */
    var edgeDirection by mutableIntStateOf(0)
    var edgeWillCreatePage by mutableStateOf(false)

    /** Active curved flight animation launching a drawer item straight onto a Home cell. */
    var activeFlight by mutableStateOf<SendToHomeFlight?>(null)

    /** Brief landing highlight pulse on the target Home cell ("pageIdx:col:row"). */
    var landedPulseCell by mutableStateOf<String?>(null)

    val isActive: Boolean
        get() = source != DragSource.NONE && itemKey != null

    fun recordFolderBounds(isDrawer: Boolean, folderId: String, bounds: Rect) {
        val key = if (isDrawer) "drawer:$folderId" else "home:$folderId"
        if (folderBounds[key] != bounds) {
            folderBounds = folderBounds + (key to bounds)
        }
    }

    fun getFolderBounds(isDrawer: Boolean, folderId: String): Rect? {
        val key = if (isDrawer) "drawer:$folderId" else "home:$folderId"
        return folderBounds[key]
    }

    fun startFromDrawer(key: String, startRootOffset: Offset) {
        source = DragSource.DRAWER
        itemKey = key
        pointerInRoot = startRootOffset
        hoverCol = -1
        hoverRow = -1
        isHoveringDock = false
        isHoveringSendToHomeTop = false
        isFolderMergeArmed = false
        edgeDirection = 0
        edgeWillCreatePage = false
    }

    fun updatePointer(
        rootOffset: Offset,
        gridCols: Int,
        gridRows: Int,
        edgeZonePx: Float,
        currentPage: Int,
        pageCount: Int,
        maxPages: Int,
    ) {
        pointerInRoot = rootOffset

        // Dock hit test (with generous vertical tolerance for thumb ergonomics)
        val dockHit = dockBounds != Rect.Zero &&
            rootOffset.x in (dockBounds.left - 16f)..(dockBounds.right + 16f) &&
            rootOffset.y in (dockBounds.top - 24f)..(dockBounds.bottom + 24f)
        isHoveringDock = dockHit

        if (!dockHit && homeGridBounds != Rect.Zero && homeGridBounds.contains(rootOffset)) {
            val relX = (rootOffset.x - homeGridBounds.left).coerceAtLeast(0f)
            val relY = (rootOffset.y - homeGridBounds.top).coerceAtLeast(0f)
            val cellW = (homeGridBounds.width / gridCols.coerceAtLeast(1)).coerceAtLeast(1f)
            val cellH = (homeGridBounds.height / gridRows.coerceAtLeast(1)).coerceAtLeast(1f)
            hoverCol = (relX / cellW).toInt().coerceIn(0, gridCols - 1)
            hoverRow = (relY / cellH).toInt().coerceIn(0, gridRows - 1)
        } else {
            hoverCol = -1
            hoverRow = -1
            isFolderMergeArmed = false
        }

        // Screen edge detection for page switching / creating a new page
        val w = rootSize.width.toFloat()
        if (w > 0f && !dockHit) {
            when {
                rootOffset.x < edgeZonePx && currentPage > 0 -> {
                    edgeDirection = -1
                    edgeWillCreatePage = false
                }
                rootOffset.x > w - edgeZonePx && currentPage < pageCount - 1 -> {
                    edgeDirection = 1
                    edgeWillCreatePage = false
                }
                rootOffset.x > w - edgeZonePx && currentPage == pageCount - 1 && pageCount < maxPages -> {
                    edgeDirection = 1
                    edgeWillCreatePage = true
                }
                else -> {
                    edgeDirection = 0
                    edgeWillCreatePage = false
                }
            }
        } else {
            edgeDirection = 0
            edgeWillCreatePage = false
        }
    }

    fun end() {
        source = DragSource.NONE
        itemKey = null
        hoverCol = -1
        hoverRow = -1
        isHoveringDock = false
        isHoveringSendToHomeTop = false
        isFolderMergeArmed = false
        edgeDirection = 0
        edgeWillCreatePage = false
    }
}
