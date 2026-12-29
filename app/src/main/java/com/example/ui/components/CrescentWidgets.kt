package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.example.launcher.CrescentWidgetHostManager
import com.example.model.CrescentUiState
import com.example.model.CrescentWidgetType
import com.example.model.HomeWidgetData
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.ThermalGreen
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CrescentHomeWidgetCard(
    widget: HomeWidgetData,
    state: CrescentUiState,
    widgetHostManager: CrescentWidgetHostManager,
    pageIndex: Int,
    isEditMode: Boolean,
    onOpenSearch: () -> Unit,
    onToggleTorch: () -> Unit,
    onOpenSystemAction: (String) -> Unit,
    onOpenShade: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSkylight: () -> Unit,
    onNoteChange: (String) -> Unit,
    onMovePage: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = state.settings
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_widget_${if (widget.isSystemWidget) "sys" else widget.type.name}_${widget.id}"),
    ) {
        if (widget.isSystemWidget && widget.systemAppWidgetId != null) {
            val appWidgetId = widget.systemAppWidgetId
            val hostView = remember(appWidgetId) {
                widgetHostManager.getOrCreateHostView(context, appWidgetId)
            }

            if (hostView != null) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (isEditMode) {
                                Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                            } else Modifier
                        ),
                ) {
                    val wDp = maxWidth.value
                    val hDp = maxHeight.value
                    LaunchedEffect(hostView, wDp, hDp) {
                        widgetHostManager.updateWidgetSize(hostView, wDp, hDp)
                    }
                    LaunchedEffect(hostView, isEditMode) {
                        hostView.blockChildTouches = isEditMode
                    }

                    AndroidView(
                        factory = {
                            (hostView.parent as? android.view.ViewGroup)?.removeView(hostView)
                            hostView
                        },
                        update = { view ->
                            view.blockChildTouches = isEditMode
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isEditMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(2f),
                        )
                    }
                }
            } else {
                LiquidGlassSurface(
                    frostedEnabled = s.frostedEnabled,
                    blurDp = s.glassBlurDp,
                    cornerRadius = 20.dp,
                    baseAlpha = 0.42f,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            tint = SolarAmber,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = widget.displayTitle,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Widget unavailable",
                            style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted, fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                }
            }
        } else if (widget.type == CrescentWidgetType.SKYLIGHT_WEATHER) {
            SkylightWeatherWidgetCard(
                isEditMode = isEditMode,
                onOpenSkylight = onOpenSkylight,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LiquidGlassSurface(
                frostedEnabled = s.frostedEnabled,
                blurDp = s.glassBlurDp,
                tiltX = state.tiltX,
                tiltY = state.tiltY,
                gyroEnabled = s.gyroPhysicsEnabled,
                cornerRadius = 20.dp,
                baseAlpha = 0.36f,
                modifier = Modifier.fillMaxSize(),
            ) {
                when (widget.type) {
                    CrescentWidgetType.DIGITAL_CLOCK -> DigitalClockWidgetBody()
                    CrescentWidgetType.ANALOG_CLOCK -> AnalogClockWidgetBody()
                    CrescentWidgetType.BATTERY -> BatteryWidgetBody(
                        percent = state.batteryPercent,
                        isCharging = state.isCharging,
                    )
                    CrescentWidgetType.SEARCH_BAR -> SearchWidgetBody(onClick = onOpenSearch)
                    CrescentWidgetType.QUICK_NOTE -> QuickNoteWidgetBody(
                        text = s.noteWidgetText,
                        onTextChange = onNoteChange,
                    )
                    CrescentWidgetType.QUICK_ACTIONS -> QuickActionsWidgetBody(
                        isTorchOn = state.isTorchOn,
                        onToggleTorch = onToggleTorch,
                        onOpenWifi = { onOpenSystemAction(Settings.ACTION_WIFI_SETTINGS) },
                        onOpenShade = onOpenShade,
                        onOpenSettings = onOpenSettings,
                    )
                    CrescentWidgetType.SKYLIGHT_WEATHER -> Unit
                }
            }
        }

        // Compact floating edit controls centered along top edge so all 4 corners stay clear for resizing
        if (isEditMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(4f)
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pageIndex > 0) {
                    WidgetOverlayBadgeButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Move widget to previous page",
                        tint = OnSkyPrimary,
                        bgColor = Color(0xCC1E2B45),
                        onClick = { onMovePage(-1) },
                        testTag = "widget_prev_page_${widget.id}",
                    )
                }
                WidgetOverlayBadgeButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Move widget to next page",
                    tint = OnSkyPrimary,
                    bgColor = Color(0xCC1E2B45),
                    onClick = { onMovePage(1) },
                    testTag = "widget_next_page_${widget.id}",
                )
                WidgetOverlayBadgeButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Remove widget",
                    tint = Color(0xFFFF9A9A),
                    bgColor = Color(0xCC3A1B24),
                    onClick = onRemove,
                    testTag = "widget_remove_${widget.id}",
                )
            }
        }
    }
}

