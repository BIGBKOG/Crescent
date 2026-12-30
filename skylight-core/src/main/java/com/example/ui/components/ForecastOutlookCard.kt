package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CityWeatherBundle
import com.example.model.DailyForecast
import com.example.model.EnsembleModelSource
import com.example.model.ForecastCertaintyLevel
import com.example.model.HazardEventOutlook
import com.example.model.PrecipitationHazard
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.formatPrecip
import com.example.model.formatSnow
import com.example.model.formatTemp
import com.example.model.formatTempSpread
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StormViolet
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.ThermalCyan
import com.example.ui.theme.ThermalGreen
import com.example.ui.theme.ThermalOrange
import com.example.ui.theme.ThermalYellow

fun certaintyAccentColor(level: ForecastCertaintyLevel): Color = when (level) {
    ForecastCertaintyLevel.HIGH -> ThermalGreen
    ForecastCertaintyLevel.MODERATE -> SolarAmber
    ForecastCertaintyLevel.LOW -> ThermalOrange
    ForecastCertaintyLevel.UNPREDICTABLE -> ThermalCoral
}

fun certaintyColorForScore(score: Int): Color = when {
    score >= 76 -> ThermalGreen
    score >= 58 -> SolarAmber
    score >= 42 -> ThermalOrange
    else -> ThermalCoral
}

fun hazardAccentColor(hazard: PrecipitationHazard): Color = when (hazard) {
    PrecipitationHazard.SEVERE_STORM -> ThermalCoral
    PrecipitationHazard.THUNDERSTORM -> StormViolet
    PrecipitationHazard.HEAVY_SNOW, PrecipitationHazard.SNOW -> ThermalCyan
    PrecipitationHazard.MIX -> Color(0xFF8FB8FF)
    PrecipitationHazard.HEAVY_RAIN, PrecipitationHazard.RAIN -> RainBlue
    PrecipitationHazard.NONE -> OnSkyMuted
}

fun hazardIcon(hazard: PrecipitationHazard): ImageVector = when (hazard) {
    PrecipitationHazard.SEVERE_STORM, PrecipitationHazard.THUNDERSTORM -> Icons.Rounded.Thunderstorm
    PrecipitationHazard.HEAVY_SNOW, PrecipitationHazard.SNOW -> Icons.Rounded.AcUnit
    else -> Icons.Rounded.WaterDrop
}

