package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioOutputRouteInfo
import com.example.data.model.FlightRouteItinerary
import com.example.data.model.FlightState
import com.example.data.model.UnitSystem
import com.example.data.model.VhfChannelType
import com.example.data.model.VhfRadioChannel
import com.example.ui.RadioSignalsUiState
import com.example.ui.components.AtcRadioPlayerCard
import com.example.ui.components.ConfigureRadioStreamDialog
import com.example.ui.components.RadioStatusBadge
import com.example.ui.components.TransponderSignalCard
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TelemetryMonoLarge
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall

@Composable
fun RadioSignalsScreen(
    uiState: RadioSignalsUiState,
    selectedFlight: FlightState?,
    selectedRoute: FlightRouteItinerary?,
    units: UnitSystem,
    onSearchQueryChange: (String) -> Unit,
    onSelectTypeFilter: (VhfChannelType) -> Unit,
    onSelectChannel: (VhfRadioChannel) -> Unit,
    onFilterByAirportCode: (String) -> Unit,
    onVerifySelected: () -> Unit,
    onOpenConfigureDialog: () -> Unit,
    onDismissConfigureDialog: () -> Unit,
    onSaveCustomUrl: (String) -> Unit,
    onClearCustomUrl: () -> Unit,
    onNavigateBack: () -> Unit,
    allowCustomUrls: Boolean = true,
    audioOutputRoutes: List<AudioOutputRouteInfo> = emptyList(),
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val isWide = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("radio_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.radio_hub_kicker),
                        style = TelemetryMonoSmall,
                        color = SkyCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.radio_hub_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .fillMaxHeight()
                    ) {
                        RadioSearchAndFilters(
                            searchQuery = uiState.searchQuery,
                            typeFilter = uiState.typeFilter,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectTypeFilter = onSelectTypeFilter
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (uiState.filteredChannels.isEmpty()) {
                                item { EmptyRadioMessage() }
                            } else {
                                items(items = uiState.filteredChannels, key = { it.id }) { ch ->
                                    VhfChannelDirectoryCard(
                                        channel = ch,
                                        isSelected = ch.id == uiState.selectedChannel?.id,
                                        onClick = { onSelectChannel(ch) }
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SelectedAircraftSignalsSection(
                            selectedFlight = selectedFlight,
                            selectedRoute = selectedRoute,
                            units = units,
                            onFilterByAirportCode = onFilterByAirportCode
                        )
                        uiState.selectedChannel?.let { ch ->
                            AtcRadioPlayerCard(
                                channel = ch,
                                isVerifying = uiState.isVerifyingChannel,
                                onVerifyChannel = onVerifySelected,
                                onOpenConfigureDialog = onOpenConfigureDialog,
                                allowCustomUrls = allowCustomUrls,
                                audioOutputRoutes = audioOutputRoutes
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedFlight != null) {
                        item(key = "selected_aircraft_signals") {
                            SelectedAircraftSignalsSection(
                                selectedFlight = selectedFlight,
                                selectedRoute = selectedRoute,
                                units = units,
                                onFilterByAirportCode = onFilterByAirportCode
                            )
                        }
                    }

                    uiState.selectedChannel?.let { ch ->
                        item(key = "selected_radio_console") {
                            AtcRadioPlayerCard(
                                channel = ch,
                                isVerifying = uiState.isVerifyingChannel,
                                onVerifyChannel = onVerifySelected,
                                onOpenConfigureDialog = onOpenConfigureDialog,
                                allowCustomUrls = allowCustomUrls,
                                audioOutputRoutes = audioOutputRoutes
                            )
                        }
                    }

                    item(key = "radio_search_filters") {
                        RadioSearchAndFilters(
                            searchQuery = uiState.searchQuery,
                            typeFilter = uiState.typeFilter,
                            onSearchQueryChange = onSearchQueryChange,
                            onSelectTypeFilter = onSelectTypeFilter
                        )
                    }

                    if (uiState.filteredChannels.isEmpty()) {
                        item(key = "radio_empty_state") {
                            EmptyRadioMessage()
                        }
                    } else {
                        items(items = uiState.filteredChannels, key = { it.id }) { ch ->
                            VhfChannelDirectoryCard(
                                channel = ch,
                                isSelected = ch.id == uiState.selectedChannel?.id,
                                onClick = { onSelectChannel(ch) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showConfigureDialog) {
        uiState.selectedChannel?.let { ch ->
            ConfigureRadioStreamDialog(
                channel = ch,
                errorText = uiState.configureError,
                onSave = onSaveCustomUrl,
                onClearCustom = onClearCustomUrl,
                onDismiss = onDismissConfigureDialog
            )
        }
    }
}

@Composable
private fun SelectedAircraftSignalsSection(
    selectedFlight: FlightState?,
    selectedRoute: FlightRouteItinerary?,
    units: UnitSystem,
    onFilterByAirportCode: (String) -> Unit
) {
    if (selectedFlight == null) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Flight,
                    contentDescription = null,
                    tint = SkyCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${selectedFlight.displayCallsign} • ${stringResource(R.string.signals_active_target)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = SkyCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (selectedRoute != null && selectedRoute.hasResolvedEndpoints) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    selectedRoute.origin?.let { orig ->
                        TextButton(onClick = { onFilterByAirportCode(orig.displayCode) }) {
                            Text(orig.displayCode, style = TelemetryMonoSmall)
                        }
                    }
                    selectedRoute.destination?.let { dest ->
                        TextButton(onClick = { onFilterByAirportCode(dest.displayCode) }) {
                            Text(dest.displayCode, style = TelemetryMonoSmall)
                        }
                    }
                }
            }
        }

        TransponderSignalCard(flight = selectedFlight, units = units)
    }
}

@Composable
private fun RadioSearchAndFilters(
    searchQuery: String,
    typeFilter: VhfChannelType,
    onSearchQueryChange: (String) -> Unit,
    onSelectTypeFilter: (VhfChannelType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("radio_search_input"),
            placeholder = {
                Text(
                    text = stringResource(R.string.radio_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("radio_clear_search_button")
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.cd_close))
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SkyCyan,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VhfChannelType.entries.forEach { type ->
                FilterChip(
                    selected = typeFilter == type,
                    onClick = { onSelectTypeFilter(type) },
                    label = { Text(type.shortTag) },
                    modifier = Modifier.testTag("radio_type_filter_${type.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun VhfChannelDirectoryCard(
    channel: VhfRadioChannel,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("radio_channel_card_${channel.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) SkyCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = SkyCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${channel.frequencyMhz} MHz",
                            style = TelemetryMonoMedium,
                            color = SkyCyan,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = channel.airportIata.ifBlank { channel.airportIcao },
                        style = TelemetryMonoLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                RadioStatusBadge(status = channel.legalStatus)
            }

            Text(
                text = "${channel.airportName} • ${channel.label}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = channel.statusNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyRadioMessage() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.radio_directory_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