@Composable
private fun WidgetOverlayBadgeButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    bgColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun DigitalClockWidgetBody() {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val date = Date(nowMs)
    val timeStr = remember(nowMs / 60_000L) {
        SimpleDateFormat("h:mm", Locale.getDefault()).format(date)
    }
    val amPm = remember(nowMs / 60_000L) {
        SimpleDateFormat("a", Locale.getDefault()).format(date)
    }
    val dateStr = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(date)
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = timeStr,
                style = MaterialTheme.typography.headlineLarge.copy(
                    color = OnSkyPrimary,
                    fontWeight = FontWeight.Light,
                    fontSize = 34.sp,
                ),
                maxLines = 1,
            )
            Text(
                text = amPm,
                style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                modifier = Modifier.padding(bottom = 5.dp),
                maxLines = 1,
            )
        }
        Text(
            text = dateStr,
            style = MaterialTheme.typography.titleSmall.copy(color = OnSkySecondary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AnalogClockWidgetBody() {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(10_000L)
        }
    }
    val cal = remember(nowMs) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val dateStr = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val dialSize = (min(maxWidth, maxHeight) - 4.dp).coerceAtLeast(36.dp)
            Canvas(modifier = Modifier.size(dialSize)) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = r,
                    center = center,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 2f),
                )
                for (i in 0 until 12) {
                    val angle = (i * 30.0 - 90.0) * PI / 180.0
                    val start = Offset(
                        center.x + (r * 0.78f * cos(angle)).toFloat(),
                        center.y + (r * 0.78f * sin(angle)).toFloat(),
                    )
                    val end = Offset(
                        center.x + (r * 0.92f * cos(angle)).toFloat(),
                        center.y + (r * 0.92f * sin(angle)).toFloat(),
                    )
                    drawLine(
                        color = if (i % 3 == 0) Color.White else Color.White.copy(alpha = 0.45f),
                        start = start,
                        end = end,
                        strokeWidth = if (i % 3 == 0) 2.8f else 1.5f,
                        cap = StrokeCap.Round,
                    )
                }
                val hourAngle = (((hour + minute / 60.0) * 30.0) - 90.0) * PI / 180.0
                drawLine(
                    color = Color.White,
                    start = center,
                    end = Offset(
                        center.x + (r * 0.48f * cos(hourAngle)).toFloat(),
                        center.y + (r * 0.48f * sin(hourAngle)).toFloat(),
                    ),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round,
                )
                val minAngle = ((minute * 6.0) - 90.0) * PI / 180.0
                drawLine(
                    color = Color(0xFF5BB2FF),
                    start = center,
                    end = Offset(
                        center.x + (r * 0.70f * cos(minAngle)).toFloat(),
                        center.y + (r * 0.70f * sin(minAngle)).toFloat(),
                    ),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
                drawCircle(color = Color(0xFFFFCA45), radius = 3.5f, center = center)
            }
        }
        Text(
            text = dateStr,
            style = MaterialTheme.typography.labelSmall.copy(
                color = OnSkySecondary,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun BatteryWidgetBody(percent: Int, isCharging: Boolean) {
    val barColor = when {
        isCharging -> ThermalGreen
        percent <= 20 -> Color(0xFFFF6B6B)
        else -> RainBlue
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(
                    imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Battery",
                    tint = barColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isCharging) "Charging" else "Battery",
                    style = MaterialTheme.typography.labelMedium.copy(color = OnSkyPrimary, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
            }
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleMedium.copy(color = OnSkyPrimary, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent / 100f).coerceIn(0.03f, 1f))
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.75f), barColor))),
            )
        }
    }
}

@Composable
private fun SearchWidgetBody(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Search, contentDescription = "Search apps", tint = OnSkySecondary, modifier = Modifier.size(20.dp))
        Text(
            text = "Search apps in Crescent",
            style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickNoteWidgetBody(
    text: String,
    onTextChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(16.dp))
            Text(
                text = "Quick Note",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = SolarAmber,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (text.isEmpty()) {
                Text(
                    text = "Tap to jot down a note…",
                    style = MaterialTheme.typography.bodySmall.copy(color = OnSkyMuted),
                )
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = OnSkyPrimary),
                cursorBrush = SolidColor(RainBlue),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("widget_quick_note_input"),
            )
        }
    }
}

@Composable
private fun QuickActionsWidgetBody(
    isTorchOn: Boolean,
    onToggleTorch: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenShade: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniActionChip(
            icon = if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
            label = "Torch",
            active = isTorchOn,
            onClick = onToggleTorch,
        )
        MiniActionChip(icon = Icons.Rounded.Wifi, label = "Wi-Fi", active = false, onClick = onOpenWifi)
        MiniActionChip(icon = Icons.Rounded.Tune, label = "Shade", active = false, onClick = onOpenShade)
        MiniActionChip(icon = Icons.Rounded.Settings, label = "Settings", active = false, onClick = onOpenSettings)
    }
}

@Composable
private fun MiniActionChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) RainBlue else Color.White.copy(alpha = 0.12f))
                .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color(0xFF041124) else OnSkyPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = OnSkySecondary, fontSize = 10.sp),
            maxLines = 1,
        )
    }
}