@Composable
fun ForecastOutlookCard(
    bundle: CityWeatherBundle,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    selectedModel: EnsembleModelSource = bundle.outlook?.modelSource ?: EnsembleModelSource.GFS,
    isLoadingModel: Boolean = false,
    onSelectModel: ((EnsembleModelSource) -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outlook = bundle.outlook ?: return
    val animatedAccent by animateColorAsState(
        targetValue = certaintyAccentColor(outlook.nearTermLevel),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "outlook_accent",
    )
    val animatedScore by animateIntAsState(
        targetValue = outlook.nearTermScore,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f),
        label = "outlook_score",
    )
    val today = bundle.dailyTenDays.firstOrNull()
    val todayCertainty = today?.certainty

    WeatherGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.74f, stiffness = 380f))
            .testTag("card_forecast_certainty"),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                WeatherCardHeader(
                    icon = Icons.Rounded.Insights,
                    title = "Forecast Certainty",
                    trailing = if (isLoadingModel) null else "Details >",
                    modifier = Modifier.weight(1f),
                )
                if (isLoadingModel) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = animatedAccent,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "$animatedScore%",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Column(modifier = Modifier.padding(bottom = 3.dp)) {
                        AnimatedContent(
                            targetState = outlook.nearTermLevel.label,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically { it / 4 }) togetherWith
                                    (fadeOut(tween(140)) + slideOutVertically { -it / 4 })
                            },
                            label = "outlook_level_label",
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = animatedAccent,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = outlook.modelSourceLabel,
                            style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                            maxLines = 1,
                        )
                    }
                }
                CertaintyBadgePill(level = outlook.nearTermLevel)
            }

            CertaintyGaugeBar(
                score = outlook.nearTermScore,
                modifier = Modifier.fillMaxWidth(),
            )

            // Interactive spring-sliding Forecast Model Toggle (GFS | ECMWF | ICON)
            if (onSelectModel != null) {
                GlowingSegmentedPillToggle(
                    options = EnsembleModelSource.entries,
                    selectedOption = selectedModel,
                    labelForOption = { it.shortLabel },
                    glowColorForOption = { opt ->
                        if (opt == selectedModel) animatedAccent else RainBlue
                    },
                    onSelectOption = onSelectModel,
                    tagPrefix = "home_model_toggle",
                )
            }

            AnimatedContent(
                targetState = Triple(outlook.summaryHeadline, outlook.summaryReason, todayCertainty?.tempSpreadC),
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically { it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutVertically { -it / 6 })
                },
                label = "outlook_narrative",
            ) { (headline, reason, _) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (todayCertainty != null && todayCertainty.tempSpreadC >= 0.5) {
                        Text(
                            text = "Today's high spread: ${formatTemp(todayCertainty.tempMaxLowC, tempUnit)}° – ${formatTemp(todayCertainty.tempMaxHighC, tempUnit)}° (±${(formatTempSpread(todayCertainty.tempSpreadC, tempUnit) / 2).coerceAtLeast(1)}°)",
                            style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

            // Storm, Snow, and Rain at-a-glance strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HazardMiniPill(
                    icon = Icons.Rounded.Thunderstorm,
                    label = "Storms",
                    accent = if (outlook.stormSummary != null) hazardAccentColor(outlook.stormSummary.hazard) else OnSkyMuted,
                    status = outlook.stormSummary?.dayLabel ?: "Clear 10d",
                    detail = outlook.stormSummary?.let { event ->
                        event.timingWindow ?: "${event.probabilityPct}% chance"
                    } ?: "None expected",
                    active = outlook.stormSummary != null,
                    modifier = Modifier.weight(1f),
                )
                HazardMiniPill(
                    icon = Icons.Rounded.AcUnit,
                    label = "Snow",
                    accent = if (outlook.snowSummary != null) ThermalCyan else OnSkyMuted,
                    status = outlook.snowSummary?.dayLabel ?: "None 10d",
                    detail = outlook.snowSummary?.let { event ->
                        val day = bundle.dailyTenDays.getOrNull(event.dayIndex)
                        if (day != null && day.snowfallSumCm >= 0.2) {
                            formatSnow(day.snowfallSumCm, speedUnit)
                        } else {
                            "${event.probabilityPct}% chance"
                        }
                    } ?: "Dry / warm",
                    active = outlook.snowSummary != null,
                    modifier = Modifier.weight(1f),
                )
                HazardMiniPill(
                    icon = Icons.Rounded.WaterDrop,
                    label = "Rain",
                    accent = if (outlook.rainSummary != null) RainBlue else OnSkyMuted,
                    status = outlook.rainSummary?.dayLabel ?: "Dry 10d",
                    detail = outlook.rainSummary?.let { event ->
                        val day = bundle.dailyTenDays.getOrNull(event.dayIndex)
                        if (day != null && day.precipSumMm >= 0.5) {
                            formatPrecip(day.precipSumMm, speedUnit)
                        } else {
                            "${event.probabilityPct}% chance"
                        }
                    } ?: "Low risk",
                    active = outlook.rainSummary != null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * Spring-sliding segmented pill toggle with a luminous glowing active indicator.
 * Used for switching weather forecast models (GFS / ECMWF / ICON) and confidence filters.
 */
@Composable
fun <T> GlowingSegmentedPillToggle(
    options: List<T>,
    selectedOption: T,
    labelForOption: (T) -> String,
    glowColorForOption: (T) -> Color,
    onSelectOption: (T) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    val activeGlow by animateColorAsState(
        targetValue = glowColorForOption(options[selectedIndex]),
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 340f),
        label = "pill_toggle_glow",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(Color(0xFF071327).copy(alpha = 0.58f))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(4.dp),
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.60f,
                stiffness = 410f,
            ),
            label = "pill_toggle_offset",
        )

        // Glowing spring-sliding thumb behind the selected label
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .drawBehind {
                    drawRoundRect(
                        color = activeGlow.copy(alpha = 0.24f),
                        topLeft = Offset(-4.dp.toPx(), -3.dp.toPx()),
                        size = Size(size.width + 8.dp.toPx(), size.height + 6.dp.toPx()),
                        cornerRadius = CornerRadius(size.height, size.height),
                    )
                    drawRoundRect(
                        color = activeGlow.copy(alpha = 0.16f),
                        topLeft = Offset(-7.dp.toPx(), -5.dp.toPx()),
                        size = Size(size.width + 14.dp.toPx(), size.height + 10.dp.toPx()),
                        cornerRadius = CornerRadius(size.height, size.height),
                    )
                }
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            activeGlow.copy(alpha = 0.34f),
                            activeGlow.copy(alpha = 0.18f),
                        )
                    )
                )
                .border(1.1.dp, activeGlow.copy(alpha = 0.80f), CircleShape),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { idx, opt ->
                val isSelected = idx == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) OnSkyPrimary else OnSkyMuted,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "pill_text_color_$idx",
                )
                val dotColor by animateColorAsState(
                    targetValue = if (isSelected) activeGlow else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "pill_dot_color_$idx",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (opt != selectedOption) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectOption(opt)
                            }
                        }
                        .testTag("${tagPrefix}_${labelForOption(opt).lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                        Text(
                            text = labelForOption(opt),
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = textColor,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HazardMiniPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    status: String,
    detail: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f)
    val stroke = if (active) accent.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.12f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(0.8.dp, stroke, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else OnSkyMuted,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (active) accent else OnSkyMuted,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = status,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (active) OnSkyPrimary else OnSkySecondary,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CertaintyBadgePill(
    level: ForecastCertaintyLevel,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(
        targetValue = certaintyAccentColor(level),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "badge_glow_color",
    )
    val shouldPulse = level == ForecastCertaintyLevel.LOW || level == ForecastCertaintyLevel.UNPREDICTABLE
    val infinite = rememberInfiniteTransition(label = "badge_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = if (shouldPulse) 0.22f else 0.16f,
        targetValue = if (shouldPulse) 0.44f else 0.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "badge_pulse_alpha",
    )

    Box(
        modifier = modifier
            .drawBehind {
                // Soft outer neon/glass aura halo
                drawRoundRect(
                    color = accent.copy(alpha = pulseAlpha * 0.55f),
                    topLeft = Offset(-5.dp.toPx(), -3.dp.toPx()),
                    size = Size(size.width + 10.dp.toPx(), size.height + 6.dp.toPx()),
                    cornerRadius = CornerRadius(size.height, size.height),
                )
                drawRoundRect(
                    color = accent.copy(alpha = pulseAlpha * 0.28f),
                    topLeft = Offset(-9.dp.toPx(), -6.dp.toPx()),
                    size = Size(size.width + 18.dp.toPx(), size.height + 12.dp.toPx()),
                    cornerRadius = CornerRadius(size.height, size.height),
                )
            }
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.20f))
            .border(1.dp, accent.copy(alpha = 0.72f), CircleShape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = level.shortLabel,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(initialScale = 0.86f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f))) togetherWith
                    (fadeOut(tween(130)) + scaleOut(targetScale = 0.88f))
            },
            label = "badge_label_anim",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = accent,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CertaintyGaugeBar(
    score: Int,
    modifier: Modifier = Modifier,
) {
    val targetFrac = (score / 100f).coerceIn(0.03f, 0.97f)
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = spring(
            dampingRatio = 0.56f,
            stiffness = 280f,
        ),
        label = "gauge_orb_frac",
    )
    val orbGlowColor by animateColorAsState(
        targetValue = certaintyColorForScore(score),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "gauge_orb_glow",
    )

    Canvas(
        modifier = modifier
            .height(10.dp)
    ) {
        val barH = size.height * 0.72f
        val barTop = (size.height - barH) / 2f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(ThermalCoral, ThermalOrange, ThermalYellow, ThermalGreen),
            ),
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
        )
        val dotX = (size.width * animatedFrac).coerceIn(size.height * 0.8f, size.width - size.height * 0.8f)
        val center = Offset(dotX, size.height / 2f)

        // Luminous outer aura around the moving confidence orb
        drawCircle(
            color = orbGlowColor.copy(alpha = 0.36f),
            radius = size.height * 1.45f,
            center = center,
        )
        drawCircle(
            color = orbGlowColor.copy(alpha = 0.65f),
            radius = size.height * 0.95f,
            center = center,
        )
        drawCircle(
            color = Color(0xFF0A1426),
            radius = size.height * 0.76f,
            center = center,
        )
        drawCircle(
            color = Color.White,
            radius = size.height * 0.50f,
            center = center,
        )
    }
}

