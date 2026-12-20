package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FlightDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.AirspaceHub
import com.example.data.model.FlightFilter
import com.example.data.model.FlightPhase
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightSort
import com.example.data.model.FlightState
import com.example.data.model.RadarFilterCriteria
import com.example.data.model.RealTimeFlightKinematics
import com.example.data.model.TextSizePreset
import com.example.data.model.UnitSystem
import com.example.data.model.extractAirlinePrefix
import com.example.data.repository.AircraftPhotoRepository
import com.example.data.repository.AirspaceApiException
import com.example.data.repository.FlightRepository
import com.example.data.repository.RouteAndRadioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RadarFocusTarget(
    val latitude: Double,
    val longitude: Double,
    val zoom: Float,
    val requestId: Long = System.currentTimeMillis()
)

data class AirspaceStats(
    val totalCount: Int = 0,
    val airborneCount: Int = 0,
    val groundedCount: Int = 0,
    val avgAltitudeMeters: Double = 0.0,
    val avgSpeedMps: Double = 0.0,
    val emergencyCount: Int = 0,
    val militaryCount: Int = 0,
    val altitudeBands: List<Pair<String, Int>> = emptyList(),
    val topCountries: List<Pair<String, Int>> = emptyList()
)

data class FlightTrackerUiState(
    val flights: List<FlightState> = emptyList(),
    val radarFlights: List<FlightState> = emptyList(),
    val filteredFlights: List<FlightState> = emptyList(),
    val radarFilter: RadarFilterCriteria = RadarFilterCriteria(),
    val showRadarFilterSheet: Boolean = false,
    val topRadarAirlines: List<Pair<String, Int>> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val warningMessage: String? = null,
    val sourceSummary: String = "",
    val lastUpdatedMs: Long = 0L,
    val countdownSec: Int = 15,
    val nextIntervalSec: Int = 15,
    val selectedHub: AirspaceHub = AirspaceHub.EUROPE,
    val customNearbyLat: Double? = null,
    val customNearbyLon: Double? = null,
    val regionalRangeNm: Int = 250,
    val showRadarVectors: Boolean = true,
    val showVerticalProfile: Boolean = true,
    val selectedFlight: FlightState? = null,
    val selectedRoute: FlightRouteItinerary? = null,
    val isResolvingRoute: Boolean = false,
    val showDetailSheet: Boolean = false,
    val isEnrichingSelected: Boolean = false,
    val searchQuery: String = "",
    val selectedFilter: FlightFilter = FlightFilter.ALL,
    val selectedSort: FlightSort = FlightSort.ALTITUDE_DESC,
    val liveSearchResults: List<FlightState> = emptyList(),
    val isSearchingLive: Boolean = false,
    val liveSearchPerformed: Boolean = false,
    val liveSearchError: String? = null,
    val isRefreshingWatchlist: Boolean = false,
    val watchlistStatusMessage: String? = null,
    val emergencyFlights: List<FlightState> = emptyList(),
    val radarFocusTarget: RadarFocusTarget? = null,
    val stats: AirspaceStats = AirspaceStats(),
    val showWeatherOverlay: Boolean = false
)

class FlightTrackerViewModel(application: Application) : AndroidViewModel(application) {

