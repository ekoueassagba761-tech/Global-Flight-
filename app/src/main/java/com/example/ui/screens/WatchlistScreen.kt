package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AircraftPhotoLookupState
import com.example.data.model.FlightState
import com.example.data.model.UnitSystem
import com.example.data.repository.AircraftPhotoRepository
import com.example.ui.components.FlightListCard
import com.example.ui.theme.SkyCyan

@Composable
fun WatchlistScreen(
    pinnedFlights: List<FlightState>,
    recentFlights: List<FlightState>,
    units: UnitSystem,
    isRefreshingWatchlist: Boolean = false,
    statusMessage: String? = null,
    onSelectFlight: (FlightState) -> Unit,
    onTogglePin: (FlightState) -> Unit,
    onRefreshAllPinned: () -> Unit = {},
    onRemoveRecent: (String) -> Unit = {},
    onNavigateToRadar: () -> Unit,
    aircraftPhotos: Map<String, AircraftPhotoLookupState> = emptyMap(),
    onRequestAircraftPhoto: (FlightState) -> Unit = {},
    modifier: Modifier = Modifier
) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.watchlist_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )
                if (pinnedFlights.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = onRefreshAllPinned,
                        enabled = !isRefreshingWatchlist,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("watchlist_refresh_all_button")
                    ) {
                        if (isRefreshingWatchlist) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = SkyCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.watchlist_refresh_all))
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("watchlist_status_message"),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = SkyCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (pinnedFlights.isEmpty() && recentFlights.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_radar_empty),
                        contentDescription = stringResource(R.string.cd_empty_radar),
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(190.dp)
                            .clip(MaterialTheme.shapes.large),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = stringResource(R.string.watchlist_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.watchlist_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = onNavigateToRadar,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("watchlist_open_radar_button")
                    ) {
                        Text(stringResource(R.string.nav_radar))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pinnedFlights.isNotEmpty()) {
                        item(key = "header_pinned") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.watchlist_pinned),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SkyCyan
                                )
                                Text(
                                    text = "${pinnedFlights.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(items = pinnedFlights, key = { "pinned_${it.icao24}" }) { flight ->
                            val photoKey = AircraftPhotoRepository.normalizeIcaoKey(flight.icao24)
                            FlightListCard(
                                flight = flight,
                                units = units,
                                isPinned = true,
                                showFreshness = true,
                                photoState = aircraftPhotos[photoKey],
                                onRequestPhoto = { onRequestAircraftPhoto(flight) },
                                onClick = { onSelectFlight(flight) },
                                onTogglePin = { onTogglePin(flight) }
                            )
                        }
                    }

                    if (recentFlights.isNotEmpty()) {
                        item(key = "header_recent") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.watchlist_recent),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        items(items = recentFlights, key = { "recent_${it.icao24}" }) { flight ->
                            val photoKey = AircraftPhotoRepository.normalizeIcaoKey(flight.icao24)
                            FlightListCard(
                                flight = flight,
                                units = units,
                                isPinned = false,
                                showFreshness = true,
                                photoState = aircraftPhotos[photoKey],
                                onRequestPhoto = { onRequestAircraftPhoto(flight) },
                                onClick = { onSelectFlight(flight) },
                                onTogglePin = { onTogglePin(flight) },
                                onRemove = { onRemoveRecent(flight.icao24) }
                            )
                        }
                    }
                }
            }
        }
    }
}
