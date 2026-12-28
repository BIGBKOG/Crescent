package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CrescentUiState
import com.example.ui.components.CrescentMotion
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.crescentPressScale
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import kotlin.math.roundToInt

@Composable
fun CrescentSettingsSheet(
    state: CrescentUiState,
    onSetDefaultLauncher: () -> Unit,
    onToggleFrosted: (Boolean) -> Unit,
    onBlurChange: (Float) -> Unit,
    onToggleGyro: (Boolean) -> Unit,
    onToggleShowStockOs: (Boolean) -> Unit,
    onToggleTopClock: (Boolean) -> Unit,
    onEditDock: () -> Unit,
    onAddWidget: () -> Unit,
    onAddPage: () -> Unit,
    onReplayTour: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    val s = state.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99030814))
            .clickable(onClick = onClose)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 30.dp,
            baseAlpha = 0.56f,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .testTag("crescent_settings_sheet"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = RainBlue, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.crescent_settings),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close settings", tint = OnSkyPrimary)
                    }
                }

                // Default Home Launcher card
                val launcherCardBg by animateColorAsState(
                    targetValue = if (state.isDefaultHomeLauncher) Color(0xFF1A4338).copy(alpha = 0.55f)
                    else RainBlue.copy(alpha = 0.18f),
                    animationSpec = CrescentMotion.fadeSpec(260),
                    label = "launcher_card_bg",
                )
                val launcherCardInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .crescentPressScale(launcherCardInteraction, pressedScale = 0.97f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(launcherCardBg)
                        .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = launcherCardInteraction,
                            indication = LocalIndication.current,
                            onClick = onSetDefaultLauncher,
                        )
                        .padding(16.dp)
                        .testTag("set_default_launcher_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Home, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (state.isDefaultHomeLauncher) "Crescent is Default Home" else stringResource(R.string.crescent_set_default_launcher),
                                style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary, fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = if (state.isDefaultHomeLauncher) "Boot straight into Crescent every time" else "Tap to choose Crescent as your home launcher",
                                style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = OnSkySecondary)
                }

                SettingsToggleRow(
                    title = "Frosted Glass Background",
                    subtitle = "Enable translucent frost on App Drawer, Pulse Pill & Quick Shade",
                    checked = s.frostedEnabled,
                    onCheckedChange = onToggleFrosted,
                    testTag = "toggle_frosted_glass",
                )

                // Liquid Glass Blur Slider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Liquid Glass Blur",
                            style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary, fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = "${s.glassBlurDp.roundToInt()} dp",
                            style = MaterialTheme.typography.labelLarge.copy(color = RainBlue, fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Slider(
                        value = s.glassBlurDp,
                        onValueChange = onBlurChange,
                        valueRange = 0f..40f,
                        enabled = s.frostedEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = OnSkyPrimary,
                            activeTrackColor = RainBlue,
                            inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                        ),
                        modifier = Modifier.testTag("liquid_glass_blur_slider"),
                    )
                }

                // Gyroscope tilt physics toggle with performance warning
                SettingsToggleRow(
                    title = "Gyroscope Tilt & Refraction",
                    subtitle = stringResource(R.string.crescent_gyro_warning),
                    checked = s.gyroPhysicsEnabled,
                    onCheckedChange = onToggleGyro,
                    warningIcon = true,
                    testTag = "toggle_gyro_physics",
                )

                // Show Stock OS quick launch toggle
                SettingsToggleRow(
                    title = "Show \"Stock OS\" Quick Launch",
                    subtitle = "Keep a shortcut icon to return to your phone's default launcher",
                    checked = s.showStockOsShortcut,
                    onCheckedChange = onToggleShowStockOs,
                    testTag = "toggle_show_stock_os",
                )

                // Top Clock Header toggle (5×6 vs 5×8)
                SettingsToggleRow(
                    title = "Top Clock Header",
                    subtitle = "Turn off to expand the home grid from 5×6 to 5×8",
                    checked = s.showTopClock,
                    onCheckedChange = onToggleTopClock,
                    testTag = "toggle_top_clock",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onAddWidget,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_add_widget_button"),
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Widget", color = OnSkyPrimary)
                    }
                    OutlinedButton(
                        onClick = onAddPage,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_add_page_button"),
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Page", color = OnSkyPrimary)
                    }
                }

                OutlinedButton(
                    onClick = onEditDock,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_edit_dock_button"),
                ) {
                    Icon(Icons.Rounded.ViewAgenda, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Customize Bottom Bar", color = OnSkyPrimary)
                }

                OutlinedButton(
                    onClick = onReplayTour,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("replay_tour_button"),
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Replay Welcome Tour", color = OnSkyPrimary)
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    warningIcon: Boolean = false,
    testTag: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .crescentPressScale(interactionSource, pressedScale = 0.98f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary, fontWeight = FontWeight.Medium),
                )
                if (warningIcon) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Rounded.WarningAmber, contentDescription = "Performance note", tint = SolarAmber, modifier = Modifier.size(15.dp))
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = if (warningIcon) SolarAmber.copy(alpha = 0.9f) else OnSkyMuted),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnSkyPrimary,
                checkedTrackColor = RainBlue,
                uncheckedThumbColor = OnSkySecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
            ),
        )
    }
}

