package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AirportCameraFeed
import com.example.data.model.CameraStreamStatus
import com.example.data.model.CameraViewZone
import com.example.data.model.FlightCameraRelation
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.LiveDirectoryStatusFilter
import com.example.data.model.LiveNavigationSection
import com.example.data.repository.LiveCameraRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LiveVideoUiState(
    val allCameras: List<AirportCameraFeed> = emptyList(),
    val filteredCameras: List<AirportCameraFeed> = emptyList(),
    val selectedCamera: AirportCameraFeed? = null,
    val activeSection: LiveNavigationSection = LiveNavigationSection.AIRPORT_LIVE,
    val searchQuery: String = "",
    val statusFilter: LiveDirectoryStatusFilter = LiveDirectoryStatusFilter.ALL,
    val zoneFilter: CameraViewZone? = null,
    val isLoadingDirectory: Boolean = true,
    val isVerifyingCamera: Boolean = false,
    val directoryWarning: String? = null,
    val showConfigureStreamDialog: Boolean = false,
    val configureError: String? = null,
    val bandwidthSaverEnabled: Boolean = false
)

class LiveVideoViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepository = UserPreferencesRepository(application)
    private val repository = LiveCameraRepository(prefsRepository)

    private val _uiState = MutableStateFlow(LiveVideoUiState())
    val uiState: StateFlow<LiveVideoUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            loadDirectoryInternal()
        }
    }

    fun refreshDirectory() {
        viewModelScope.launch(Dispatchers.IO) {
            loadDirectoryInternal()
        }
    }

    private suspend fun loadDirectoryInternal() {
        _uiState.update { it.copy(isLoadingDirectory = true, directoryWarning = null) }
        val prefs = prefsRepository.preferencesFlow.first()

        // Emit curated international directory immediately so UI renders without waiting on FAA DNS/TLS
        val curatedFast = LiveCameraRepository.curatedInternationalCatalog()
        _uiState.update { current ->
            if (current.allCameras.isNotEmpty()) current
            else {
                val nextSelected = current.selectedCamera ?: curatedFast.firstOrNull()
                current.copy(
                    allCameras = curatedFast,
                    filteredCameras = filterCameras(
                        cameras = curatedFast,
                        section = current.activeSection,
                        query = current.searchQuery,
                        statusFilter = current.statusFilter,
                        zoneFilter = current.zoneFilter
                    ),
                    selectedCamera = nextSelected,
                    isLoadingDirectory = false
                )
            }
        }

        val result = repository.loadCameraDirectory(prefs.customCameraStreams)

        _uiState.update { current ->
            val list = result.cameras
            val prevSelectedId = current.selectedCamera?.id
            val nextSelected = list.firstOrNull { it.id == prevSelectedId }
                ?: list.firstOrNull { it.status == CameraStreamStatus.OPERATIONAL }
                ?: list.firstOrNull()
            current.copy(
                allCameras = list,
                filteredCameras = filterCameras(
                    cameras = list,
                    section = current.activeSection,
                    query = current.searchQuery,
                    statusFilter = current.statusFilter,
                    zoneFilter = current.zoneFilter
                ),
                selectedCamera = nextSelected,
                isLoadingDirectory = false,
                directoryWarning = result.warningMessage
            )
        }

        // Automatically verify the initial selected camera if it has a live FAA site or stream URL
        val initialCam = _uiState.value.selectedCamera
        if (initialCam != null && (initialCam.faaSiteId != null || initialCam.streamUrl != null)) {
            verifyCamera(initialCam)
        }
    }

    fun selectSection(section: LiveNavigationSection) {
        if (section == LiveNavigationSection.FLIGHT_RADAR) return
        _uiState.update { current ->
            val filtered = filterCameras(
                cameras = current.allCameras,
                section = section,
                query = current.searchQuery,
                statusFilter = current.statusFilter,
                zoneFilter = current.zoneFilter
            )
            val nextSelected = if (current.selectedCamera != null && filtered.any { it.id == current.selectedCamera.id }) {
                current.selectedCamera
            } else {
                filtered.firstOrNull() ?: current.selectedCamera
            }
            current.copy(
                activeSection = section,
                filteredCameras = filtered,
                selectedCamera = nextSelected
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredCameras = filterCameras(
                    cameras = current.allCameras,
                    section = current.activeSection,
                    query = query,
                    statusFilter = current.statusFilter,
                    zoneFilter = current.zoneFilter
                )
            )
        }
    }

    fun setStatusFilter(filter: LiveDirectoryStatusFilter) {
        _uiState.update { current ->
            current.copy(
                statusFilter = filter,
                filteredCameras = filterCameras(
                    cameras = current.allCameras,
                    section = current.activeSection,
                    query = current.searchQuery,
                    statusFilter = filter,
                    zoneFilter = current.zoneFilter
                )
            )
        }
    }

    fun setZoneFilter(zone: CameraViewZone?) {
        _uiState.update { current ->
            current.copy(
                zoneFilter = zone,
                filteredCameras = filterCameras(
                    cameras = current.allCameras,
                    section = current.activeSection,
                    query = current.searchQuery,
                    statusFilter = current.statusFilter,
                    zoneFilter = zone
                )
            )
        }
    }

    fun toggleBandwidthSaver() {
        _uiState.update { it.copy(bandwidthSaverEnabled = !it.bandwidthSaverEnabled) }
    }

    fun selectCamera(camera: AirportCameraFeed, switchToAirportLiveIfTakeoffHidden: Boolean = false) {
        _uiState.update { current ->
            val nextSection = when {
                current.activeSection == LiveNavigationSection.FLIGHT_RADAR -> LiveNavigationSection.AIRPORT_LIVE
                switchToAirportLiveIfTakeoffHidden &&
                    current.activeSection == LiveNavigationSection.TAKEOFF_LIVE &&
                    !camera.matchesSection(LiveNavigationSection.TAKEOFF_LIVE) -> LiveNavigationSection.AIRPORT_LIVE
                else -> current.activeSection
            }
            current.copy(
                selectedCamera = camera,
                activeSection = nextSection,
                filteredCameras = filterCameras(
                    cameras = current.allCameras,
                    section = nextSection,
                    query = current.searchQuery,
                    statusFilter = current.statusFilter,
                    zoneFilter = current.zoneFilter
                )
            )
        }
        verifyCamera(camera)
    }

    fun verifySelectedCamera() {
        val cam = _uiState.value.selectedCamera ?: return
        verifyCamera(cam)
    }

    private fun verifyCamera(camera: AirportCameraFeed) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { current ->
                val verifying = camera.copy(status = CameraStreamStatus.VERIFYING)
                val updatedList = current.allCameras.map { if (it.id == camera.id) verifying else it }
                current.copy(
                    allCameras = updatedList,
                    filteredCameras = filterCameras(
                        cameras = updatedList,
                        section = current.activeSection,
                        query = current.searchQuery,
                        statusFilter = current.statusFilter,
                        zoneFilter = current.zoneFilter
                    ),
                    selectedCamera = if (current.selectedCamera?.id == camera.id) verifying else current.selectedCamera,
                    isVerifyingCamera = true
                )
            }

            val verified = repository.verifyAndRefreshCamera(camera)
            _uiState.update { current ->
                val updatedList = current.allCameras.map { if (it.id == verified.id) verified else it }
                current.copy(
                    allCameras = updatedList,
                    filteredCameras = filterCameras(
                        cameras = updatedList,
                        section = current.activeSection,
                        query = current.searchQuery,
                        statusFilter = current.statusFilter,
                        zoneFilter = current.zoneFilter
                    ),
                    selectedCamera = if (current.selectedCamera?.id == verified.id) verified else current.selectedCamera,
                    isVerifyingCamera = false
                )
            }
        }
    }

    fun openConfigureStreamDialog() {
        _uiState.update { it.copy(showConfigureStreamDialog = true, configureError = null) }
    }

    fun dismissConfigureStreamDialog() {
        _uiState.update { it.copy(showConfigureStreamDialog = false, configureError = null) }
    }

    fun saveCustomStreamUrl(rawUrl: String) {
        val target = _uiState.value.selectedCamera ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.saveCustomStreamUrl(target.id, rawUrl)
            result.fold(
                onSuccess = { validUrl ->
                    _uiState.update { it.copy(showConfigureStreamDialog = false, configureError = null) }
                    val updatedCam = target.copy(
                        streamUrl = validUrl,
                        status = CameraStreamStatus.OPERATIONAL,
                        isUserConfigured = true
                    )
                    verifyCamera(updatedCam)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(configureError = err.message ?: "Invalid stream URL")
                    }
                }
            )
        }
    }

    fun clearCustomStreamUrl() {
        val target = _uiState.value.selectedCamera ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearCustomStreamUrl(target.id)
            _uiState.update { it.copy(showConfigureStreamDialog = false, configureError = null) }
            refreshDirectory()
        }
    }

    fun findRelatedCameras(
        flight: FlightState?,
        route: FlightRouteItinerary?,
        maxRangeNm: Double = 220.0
    ): List<FlightCameraRelation> {
        if (flight == null) return emptyList()
        return matchCamerasForFlight(
            allCameras = _uiState.value.allCameras,
            flight = flight,
            route = route,
            maxRangeNm = maxRangeNm
        )
    }

    private fun filterCameras(
        cameras: List<AirportCameraFeed>,
        section: LiveNavigationSection,
        query: String,
        statusFilter: LiveDirectoryStatusFilter,
        zoneFilter: CameraViewZone?
    ): List<AirportCameraFeed> {
        return cameras.filter { cam ->
            cam.matchesSection(section) &&
                cam.matchesStatusFilter(statusFilter) &&
                (zoneFilter == null || cam.viewZone == zoneFilter) &&
                cam.matchesSearch(query)
        }
    }

    companion object {
        /**
         * Matches airport cameras to a flight using verified route waypoints (Origin/Stopover/Destination)
         * or physical proximity, without ever claiming a camera is filming the aircraft unless proven.
         */
        fun matchCamerasForFlight(
            allCameras: List<AirportCameraFeed>,
            flight: FlightState,
            route: FlightRouteItinerary?,
            maxRangeNm: Double = 220.0
        ): List<FlightCameraRelation> {
            val added = linkedMapOf<String, FlightCameraRelation>()

            fun addWaypointMatch(icao: String, iata: String, rolePrefix: String) {
                if (icao.isBlank() && iata.isBlank()) return
                allCameras.filter { cam ->
                    (icao.isNotBlank() && cam.icaoCode.equals(icao, ignoreCase = true)) ||
                        (iata.isNotBlank() && cam.iataCode.equals(iata, ignoreCase = true))
                }.forEach { cam ->
                    if (!added.containsKey(cam.id)) {
                        val dist = cam.distanceNmTo(flight.latitude, flight.longitude)
                        added[cam.id] = FlightCameraRelation(
                            camera = cam,
                            distanceNm = dist,
                            relationLabel = "$rolePrefix (${cam.iataCode.ifBlank { cam.icaoCode }})",
                            isVerifiedFilmingFlight = false
                        )
                    }
                }
            }

            route?.origin?.let { addWaypointMatch(it.icaoCode, it.iataCode, "Origin Airport") }
            route?.stopovers?.forEach { stop -> addWaypointMatch(stop.icaoCode, stop.iataCode, "Stopover Airport") }
            route?.destination?.let { addWaypointMatch(it.icaoCode, it.iataCode, "Destination Airport") }

            allCameras
                .map { cam -> cam to cam.distanceNmTo(flight.latitude, flight.longitude) }
                .filter { (_, dist) -> dist <= maxRangeNm }
                .sortedBy { (_, dist) -> dist }
                .forEach { (cam, dist) ->
                    if (!added.containsKey(cam.id)) {
                        val label = if (dist <= 15.0 && (flight.onGround || (flight.altitudeFeet ?: 99_999) < 4000)) {
                            "In Airport Vicinity (<15 NM)"
                        } else {
                            "Nearby Airfield"
                        }
                        added[cam.id] = FlightCameraRelation(
                            camera = cam,
                            distanceNm = dist,
                            relationLabel = label,
                            isVerifiedFilmingFlight = false
                        )
                    }
                }

            return added.values
                .sortedWith(
                    compareByDescending<FlightCameraRelation> { it.camera.status == CameraStreamStatus.OPERATIONAL }
                        .thenBy { it.distanceNm }
                )
                .take(5)
        }
    }
}
