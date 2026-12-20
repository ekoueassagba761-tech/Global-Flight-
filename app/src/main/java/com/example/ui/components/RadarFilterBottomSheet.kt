package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Airlines
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlightLand
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FlightState
import com.example.data.model.RadarFilterCriteria
import com.example.data.model.RadarStatusFilter
import com.example.data.model.UnitSystem
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.telemetryMonoMedium
import com.example.ui.theme.telemetryMonoSmall
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RadarFilterBottomSheet(
    initialCriteria: RadarFilterCriteria,
    allFlights: List<FlightState>,
    topAirlines: List<Pair<String, Int>>,
    units: UnitSystem,
    onApply: (RadarFilterCriteria) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(initialCriteria) { mutableStateOf(initialCriteria) }
    val matchingCount = remember(draft, allFlights) {
        allFlights.count { draft.matches(it) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        ProvideSafeTextToolbar {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = SkyCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.radar_filter_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.radar_filter_count_preview,
                            matchingCount,
                            allFlights.size
                        ),
                        style = telemetryMonoSmall(),
                        color = if (matchingCount > 0) EmeraldAirborne else AmberAltitude
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("radar_filter_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 1. Flight Status (All / Airborne / Landed)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.radar_filter_status),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadarStatusFilter.entries.forEach { status ->
                        val selected = draft.status == status
                        val labelRes = when (status) {
                            RadarStatusFilter.ALL -> R.string.radar_filter_status_all
                            RadarStatusFilter.AIRBORNE -> R.string.radar_filter_status_airborne
                            RadarStatusFilter.LANDED -> R.string.radar_filter_status_landed
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { draft = draft.copy(status = status) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("radar_filter_status_${status.name.lowercase()}"),
                            leadingIcon = when (status) {
                                RadarStatusFilter.AIRBORNE -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.FlightTakeoff,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                RadarStatusFilter.LANDED -> {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.FlightLand,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                RadarStatusFilter.ALL -> null
                            },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // 2. Altitude Range Slider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.radar_filter_altitude),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = formatAltitudeRange(
                            draft.minAltitudeFeet,
                            draft.maxAltitudeFeet,
                            units
                        ),
                        style = telemetryMonoMedium(),
                        color = SkyCyan
                    )
                }

                RangeSlider(
                    value = draft.minAltitudeFeet.toFloat()..draft.maxAltitudeFeet.toFloat(),
                    onValueChange = { range ->
                        val minAlt = ((range.start / 1000f).roundToInt() * 1000)
                            .coerceIn(RadarFilterCriteria.MIN_ALTITUDE_FEET, RadarFilterCriteria.MAX_ALTITUDE_FEET)
                        val maxAlt = ((range.endInclusive / 1000f).roundToInt() * 1000)
                            .coerceIn(minAlt, RadarFilterCriteria.MAX_ALTITUDE_FEET)
                        draft = draft.copy(minAltitudeFeet = minAlt, maxAltitudeFeet = maxAlt)
                    },
                    valueRange = RadarFilterCriteria.MIN_ALTITUDE_FEET.toFloat()..RadarFilterCriteria.MAX_ALTITUDE_FEET.toFloat(),
                    steps = 49,
                    modifier = Modifier.testTag("radar_filter_altitude_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = SkyCyan,
                        activeTrackColor = SkyCyan
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isLow = draft.minAltitudeFeet == 0 && draft.maxAltitudeFeet == 10_000
                    val isCruise = draft.minAltitudeFeet == 28_000 && draft.maxAltitudeFeet == RadarFilterCriteria.MAX_ALTITUDE_FEET
                    val isHigh = draft.minAltitudeFeet == 38_000 && draft.maxAltitudeFeet == RadarFilterCriteria.MAX_ALTITUDE_FEET
                    FilterChip(
                        selected = isLow,
                        onClick = {
                            draft = if (isLow) {
                                draft.copy(
                                    minAltitudeFeet = RadarFilterCriteria.MIN_ALTITUDE_FEET,
                                    maxAltitudeFeet = RadarFilterCriteria.MAX_ALTITUDE_FEET
                                )
                            } else {
                                draft.copy(minAltitudeFeet = 0, maxAltitudeFeet = 10_000)
                            }
                        },
                        label = { Text(stringResource(R.string.radar_filter_preset_low)) },
                        modifier = Modifier.testTag("radar_filter_alt_preset_low")
                    )
                    FilterChip(
                        selected = isCruise,
                        onClick = {
                            draft = if (isCruise) {
                                draft.copy(
                                    minAltitudeFeet = RadarFilterCriteria.MIN_ALTITUDE_FEET,
                                    maxAltitudeFeet = RadarFilterCriteria.MAX_ALTITUDE_FEET
                                )
                            } else {
                                draft.copy(
                                    minAltitudeFeet = 28_000,
                                    maxAltitudeFeet = RadarFilterCriteria.MAX_ALTITUDE_FEET
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.radar_filter_preset_cruise)) },
                        modifier = Modifier.testTag("radar_filter_alt_preset_cruise")
                    )
                    FilterChip(
                        selected = isHigh,
                        onClick = {
                            draft = if (isHigh) {
                                draft.copy(
                                    minAltitudeFeet = RadarFilterCriteria.MIN_ALTITUDE_FEET,
                                    maxAltitudeFeet = RadarFilterCriteria.MAX_ALTITUDE_FEET
                                )
                            } else {
                                draft.copy(
                                    minAltitudeFeet = 38_000,
                                    maxAltitudeFeet = RadarFilterCriteria.MAX_ALTITUDE_FEET
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.radar_filter_preset_high)) },
                        modifier = Modifier.testTag("radar_filter_alt_preset_high")
                    )
                }
            }

            // 3. Ground Speed Range Slider
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = EmeraldAirborne,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.radar_filter_speed),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = formatSpeedRange(
                            draft.minSpeedKnots,
                            draft.maxSpeedKnots,
                            units
                        ),
                        style = telemetryMonoMedium(),
                        color = EmeraldAirborne
                    )
                }

                RangeSlider(
                    value = draft.minSpeedKnots.toFloat()..draft.maxSpeedKnots.toFloat(),
                    onValueChange = { range ->
                        val minSpd = ((range.start / 25f).roundToInt() * 25)
                            .coerceIn(RadarFilterCriteria.MIN_SPEED_KNOTS, RadarFilterCriteria.MAX_SPEED_KNOTS)
                        val maxSpd = ((range.endInclusive / 25f).roundToInt() * 25)
                            .coerceIn(minSpd, RadarFilterCriteria.MAX_SPEED_KNOTS)
                        draft = draft.copy(minSpeedKnots = minSpd, maxSpeedKnots = maxSpd)
                    },
                    valueRange = RadarFilterCriteria.MIN_SPEED_KNOTS.toFloat()..RadarFilterCriteria.MAX_SPEED_KNOTS.toFloat(),
                    steps = 27,
                    modifier = Modifier.testTag("radar_filter_speed_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = EmeraldAirborne,
                        activeTrackColor = EmeraldAirborne
                    )
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isSlow = draft.minSpeedKnots == 0 && draft.maxSpeedKnots == 150
                    val isFast = draft.minSpeedKnots == 450 && draft.maxSpeedKnots == RadarFilterCriteria.MAX_SPEED_KNOTS
                    FilterChip(
                        selected = isSlow,
                        onClick = {
                            draft = if (isSlow) {
                                draft.copy(
                                    minSpeedKnots = RadarFilterCriteria.MIN_SPEED_KNOTS,
                                    maxSpeedKnots = RadarFilterCriteria.MAX_SPEED_KNOTS
                                )
                            } else {
                                draft.copy(minSpeedKnots = 0, maxSpeedKnots = 150)
                            }
                        },
                        label = { Text(stringResource(R.string.radar_filter_preset_slow)) },
                        modifier = Modifier.testTag("radar_filter_spd_preset_slow")
                    )
                    FilterChip(
                        selected = isFast,
                        onClick = {
                            draft = if (isFast) {
                                draft.copy(
                                    minSpeedKnots = RadarFilterCriteria.MIN_SPEED_KNOTS,
                                    maxSpeedKnots = RadarFilterCriteria.MAX_SPEED_KNOTS
                                )
                            } else {
                                draft.copy(
                                    minSpeedKnots = 450,
                                    maxSpeedKnots = RadarFilterCriteria.MAX_SPEED_KNOTS
                                )
                            }
                        },
                        label = { Text(stringResource(R.string.radar_filter_preset_fast)) },
                        modifier = Modifier.testTag("radar_filter_spd_preset_fast")
                    )
                }
            }

            // 4. Airline / Callsign Prefix
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Airlines,
                        contentDescription = null,
                        tint = AmberAltitude,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.radar_filter_airline),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedTextField(
                    value = draft.airlineCode,
                    onValueChange = { input ->
                        draft = draft.copy(airlineCode = input.uppercase().take(12))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radar_filter_airline_input"),
                    placeholder = { Text(stringResource(R.string.radar_filter_airline_hint)) },
                    trailingIcon = {
                        if (draft.airlineCode.isNotEmpty()) {
                            IconButton(
                                onClick = { draft = draft.copy(airlineCode = "") },
                                modifier = Modifier.testTag("radar_filter_clear_airline")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.cd_close)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onApply(draft) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SkyCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                if (topAirlines.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.radar_filter_active_airlines),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topAirlines.forEach { (code, count) ->
                            val selected = draft.sanitizedAirline == code
                            Surface(
                                onClick = {
                                    draft = draft.copy(
                                        airlineCode = if (selected) "" else code
                                    )
                                },
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) SkyCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier.testTag("radar_filter_airline_chip_$code")
                            ) {
                                Text(
                                    text = "$code • $count",
                                    style = telemetryMonoSmall(),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bottom Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        draft = RadarFilterCriteria()
                        onReset()
                    },
                    enabled = draft.isActive || initialCriteria.isActive,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("radar_filter_reset_button")
                ) {
                    Text(stringResource(R.string.radar_filter_reset))
                }

                Button(
                    onClick = { onApply(draft) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                        .testTag("radar_filter_apply_button")
                ) {
                    Text(stringResource(R.string.radar_filter_apply, matchingCount))
                }
            }
        }
        }
    }
}

