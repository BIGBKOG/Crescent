package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.model.CrescentUiState
import com.example.model.CrescentWidgetType
import com.example.model.SystemWidgetProviderInfo
import com.example.ui.components.CrescentMotion
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.crescentPressScale
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber

@Composable
fun CrescentWidgetPickerSheet(
    state: CrescentUiState,
    onSearchChange: (String) -> Unit,
    onAddCrescentWidget: (CrescentWidgetType) -> Unit,
    onAddSystemWidget: (SystemWidgetProviderInfo) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    val s = state.settings
    val pageNumber = state.activePageIndex + 1
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = System, 1 = Crescent

    val filteredSystemWidgets = remember(state.systemWidgets, state.systemWidgetSearchQuery) {
        val q = state.systemWidgetSearchQuery.trim().lowercase()
        if (q.isEmpty()) state.systemWidgets
        else state.systemWidgets.filter {
            it.label.lowercase().contains(q) ||
                it.appLabel.lowercase().contains(q) ||
                it.packageName.lowercase().contains(q)
        }
    }

    val groupedSystemWidgets = remember(filteredSystemWidgets) {
        filteredSystemWidgets.groupBy { it.appLabel }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x90030816))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 30.dp,
            baseAlpha = 0.60f,
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .clickable(enabled = false) {}
                .testTag("crescent_widget_picker_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Add Widget",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = "Adding to Page $pageNumber · 5×${s.gridRows} grid",
                            style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("widget_picker_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close widget picker", tint = OnSkyPrimary)
                    }
                }

                // Segmented Tabs: System Widgets | Crescent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PickerTabPill(
                        label = "System (${state.systemWidgets.size})",
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("widget_tab_system"),
                    )
                    PickerTabPill(
                        label = "Crescent (${CrescentWidgetType.entries.size})",
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("widget_tab_crescent"),
                    )
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn(CrescentMotion.fadeSpec(200)) +
                            slideInHorizontally(CrescentMotion.fluidSpring()) { it / 5 * dir })
                            .togetherWith(
                                fadeOut(CrescentMotion.fadeSpec(150)) +
                                    slideOutHorizontally(CrescentMotion.fadeSpec(170)) { -it / 6 * dir }
                            )
                    },
                    modifier = Modifier.weight(1f),
                    label = "widget_picker_tab_content",
                ) { tabIdx ->
                    if (tabIdx == 0) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Search bar for device system widgets
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = OnSkySecondary, modifier = Modifier.size(18.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (state.systemWidgetSearchQuery.isEmpty()) {
                                        Text(
                                            text = "Search Android system widgets…",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyMuted),
                                        )
                                    }
                                    BasicTextField(
                                        value = state.systemWidgetSearchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = OnSkyPrimary),
                                        cursorBrush = SolidColor(RainBlue),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("system_widget_search_input"),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = state.systemWidgetSearchQuery.isNotEmpty(),
                                    enter = fadeIn(CrescentMotion.fadeSpec(140)) + scaleIn(initialScale = 0.5f),
                                    exit = fadeOut(CrescentMotion.fadeSpec(120)) + scaleOut(targetScale = 0.5f),
                                ) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = OnSkySecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }

                            if (groupedSystemWidgets.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(24.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Widgets,
                                            contentDescription = null,
                                            tint = OnSkyMuted,
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Text(
                                            text = if (state.systemWidgetSearchQuery.isNotBlank()) "No matching system widgets" else "No system widgets found on this device",
                                            style = MaterialTheme.typography.titleSmall.copy(color = OnSkySecondary),
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = "Installed apps that publish widgets appear here automatically.",
                                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkyMuted),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    groupedSystemWidgets.forEach { (appLabel, providers) ->
                                        item(key = "hdr_$appLabel") {
                                            Text(
                                                text = appLabel,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = RainBlue,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                modifier = Modifier
                                                    .animateItem(
                                                        fadeInSpec = CrescentMotion.fadeSpec(180),
                                                        fadeOutSpec = CrescentMotion.fadeSpec(140),
                                                        placementSpec = CrescentMotion.offsetSpring(),
                                                    )
                                                    .padding(top = 6.dp, start = 4.dp),
                                            )
                                        }
                                        items(
                                            items = providers,
                                            key = { "${it.provider.flattenToString()}_${it.profile?.hashCode() ?: 0}" },
                                        ) { info ->
                                            SystemWidgetProviderCard(
                                                info = info,
                                                onClick = { onAddSystemWidget(info) },
                                                modifier = Modifier.animateItem(
                                                    fadeInSpec = CrescentMotion.fadeSpec(200),
                                                    fadeOutSpec = CrescentMotion.fadeSpec(150),
                                                    placementSpec = CrescentMotion.offsetSpring(),
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(CrescentWidgetType.entries) { type ->
                                val interactionSource = remember(type) { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .crescentPressScale(interactionSource, pressedScale = 0.96f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                        ) { onAddCrescentWidget(type) }
                                        .padding(horizontal = 14.dp, vertical = 14.dp)
                                        .testTag("pick_widget_${type.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (type == CrescentWidgetType.SKYLIGHT_WEATHER) {
                                                        Brush.linearGradient(
                                                            listOf(
                                                                Color(0xFF1456B8),
                                                                Color(0xFF4CA2F2),
                                                            ),
                                                        )
                                                    } else {
                                                        Brush.linearGradient(
                                                            listOf(
                                                                RainBlue.copy(alpha = 0.18f),
                                                                RainBlue.copy(alpha = 0.18f),
                                                            ),
                                                        )
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = widgetIcon(type),
                                                contentDescription = null,
                                                tint = SolarAmber,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = type.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = OnSkyPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            )
                                            Text(
                                                text = type.description,
                                                style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add ${type.title}",
                                        tint = RainBlue,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) RainBlue else Color.Transparent,
        animationSpec = CrescentMotion.fadeSpec(200),
        label = "tab_pill_bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color(0xFF041124) else OnSkySecondary,
        animationSpec = CrescentMotion.fadeSpec(200),
        label = "tab_pill_text",
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = textColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SystemWidgetProviderCard(
    info: SystemWidgetProviderInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewBitmap = remember(info.preview) {
        runCatching { info.preview?.toBitmap(width = 240, height = 140)?.asImageBitmap() }.getOrNull()
    }
    val iconBitmap = remember(info.icon) {
        runCatching { info.icon?.toBitmap(width = 96, height = 96)?.asImageBitmap() }.getOrNull()
    }
    val interactionSource = remember(info.provider) { MutableInteractionSource() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .crescentPressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("pick_system_widget_${info.provider.flattenToShortString()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 76.dp, height = 56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                previewBitmap != null -> Image(
                    bitmap = previewBitmap,
                    contentDescription = info.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                )
                iconBitmap != null -> Image(
                    bitmap = iconBitmap,
                    contentDescription = info.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(34.dp),
                )
                else -> Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = null,
                    tint = SolarAmber,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = info.label,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = OnSkyPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${info.spanCols}×${info.spanRows}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = SolarAmber,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    ),
                )
                if (info.needsConfiguration) {
                    Text(
                        text = "· Setup required",
                        style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                        maxLines = 1,
                    )
                }
            }
        }

        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Add ${info.label}",
            tint = RainBlue,
        )
    }
}

private fun widgetIcon(type: CrescentWidgetType): ImageVector = when (type) {
    CrescentWidgetType.DIGITAL_CLOCK -> Icons.Rounded.AccessTime
    CrescentWidgetType.ANALOG_CLOCK -> Icons.Rounded.Schedule
    CrescentWidgetType.BATTERY -> Icons.Rounded.BatteryStd
    CrescentWidgetType.SEARCH_BAR -> Icons.Rounded.Search
    CrescentWidgetType.QUICK_NOTE -> Icons.Rounded.EditNote
    CrescentWidgetType.QUICK_ACTIONS -> Icons.Rounded.Tune
    CrescentWidgetType.SKYLIGHT_WEATHER -> Icons.Rounded.WbSunny
}
