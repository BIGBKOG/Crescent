package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SavedCity
import com.example.model.SevereAlertCategory
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.WeatherAlertSettings
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(name = "skylight_weather_prefs")

@JsonClass(generateAdapter = true)
data class StoredCityRecord(
    val id: String,
    val name: String,
    val adminRegion: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false,
)

data class WeatherPrefsSnapshot(
    val savedCities: List<SavedCity>,
    val activeCityIndex: Int,
    val tempUnit: TempUnit,
    val speedUnit: SpeedUnit,
    val alertSettings: WeatherAlertSettings,
)

class WeatherPreferencesRepository(private val context: Context) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, StoredCityRecord::class.java)
    private val citiesAdapter = moshi.adapter<List<StoredCityRecord>>(listType)

    private val cooldownType = Types.newParameterizedType(Map::class.java, String::class.java, Long::class.javaObjectType)
    private val cooldownAdapter = moshi.adapter<Map<String, Long>>(cooldownType)

    private object Keys {
        val citiesJson = stringPreferencesKey("saved_cities_json")
        val activeCityIndex = intPreferencesKey("active_city_index")
        val tempUnit = stringPreferencesKey("temp_unit")
        val speedUnit = stringPreferencesKey("speed_unit")
        val alertsEnabled = booleanPreferencesKey("alerts_enabled")
        val mutedAlertCities = stringSetPreferencesKey("muted_alert_city_ids")
        val enabledAlertCategories = stringSetPreferencesKey("enabled_alert_categories")
        val alertCooldownJson = stringPreferencesKey("alert_cooldown_map_json")
        val alertsLastCheckedMillis = longPreferencesKey("alerts_last_checked_millis")
        val alertsLastCount = intPreferencesKey("alerts_last_count")
    }

    val prefsFlow: Flow<WeatherPrefsSnapshot> = context.weatherDataStore.data.map { p ->
        val decodedCities = p[Keys.citiesJson]?.let { json ->
            runCatching { citiesAdapter.fromJson(json) }.getOrNull()
        }?.map {
            SavedCity(
                id = it.id,
                name = it.name,
                adminRegion = it.adminRegion,
                country = it.country,
                latitude = it.latitude,
                longitude = it.longitude,
                isCurrentLocation = it.isCurrentLocation,
            )
        }.orEmpty()

        val cities = if (decodedCities.isNotEmpty()) decodedCities else DEFAULT_CITIES
        val enabledCats = p[Keys.enabledAlertCategories]?.mapNotNull { raw ->
            runCatching { SevereAlertCategory.valueOf(raw) }.getOrNull()
        }?.toSet() ?: SevereAlertCategory.entries.toSet()

        WeatherPrefsSnapshot(
            savedCities = cities,
            activeCityIndex = (p[Keys.activeCityIndex] ?: 0).coerceIn(0, (cities.size - 1).coerceAtLeast(0)),
            tempUnit = p[Keys.tempUnit]?.let { runCatching { TempUnit.valueOf(it) }.getOrNull() } ?: TempUnit.FAHRENHEIT,
            speedUnit = p[Keys.speedUnit]?.let { runCatching { SpeedUnit.valueOf(it) }.getOrNull() } ?: SpeedUnit.MPH,
            alertSettings = WeatherAlertSettings(
                enabled = p[Keys.alertsEnabled] ?: true,
                mutedCityIds = p[Keys.mutedAlertCities].orEmpty(),
                enabledCategories = enabledCats,
                lastCheckedMillis = p[Keys.alertsLastCheckedMillis] ?: 0L,
                lastAlertCount = p[Keys.alertsLastCount] ?: 0,
            ),
        )
    }

    suspend fun saveCities(cities: List<SavedCity>) {
        val records = cities.map {
            StoredCityRecord(
                id = it.id,
                name = it.name,
                adminRegion = it.adminRegion,
                country = it.country,
                latitude = it.latitude,
                longitude = it.longitude,
                isCurrentLocation = it.isCurrentLocation,
            )
        }
        val json = citiesAdapter.toJson(records)
        context.weatherDataStore.edit { p ->
            p[Keys.citiesJson] = json
        }
    }

    suspend fun saveActiveCityIndex(index: Int) {
        context.weatherDataStore.edit { p ->
            p[Keys.activeCityIndex] = index
        }
    }

    suspend fun saveUnits(tempUnit: TempUnit, speedUnit: SpeedUnit) {
        context.weatherDataStore.edit { p ->
            p[Keys.tempUnit] = tempUnit.name
            p[Keys.speedUnit] = speedUnit.name
        }
    }

    suspend fun saveAlertEnabled(enabled: Boolean) {
        context.weatherDataStore.edit { p ->
            p[Keys.alertsEnabled] = enabled
        }
    }

    suspend fun saveMutedAlertCities(cityIds: Set<String>) {
        context.weatherDataStore.edit { p ->
            p[Keys.mutedAlertCities] = cityIds
        }
    }

    suspend fun saveEnabledAlertCategories(categories: Set<SevereAlertCategory>) {
        context.weatherDataStore.edit { p ->
            p[Keys.enabledAlertCategories] = categories.map { it.name }.toSet()
        }
    }

    suspend fun saveLastAlertCheck(timestampMillis: Long, alertCount: Int) {
        context.weatherDataStore.edit { p ->
            p[Keys.alertsLastCheckedMillis] = timestampMillis
            p[Keys.alertsLastCount] = alertCount
        }
    }

    suspend fun readCooldownMap(): Map<String, Long> {
        val raw = context.weatherDataStore.data.first()[Keys.alertCooldownJson] ?: return emptyMap()
        return runCatching { cooldownAdapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    suspend fun writeCooldownMap(map: Map<String, Long>) {
        val pruned = map.filterValues { System.currentTimeMillis() - it < COOLDOWN_RETENTION_MS }
        val json = cooldownAdapter.toJson(pruned)
        context.weatherDataStore.edit { p ->
            p[Keys.alertCooldownJson] = json
        }
    }

    companion object {
        const val ALERT_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours per alert signature
        private const val COOLDOWN_RETENTION_MS = 48L * 60L * 60L * 1000L

        val DEFAULT_CITIES = listOf(
            SavedCity(
                id = "sf_ca",
                name = "San Francisco",
                adminRegion = "California",
                country = "United States",
                latitude = 37.7749,
                longitude = -122.4194,
            ),
            SavedCity(
                id = "nyc_ny",
                name = "New York",
                adminRegion = "New York",
                country = "United States",
                latitude = 40.7128,
                longitude = -74.0060,
            ),
            SavedCity(
                id = "tokyo_jp",
                name = "Tokyo",
                adminRegion = "Tokyo",
                country = "Japan",
                latitude = 35.6762,
                longitude = 139.6503,
            ),
            SavedCity(
                id = "london_uk",
                name = "London",
                adminRegion = "England",
                country = "United Kingdom",
                latitude = 51.5072,
                longitude = -0.1276,
            ),
        )
    }
}