private fun formatAltitudeRange(minFeet: Int, maxFeet: Int, units: UnitSystem): String {
    val maxCap = maxFeet >= RadarFilterCriteria.MAX_ALTITUDE_FEET
    return when (units) {
        UnitSystem.AVIATION -> {
            val minLabel = if (minFeet == 0) "0" else "${minFeet / 1000}k"
            val maxLabel = if (maxCap) "50k+" else "${maxFeet / 1000}k"
            "$minLabel – $maxLabel ft"
        }
        UnitSystem.METRIC -> {
            val minM = (minFeet * 0.3048).roundToInt()
            val maxM = (maxFeet * 0.3048).roundToInt()
            val maxLabel = if (maxCap) "$maxM+" else "$maxM"
            "$minM – $maxLabel m"
        }
    }
}

private fun formatSpeedRange(minKnots: Int, maxKnots: Int, units: UnitSystem): String {
    val maxCap = maxKnots >= RadarFilterCriteria.MAX_SPEED_KNOTS
    return when (units) {
        UnitSystem.AVIATION -> {
            val maxLabel = if (maxCap) "700+" else "$maxKnots"
            "$minKnots – $maxLabel kt"
        }
        UnitSystem.METRIC -> {
            val minKmh = (minKnots * 1.852).roundToInt()
            val maxKmh = (maxKnots * 1.852).roundToInt()
            val maxLabel = if (maxCap) "$maxKmh+" else "$maxKmh"
            "$minKmh – $maxLabel km/h"
        }
    }
}
