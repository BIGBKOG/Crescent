package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skylight.core.R
import com.example.data.LocationQueryParser
import com.example.model.CityWeatherBundle
import com.example.model.SavedCity
import com.example.model.SkyMood
import com.example.model.TempUnit
import com.example.model.WeatherUiState
import com.example.model.formatTemp
import com.example.ui.components.skyGradientColors
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.ThermalOrange

@Composable
fun CitiesSearchSheet(
    state: WeatherUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectCityIndex: (Int) -> Unit,
    onAddOrSelectCity: (SavedCity) -> Unit,
    onRemoveCity: (SavedCity) -> Unit,
    onUseCurrentLocation: () -> Unit,
    onToggleUnit: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onClose() }

    val activeBundle = state.activeBundle
    val backdropColors = skyGradientColors(
        skyMood = activeBundle?.skyMood ?: SkyMood.CLEAR_NIGHT,
        precipMm = activeBundle?.currentPrecipMm ?: 0.0,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        backdropColors.first.copy(alpha = 0.88f),
                        Color(0xFF060E1F).copy(alpha = 0.94f),
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("cities_search_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Weather",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedButton(
                        onClick = onToggleUnit,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cities_unit_toggle"),
                    ) {
                        Text(
                            text = if (state.tempUnit == TempUnit.FAHRENHEIT) "°F / mph" else "°C / km/h",
                            color = OnSkyPrimary,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("cities_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close city list", tint = OnSkyPrimary)
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_cities_hint),
                        color = OnSkyMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = OnSkyMuted)
                },
                trailingIcon = {
                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = RainBlue)
                    } else if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = OnSkyMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = OnSkyPrimary,
                    unfocusedTextColor = OnSkyPrimary,
                    focusedContainerColor = Color.White.copy(alpha = 0.09f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.07f),
                    focusedBorderColor = RainBlue.copy(alpha = 0.6f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("city_search_input"),
            )

            // Use Current Location action pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(RainBlue.copy(alpha = 0.18f))
                    .clickable(onClick = onUseCurrentLocation)
                    .padding(horizontal = 14.dp)
                    .testTag("use_current_location_button"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = RainBlue, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (state.hasLocationPermission) "Refresh Current Location" else "Use Current Location",
                    style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary),
                )
            }

            // Live search results OR Saved City cards
            if (state.searchQuery.trim().length >= 2) {
                if (!state.isSearching && state.searchResults.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No matching cities found",
                            style = MaterialTheme.typography.bodyLarge.copy(color = OnSkyMuted),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.searchResults, key = { it.id }) { city ->
                            val displayName = LocationQueryParser.formatCityDisplayName(city)
                            val displaySubtitle = LocationQueryParser.formatCitySubtitle(city)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { onAddOrSelectCity(city) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("search_result_item_${city.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(color = OnSkyPrimary),
                                    )
                                    if (displaySubtitle.isNotEmpty()) {
                                        Text(
                                            text = displaySubtitle,
                                            style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Icon(Icons.Rounded.Add, contentDescription = "Add $displayName", tint = RainBlue)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(state.savedCities, key = { _, c -> c.id }) { idx, city ->
                        SavedCityCard(
                            city = city,
                            bundle = state.cityWeatherMap[city.id],
                            tempUnit = state.tempUnit,
                            alertCount = state.activeCityAlerts[city.id]?.size ?: 0,
                            canDelete = state.savedCities.size > 1,
                            onSelect = {
                                onSelectCityIndex(idx)
                                onClose()
                            },
                            onDelete = { onRemoveCity(city) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedCityCard(
    city: SavedCity,
    bundle: CityWeatherBundle?,
    tempUnit: TempUnit,
    alertCount: Int,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = skyGradientColors(
        skyMood = bundle?.skyMood ?: SkyMood.PARTLY_CLOUDY_DAY,
        precipMm = bundle?.currentPrecipMm ?: 0.0,
    )
    val gradientColors = listOf(palette.first, palette.second)
    val today = bundle?.dailyTenDays?.firstOrNull()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(106.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(gradientColors))
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("saved_city_card_${city.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (city.isCurrentLocation) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Current location",
                            tint = OnSkyPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = city.name,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (alertCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "$alertCount active severe weather alert",
                            tint = ThermalOrange,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                val stateAbbrev = if (LocationQueryParser.isUnitedStates(city.country)) {
                    LocationQueryParser.stateAbbrevFor(city.adminRegion)
                } else {
                    null
                }
                val metaLine = listOfNotNull(
                    stateAbbrev,
                    bundle?.localTimeFormatted ?: city.subtitle.takeIf { it.isNotBlank() && stateAbbrev == null },
                ).joinToString(" · ")
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = bundle?.conditionLabel ?: "Loading...",
                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                maxLines = 1,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (bundle != null) "${formatTemp(bundle.currentTempC, tempUnit)}°" else "--°",
                    style = MaterialTheme.typography.displayMedium.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.Light,
                    ),
                )
                if (today != null) {
                    Text(
                        text = "H:${formatTemp(today.tempMaxC, tempUnit)}°  L:${formatTemp(today.tempMinC, tempUnit)}°",
                        style = MaterialTheme.typography.labelMedium.copy(color = OnSkySecondary),
                    )
                }
            }
            if (canDelete) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ${city.name}",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
