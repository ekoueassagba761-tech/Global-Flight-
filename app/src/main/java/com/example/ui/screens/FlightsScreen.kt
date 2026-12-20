package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.FlightFilter
import com.example.data.model.FlightSort
import com.example.data.model.FlightState
import com.example.data.model.UnitSystem
import com.example.data.model.VoiceRecognitionUiState
import com.example.data.model.sanitizeSearchToken
import com.example.data.repository.AircraftPhotoRepository
import com.example.ui.FlightTrackerUiState
import com.example.ui.components.FlightListCard
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.telemetryMonoMedium

@Composable
fun FlightsScreen(
    uiState: FlightTrackerUiState,
    units: UnitSystem,
    pinnedIds: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onTriggerLiveSearch: () -> Unit,
    onSelectFilter: (FlightFilter) -> Unit,
    onSelectSort: (FlightSort) -> Unit,
    onSelectFlight: (FlightState) -> Unit,
    onTogglePin: (FlightState) -> Unit,
    showRestrictedHubs: Boolean = true,
    voiceState: VoiceRecognitionUiState = VoiceRecognitionUiState(),
    onStartVoiceSearch: () -> Unit = {},
    onStopVoiceSearch: () -> Unit = {},
    onRecordMicPermissionAttempt: () -> Unit = {},
    aircraftPhotos: Map<String, AircraftPhotoLookupState> = emptyMap(),
    onRequestAircraftPhoto: (FlightState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRecordMicPermissionAttempt()
        if (granted) {
            onStartVoiceSearch()
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(top = 12.dp)
        ) {
            val isShowingLiveResults = uiState.liveSearchPerformed
            val sanitizedToken = sanitizeSearchToken(uiState.searchQuery)

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_flights),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(
                        R.string.flights_tracked,
                        if (isShowingLiveResults) uiState.liveSearchResults.size else uiState.filteredFlights.size
                    ),
                    style = telemetryMonoMedium(),
                    color = SkyCyan
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Input
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("flights_search_input"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_flights_hint),
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.cd_close))
                            }
                        }
                        IconButton(
                            onClick = {
                                if (voiceState.isListening) {
                                    onStopVoiceSearch()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onStartVoiceSearch()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("flights_voice_search_button")
                        ) {
                            Icon(
                                imageVector = if (voiceState.isListening) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = stringResource(R.string.flights_voice_search_cd),
                                tint = if (voiceState.isListening) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onTriggerLiveSearch() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SkyCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            if (voiceState.isListening || voiceState.errorMessage != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("flights_voice_status_banner"),
                    shape = MaterialTheme.shapes.small,
                    color = if (voiceState.isListening) {
                        SkyCyan.copy(alpha = 0.14f)
                    } else {
                        SquawkRed.copy(alpha = 0.12f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (voiceState.isListening) SkyCyan.copy(alpha = 0.5f) else SquawkRed.copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (voiceState.isListening) {
                                voiceState.partialText.ifBlank {
                                    stringResource(R.string.flights_voice_listening)
                                }
                            } else {
                                voiceState.errorMessage.orEmpty()
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (voiceState.isListening) SkyCyan else SquawkRed,
                            modifier = Modifier.weight(1f)
                        )
                        if (voiceState.isListening) {
                            TextButton(onClick = onStopVoiceSearch) {
                                Text(stringResource(R.string.flights_voice_stop))
                            }
                        }
                    }
                }
            }

            if (sanitizedToken.length >= 2) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onTriggerLiveSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(48.dp)
                        .testTag("search_global_adsb_button")
                ) {
                    if (uiState.isSearchingLive) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("${stringResource(R.string.search_live_api)} \"$sanitizedToken\"")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val visibleFilters = if (showRestrictedHubs) {
                    FlightFilter.entries
                } else {
                    FlightFilter.entries.filter {
                        it != FlightFilter.MILITARY && it != FlightFilter.EMERGENCY
                    }
                }
                visibleFilters.forEach { filter ->
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                        label = { Text(filterLabel(filter)) }
                    )
                }
            }

            // Sort Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlightSort.entries.forEach { sort ->
                    FilterChip(
                        selected = uiState.selectedSort == sort,
                        onClick = { onSelectSort(sort) },
                        modifier = Modifier.testTag("sort_chip_${sort.name.lowercase()}"),
                        label = { Text(sortLabel(sort)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val displayList = if (isShowingLiveResults) {
                uiState.liveSearchResults
            } else {
                uiState.filteredFlights
            }

            if (isShowingLiveResults && uiState.liveSearchError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, SquawkRed.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("live_search_error_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = SquawkRed,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = uiState.liveSearchError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onTriggerLiveSearch,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("live_search_retry_button")
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
            } else if (displayList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val emptyText = if (isShowingLiveResults && !uiState.isSearchingLive) {
                        stringResource(
                            R.string.live_search_no_results,
                            sanitizedToken.ifEmpty { uiState.searchQuery.trim().uppercase() }
                        )
                    } else if (uiState.isSearchingLive) {
                        stringResource(R.string.loading_airspace)
                    } else {
                        stringResource(R.string.no_flights_found)
                    }
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = displayList,
                        key = { it.icao24 }
                    ) { flight ->
                        val photoKey = AircraftPhotoRepository.normalizeIcaoKey(flight.icao24)
                        FlightListCard(
                            flight = flight,
                            units = units,
                            isPinned = pinnedIds.contains(flight.icao24.lowercase()),
                            showFreshness = isShowingLiveResults || flight.isStale(),
                            photoState = aircraftPhotos[photoKey],
                            onRequestPhoto = { onRequestAircraftPhoto(flight) },
                            onClick = { onSelectFlight(flight) },
                            onTogglePin = { onTogglePin(flight) }
                        )
                    }
                }
            }
        }
    }
}

private fun filterLabel(filter: FlightFilter): String = when (filter) {
    FlightFilter.ALL -> "All"
    FlightFilter.AIRBORNE -> "Airborne"
    FlightFilter.HIGH_ALTITUDE -> "30,000+ ft"
    FlightFilter.CLIMBING -> "Climbing"
    FlightFilter.DESCENDING -> "Descending"
    FlightFilter.MILITARY -> "Military"
    FlightFilter.EMERGENCY -> "Squawk 7700"
}

private fun sortLabel(sort: FlightSort): String = when (sort) {
    FlightSort.ALTITUDE_DESC -> "Sort: Altitude"
    FlightSort.SPEED_DESC -> "Sort: Speed"
    FlightSort.CALLSIGN_ASC -> "Sort: Callsign"
}
