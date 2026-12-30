package com.example.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alerts.SevereWeatherEvaluator
import com.example.alerts.SevereWeatherNotifier
import com.example.alerts.SevereWeatherScheduler
import com.example.data.ForecastCertaintyAnalyzer
import com.example.data.WeatherPreferencesRepository
import com.example.data.WeatherRepository
import com.example.model.CertaintyFilter
import com.example.model.CityWeatherBundle
import com.example.model.DayChartMetric
import com.example.model.EnsembleModelSource
import com.example.model.SavedCity
import com.example.model.SevereAlertCategory
import com.example.model.SevereWeatherAlert
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.WeatherMetricType
import com.example.model.WeatherUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val weatherRepo = WeatherRepository()
    private val prefsRepo = WeatherPreferencesRepository(application)

    private val _state = MutableStateFlow(WeatherUiState())
    val state: StateFlow<WeatherUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var toastJob: Job? = null
    private var modelSwitchJob: Job? = null
    private val ensembleSpreadCache = mutableMapOf<String, ForecastCertaintyAnalyzer.EnsembleDailySpread?>()

    init {
        loadInitialCities()
    }

    private fun loadInitialCities() {
        viewModelScope.launch {
            val prefs = prefsRepo.prefsFlow.first()
            val hasLoc = checkCoarseLocationPermission()
            val hasNotif = SevereWeatherNotifier.hasNotificationPermission(getApplication())
            _state.update {
                it.copy(
                    savedCities = prefs.savedCities,
                    activeCityIndex = prefs.activeCityIndex,
                    tempUnit = prefs.tempUnit,
                    speedUnit = prefs.speedUnit,
                    alertSettings = prefs.alertSettings,
                    hasLocationPermission = hasLoc,
                    hasNotificationPermission = hasNotif,
                    isLoading = true,
                )
            }
            SevereWeatherScheduler.syncSchedule(getApplication(), prefs.alertSettings.enabled)
            if (hasLoc) {
                refreshCurrentDeviceLocationCity(silent = true)
            }
            refreshAllCities()
        }
    }

    fun checkCoarseLocationPermission(): Boolean {
        val ctx = getApplication<Application>()
        return ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _state.update { it.copy(hasLocationPermission = granted) }
        if (granted) {
            refreshCurrentDeviceLocationCity(silent = false)
        } else {
            showToast("Location skipped — search any city manually")
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshCurrentDeviceLocationCity(silent: Boolean = false) {
        if (!checkCoarseLocationPermission()) return
        viewModelScope.launch {
            val locCity = resolveBestDeviceCity()
            if (locCity == null) {
                if (!silent) showToast("Couldn't get device location — showing saved cities")
                return@launch
            }
            val currentList = _state.value.savedCities.filterNot { it.isCurrentLocation }
            val updated = listOf(locCity) + currentList
            _state.update { it.copy(savedCities = updated, activeCityIndex = 0) }
            prefsRepo.saveCities(updated)
            prefsRepo.saveActiveCityIndex(0)
            fetchSingleCity(locCity)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveBestDeviceCity(): SavedCity? = withContext(Dispatchers.IO) {
        try {
            val ctx = getApplication<Application>()
            val lm = ctx.getSystemService(LocationManager::class.java) ?: return@withContext null
            val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            var best: Location? = null
            for (provider in providers) {
                if (lm.isProviderEnabled(provider)) {
                    val candidate = runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
                    if (candidate != null && (best == null || candidate.time > best.time)) {
                        best = candidate
                    }
                }
            }
            if (best == null) return@withContext null

            var cityName = "Current Location"
            var admin = ""
            var country = ""
            runCatching {
                @Suppress("DEPRECATION")
                val addresses = Geocoder(ctx, Locale.getDefault()).getFromLocation(best.latitude, best.longitude, 1)
                val addr = addresses?.firstOrNull()
                if (addr != null) {
                    cityName = addr.locality ?: addr.subAdminArea ?: addr.adminArea ?: "Current Location"
                    admin = addr.adminArea.orEmpty()
                    country = addr.countryName.orEmpty()
                }
            }

            SavedCity(
                id = "current_location",
                name = cityName,
                adminRegion = admin,
                country = country,
                latitude = best.latitude,
                longitude = best.longitude,
                isCurrentLocation = true,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun refreshAllCities() {
        val cities = _state.value.savedCities
        if (cities.isEmpty()) return
        val model = _state.value.selectedEnsembleModel
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true, errorMessage = null) }
            val results = cities.map { city ->
                async {
                    city.id to runCatching { weatherRepo.fetchCityWeather(city, modelSource = model) }
                }
            }.awaitAll()

            val newMap = _state.value.cityWeatherMap.toMutableMap()
            var anySuccess = false
            var firstError: Throwable? = null
            results.forEach { (id, res) ->
                res.onSuccess { bundle ->
                    newMap[id] = bundle
                    anySuccess = true
                }.onFailure { err ->
                    if (firstError == null) firstError = err
                }
            }

            _state.update {
                it.copy(
                    cityWeatherMap = newMap,
                    isLoading = false,
                    isRefreshing = false,
                    errorMessage = if (!anySuccess) {
                        "Unable to reach weather service (${firstError?.localizedMessage ?: "network error"})."
                    } else {
                        null
                    },
                )
            }
            evaluateAndDispatchAlerts(newMap, dispatchNotifications = anySuccess)
        }
    }

    private fun fetchSingleCity(city: SavedCity) {
        val model = _state.value.selectedEnsembleModel
        viewModelScope.launch {
            runCatching { weatherRepo.fetchCityWeather(city, modelSource = model) }
                .onSuccess { bundle ->
                    val updatedMap = _state.value.cityWeatherMap + (city.id to bundle)
                    _state.update { current ->
                        current.copy(
                            cityWeatherMap = updatedMap,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    evaluateAndDispatchAlerts(updatedMap, dispatchNotifications = true)
                }
                .onFailure {
                    _state.update { it.copy(isLoading = false) }
                }
        }
    }

    fun selectCityIndex(index: Int) {
        val clamped = index.coerceIn(0, (_state.value.savedCities.size - 1).coerceAtLeast(0))
        if (clamped == _state.value.activeCityIndex) return
        _state.update {
            it.copy(
                activeCityIndex = clamped,
                selectedDayIndex = null,
                selectedMetricDetail = null,
            )
        }
        viewModelScope.launch { prefsRepo.saveActiveCityIndex(clamped) }
    }

    fun openCityList(open: Boolean) {
        _state.update {
            it.copy(
                isCityListOpen = open,
                searchQuery = if (!open) "" else it.searchQuery,
                searchResults = if (!open) emptyList() else it.searchResults,
            )
        }
    }

    fun updateCitySearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _state.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(280L)
            _state.update { it.copy(isSearching = true) }
            val results = runCatching { weatherRepo.searchCities(query) }.getOrDefault(emptyList())
            _state.update { it.copy(searchResults = results, isSearching = false) }
        }
    }

    fun addOrSelectCity(city: SavedCity) {
        val existingIdx = _state.value.savedCities.indexOfFirst {
            it.id == city.id || (
                it.name.equals(city.name, ignoreCase = true) &&
                    it.adminRegion.equals(city.adminRegion, ignoreCase = true) &&
                    it.country.equals(city.country, ignoreCase = true)
                )
        }
        if (existingIdx >= 0) {
            _state.update {
                it.copy(
                    activeCityIndex = existingIdx,
                    isCityListOpen = false,
                    searchQuery = "",
                    searchResults = emptyList(),
                )
            }
            viewModelScope.launch { prefsRepo.saveActiveCityIndex(existingIdx) }
            return
        }

        val updated = _state.value.savedCities + city
        val newIndex = updated.lastIndex
        _state.update {
            it.copy(
                savedCities = updated,
                activeCityIndex = newIndex,
                isCityListOpen = false,
                searchQuery = "",
                searchResults = emptyList(),
            )
        }
        viewModelScope.launch {
            prefsRepo.saveCities(updated)
            prefsRepo.saveActiveCityIndex(newIndex)
        }
        fetchSingleCity(city)
    }

    fun removeCity(city: SavedCity) {
        if (_state.value.savedCities.size <= 1) {
            showToast("Keep at least one city in your list")
            return
        }
        val updated = _state.value.savedCities.filterNot { it.id == city.id }
        val newActive = _state.value.activeCityIndex.coerceIn(0, updated.lastIndex)
        _state.update {
            it.copy(
                savedCities = updated,
                activeCityIndex = newActive,
            )
        }
        viewModelScope.launch {
            prefsRepo.saveCities(updated)
            prefsRepo.saveActiveCityIndex(newActive)
        }
    }

    fun toggleTemperatureUnit() {
        val nextTemp = if (_state.value.tempUnit == TempUnit.FAHRENHEIT) TempUnit.CELSIUS else TempUnit.FAHRENHEIT
        val nextSpeed = if (nextTemp == TempUnit.FAHRENHEIT) SpeedUnit.MPH else SpeedUnit.KMH
        _state.update { it.copy(tempUnit = nextTemp, speedUnit = nextSpeed) }
        viewModelScope.launch { prefsRepo.saveUnits(nextTemp, nextSpeed) }
        showToast("Units switched to ${nextTemp.symbol} · ${nextSpeed.label}")
    }

    // ---- Pure In-App Detail Sheets (Zero websites / external links!) ----

    fun openDayDetail(dayIndex: Int, initialMetric: DayChartMetric = DayChartMetric.TEMPERATURE) {
        _state.update {
            it.copy(
                selectedDayIndex = dayIndex.coerceIn(0, 9),
                selectedDayMetric = initialMetric,
                selectedMetricDetail = null,
            )
        }
    }

    fun selectDayInSheet(dayIndex: Int) {
        _state.update { it.copy(selectedDayIndex = dayIndex.coerceIn(0, 9)) }
    }

    fun selectDayChartMetric(metric: DayChartMetric) {
        _state.update { it.copy(selectedDayMetric = metric) }
    }

    fun closeDayDetail() {
        _state.update { it.copy(selectedDayIndex = null) }
    }

    fun openMetricDetail(metric: WeatherMetricType) {
        _state.update { it.copy(selectedMetricDetail = metric, selectedDayIndex = null) }
    }

    fun closeMetricDetail() {
        _state.update { it.copy(selectedMetricDetail = null) }
    }

    fun selectCertaintyFilter(filter: CertaintyFilter) {
        _state.update { it.copy(selectedCertaintyFilter = filter) }
    }

    fun selectEnsembleModel(model: EnsembleModelSource) {
        val currentState = _state.value
        val activeCity = currentState.activeCity
        val activeBundle = currentState.activeBundle
        _state.update { it.copy(selectedEnsembleModel = model) }
        if (activeCity == null || activeBundle == null) return

        val cacheKey = "${activeCity.id}_${model.name}"
        if (ensembleSpreadCache.containsKey(cacheKey)) {
            val cached = ensembleSpreadCache[cacheKey]
            val (enrichedDays, outlook) = ForecastCertaintyAnalyzer.enrichDaysAndBuildOutlook(
                days = activeBundle.dailyTenDays,
                ensemble = cached,
                modelSource = model,
            )
            _state.update { s ->
                s.copy(
                    cityWeatherMap = s.cityWeatherMap + (activeCity.id to activeBundle.copy(
                        dailyTenDays = enrichedDays,
                        outlook = outlook,
                    )),
                    isLoadingEnsembleModel = false,
                )
            }
            return
        }

        modelSwitchJob?.cancel()
        modelSwitchJob = viewModelScope.launch {
            _state.update { it.copy(isLoadingEnsembleModel = true) }
            val spread = weatherRepo.fetchEnsembleSpread(activeCity, model)
            ensembleSpreadCache[cacheKey] = spread
            // Guard against stale selection if user tapped another model while fetching
            if (_state.value.selectedEnsembleModel != model) return@launch
            val latestBundle = _state.value.cityWeatherMap[activeCity.id] ?: activeBundle
            val (enrichedDays, outlook) = ForecastCertaintyAnalyzer.enrichDaysAndBuildOutlook(
                days = latestBundle.dailyTenDays,
                ensemble = spread,
                modelSource = model,
            )
            _state.update { s ->
                s.copy(
                    cityWeatherMap = s.cityWeatherMap + (activeCity.id to latestBundle.copy(
                        dailyTenDays = enrichedDays,
                        outlook = outlook,
                    )),
                    isLoadingEnsembleModel = false,
                )
            }
        }
    }

    // ---- Severe Weather Alert Notifications ----

    fun refreshNotificationPermission() {
        val granted = SevereWeatherNotifier.hasNotificationPermission(getApplication())
        _state.update { it.copy(hasNotificationPermission = granted) }
        SevereWeatherScheduler.syncSchedule(getApplication(), _state.value.alertSettings.enabled && granted)
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        _state.update { it.copy(hasNotificationPermission = granted) }
        if (granted) {
            SevereWeatherScheduler.syncSchedule(getApplication(), _state.value.alertSettings.enabled)
            if (_state.value.alertSettings.enabled) {
                evaluateAndDispatchAlerts(_state.value.cityWeatherMap, dispatchNotifications = true)
            }
            showToast("Severe weather alerts enabled")
        } else {
            showToast("Notifications denied — enable in system settings for alerts")
        }
    }

    fun openAlertsSheet(open: Boolean) {
        if (open) {
            refreshNotificationPermission()
        }
        _state.update {
            it.copy(
                isAlertsSheetOpen = open,
                selectedDayIndex = if (open) null else it.selectedDayIndex,
                selectedMetricDetail = if (open) null else it.selectedMetricDetail,
            )
        }
    }

    fun setAlertsEnabled(enabled: Boolean) {
        _state.update { it.copy(alertSettings = it.alertSettings.copy(enabled = enabled)) }
        viewModelScope.launch {
            prefsRepo.saveAlertEnabled(enabled)
            SevereWeatherScheduler.syncSchedule(getApplication(), enabled)
            if (enabled) {
                evaluateAndDispatchAlerts(_state.value.cityWeatherMap, dispatchNotifications = true)
            }
        }
    }

    fun toggleCityAlertMuted(cityId: String) {
        val currentMuted = _state.value.alertSettings.mutedCityIds
        val updatedMuted = if (cityId in currentMuted) currentMuted - cityId else currentMuted + cityId
        _state.update { it.copy(alertSettings = it.alertSettings.copy(mutedCityIds = updatedMuted)) }
        viewModelScope.launch {
            prefsRepo.saveMutedAlertCities(updatedMuted)
            evaluateAndDispatchAlerts(_state.value.cityWeatherMap, dispatchNotifications = false)
        }
    }

    fun toggleAlertCategory(category: SevereAlertCategory) {
        val current = _state.value.alertSettings.enabledCategories
        val updated = if (category in current) current - category else current + category
        if (updated.isEmpty()) {
            showToast("Keep at least one alert type selected")
            return
        }
        _state.update { it.copy(alertSettings = it.alertSettings.copy(enabledCategories = updated)) }
        viewModelScope.launch {
            prefsRepo.saveEnabledAlertCategories(updated)
            evaluateAndDispatchAlerts(_state.value.cityWeatherMap, dispatchNotifications = false)
        }
    }

    fun checkAlertsNow() {
        refreshAllCities()
        if (_state.value.hasNotificationPermission && _state.value.alertSettings.enabled) {
            SevereWeatherScheduler.triggerImmediateCheck(getApplication())
            showToast("Checking saved cities for severe weather…")
        } else {
            showToast("Refreshed active alerts in app")
        }
    }

    fun sendTestAlertNotification() {
        val ctx = getApplication<Application>()
        val city = _state.value.activeCity ?: _state.value.savedCities.firstOrNull()
        val testAlert = SevereWeatherEvaluator.buildTestAlert(
            cityId = city?.id ?: "test_city",
            cityName = city?.name ?: "Your City",
        )
        val posted = SevereWeatherNotifier.postAlert(ctx, testAlert)
        showToast(
            if (posted) "Test alert sent for ${testAlert.cityName}"
            else "Allow notification permission to receive alerts"
        )
    }

    fun selectCityById(cityId: String) {
        val idx = _state.value.savedCities.indexOfFirst { it.id == cityId }
        if (idx >= 0) {
            _state.update {
                it.copy(
                    activeCityIndex = idx,
                    isAlertsSheetOpen = false,
                    isCityListOpen = false,
                    selectedDayIndex = null,
                    selectedMetricDetail = null,
                )
            }
            viewModelScope.launch { prefsRepo.saveActiveCityIndex(idx) }
        }
    }

    private fun evaluateAndDispatchAlerts(
        bundlesByCityId: Map<String, CityWeatherBundle>,
        dispatchNotifications: Boolean,
    ) {
        val current = _state.value
        val settings = current.alertSettings
        val now = System.currentTimeMillis()
        val alertMap = mutableMapOf<String, List<SevereWeatherAlert>>()
        var totalAlerts = 0

        current.savedCities.forEach { city ->
            if (city.id in settings.mutedCityIds) return@forEach
            val bundle = bundlesByCityId[city.id] ?: return@forEach
            val alerts = SevereWeatherEvaluator.evaluate(
                bundle = bundle,
                enabledCategories = settings.enabledCategories,
                tempUnit = current.tempUnit,
                speedUnit = current.speedUnit,
                nowMillis = now,
            )
            if (alerts.isNotEmpty()) {
                alertMap[city.id] = alerts
                totalAlerts += alerts.size
            }
        }

        _state.update {
            it.copy(
                activeCityAlerts = alertMap,
                alertSettings = it.alertSettings.copy(
                    lastCheckedMillis = now,
                    lastAlertCount = totalAlerts,
                ),
            )
        }

        viewModelScope.launch {
            prefsRepo.saveLastAlertCheck(now, totalAlerts)
            if (dispatchNotifications && settings.enabled && SevereWeatherNotifier.hasNotificationPermission(getApplication())) {
                val cooldowns = prefsRepo.readCooldownMap().toMutableMap()
                var postedAny = false
                alertMap.values.flatten().forEach { alert ->
                    val lastSent = cooldowns[alert.signature] ?: 0L
                    if (now - lastSent >= WeatherPreferencesRepository.ALERT_COOLDOWN_MS) {
                        if (SevereWeatherNotifier.postAlert(getApplication(), alert)) {
                            cooldowns[alert.signature] = now
                            postedAny = true
                        }
                    }
                }
                if (postedAny) {
                    prefsRepo.writeCooldownMap(cooldowns)
                }
            }
        }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2400L)
            _state.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }
}
