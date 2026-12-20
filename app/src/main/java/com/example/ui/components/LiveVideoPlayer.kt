package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.AirportCameraFeed
import com.example.data.model.CameraStreamStatus
import com.example.data.model.ContentFreshness
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoSmall

@Composable
fun LiveCameraPlayerCard(
    camera: AirportCameraFeed,
    isVerifying: Boolean,
    isOnline: Boolean = true,
    bandwidthSaverEnabled: Boolean = false,
    onToggleBandwidthSaver: () -> Unit = {},
    onVerifyOrRefresh: () -> Unit,
    onOpenConfigureStream: () -> Unit,
    allowCustomUrls: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isFullscreen by remember(camera.id) { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_camera_player_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top Status, Freshness & Airport Identity Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${camera.airportName} (${camera.displayAirportBadge})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${camera.city}, ${camera.country} • ${camera.cameraLocation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CameraStatusChip(status = camera.status)
                    ContentFreshnessChip(freshness = camera.contentFreshness)
                }
            }

            // Video / Live Frame Stage
            val streamUrl = camera.streamUrl
            when {
                !streamUrl.isNullOrBlank() -> {
                    HlsExoPlayerStage(
                        streamUrl = streamUrl,
                        freshness = camera.contentFreshness,
                        isOnline = isOnline,
                        bandwidthSaverEnabled = bandwidthSaverEnabled,
                        isFullscreen = isFullscreen,
                        onToggleBandwidthSaver = onToggleBandwidthSaver,
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onRetryExternal = onVerifyOrRefresh
                    )
                }
                camera.angleFrames.isNotEmpty() || !camera.snapshotImageUrl.isNullOrBlank() -> {
                    WeatherCamFrameStage(
                        camera = camera,
                        isOnline = isOnline,
                        isFullscreen = isFullscreen,
                        onToggleFullscreen = { isFullscreen = !isFullscreen },
                        onRefresh = onVerifyOrRefresh
                    )
                }
                else -> {
                    ExternalStreamPlaceholderStage(
                        camera = camera,
                        isVerifying = isVerifying,
                        isOnline = isOnline,
                        onOpenPortal = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(camera.officialPortalUrl))
                                )
                            }
                        },
                        onConfigureStream = onOpenConfigureStream,
                        onVerify = onVerifyOrRefresh
                    )
                }
            }

            // Attribution & Verification Metadata
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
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
                            text = "${stringResource(R.string.live_stream_source)}: ${camera.streamFormat.displayName}",
                            style = TelemetryMonoSmall,
                            color = SkyCyan
                        )
                        Text(
                            text = camera.formatLastVerified(),
                            style = TelemetryMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.live_stream_attribution)}: ${camera.attribution}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = camera.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (camera.status == CameraStreamStatus.OFFLINE) {
                            SquawkRed
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Quick Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onVerifyOrRefresh,
                    enabled = !isVerifying,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("camera_verify_button")
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SkyCyan
                        )
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.live_verify_stream), maxLines = 1)
                }

                if (allowCustomUrls) {
                    OutlinedButton(
                        onClick = onOpenConfigureStream,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("camera_configure_stream_button")
                    ) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.live_configure_stream), maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun HlsExoPlayerStage(
    streamUrl: String,
    freshness: ContentFreshness,
    isOnline: Boolean,
    bandwidthSaverEnabled: Boolean,
    isFullscreen: Boolean,
    onToggleBandwidthSaver: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onRetryExternal: () -> Unit
) {
    val context = LocalContext.current
    var isBuffering by remember(streamUrl) { mutableStateOf(true) }
    var isPlaying by remember(streamUrl) { mutableStateOf(true) }
    var isMuted by remember(streamUrl) { mutableStateOf(true) }
    var playerError by remember(streamUrl) { mutableStateOf<String?>(null) }

    val trackSelector = remember { DefaultTrackSelector(context) }

    val exoPlayer = remember(streamUrl) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("GlobalFlightAndroid/1.0")
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(12_000)
            .setAllowCrossProtocolRedirects(false)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_500, 12_000, 1_000, 2_000)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                volume = 0f
                val mediaItem = MediaItem.Builder()
                    .setUri(streamUrl)
                    .apply {
                        if (streamUrl.contains(".m3u8", ignoreCase = true)) {
                            setMimeType(MimeTypes.APPLICATION_M3U8)
                        }
                    }
                    .build()
                setMediaItem(mediaItem)
                playWhenReady = isOnline
                prepare()
            }
    }

    LaunchedEffect(trackSelector, bandwidthSaverEnabled) {
        val params = trackSelector.buildUponParameters().apply {
            if (bandwidthSaverEnabled) {
                setMaxVideoSize(854, 480)
                setMaxVideoBitrate(1_200_000)
            } else {
                clearVideoSizeConstraints()
                setMaxVideoBitrate(Int.MAX_VALUE)
            }
        }.build()
        trackSelector.parameters = params
    }

    LaunchedEffect(exoPlayer, isOnline) {
        if (!isOnline) {
            exoPlayer.pause()
        } else if (playerError == null) {
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Stream playback interrupted"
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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (isOnline && playerError == null && isPlaying) {
            exoPlayer.play()
        }
    }

    val retryPlayback: () -> Unit = {
        onRetryExternal()
        if (isOnline) {
            playerError = null
            isBuffering = true
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        }
    }

    val toggleMute: () -> Unit = {
        val nextMuted = !isMuted
        isMuted = nextMuted
        exoPlayer.volume = if (nextMuted) 0f else 1f
    }

    val togglePlayPause: () -> Unit = {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else if (isOnline) {
            exoPlayer.play()
        }
    }

    if (isFullscreen) {
        BackHandler(enabled = true) {
            onToggleFullscreen()
        }
        Dialog(
            onDismissRequest = onToggleFullscreen,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                PlayerVideoSurface(
                    exoPlayer = exoPlayer,
                    freshness = freshness,
                    isOnline = isOnline,
                    bandwidthSaverEnabled = bandwidthSaverEnabled,
                    isBuffering = isBuffering,
                    isPlaying = isPlaying,
                    isMuted = isMuted,
                    isFullscreen = true,
                    playerError = playerError,
                    onToggleBandwidthSaver = onToggleBandwidthSaver,
                    onTogglePlayPause = togglePlayPause,
                    onToggleMute = toggleMute,
                    onToggleFullscreen = onToggleFullscreen,
                    onRetry = retryPlayback,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        PlayerVideoSurface(
            exoPlayer = exoPlayer,
            freshness = freshness,
            isOnline = isOnline,
            bandwidthSaverEnabled = bandwidthSaverEnabled,
            isBuffering = isBuffering,
            isPlaying = isPlaying,
            isMuted = isMuted,
            isFullscreen = false,
            playerError = playerError,
            onToggleBandwidthSaver = onToggleBandwidthSaver,
            onTogglePlayPause = togglePlayPause,
            onToggleMute = toggleMute,
            onToggleFullscreen = onToggleFullscreen,
            onRetry = retryPlayback,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(MaterialTheme.shapes.medium)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerVideoSurface(
    exoPlayer: ExoPlayer,
    freshness: ContentFreshness,
    isOnline: Boolean,
    bandwidthSaverEnabled: Boolean,
    isBuffering: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean,
    isFullscreen: Boolean,
    playerError: String?,
    onToggleBandwidthSaver: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isOnline && isBuffering && playerError == null) {
            CircularProgressIndicator(color = SkyCyan)
        }

        if (!isOnline) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.86f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = AmberAltitude,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.live_offline_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.live_offline_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("video_retry_button")
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        } else if (playerError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.82f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = SquawkRed,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = playerError,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("video_retry_button")
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        }

        // Top-Left LIVE / RECORDED / OFFLINE badge
        val badgeColor = when {
            !isOnline || playerError != null -> SquawkRed
            freshness == ContentFreshness.RECORDED -> SkyCyan
            freshness == ContentFreshness.DELAYED -> AmberAltitude
            else -> EmeraldAirborne
        }
        val badgeText = when {
            !isOnline -> "OFFLINE"
            playerError != null -> "UNAVAILABLE"
            freshness == ContentFreshness.RECORDED -> "RECORDED"
            freshness == ContentFreshness.DELAYED -> "DELAYED"
            else -> "HLS LIVE"
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.65f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = badgeText,
                    style = TelemetryMonoSmall,
                    color = Color.White
                )
            }
        }

        // Top-Right Bandwidth Saver / HD Quality toggle
        Surface(
            onClick = onToggleBandwidthSaver,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .minimumInteractiveComponentSize()
                .testTag("video_bandwidth_saver_button"),
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.68f),
            border = BorderStroke(
                1.dp,
                if (bandwidthSaverEnabled) EmeraldAirborne.copy(alpha = 0.7f) else SkyCyan.copy(alpha = 0.6f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (bandwidthSaverEnabled) Icons.Default.DataSaverOn else Icons.Default.Hd,
                    contentDescription = null,
                    tint = if (bandwidthSaverEnabled) EmeraldAirborne else SkyCyan,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(
                        if (bandwidthSaverEnabled) R.string.live_bandwidth_saver_on else R.string.live_bandwidth_saver_off
                    ),
                    style = TelemetryMonoSmall,
                    color = Color.White
                )
            }
        }

        // Bottom Controls Bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(R.string.cd_toggle_playback),
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("video_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_toggle_audio),
                        tint = Color.White
                    )
                }
            }
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("video_fullscreen_button")
            ) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    contentDescription = stringResource(R.string.cd_toggle_fullscreen),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun WeatherCamFrameStage(
    camera: AirportCameraFeed,
    isOnline: Boolean,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onRefresh: () -> Unit
) {
    val frames = camera.angleFrames
    var selectedAngleIdx by remember(camera.id, frames.size) { mutableIntStateOf(0) }
    val currentFrameUrl = frames.getOrNull(selectedAngleIdx)?.imageUrl ?: camera.snapshotImageUrl

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (frames.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                frames.forEachIndexed { idx, frame ->
                    FilterChip(
                        selected = idx == selectedAngleIdx,
                        onClick = { selectedAngleIdx = idx },
                        label = { Text(frame.directionLabel) },
                        modifier = Modifier.testTag("weathercam_angle_${idx}")
                    )
                }
            }
        }

        val frameContent: @Composable (Modifier) -> Unit = { mod ->
            Box(
                modifier = mod.background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (!isOnline) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.85f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = AmberAltitude,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.live_offline_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onRefresh,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("video_retry_button")
                        ) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                } else {
                    SubcomposeAsyncImage(
                        model = currentFrameUrl,
                        contentDescription = camera.cameraTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = SkyCyan)
                            }
                        },
                        error = {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = AmberAltitude
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.live_frame_unavailable),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = onRefresh,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("video_retry_button")
                                ) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = frames.getOrNull(selectedAngleIdx)?.directionLabel ?: "FAA WEATHERCAM (DELAYED)",
                        style = TelemetryMonoSmall,
                        color = AmberAltitude,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.live_verify_stream),
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = stringResource(R.string.cd_toggle_fullscreen),
                            tint = Color.White
                        )
                    }
                }
            }
        }

        if (isFullscreen) {
            BackHandler(enabled = true) {
                onToggleFullscreen()
            }
            Dialog(
                onDismissRequest = onToggleFullscreen,
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                frameContent(Modifier.fillMaxSize())
            }
        } else {
            frameContent(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium)
            )
        }
    }
}