@Composable
fun CrescentPowerMenuSheet(
    state: CrescentUiState,
    onOpenStockOs: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }
    val s = state.settings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6020612))
            .clickable(onClick = onClose)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            frostedEnabled = s.frostedEnabled,
            blurDp = s.glassBlurDp,
            tiltX = state.tiltX,
            tiltY = state.tiltY,
            gyroEnabled = s.gyroPhysicsEnabled,
            cornerRadius = 28.dp,
            baseAlpha = 0.62f,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
                .testTag("crescent_power_menu"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = Color(0xFFFF7A7A), modifier = Modifier.size(32.dp))
                Text(
                    text = "Power & OS Controls",
                    style = MaterialTheme.typography.titleLarge.copy(color = OnSkyPrimary, fontWeight = FontWeight.Bold),
                )
                Text(
                    text = stringResource(R.string.crescent_power_menu_note),
                    style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                    textAlign = TextAlign.Center,
                )

                PowerActionTile(
                    icon = Icons.AutoMirrored.Rounded.ExitToApp,
                    label = "Switch to Stock OS",
                    onClick = onOpenStockOs,
                )
                PowerActionTile(
                    icon = Icons.Rounded.Home,
                    label = "Default Home Launcher Settings",
                    onClick = onOpenHomeSettings,
                )
                PowerActionTile(
                    icon = Icons.Rounded.Smartphone,
                    label = "Display & Screen Timeout",
                    onClick = onOpenDisplaySettings,
                )

                TextButton(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Cancel", color = OnSkySecondary)
                }
            }
        }
    }
}

@Composable
private fun PowerActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .crescentPressScale(interactionSource, pressedScale = 0.96f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = OnSkyPrimary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(text = label, style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary))
    }
}

private data class TourStepCopy(
    val title: String,
    val description: String,
    val tip: String,
)

private val CRESCENT_TOUR_STEPS = listOf(
    TourStepCopy(
        title = "Welcome to Crescent",
        description = "A clean, minimal liquid-glass home launcher designed to stay fast and uncluttered.",
        tip = "Step 1 of 4",
    ),
    TourStepCopy(
        title = "Pulse Pill",
        description = "Tap the frosted Pulse Pill at the top anytime to view battery status and quick shortcuts.",
        tip = "Step 2 of 4",
    ),
    TourStepCopy(
        title = "Swipe Down & Up",
        description = "Swipe down for the frosted Quick Shade (brightness, volume, flashlight, Stock OS & power). Swipe up for your frosted App Drawer.",
        tip = "Step 3 of 4",
    ),
    TourStepCopy(
        title = "Make It Yours",
        description = "Open Crescent Settings to adjust liquid-glass blur, toggle gyroscope tilt physics, set Crescent as default home, or hide Stock OS.",
        tip = "Step 4 of 4",
    ),
)

@Composable
fun CrescentTourOverlay(
    stepIndex: Int,
    frostedEnabled: Boolean,
    blurDp: Float,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val safeIdx = stepIndex.coerceIn(0, CRESCENT_TOUR_STEPS.lastIndex)
    val step = CRESCENT_TOUR_STEPS[safeIdx]
    val isLast = safeIdx == CRESCENT_TOUR_STEPS.lastIndex

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88020714))
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        LiquidGlassSurface(
            frostedEnabled = frostedEnabled,
            blurDp = blurDp,
            cornerRadius = 28.dp,
            baseAlpha = 0.60f,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .testTag("crescent_tour_overlay"),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = step.tip,
                        transitionSpec = {
                            fadeIn(CrescentMotion.fadeSpec(200))
                                .togetherWith(fadeOut(CrescentMotion.fadeSpec(150)))
                        },
                        label = "tour_tip_fade",
                    ) { tipText ->
                        Text(
                            text = tipText.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = RainBlue,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.testTag("tour_skip_button"),
                    ) {
                        Text("Skip", color = OnSkyMuted)
                    }
                }

                AnimatedContent(
                    targetState = safeIdx,
                    transitionSpec = {
                        val direction = if (targetState >= initialState) 1 else -1
                        (slideInHorizontally(animationSpec = CrescentMotion.fluidSpring()) { it / 4 * direction } +
                            fadeIn(CrescentMotion.fadeSpec(220)))
                            .togetherWith(
                                slideOutHorizontally(animationSpec = CrescentMotion.fluidSpring()) { -it / 4 * direction } +
                                    fadeOut(CrescentMotion.fadeSpec(160))
                            )
                    },
                    label = "tour_step_content",
                ) { idx ->
                    val current = CRESCENT_TOUR_STEPS[idx]
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = current.description,
                            style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                        )
                    }
                }

                // Step indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    CRESCENT_TOUR_STEPS.indices.forEach { idx ->
                        val active = idx == safeIdx
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 22.dp else 6.dp,
                            animationSpec = CrescentMotion.dpSpring(),
                            label = "tour_dot_width",
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (active) RainBlue else Color.White.copy(alpha = 0.28f),
                            animationSpec = CrescentMotion.fadeSpec(200),
                            label = "tour_dot_color",
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                Button(
                    onClick = onNext,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RainBlue,
                        contentColor = Color(0xFF041124),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("tour_next_button"),
                ) {
                    Text(
                        text = if (isLast) "Start Using Crescent" else "Next",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}