@Composable
fun DailyCertaintyBanner(
    day: DailyForecast,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    modifier: Modifier = Modifier,
) {
    val c = day.certainty ?: return
    val accent by animateColorAsState(
        targetValue = certaintyAccentColor(c.level),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "day_banner_accent",
    )
    WeatherGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_certainty_banner"),
        containerColor = Color(0xFF0A162B).copy(alpha = 0.62f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "FORECAST CERTAINTY · ${c.score}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                CertaintyBadgePill(level = c.level)
            }

            CertaintyGaugeBar(
                score = c.score,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = c.headline,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = OnSkyPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
            Text(
                text = c.reason,
                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (c.isEnsembleBacked) "MODEL HIGH RANGE" else "EST. HIGH RANGE",
                        style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                    )
                    Text(
                        text = "${formatTemp(c.tempMaxLowC, tempUnit)}° – ${formatTemp(c.tempMaxHighC, tempUnit)}°",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
                if (c.hazard != PrecipitationHazard.NONE) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = c.hazard.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(color = hazardAccentColor(c.hazard)),
                        )
                        val isSnow = c.hazard == PrecipitationHazard.SNOW || c.hazard == PrecipitationHazard.HEAVY_SNOW
                        val rangeText = when {
                            isSnow && c.isEnsembleBacked && c.snowHighCm >= 0.2 ->
                                "${formatSnow(c.snowLowCm, speedUnit)} – ${formatSnow(c.snowHighCm, speedUnit)}"
                            isSnow && day.snowfallSumCm >= 0.2 ->
                                formatSnow(day.snowfallSumCm, speedUnit)
                            c.isEnsembleBacked && c.precipHighMm >= 0.5 ->
                                "${formatPrecip(c.precipLowMm, speedUnit)} – ${formatPrecip(c.precipHighMm, speedUnit)}"
                            else -> c.timingWindow ?: "${day.precipProbabilityMax}% chance"
                        }
                        Text(
                            text = rangeText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (c.timingWindow != null && c.hazard != PrecipitationHazard.NONE) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = hazardIcon(c.hazard),
                        contentDescription = null,
                        tint = hazardAccentColor(c.hazard),
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(1.dp))
                    Text(
                        text = "${c.hazard.label} window: ${c.timingWindow}",
                        style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                    )
                }
            }
        }
    }
}

