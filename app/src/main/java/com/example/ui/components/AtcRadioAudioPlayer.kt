package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Usb
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.R
import com.example.data.model.AudioOutputRouteInfo
import com.example.data.model.AudioRouteKind
import com.example.data.model.RadioLegalStatus
import com.example.data.model.VhfRadioChannel
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoSmall

@OptIn(UnstableApi::class)
@Composable
fun AtcRadioPlayerCard(
    channel: VhfRadioChannel,
    isVerifying: Boolean,
    onVerifyChannel: () -> Unit,
    onOpenConfigureDialog: () -> Unit,
    allowCustomUrls: Boolean = true,
    audioOutputRoutes: List<AudioOutputRouteInfo> = emptyList(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val streamUrl = channel.streamUrl

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("atc_radio_player_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                    Icon(
                        imageVector = Icons.Default.Radio,
                        contentDescription = null,
                        tint = SkyCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "${channel.displayAirportCode} • ${channel.label}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${channel.city}, ${channel.country} • ${channel.modulation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                RadioStatusBadge(status = channel.legalStatus)
            }

            if (!streamUrl.isNullOrBlank()) {
                AtcLiveAudioStage(
                    streamUrl = streamUrl,
                    frequencyMhz = channel.frequencyMhz
                )
            } else {
                VhfSignalSpectrumCanvas(
                    frequencyMhz = channel.frequencyMhz,
                    signalStrength = if (channel.legalStatus == RadioLegalStatus.RESTRICTED_JURISDICTION) 0.42f else 0.72f,
                    isActiveAudio = false,
                    accentColor = if (channel.legalStatus == RadioLegalStatus.RESTRICTED_JURISDICTION) AmberAltitude else SkyCyan
                )
            }

            val preferredRoute = audioOutputRoutes.firstOrNull { it.kind == AudioRouteKind.BLUETOOTH }
                ?: audioOutputRoutes.firstOrNull { it.kind == AudioRouteKind.WIRED || it.kind == AudioRouteKind.USB }
                ?: audioOutputRoutes.firstOrNull()
            if (preferredRoute != null) {
                val routeTint = if (preferredRoute.kind == AudioRouteKind.BLUETOOTH) EmeraldAirborne else SkyCyan
                val routeIcon = when (preferredRoute.kind) {
                    AudioRouteKind.BLUETOOTH -> Icons.Default.Bluetooth
                    AudioRouteKind.WIRED -> Icons.Default.Headphones
                    AudioRouteKind.USB -> Icons.Default.Usb
                    AudioRouteKind.SPEAKER -> Icons.Default.Speaker
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = routeTint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, routeTint.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("radio_audio_route_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(routeIcon, contentDescription = null, tint = routeTint, modifier = Modifier.size(14.dp))
                        Text(
                            text = stringResource(R.string.hardware_bt_audio_route, preferredRoute.productName),
                            style = TelemetryMonoSmall,
                            color = routeTint
                        )
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = channel.attribution,
                            style = TelemetryMonoSmall,
                            color = SkyCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = channel.formatLastVerified(),
                            style = TelemetryMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (channel.legalStatus == RadioLegalStatus.RESTRICTED_JURISDICTION) AmberAltitude else EmeraldAirborne,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = channel.statusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(channel.portalUrl))
                            )
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("radio_open_portal_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.live_open_portal), maxLines = 1)
                }

                if (allowCustomUrls) {
                    OutlinedButton(
                        onClick = onOpenConfigureDialog,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("radio_configure_stream_button")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.radio_attach_audio_url), maxLines = 1)
                    }
                }

                if (!streamUrl.isNullOrBlank()) {
                    IconButton(
                        onClick = onVerifyChannel,
                        enabled = !isVerifying,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("radio_verify_button")
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SkyCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.live_verify_stream),
                                tint = SkyCyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun AtcLiveAudioStage(
    streamUrl: String,
    frequencyMhz: String
) {
    val context = LocalContext.current
    var isBuffering by remember(streamUrl) { mutableStateOf(true) }
    var isPlaying by remember(streamUrl) { mutableStateOf(true) }
    var isMuted by remember(streamUrl) { mutableStateOf(false) }
    var audioError by remember(streamUrl) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(streamUrl) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("GlobalFlightAndroid/1.0")
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(false)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                volume = 1f
                val mediaItem = MediaItem.Builder()
                    .setUri(streamUrl)
                    .apply {
                        if (streamUrl.contains(".m3u8", ignoreCase = true)) {
                            setMimeType(MimeTypes.APPLICATION_M3U8)
                        }
                    }
                    .build()
                setMediaItem(mediaItem)
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    audioError = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                audioError = error.localizedMessage ?: "ATC audio stream unavailable"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        exoPlayer.pause()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VhfSignalSpectrumCanvas(
            frequencyMhz = frequencyMhz,
            signalStrength = if (audioError == null && isPlaying) 0.96f else 0.35f,
            isActiveAudio = audioError == null && isPlaying,
            accentColor = if (audioError != null) SquawkRed else EmeraldAirborne
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("radio_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.cd_toggle_playback),
                        tint = SkyCyan
                    )
                }
                IconButton(
                    onClick = {
                        val nextMuted = !isMuted
                        isMuted = nextMuted
                        exoPlayer.volume = if (nextMuted) 0f else 1f
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("radio_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_toggle_audio),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = when {
                        audioError != null -> audioError.orEmpty()
                        isBuffering -> stringResource(R.string.live_status_verifying)
                        isPlaying -> stringResource(R.string.radio_audio_streaming)
                        else -> stringResource(R.string.radio_audio_paused)
                    },
                    style = TelemetryMonoSmall,
                    color = if (audioError != null) SquawkRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (audioError != null) {
                TextButton(
                    onClick = {
                        audioError = null
                        isBuffering = true
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                        exoPlayer.play()
                    }
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        }
    }
}

@Composable
fun RadioStatusBadge(status: RadioLegalStatus, modifier: Modifier = Modifier) {
    val (labelRes, color) = when (status) {
        RadioLegalStatus.OPERATIONAL_AUDIO -> R.string.radio_status_operational to EmeraldAirborne
        RadioLegalStatus.FREQUENCY_DIRECTORY_ONLY -> R.string.radio_status_directory to SkyCyan
        RadioLegalStatus.RESTRICTED_JURISDICTION -> R.string.radio_status_restricted to AmberAltitude
        RadioLegalStatus.OFFLINE -> R.string.live_status_offline to SquawkRed
        RadioLegalStatus.VERIFYING -> R.string.live_status_verifying to SkyCyan
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = stringResource(labelRes),
            style = TelemetryMonoSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ConfigureRadioStreamDialog(
    channel: VhfRadioChannel,
    errorText: String?,
    onSave: (String) -> Unit,
    onClearCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember(channel.id) { mutableStateOf(channel.streamUrl.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.radio_configure_dialog_title)) },
        text = {
            ProvideSafeTextToolbar {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.radio_configure_dialog_desc,
                        "${channel.airportName} (${channel.frequencyMhz} MHz)"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://.../atc-feed.mp3") },
                    singleLine = true,
                    isError = errorText != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("configure_radio_url_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.labelSmall,
                        color = SquawkRed
                    )
                }
            }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(urlInput) },
                modifier = Modifier.testTag("configure_radio_save_button")
            ) {
                Text(stringResource(R.string.live_verify_and_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (channel.isUserConfigured) {
                    TextButton(onClick = onClearCustom) {
                        Text(stringResource(R.string.radar_filter_reset))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.cd_close))
                }
            }
        }
    )
}
