package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CalendarMonth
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CertaintyFilter
import com.example.model.CityWeatherBundle
import com.example.model.DailyForecast
import com.example.model.EnsembleModelSource
import com.example.model.ForecastCertaintyLevel
import com.example.model.HazardEventOutlook
import com.example.model.PrecipitationHazard
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.formatSpeed
import com.example.model.formatTemp
import com.example.model.formatTempSpread
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.ThermalCyan
import com.example.ui.theme.ThermalGreen
import com.example.ui.theme.ThermalOrange

@Composable
fun ForecastOutlookDetailContent(
    bundle: CityWeatherBundle,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    selectedModel: EnsembleModelSource = bundle.outlook?.modelSource ?: EnsembleModelSource.GFS,
    isLoadingModel: Boolean = false,
    selectedFilter: CertaintyFilter = CertaintyFilter.ALL,
    onSelectModel: (EnsembleModelSource) -> Unit = {},
    onSelectFilter: (CertaintyFilter) -> Unit = {},
) {
    val outlook = bundle.outlook ?: return
    val animatedAccent by animateColorAsState(
        targetValue = certaintyAccentColor(outlook.nearTermLevel),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 340f),
        label = "detail_hero_accent",
    )
    val animatedScore by animateIntAsState(
        targetValue = outlook.nearTermScore,
        animationSpec = spring(dampingRatio = 0.66f, stiffness = 290f),
        label = "detail_hero_score",
    )

    // 1. Hero Certainty Card with glowing model toggle
    WeatherGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.74f, stiffness = 380f)),
        containerColor = Color(0xFF0A162B).copy(alpha = 0.62f),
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
                    title = "Model Confidence",
                    trailing = if (isLoadingModel) null else outlook.modelSourceLabel,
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
                        style = MaterialTheme.typography.displaySmall.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    AnimatedContent(
                        targetState = outlook.nearTermLevel.label,
                        transitionSpec = {
                            (fadeIn(tween(180)) + slideInVertically { it / 4 }) togetherWith
                                (fadeOut(tween(140)) + slideOutVertically { -it / 4 })
                        },
                        label = "detail_level_label",
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = animatedAccent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(bottom = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CertaintyBadgePill(level = outlook.nearTermLevel)
            }

            CertaintyGaugeBar(
                score = outlook.nearTermScore,
                modifier = Modifier.fillMaxWidth(),
            )

            // Switch live between NOAA GFS, European ECMWF, and DWD ICON ensembles
            GlowingSegmentedPillToggle(
                options = EnsembleModelSource.entries,
                selectedOption = selectedModel,
                labelForOption = { it.shortLabel },
                glowColorForOption = { opt ->
                    if (opt == selectedModel) animatedAccent else RainBlue
                },
                onSelectOption = onSelectModel,
                tagPrefix = "detail_model_toggle",
            )

            AnimatedContent(
                targetState = outlook.summaryHeadline to outlook.summaryReason,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically { it / 6 }) togetherWith
                        (fadeOut(tween(150)) + slideOutVertically { -it / 6 })
                },
                label = "detail_narrative",
            ) { (headline, reason) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyLarge.copy(color = OnSkySecondary),
                    )
                }
            }

            Text(
                text = if (outlook.isEnsembleBacked) {
                    "Measured from live agreement across ${outlook.modelCount} ${selectedModel.fullName} ensemble runs on temperature, rain, snow, and wind gusts."
                } else {
                    "Estimated from lead time, pressure swings, precipitation odds, and storm indicators. Switch models above or refresh when online for full ensemble spread."
                },
                style = MaterialTheme.typography.bodySmall.copy(color = OnSkyMuted),
            )
        }
    }

    // 2. Storm, Snow & Rain Outlook Cards
    WeatherGlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Color(0xFF0A162B).copy(alpha = 0.56f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WeatherCardHeader(
                icon = Icons.Rounded.Thunderstorm,
                title = "Storm, Snow & Rain Outlook",
            )
            HazardDetailRow(
                icon = Icons.Rounded.Thunderstorm,
                category = "Storms & Thunder",
                event = outlook.stormSummary,
                emptyText = "No thunderstorms expected in the next 10 days.",
                accent = outlook.stormSummary?.let { hazardAccentColor(it.hazard) } ?: OnSkyMuted,
                bundle = bundle,
                speedUnit = speedUnit,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            HazardDetailRow(
                icon = Icons.Rounded.AcUnit,
                category = "Snow Outlook",
                event = outlook.snowSummary,
                emptyText = "No measurable snow expected over the next 10 days.",
                accent = ThermalCyan,
                bundle = bundle,
                speedUnit = speedUnit,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            HazardDetailRow(
                icon = Icons.Rounded.WaterDrop,
                category = "Rain & Showers",
                event = outlook.rainSummary,
                emptyText = "Mostly dry conditions expected across the next 10 days.",
                accent = RainBlue,
                bundle = bundle,
                speedUnit = speedUnit,
            )
        }
    }

    // 3. 10-Day Certainty & Spread Breakdown with glowing Certain / Uncertain filter toggle
    val filteredDays = when (selectedFilter) {
        CertaintyFilter.ALL -> bundle.dailyTenDays
        CertaintyFilter.HIGH_CERTAINTY -> bundle.dailyTenDays.filter {
            it.certainty?.level == ForecastCertaintyLevel.HIGH ||
                it.certainty?.level == ForecastCertaintyLevel.MODERATE
        }
        CertaintyFilter.UNCERTAIN -> bundle.dailyTenDays.filter {
            it.certainty?.level == ForecastCertaintyLevel.LOW ||
                it.certainty?.level == ForecastCertaintyLevel.UNPREDICTABLE
        }
    }

    WeatherGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.72f, stiffness = 360f)),
        containerColor = Color(0xFF0A162B).copy(alpha = 0.56f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WeatherCardHeader(
                icon = Icons.Rounded.CalendarMonth,
                title = "10-Day Certainty Breakdown",
                trailing = "${filteredDays.size} days",
            )

            GlowingSegmentedPillToggle(
                options = CertaintyFilter.entries,
                selectedOption = selectedFilter,
                labelForOption = { it.label },
                glowColorForOption = { filter ->
                    when (filter) {
                        CertaintyFilter.ALL -> RainBlue
                        CertaintyFilter.HIGH_CERTAINTY -> ThermalGreen
                        CertaintyFilter.UNCERTAIN -> ThermalOrange
                    }
                },
                onSelectOption = onSelectFilter,
                tagPrefix = "certainty_filter_toggle",
            )

            AnimatedContent(
                targetState = selectedFilter to filteredDays,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically { it / 8 }) togetherWith
                        (fadeOut(tween(150)) + slideOutVertically { -it / 8 })
                },
                label = "filtered_days_anim",
            ) { (_, daysList) ->
                if (daysList.isEmpty()) {
                    Text(
                        text = if (selectedFilter == CertaintyFilter.UNCERTAIN) {
                            "Good news — no strongly uncertain or unpredictable days right now."
                        } else {
                            "No high-certainty days in this model run. Check the Uncertain tab for details."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyMuted),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        daysList.forEachIndexed { idx, day ->
                            if (idx > 0) {
                                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                            }
                            DayCertaintyBreakdownRow(
                                day = day,
                                tempUnit = tempUnit,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HazardDetailRow(
    icon: ImageVector,
    category: String,
    event: HazardEventOutlook?,
    emptyText: String,
    accent: Color,
    bundle: CityWeatherBundle,
    speedUnit: SpeedUnit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category,
            tint = if (event != null) accent else OnSkyMuted,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = category,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                if (event != null) {
                    CertaintyBadgePill(level = event.certainty)
                }
            }
            if (event == null) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyMuted),
                )
            } else {
                val day = bundle.dailyTenDays.getOrNull(event.dayIndex)
                val headlineParts = buildList {
                    add("${event.dayLabel}: ${event.title}")
                    event.timingWindow?.let { add(it) }
                }.joinToString(" · ")
                Text(
                    text = headlineParts,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = accent,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                val amountLine = formatHazardSummaryForEvent(event, bundle, speedUnit)
                val extraParts = buildList {
                    add(amountLine)
                    if (day != null && day.windGustMaxKmh >= 35.0) {
                        add("Gusts ${formatSpeed(day.windGustMaxKmh, speedUnit)}")
                    }
                }.joinToString(" · ")
                Text(
                    text = extraParts,
                    style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                )
                event.modelAgreeNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCertaintyBreakdownRow(
    day: DailyForecast,
    tempUnit: TempUnit,
) {
    val c = day.certainty ?: return
    val accent by animateColorAsState(
        targetValue = certaintyAccentColor(c.level),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "row_accent_${day.dayIndex}",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = day.dayLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = OnSkyPrimary,
                        fontWeight = if (day.dayIndex <= 1) FontWeight.Bold else FontWeight.Medium,
                    ),
                    modifier = Modifier.width(78.dp),
                    maxLines = 1,
                )
                if (c.hazard != PrecipitationHazard.NONE) {
                    Icon(
                        imageVector = hazardIcon(c.hazard),
                        contentDescription = c.hazard.label,
                        tint = hazardAccentColor(c.hazard),
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "${c.score}%",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = "${formatTemp(c.tempMaxLowC, tempUnit)}°–${formatTemp(c.tempMaxHighC, tempUnit)}° (±${(formatTempSpread(c.tempSpreadC, tempUnit) / 2).coerceAtLeast(1)}°)",
                    style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = c.level.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.6.dp, accent.copy(alpha = 0.48f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        CertaintyGaugeBar(
            score = c.score,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
        )
        Text(
            text = c.reason,
            style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