fun formatHazardSummaryForEvent(
    event: HazardEventOutlook,
    bundle: CityWeatherBundle,
    speedUnit: SpeedUnit,
): String {
    val day = bundle.dailyTenDays.getOrNull(event.dayIndex) ?: return event.amountLabel
    val c = day.certainty
    val isSnow = event.hazard == PrecipitationHazard.SNOW || event.hazard == PrecipitationHazard.HEAVY_SNOW
    return when {
        isSnow && c != null && c.isEnsembleBacked && c.snowHighCm >= 0.2 ->
            "Est. ${formatSnow(day.snowfallSumCm, speedUnit)} (range ${formatSnow(c.snowLowCm, speedUnit)}–${formatSnow(c.snowHighCm, speedUnit)})"
        isSnow -> "Est. ${formatSnow(day.snowfallSumCm, speedUnit)} snow"
        c != null && c.isEnsembleBacked && c.precipHighMm >= 0.5 ->
            "Est. ${formatPrecip(day.precipSumMm, speedUnit)} (range ${formatPrecip(c.precipLowMm, speedUnit)}–${formatPrecip(c.precipHighMm, speedUnit)})"
        day.precipSumMm >= 0.2 -> "Est. ${formatPrecip(day.precipSumMm, speedUnit)}"
        else -> "${event.probabilityPct}% chance"
    }
}
