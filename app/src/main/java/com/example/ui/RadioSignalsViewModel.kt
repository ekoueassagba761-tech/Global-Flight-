package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.RadioLegalStatus
import com.example.data.model.VhfChannelType
import com.example.data.model.VhfRadioChannel
import com.example.data.repository.RouteAndRadioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RadioSignalsUiState(
    val allChannels: List<VhfRadioChannel> = emptyList(),
    val filteredChannels: List<VhfRadioChannel> = emptyList(),
    val selectedChannel: VhfRadioChannel? = null,
    val searchQuery: String = "",
    val typeFilter: VhfChannelType = VhfChannelType.ALL,
    val isVerifyingChannel: Boolean = false,
    val showConfigureDialog: Boolean = false,
    val configureError: String? = null
)

class RadioSignalsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepository = UserPreferencesRepository(application)
    private val repository = RouteAndRadioRepository(prefsRepository)

    private val _uiState = MutableStateFlow(RadioSignalsUiState())
    val uiState: StateFlow<RadioSignalsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val initial = repository.loadRadioDirectory(emptyMap())
            _uiState.update { current ->
                if (current.allChannels.isNotEmpty()) current
                else current.copy(
                    allChannels = initial,
                    filteredChannels = initial,
                    selectedChannel = initial.firstOrNull { ch -> ch.airportIata == "JFK" } ?: initial.firstOrNull()
                )
            }
            prefsRepository.preferencesFlow.collectLatest { prefs ->
                val updatedList = repository.loadRadioDirectory(prefs.customRadioStreams)
                _uiState.update { current ->
                    val nextSelected = current.selectedChannel?.let { sel ->
                        updatedList.firstOrNull { it.id == sel.id }
                    } ?: updatedList.firstOrNull { ch -> ch.airportIata == "JFK" } ?: updatedList.firstOrNull()
                    current.copy(
                        allChannels = updatedList,
                        filteredChannels = applyFilters(updatedList, current.searchQuery, current.typeFilter),
                        selectedChannel = nextSelected
                    )
                }
            }
        }
    }

    fun selectChannel(channel: VhfRadioChannel) {
        _uiState.update { it.copy(selectedChannel = channel) }
        if (!channel.streamUrl.isNullOrBlank()) {
            verifySelectedChannel()
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredChannels = applyFilters(current.allChannels, query, current.typeFilter)
            )
        }
    }

    fun setTypeFilter(type: VhfChannelType) {
        _uiState.update { current ->
            current.copy(
                typeFilter = type,
                filteredChannels = applyFilters(current.allChannels, current.searchQuery, type)
            )
        }
    }

    fun filterByAirportCode(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        _uiState.update { current ->
            val filtered = applyFilters(current.allChannels, clean, VhfChannelType.ALL)
            current.copy(
                searchQuery = clean,
                typeFilter = VhfChannelType.ALL,
                filteredChannels = filtered,
                selectedChannel = filtered.firstOrNull() ?: current.selectedChannel
            )
        }
    }

    fun verifySelectedChannel() {
        val target = _uiState.value.selectedChannel ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isVerifyingChannel = true,
                    selectedChannel = target.copy(legalStatus = RadioLegalStatus.VERIFYING)
                )
            }
            val verified = repository.verifyRadioChannel(target)
            _uiState.update { current ->
                val updatedAll = current.allChannels.map { if (it.id == verified.id) verified else it }
                current.copy(
                    allChannels = updatedAll,
                    filteredChannels = applyFilters(updatedAll, current.searchQuery, current.typeFilter),
                    selectedChannel = if (current.selectedChannel?.id == verified.id) verified else current.selectedChannel,
                    isVerifyingChannel = false
                )
            }
        }
    }

    fun openConfigureDialog() {
        _uiState.update { it.copy(showConfigureDialog = true, configureError = null) }
    }

    fun dismissConfigureDialog() {
        _uiState.update { it.copy(showConfigureDialog = false, configureError = null) }
    }

    fun saveCustomRadioStreamUrl(rawUrl: String) {
        val selected = _uiState.value.selectedChannel ?: return
        viewModelScope.launch {
            val result = repository.saveCustomRadioStreamUrl(selected.id, rawUrl)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(showConfigureDialog = false, configureError = null) }
                    verifySelectedChannel()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(configureError = err.message ?: "Invalid HTTPS audio stream URL") }
                }
            )
        }
    }

    fun clearCustomRadioStreamUrl() {
        val selected = _uiState.value.selectedChannel ?: return
        viewModelScope.launch {
            repository.clearCustomRadioStreamUrl(selected.id)
            _uiState.update { it.copy(showConfigureDialog = false, configureError = null) }
        }
    }

    fun findRelatedChannels(
        flight: FlightState?,
        route: FlightRouteItinerary?
    ): List<Pair<VhfRadioChannel, String>> {
        val all = _uiState.value.allChannels
        if (flight == null) return emptyList()

        val results = mutableListOf<Pair<VhfRadioChannel, String>>()
        val addedIds = mutableSetOf<String>()

        fun addWaypointChannels(icao: String, iata: String, roleLabel: String) {
            if (icao.isBlank() && iata.isBlank()) return
            all.filter { ch ->
                (icao.isNotBlank() && ch.airportIcao.equals(icao, ignoreCase = true)) ||
                    (iata.isNotBlank() && ch.airportIata.equals(iata, ignoreCase = true))
            }.take(2).forEach { ch ->
                if (addedIds.add(ch.id)) {
                    results += ch to roleLabel
                }
            }
        }

        route?.origin?.let { addWaypointChannels(it.icaoCode, it.iataCode, "Origin") }
        route?.stopovers?.forEach { stop -> addWaypointChannels(stop.icaoCode, stop.iataCode, "Stopover") }
        route?.destination?.let { addWaypointChannels(it.icaoCode, it.iataCode, "Destination") }

        // Nearest sector VHF channels within 300 NM
        all.filter { it.channelType != VhfChannelType.EMERGENCY_GUARD }
            .map { it to it.distanceNmTo(flight.latitude, flight.longitude) }
            .filter { it.second <= 300.0 }
            .sortedBy { it.second }
            .take(3)
            .forEach { (ch, distNm) ->
                if (addedIds.add(ch.id)) {
                    results += ch to "${distNm.toInt()} NM"
                }
            }

        if (flight.isEmergencySquawk) {
            all.firstOrNull { it.channelType == VhfChannelType.EMERGENCY_GUARD }?.let { guard ->
                if (addedIds.add(guard.id)) {
                    results.add(0, guard to "GUARD 121.5")
                }
            }
        }

        return results.take(5)
    }

    private fun applyFilters(
        channels: List<VhfRadioChannel>,
        query: String,
        typeFilter: VhfChannelType
    ): List<VhfRadioChannel> {
        return channels.filter { it.matchesSearch(query) && it.matchesTypeFilter(typeFilter) }
    }
}