@Composable
private fun ExternalStreamPlaceholderStage(
    camera: AirportCameraFeed,
    isVerifying: Boolean,
    isOnline: Boolean,
    onOpenPortal: () -> Unit,
    onConfigureStream: () -> Unit,
    onVerify: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (!isOnline || camera.status == CameraStreamStatus.OFFLINE) {
                SquawkRed.copy(alpha = 0.6f)
            } else {
                AmberAltitude.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isVerifying) {
                CircularProgressIndicator(color = SkyCyan)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.live_status_verifying),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (!isOnline) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = AmberAltitude,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.live_offline_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.live_offline_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onVerify,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("video_retry_button")
                ) {
                    Text(stringResource(R.string.retry), maxLines = 1)
                }
            } else {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = null,
                    tint = if (camera.status == CameraStreamStatus.OFFLINE) SquawkRed else AmberAltitude,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (camera.status == CameraStreamStatus.OFFLINE) {
                        stringResource(R.string.live_stream_offline_title)
                    } else {
                        stringResource(R.string.live_external_config_title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = camera.statusNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenPortal,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("camera_open_portal_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.live_open_portal), maxLines = 1)
                    }

                    if (camera.status == CameraStreamStatus.OFFLINE) {
                        OutlinedButton(
                            onClick = onVerify,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.retry), maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onConfigureStream,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(stringResource(R.string.live_attach_hls), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CameraStatusChip(status: CameraStreamStatus, modifier: Modifier = Modifier) {
    val (labelRes, color) = when (status) {
        CameraStreamStatus.OPERATIONAL -> R.string.live_status_operational to EmeraldAirborne
        CameraStreamStatus.EXTERNAL_CONFIG_REQUIRED -> R.string.live_status_external to AmberAltitude
        CameraStreamStatus.OFFLINE -> R.string.live_status_offline to SquawkRed
        CameraStreamStatus.VERIFYING -> R.string.live_status_verifying to SkyCyan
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
fun ContentFreshnessChip(freshness: ContentFreshness, modifier: Modifier = Modifier) {
    val (labelRes, color) = when (freshness) {
        ContentFreshness.LIVE -> R.string.live_freshness_live to EmeraldAirborne
        ContentFreshness.DELAYED -> R.string.live_freshness_delayed to AmberAltitude
        ContentFreshness.RECORDED -> R.string.live_freshness_recorded to SkyCyan
        ContentFreshness.UNAVAILABLE -> R.string.live_freshness_unavailable to SquawkRed
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.50f))
    ) {
        Text(
            text = stringResource(labelRes),
            style = TelemetryMonoSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ConfigureStreamUrlDialog(
    camera: AirportCameraFeed,
    errorText: String?,
    onSave: (String) -> Unit,
    onClearCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember(camera.id) { mutableStateOf(camera.streamUrl.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.live_configure_dialog_title)) },
        text = {
            ProvideSafeTextToolbar {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.live_configure_dialog_desc, camera.airportName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://.../stream.m3u8") },
                    singleLine = true,
                    isError = errorText != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("configure_stream_url_input")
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
                modifier = Modifier.testTag("configure_stream_save_button")
            ) {
                Text(stringResource(R.string.live_verify_and_save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (camera.isUserConfigured) {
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