    private val database by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        FlightDatabase.getInstance(application)
    }
    private val repository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        FlightRepository(database.flightDao())
    }
    private val prefsRepository = UserPreferencesRepository(application)
    private val routeRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        RouteAndRadioRepository(prefsRepository)
    }
    private val photoRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AircraftPhotoRepository()
    }

    private val _uiState = MutableStateFlow(FlightTrackerUiState())
    val uiState: StateFlow<FlightTrackerUiState> = _uiState.asStateFlow()

    val aircraftPhotos: StateFlow<Map<String, AircraftPhotoLookupState>> = photoRepository.photosFlow

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferencesFlow
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    val pinnedFlights: StateFlow<List<FlightState>> = repository.pinnedFlights
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val recentFlights: StateFlow<List<FlightState>> = repository.recentFlights
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val pinnedIds: StateFlow<Set<String>> = repository.pinnedIds
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    private var autoRefreshJob: Job? = null
    private var fetchJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            delay(150L)
            val savedPrefs = prefsRepository.preferencesFlow.first()
            _uiState.update {
                it.copy(
                    selectedHub = savedPrefs.selectedHub,
                    radarFocusTarget = RadarFocusTarget(
                        latitude = savedPrefs.selectedHub.centerLat,
                        longitude = savedPrefs.selectedHub.centerLon,
                        zoom = savedPrefs.selectedHub.zoomHint
                    )
                )
            }
            refreshAirspace(isInitial = true)
            startAutoRefreshLoop()
        }
    }

    private fun startAutoRefreshLoop() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(1000L)
                val autoEnabled = preferences.value.autoRefreshEnabled
                if (!autoEnabled) {
                    val base = _uiState.value.nextIntervalSec
                    _uiState.update { it.copy(countdownSec = base) }
                    continue
                }
                val currentRemaining = _uiState.value.countdownSec - 1
                if (currentRemaining <= 0) {
                    val resetInterval = _uiState.value.nextIntervalSec
                    _uiState.update { it.copy(countdownSec = resetInterval) }
                    refreshAirspace(isInitial = false)
                } else {
                    _uiState.update { it.copy(countdownSec = currentRemaining) }
                }
            }
        }
    }

    fun selectHub(hub: AirspaceHub, lat: Double? = null, lon: Double? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            prefsRepository.setSelectedHub(hub)
        }
        val targetLat = lat ?: hub.centerLat
        val targetLon = lon ?: hub.centerLon
        val isRegional = hub != AirspaceHub.GLOBAL &&
            hub != AirspaceHub.MILITARY &&
            hub != AirspaceHub.EMERGENCY
        val targetZoom = if (isRegional) {
            RealTimeFlightKinematics.zoomForRegionalRangeNm(_uiState.value.regionalRangeNm)
        } else {
            hub.zoomHint
        }
        _uiState.update {
            it.copy(
                selectedHub = hub,
                customNearbyLat = lat ?: it.customNearbyLat,
                customNearbyLon = lon ?: it.customNearbyLon,
                radarFocusTarget = RadarFocusTarget(
                    latitude = targetLat,
                    longitude = targetLon,
                    zoom = targetZoom
                ),
                countdownSec = 15
            )
        }
        refreshAirspace(isInitial = _uiState.value.flights.isEmpty())
    }

    fun setRegionalRangeNm(rangeNm: Int) {
        val clamped = rangeNm.coerceIn(50, 250)
        _uiState.update { state ->
            val anchorLat = if (state.selectedHub == AirspaceHub.NEARBY) {
                state.customNearbyLat ?: state.selectedHub.centerLat
            } else {
                state.selectedHub.centerLat
            }
            val anchorLon = if (state.selectedHub == AirspaceHub.NEARBY) {
                state.customNearbyLon ?: state.selectedHub.centerLon
            } else {
                state.selectedHub.centerLon
            }
            state.copy(
                regionalRangeNm = clamped,
                radarFocusTarget = RadarFocusTarget(
                    latitude = anchorLat,
                    longitude = anchorLon,
                    zoom = RealTimeFlightKinematics.zoomForRegionalRangeNm(clamped)
                )
            )
        }
    }

    fun toggleRadarVectors() {
        _uiState.update { it.copy(showRadarVectors = !it.showRadarVectors) }
    }

    fun toggleVerticalProfile() {
        _uiState.update { it.copy(showVerticalProfile = !it.showVerticalProfile) }
    }

    fun refreshAirspace(isInitial: Boolean = false) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch(Dispatchers.IO) {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isLoading = isInitial && it.flights.isEmpty(),
                    isRefreshing = !isInitial || it.flights.isNotEmpty(),
                    errorMessage = null
                )
            }
            val result = repository.fetchAirspace(
                hub = state.selectedHub,
                customLat = state.customNearbyLat,
                customLon = state.customNearbyLon
            )
            result.fold(
                onSuccess = { fetched ->
                    val snapshot = _uiState.value
                    val computed = withContext(Dispatchers.Default) {
                        val nextFlights = fetched.flights
                        val nextRadarFlights = nextFlights.filter { snapshot.radarFilter.matches(it) }
                        val filtered = applyFilterAndSort(
                            flights = nextFlights,
                            query = snapshot.searchQuery,
                            filter = snapshot.selectedFilter,
                            sort = snapshot.selectedSort
                        )
                        val airlines = computeTopAirlines(nextFlights)
                        val emergencies = nextFlights.filter { it.isEmergencySquawk }
                        val stats = computeStats(nextFlights)
                        ComputedAirspace(nextRadarFlights, filtered, airlines, emergencies, stats)
                    }
                    val currentSelectedId = _uiState.value.selectedFlight?.icao24
                    val updatedSelected = currentSelectedId?.let { id ->
                        fetched.flights.firstOrNull { it.icao24.equals(id, ignoreCase = true) }
                            ?: _uiState.value.selectedFlight
                    }
                    val interval = fetched.recommendedIntervalSec.coerceIn(15, 120)
                    _uiState.update { current ->
                        current.copy(
                            flights = fetched.flights,
                            radarFlights = computed.radarFlights,
                            filteredFlights = computed.filteredFlights,
                            topRadarAirlines = computed.topAirlines,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            warningMessage = fetched.warningMessage,
                            sourceSummary = fetched.sourceSummary,
                            lastUpdatedMs = fetched.fetchedAtMs,
                            countdownSec = interval,
                            nextIntervalSec = interval,
                            selectedFlight = updatedSelected,
                            emergencyFlights = computed.emergencies,
                            stats = computed.stats
                        )
                    }
                },
                onFailure = { error ->
                    val apiEx = error as? AirspaceApiException
                    val retrySec = (apiEx?.retryAfterSec ?: 30).coerceIn(15, 180)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.message ?: "Unable to connect to ADS-B network",
                            warningMessage = if (it.flights.isNotEmpty()) {
                                error.message ?: "Feed refresh failed — showing last received positions"
                            } else null,
                            countdownSec = retrySec,
                            nextIntervalSec = retrySec
                        )
                    }
                }
            )
        }
    }

    private data class ComputedAirspace(
        val radarFlights: List<FlightState>,
        val filteredFlights: List<FlightState>,
        val topAirlines: List<Pair<String, Int>>,
        val emergencies: List<FlightState>,
        val stats: AirspaceStats
    )

    fun dismissWarningBanner() {
        _uiState.update { it.copy(warningMessage = null) }
    }

    fun openRadarFilterSheet() {
        _uiState.update { it.copy(showRadarFilterSheet = true) }
    }

    fun dismissRadarFilterSheet() {
        _uiState.update { it.copy(showRadarFilterSheet = false) }
    }

    fun applyRadarFilter(criteria: RadarFilterCriteria) {
        _uiState.update { current ->
            val filteredRadar = current.flights.filter { criteria.matches(it) }
            val keepSelected = current.selectedFlight?.let { sel ->
                current.showDetailSheet || criteria.matches(sel)
            } ?: false
            current.copy(
                radarFilter = criteria,
                radarFlights = filteredRadar,
                showRadarFilterSheet = false,
                selectedFlight = if (keepSelected) current.selectedFlight else null
            )
        }
    }

    fun resetRadarFilters() {
        applyRadarFilter(RadarFilterCriteria())
    }

    fun selectFlight(flight: FlightState, openSheet: Boolean = true) {
        val isSameTarget = _uiState.value.selectedFlight?.icao24?.equals(flight.icao24, ignoreCase = true) == true
        _uiState.update {
            it.copy(
                selectedFlight = flight,
                selectedRoute = if (isSameTarget) it.selectedRoute else null,
                isResolvingRoute = true,
                showDetailSheet = openSheet,
                isEnrichingSelected = true
            )
        }
        viewModelScope.launch {
            photoRepository.fetchPhotoPriority(flight)
        }
        viewModelScope.launch {
            val enriched = repository.enrichOrRefreshFlight(flight)
            if (!enriched.registration.isNullOrBlank() && enriched.registration != flight.registration) {
                photoRepository.fetchPhotoPriority(enriched)
            }
            _uiState.update { current ->
                if (current.selectedFlight?.icao24?.equals(flight.icao24, ignoreCase = true) == true) {
                    val combinedTrail = if (current.selectedFlight.trail.size > enriched.trail.size) {
                        current.selectedFlight.trail
                    } else {
                        enriched.trail
                    }
                    current.copy(
                        selectedFlight = enriched.copy(trail = combinedTrail),
                        isEnrichingSelected = false
                    )
                } else {
                    current.copy(isEnrichingSelected = false)
                }
            }
        }
        viewModelScope.launch {
            val resolution = routeRepository.resolveFlightRouteAndTrack(flight)
            _uiState.update { current ->
                if (current.selectedFlight?.icao24?.equals(flight.icao24, ignoreCase = true) == true) {
                    val updatedFlight = if (resolution.trackPoints.size >= 2) {
                        current.selectedFlight.copy(
                            trail = (resolution.trackPoints + current.selectedFlight.trail).takeLast(45)
                        )
                    } else {
                        current.selectedFlight
                    }
                    current.copy(
                        selectedFlight = updatedFlight,
                        selectedRoute = resolution.itinerary,
                        isResolvingRoute = false
                    )
                } else {
                    current.copy(isResolvingRoute = false)
                }
            }
        }
    }

    fun requestAircraftPhoto(flight: FlightState) {
        viewModelScope.launch {
            photoRepository.ensurePhotoLoaded(flight)
        }
    }

    fun openSelectedFlightDetail() {
        _uiState.update { current ->
            if (current.selectedFlight != null) current.copy(showDetailSheet = true) else current
        }
    }

    fun dismissDetailSheet() {
        _uiState.update { it.copy(showDetailSheet = false) }
    }

    fun clearSelectedFlight() {
        _uiState.update {
            it.copy(
                selectedFlight = null,
                selectedRoute = null,
                isResolvingRoute = false,
                showDetailSheet = false,
                isEnrichingSelected = false
            )
        }
    }

    fun focusOnFlight(flight: FlightState) {
        _uiState.update {
            it.copy(
                selectedFlight = flight,
                showDetailSheet = false,
                radarFocusTarget = RadarFocusTarget(
                    latitude = flight.latitude,
                    longitude = flight.longitude,
                    zoom = 6.5f
                )
            )
        }
        viewModelScope.launch {
            photoRepository.fetchPhotoPriority(flight)
        }
    }

    fun focusOnCoordinates(latitude: Double, longitude: Double, zoom: Float = 5.2f) {
        _uiState.update {
            it.copy(
                showDetailSheet = false,
                radarFocusTarget = RadarFocusTarget(
                    latitude = latitude,
                    longitude = longitude,
                    zoom = zoom
                )
            )
        }
    }

    fun togglePin(flight: FlightState) {
        viewModelScope.launch {
            repository.togglePin(flight)
        }
    }

    fun removeCachedFlight(icao24: String) {
        viewModelScope.launch {
            repository.removeCachedFlight(icao24)
        }
    }

    fun refreshWatchlist() {
        val currentPinned = pinnedFlights.value
        if (currentPinned.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingWatchlist = true, watchlistStatusMessage = null) }
            val result = repository.refreshPinnedFlightsBatch(currentPinned)
            _uiState.update {
                result.fold(
                    onSuccess = { count ->
                        it.copy(
                            isRefreshingWatchlist = false,
                            watchlistStatusMessage = "Updated $count tracked flight(s)"
                        )
                    },
                    onFailure = { err ->
                        it.copy(
                            isRefreshingWatchlist = false,
                            watchlistStatusMessage = err.message ?: "Unable to refresh pinned flights"
                        )
                    }
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredFlights = applyFilterAndSort(
                    flights = current.flights,
                    query = query,
                    filter = current.selectedFilter,
                    sort = current.selectedSort
                ),
                liveSearchPerformed = if (query.isBlank()) false else current.liveSearchPerformed,
                liveSearchResults = if (query.isBlank()) emptyList() else current.liveSearchResults,
                liveSearchError = if (query.isBlank()) null else current.liveSearchError
            )
        }
    }

    fun triggerGlobalLiveSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.length < 2) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearchingLive = true,
                    liveSearchPerformed = true,
                    liveSearchError = null
                )
            }
            val result = repository.searchGlobalLive(query)
            _uiState.update {
                result.fold(
                    onSuccess = { flights ->
                        it.copy(
                            liveSearchResults = flights,
                            isSearchingLive = false,
                            liveSearchError = null
                        )
                    },
                    onFailure = { error ->
                        it.copy(
                            liveSearchResults = emptyList(),
                            isSearchingLive = false,
                            liveSearchError = error.message ?: "Global ADS-B search failed"
                        )
                    }
                )
            }
        }
    }

    fun setFilter(filter: FlightFilter) {
        _uiState.update { current ->
            current.copy(
                selectedFilter = filter,
                filteredFlights = applyFilterAndSort(
                    flights = current.flights,
                    query = current.searchQuery,
                    filter = filter,
                    sort = current.selectedSort
                )
            )
        }
    }

    fun setSort(sort: FlightSort) {
        _uiState.update { current ->
            current.copy(
                selectedSort = sort,
                filteredFlights = applyFilterAndSort(
                    flights = current.flights,
                    query = current.searchQuery,
                    filter = current.selectedFilter,
                    sort = sort
                )
            )
        }
    }

    fun setUnitSystem(units: UnitSystem) {
        viewModelScope.launch { prefsRepository.setUnitSystem(units) }
    }

    fun setAutoRefresh(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setAutoRefresh(enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setDarkTheme(enabled) }
    }

    fun setImmersiveFullscreen(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.setImmersiveFullscreen(enabled) }
    }

    fun setTextSizePreset(preset: TextSizePreset) {
        viewModelScope.launch { prefsRepository.setTextSizePreset(preset) }
    }

    fun toggleWeatherOverlay() {
        _uiState.update { it.copy(showWeatherOverlay = !it.showWeatherOverlay) }
    }

    private fun applyFilterAndSort(
        flights: List<FlightState>,
        query: String,
        filter: FlightFilter,
        sort: FlightSort
    ): List<FlightState> {
        val q = query.trim().lowercase()
        val filtered = flights.filter { f ->
            val matchesQuery = q.isEmpty() ||
                f.displayCallsign.lowercase().contains(q) ||
                f.icao24.lowercase().contains(q) ||
                f.originCountry.lowercase().contains(q) ||
                (f.registration?.lowercase()?.contains(q) == true) ||
                (f.aircraftTypeCode?.lowercase()?.contains(q) == true) ||
                (f.squawk?.contains(q) == true)

            val matchesFilter = when (filter) {
                FlightFilter.ALL -> true
                FlightFilter.AIRBORNE -> !f.onGround
                FlightFilter.HIGH_ALTITUDE -> (f.altitudeFeet ?: 0) >= 30_000
                FlightFilter.CLIMBING -> f.flightPhase == FlightPhase.CLIMBING
                FlightFilter.DESCENDING -> f.flightPhase == FlightPhase.DESCENDING || f.flightPhase == FlightPhase.APPROACH
                FlightFilter.MILITARY -> f.isMilitary
                FlightFilter.EMERGENCY -> f.isEmergencySquawk
            }
            matchesQuery && matchesFilter
        }

        return when (sort) {
            FlightSort.ALTITUDE_DESC -> filtered.sortedByDescending { it.altitudeMeters ?: -1.0 }
            FlightSort.SPEED_DESC -> filtered.sortedByDescending { it.velocityMps ?: -1.0 }
            FlightSort.CALLSIGN_ASC -> filtered.sortedBy { it.displayCallsign }
        }
    }

    private fun computeStats(flights: List<FlightState>): AirspaceStats {
        if (flights.isEmpty()) return AirspaceStats()
        val airborne = flights.filter { !it.onGround }
        val grounded = flights.size - airborne.size
        val avgAlt = airborne.mapNotNull { it.altitudeMeters }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val avgSpd = airborne.mapNotNull { it.velocityMps }.takeIf { it.isNotEmpty() }?.average() ?: 0.0

        val lowCount = airborne.count { (it.altitudeFeet ?: 0) < 10_000 }
        val midCount = airborne.count { (it.altitudeFeet ?: 0) in 10_000..27_999 }
        val cruiseCount = airborne.count { (it.altitudeFeet ?: 0) in 28_000..37_999 }
        val highCount = airborne.count { (it.altitudeFeet ?: 0) >= 38_000 }

        val bands = listOf(
            "GND" to grounded,
            "<10k ft" to lowCount,
            "10-28k" to midCount,
            "28-38k" to cruiseCount,
            "38k+ ft" to highCount
        )

        val countries = flights
            .groupingBy { it.originCountry.ifBlank { "International" } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        return AirspaceStats(
            totalCount = flights.size,
            airborneCount = airborne.size,
            groundedCount = grounded,
            avgAltitudeMeters = avgAlt,
            avgSpeedMps = avgSpd,
            emergencyCount = flights.count { it.isEmergencySquawk },
            militaryCount = flights.count { it.isMilitary },
            altitudeBands = bands,
            topCountries = countries
        )
    }

    private fun computeTopAirlines(flights: List<FlightState>): List<Pair<String, Int>> {
        return flights
            .mapNotNull { extractAirlinePrefix(it.displayCallsign) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key to it.value }
    }
}
