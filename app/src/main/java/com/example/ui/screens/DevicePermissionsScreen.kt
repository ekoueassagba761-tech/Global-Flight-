package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.AudioOutputRouteInfo
import com.example.data.model.AudioRouteKind
import com.example.data.model.BluetoothHardwareDevice
import com.example.data.model.DeviceCapabilityId
import com.example.data.model.DeviceHardwareUiState
import com.example.data.model.DevicePermissionEntry
import com.example.data.model.PermissionGrantStatus
import com.example.ui.auth.findActivity
import com.example.ui.components.SpotterCameraDialog
import com.example.ui.theme.AmberAltitude
import com.example.ui.theme.EmeraldAirborne
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SquawkRed
import com.example.ui.theme.TelemetryMonoMedium
import com.example.ui.theme.TelemetryMonoSmall
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePermissionsScreen(
    uiState: DeviceHardwareUiState,
    locationPermissions: Array<String>,
    bluetoothPermissions: Array<String>,
    trackedFlightCount: Int,
    emergencyFlightCount: Int,
    onRefreshPermissions: (Activity?) -> Unit,
    onRecordPermissionAttempt: (DeviceCapabilityId, Activity?) -> Unit,
    onFetchCurrentGps: () -> Unit,
    onStartBluetoothScan: () -> Unit,
    onStopBluetoothScan: () -> Unit,
    onConnectOrPairBluetooth: (String, () -> Unit) -> Unit,
    onImportDocument: (Uri) -> Unit,
    onSelectMedia: (Uri) -> Unit,
    onPhotoCaptured: (Uri) -> Unit,
    onStartVoiceTest: () -> Unit,
    onStopVoiceTest: () -> Unit,
    onSendSummaryNotification: (Int, Int) -> Unit,
    onTestVibration: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var showSpotterCamera by remember { mutableStateOf(false) }
    var launchCameraOnGrant by remember { mutableStateOf(false) }
    var startVoiceOnGrant by remember { mutableStateOf(false) }
    var sendNotifyOnGrant by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, activity) {
        onRefreshPermissions(activity)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions(activity)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        onRecordPermissionAttempt(DeviceCapabilityId.LOCATION, activity)
        if (grants.values.any { it }) {
            onFetchCurrentGps()
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRecordPermissionAttempt(DeviceCapabilityId.MICROPHONE, activity)
        if (granted && startVoiceOnGrant) {
            onStartVoiceTest()
        }
        startVoiceOnGrant = false
    }

    val bluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        onRecordPermissionAttempt(DeviceCapabilityId.BLUETOOTH, activity)
        if (grants.values.all { it }) {
            onRefreshPermissions(activity)
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRecordPermissionAttempt(DeviceCapabilityId.NOTIFICATIONS, activity)
        if (granted && sendNotifyOnGrant) {
            onSendSummaryNotification(trackedFlightCount, emergencyFlightCount)
        }
        sendNotifyOnGrant = false
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRecordPermissionAttempt(DeviceCapabilityId.CAMERA, activity)
        if (granted && launchCameraOnGrant) {
            showSpotterCamera = true
        }
        launchCameraOnGrant = false
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshPermissions(activity)
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportDocument(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSelectMedia(uri)
        }
    }

    val launchDocumentPicker = {
        openDocumentLauncher.launch(
            arrayOf("application/json", "text/csv", "text/plain", "application/gpx+xml", "*/*")
        )
    }

    val requestForCapability: (DeviceCapabilityId) -> Unit = { capabilityId ->
        when (capabilityId) {
            DeviceCapabilityId.LOCATION -> locationLauncher.launch(locationPermissions)
            DeviceCapabilityId.MICROPHONE -> {
                startVoiceOnGrant = false
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            DeviceCapabilityId.BLUETOOTH -> bluetoothLauncher.launch(bluetoothPermissions)
            DeviceCapabilityId.NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    sendNotifyOnGrant = false
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onOpenAppSettings()
                }
            }
            DeviceCapabilityId.CAMERA -> {
                launchCameraOnGrant = false
                cameraLauncher.launch(Manifest.permission.CAMERA)
            }
            DeviceCapabilityId.FILE_IMPORT -> launchDocumentPicker()
            DeviceCapabilityId.VIBRATION -> onTestVibration()
        }
    }

    val readyCount = uiState.permissions.count { it.isGrantedOrReady }
    val totalCount = uiState.permissions.size.coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = stringResource(R.string.device_permissions_kicker),
                        style = TelemetryMonoSmall,
                        color = SkyCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.device_permissions_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("device_permissions_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_back)
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { onRefreshPermissions(activity) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("device_permissions_topbar_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.device_permissions_refresh),
                        tint = SkyCyan
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "permissions_summary_card") {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)
                        ),
                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.device_permissions_summary_count,
                                        readyCount,
                                        totalCount
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (readyCount == totalCount) EmeraldAirborne else SkyCyan,
                                    modifier = Modifier.testTag("device_permissions_summary_count")
                                )
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (readyCount == totalCount) EmeraldAirborne else SkyCyan
                                )
                            }
                            Text(
                                text = stringResource(R.string.device_permissions_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.device_permissions_settings_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRefreshPermissions(activity) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("device_permissions_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.device_permissions_refresh),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onOpenAppSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("device_permissions_open_settings")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.device_permissions_open_settings),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                items(
                    items = uiState.permissions,
                    key = { it.id.name }
                ) { entry ->
                    DevicePermissionCard(
                        entry = entry,
                        onRequestOrAction = { requestForCapability(entry.id) },
                        onOpenAppSettings = onOpenAppSettings
                    )
                }

                item(key = "live_gps_card") {
                    LiveGpsHardwareCard(
                        uiState = uiState,
                        onFetchGps = onFetchCurrentGps,
                        onOpenLocationSettings = onOpenLocationSettings
                    )
                }

                item(key = "bluetooth_audio_card") {
                    BluetoothAndAudioHardwareCard(
                        uiState = uiState,
                        onRequestBluetoothPermissions = {
                            bluetoothLauncher.launch(bluetoothPermissions)
                        },
                        onEnableBluetoothAdapter = {
                            runCatching {
                                enableBluetoothLauncher.launch(
                                    Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                                )
                            }.onFailure {
                                onOpenBluetoothSettings()
                            }
                        },
                        onStartScan = onStartBluetoothScan,
                        onStopScan = onStopBluetoothScan,
                        onConnectDevice = { address ->
                            onConnectOrPairBluetooth(address, onOpenBluetoothSettings)
                        },
                        onOpenBluetoothSettings = onOpenBluetoothSettings
                    )
                }

                item(key = "live_hardware_actions_card") {
                    val hasCameraGranted = uiState.permissions
                        .firstOrNull { it.id == DeviceCapabilityId.CAMERA }
                        ?.status == PermissionGrantStatus.GRANTED
                    val hasMicGranted = uiState.permissions
                        .firstOrNull { it.id == DeviceCapabilityId.MICROPHONE }
                        ?.status == PermissionGrantStatus.GRANTED
                    val hasNotifGranted = uiState.permissions
                        .firstOrNull { it.id == DeviceCapabilityId.NOTIFICATIONS }
                        ?.status == PermissionGrantStatus.GRANTED

                    LiveHardwareActionsCard(
                        uiState = uiState,
                        onImportDocument = launchDocumentPicker,
                        onSelectPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onOpenCamera = {
                            if (hasCameraGranted) {
                                showSpotterCamera = true
                            } else {
                                launchCameraOnGrant = true
                                cameraLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onVoiceAction = {
                            if (uiState.voiceState.isListening) {
                                onStopVoiceTest()
                            } else if (hasMicGranted) {
                                onStartVoiceTest()
                            } else {
                                startVoiceOnGrant = true
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onSendNotification = {
                            if (hasNotifGranted) {
                                onSendSummaryNotification(trackedFlightCount, emergencyFlightCount)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                sendNotifyOnGrant = true
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onOpenAppSettings()
                            }
                        },
                        onTestVibration = onTestVibration
                    )
                }

                item(key = "platform_architecture_card") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("platform_architecture_card"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = SkyCyan
                                )
                                Text(
                                    text = stringResource(R.string.platform_native_note_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = stringResource(R.string.platform_native_note_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSpotterCamera) {
        SpotterCameraDialog(
            onPhotoCaptured = { uri ->
                onPhotoCaptured(uri)
                showSpotterCamera = false
            },
            onDismiss = { showSpotterCamera = false }
        )
    }
}

@Composable
private fun DevicePermissionCard(
    entry: DevicePermissionEntry,
    onRequestOrAction: () -> Unit,
    onOpenAppSettings: () -> Unit
) {
    val (nameRes, purposeRes, ctaRes, icon) = capabilityCopy(entry.id)
    val (statusRes, statusColor) = permissionStatusStyle(entry.status)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perm_card_${entry.id.name}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (entry.isDenied) SquawkRed.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(nameRes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (entry.detailNote.isNotBlank()) {
                            Text(
                                text = entry.detailNote,
                                style = TelemetryMonoSmall,
                                color = SkyCyan
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = stringResource(statusRes),
                        style = TelemetryMonoSmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                            .testTag("perm_status_${entry.id.name}")
                    )
                }
            }

            Text(
                text = stringResource(purposeRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (entry.manifestPermissions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.manifestPermissions.forEach { perm ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = perm.substringAfterLast('.'),
                                style = TelemetryMonoSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (entry.isDenied) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SquawkRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SquawkRed.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("perm_denied_notice_${entry.id.name}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = SquawkRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (entry.status == PermissionGrantStatus.PERMANENTLY_DENIED) {
                                        R.string.device_permissions_perm_denied_help
                                    } else {
                                        R.string.device_permissions_denied_retry_help
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.device_permissions_settings_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val showPrimaryRequest = entry.status == PermissionGrantStatus.NOT_REQUESTED ||
                    entry.status == PermissionGrantStatus.DENIED_CAN_RETRY ||
                    entry.status == PermissionGrantStatus.ZERO_PERMISSION_SYSTEM_PICKER ||
                    entry.status == PermissionGrantStatus.HARDWARE_SUPPORTED

                if (showPrimaryRequest) {
                    Button(
                        onClick = onRequestOrAction,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("perm_action_${entry.id.name}")
                    ) {
                        Text(
                            text = stringResource(ctaRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (entry.status == PermissionGrantStatus.PERMANENTLY_DENIED) {
                    Button(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("perm_action_${entry.id.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.device_permissions_open_settings),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (entry.status == PermissionGrantStatus.GRANTED) {
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("perm_settings_${entry.id.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.device_permissions_open_settings),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveGpsHardwareCard(
    uiState: DeviceHardwareUiState,
    onFetchGps: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.GpsFixed, contentDescription = null, tint = SkyCyan)
                Text(
                    text = stringResource(R.string.hardware_gps_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!uiState.isLocationEnabledInOs) {
                Text(
                    text = stringResource(R.string.hardware_gps_os_disabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberAltitude
                )
            }

            uiState.latestGpsFix?.let { fix ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = EmeraldAirborne.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, EmeraldAirborne.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.hardware_gps_coords,
                                fix.latitude,
                                fix.longitude,
                                fix.provider.uppercase()
                            ),
                            style = TelemetryMonoSmall,
                            color = EmeraldAirborne
                        )
                        fix.accuracyMeters?.let { acc ->
                            Text(
                                text = stringResource(R.string.hardware_gps_accuracy, acc.roundToInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            uiState.gpsErrorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = SquawkRed
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onFetchGps,
                    enabled = !uiState.isFetchingGps,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_gps_fetch_button")
                ) {
                    if (uiState.isFetchingGps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.hardware_gps_fetching),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.hardware_gps_fetch),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenLocationSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_gps_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.hardware_gps_open_os_settings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BluetoothAndAudioHardwareCard(
    uiState: DeviceHardwareUiState,
    onRequestBluetoothPermissions: () -> Unit,
    onEnableBluetoothAdapter: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onOpenBluetoothSettings: () -> Unit
) {
    val hasBtPermission = uiState.permissions
        .firstOrNull { it.id == DeviceCapabilityId.BLUETOOTH }
        ?.isGrantedOrReady == true

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Bluetooth, contentDescription = null, tint = SkyCyan)
                Text(
                    text = stringResource(R.string.hardware_bt_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (uiState.audioOutputRoutes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.audioOutputRoutes.forEach { route ->
                        AudioRouteBadge(route = route)
                    }
                }
            }

            if (!uiState.bluetoothSupported) {
                Text(
                    text = stringResource(R.string.perm_status_unsupported),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!uiState.bluetoothEnabled) {
                Text(
                    text = stringResource(R.string.hardware_bt_disabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberAltitude
                )
                Button(
                    onClick = {
                        if (!hasBtPermission) onRequestBluetoothPermissions() else onEnableBluetoothAdapter()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("hardware_bt_enable_button")
                ) {
                    Text(stringResource(R.string.hardware_bt_enable_adapter))
                }
            }

            uiState.bluetoothStatusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = TelemetryMonoSmall,
                    color = SkyCyan
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        if (!hasBtPermission) {
                            onRequestBluetoothPermissions()
                        } else if (uiState.isBluetoothScanning) {
                            onStopScan()
                        } else {
                            onStartScan()
                        }
                    },
                    enabled = uiState.bluetoothSupported,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_bt_scan_button")
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.isBluetoothScanning) R.string.hardware_bt_stop_scan else R.string.hardware_bt_scan
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_bt_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.hardware_bt_settings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (uiState.bluetoothDevices.isEmpty()) {
                Text(
                    text = stringResource(R.string.hardware_bt_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.bluetoothDevices.forEach { device ->
                        BluetoothDeviceRow(
                            device = device,
                            onAction = { onConnectDevice(device.address) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioRouteBadge(route: AudioOutputRouteInfo) {
    val icon = when (route.kind) {
        AudioRouteKind.BLUETOOTH -> Icons.Default.Bluetooth
        AudioRouteKind.WIRED -> Icons.Default.Headphones
        AudioRouteKind.USB -> Icons.Default.Usb
        AudioRouteKind.SPEAKER -> Icons.Default.Speaker
    }
    val tint = if (route.kind == AudioRouteKind.BLUETOOTH) EmeraldAirborne else SkyCyan
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(
                text = stringResource(R.string.hardware_bt_audio_route, route.productName),
                style = TelemetryMonoSmall,
                color = tint
            )
        }
    }
}

@Composable
private fun BluetoothDeviceRow(
    device: BluetoothHardwareDevice,
    onAction: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusLabel = when {
                    device.isConnected -> stringResource(R.string.hardware_bt_connected)
                    device.isBonded -> stringResource(R.string.hardware_bt_paired)
                    else -> stringResource(R.string.hardware_bt_discovered)
                }
                Text(
                    text = "${device.address} • $statusLabel",
                    style = TelemetryMonoSmall,
                    color = if (device.isConnected) EmeraldAirborne else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("bt_device_action_${device.address}")
            ) {
                Text(
                    text = stringResource(
                        if (device.isBonded) R.string.hardware_bt_connect else R.string.hardware_bt_pair
                    )
                )
            }
        }
    }
}

@Composable
private fun LiveHardwareActionsCard(
    uiState: DeviceHardwareUiState,
    onImportDocument: () -> Unit,
    onSelectPhoto: () -> Unit,
    onOpenCamera: () -> Unit,
    onVoiceAction: () -> Unit,
    onSendNotification: () -> Unit,
    onTestVibration: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SkyCyan)
                Text(
                    text = stringResource(R.string.hardware_tools_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onImportDocument,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_import_file_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.hardware_import_file),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSelectPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_pick_photo_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.hardware_pick_photo),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenCamera,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_open_camera_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.hardware_camera_open),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onVoiceAction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_voice_test_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (uiState.voiceState.isListening) R.string.flights_voice_stop else R.string.hardware_voice_test
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSendNotification,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_notify_test_button")
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.hardware_notify_test),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onTestVibration,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hardware_vibration_test_button")
                ) {
                    Icon(Icons.Default.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.perm_vibration_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (uiState.voiceState.isListening) {
                Text(
                    text = if (uiState.voiceState.partialText.isNotBlank()) {
                        "${stringResource(R.string.hardware_voice_listening)} (${uiState.voiceState.partialText})"
                    } else {
                        stringResource(R.string.hardware_voice_listening)
                    },
                    style = TelemetryMonoSmall,
                    color = SkyCyan
                )
            } else if (!uiState.voiceState.recognizedQuery.isNullOrBlank()) {
                Text(
                    text = "Voice recognized: ${uiState.voiceState.recognizedQuery}",
                    style = TelemetryMonoSmall,
                    color = EmeraldAirborne
                )
            }
            uiState.voiceState.errorMessage?.let { err ->
                Text(text = err, style = MaterialTheme.typography.bodySmall, color = SquawkRed)
            }

            uiState.latestImportedFile?.let { imported ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.hardware_imported_label,
                                imported.displayName,
                                imported.sizeBytes
                            ),
                            style = TelemetryMonoMedium,
                            color = SkyCyan
                        )
                        Text(
                            text = if (imported.extractedTokens.isNotEmpty()) {
                                stringResource(
                                    R.string.hardware_imported_tokens,
                                    imported.extractedTokens.joinToString(", ")
                                )
                            } else {
                                stringResource(R.string.hardware_imported_none)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            uiState.fileImportErrorMessage?.let { err ->
                Text(text = err, style = MaterialTheme.typography.bodySmall, color = SquawkRed)
            }
            uiState.latestSelectedMediaUri?.let { uri ->
                Text(
                    text = stringResource(R.string.hardware_photo_selected, uri),
                    style = TelemetryMonoSmall,
                    color = EmeraldAirborne,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            uiState.latestCapturedPhotoUri?.let { uri ->
                Text(
                    text = stringResource(R.string.hardware_photo_captured, uri),
                    style = TelemetryMonoSmall,
                    color = EmeraldAirborne,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            uiState.notificationStatusMessage?.let { msg ->
                Text(text = msg, style = MaterialTheme.typography.bodySmall, color = SkyCyan)
            }
            uiState.vibrationStatusMessage?.let { msg ->
                Text(text = msg, style = MaterialTheme.typography.bodySmall, color = SkyCyan)
            }
        }
    }
}

private data class CapabilityCopy(
    val nameRes: Int,
    val purposeRes: Int,
    val ctaRes: Int,
    val icon: ImageVector
)

private fun capabilityCopy(id: DeviceCapabilityId): CapabilityCopy = when (id) {
    DeviceCapabilityId.LOCATION -> CapabilityCopy(
        nameRes = R.string.perm_location_name,
        purposeRes = R.string.perm_location_purpose,
        ctaRes = R.string.perm_location_cta,
        icon = Icons.Default.GpsFixed
    )
    DeviceCapabilityId.MICROPHONE -> CapabilityCopy(
        nameRes = R.string.perm_mic_name,
        purposeRes = R.string.perm_mic_purpose,
        ctaRes = R.string.perm_mic_cta,
        icon = Icons.Default.Mic
    )
    DeviceCapabilityId.BLUETOOTH -> CapabilityCopy(
        nameRes = R.string.perm_bluetooth_name,
        purposeRes = R.string.perm_bluetooth_purpose,
        ctaRes = R.string.perm_bluetooth_cta,
        icon = Icons.Default.Bluetooth
    )
    DeviceCapabilityId.NOTIFICATIONS -> CapabilityCopy(
        nameRes = R.string.perm_notifications_name,
        purposeRes = R.string.perm_notifications_purpose,
        ctaRes = R.string.perm_notifications_cta,
        icon = Icons.Default.NotificationsActive
    )
    DeviceCapabilityId.CAMERA -> CapabilityCopy(
        nameRes = R.string.perm_camera_name,
        purposeRes = R.string.perm_camera_purpose,
        ctaRes = R.string.perm_camera_cta,
        icon = Icons.Default.CameraAlt
    )
    DeviceCapabilityId.FILE_IMPORT -> CapabilityCopy(
        nameRes = R.string.perm_file_name,
        purposeRes = R.string.perm_file_purpose,
        ctaRes = R.string.perm_file_cta,
        icon = Icons.Default.FolderOpen
    )
    DeviceCapabilityId.VIBRATION -> CapabilityCopy(
        nameRes = R.string.perm_vibration_name,
        purposeRes = R.string.perm_vibration_purpose,
        ctaRes = R.string.perm_vibration_cta,
        icon = Icons.Default.Vibration
    )
}

private fun permissionStatusStyle(status: PermissionGrantStatus): Pair<Int, Color> = when (status) {
    PermissionGrantStatus.GRANTED -> R.string.perm_status_granted to EmeraldAirborne
    PermissionGrantStatus.NOT_REQUESTED -> R.string.perm_status_not_requested to SkyCyan
    PermissionGrantStatus.DENIED_CAN_RETRY -> R.string.perm_status_denied to AmberAltitude
    PermissionGrantStatus.PERMANENTLY_DENIED -> R.string.perm_status_permanently_denied to SquawkRed
    PermissionGrantStatus.ZERO_PERMISSION_SYSTEM_PICKER -> R.string.perm_status_zero_permission to EmeraldAirborne
    PermissionGrantStatus.HARDWARE_SUPPORTED -> R.string.perm_status_hardware_ready to EmeraldAirborne
    PermissionGrantStatus.HARDWARE_UNSUPPORTED -> R.string.perm_status_unsupported to Color(0xFF94A3B8)
}
