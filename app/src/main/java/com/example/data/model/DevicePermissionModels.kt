package com.example.data.model

enum class DeviceCapabilityId {
    LOCATION,
    MICROPHONE,
    BLUETOOTH,
    NOTIFICATIONS,
    CAMERA,
    FILE_IMPORT,
    VIBRATION
}

enum class PermissionGrantStatus {
    GRANTED,
    NOT_REQUESTED,
    DENIED_CAN_RETRY,
    PERMANENTLY_DENIED,
    ZERO_PERMISSION_SYSTEM_PICKER,
    HARDWARE_SUPPORTED,
    HARDWARE_UNSUPPORTED
}

data class DevicePermissionEntry(
    val id: DeviceCapabilityId,
    val manifestPermissions: List<String>,
    val status: PermissionGrantStatus,
    val isHardwareSupported: Boolean = true,
    val detailNote: String = ""
) {
    val isGrantedOrReady: Boolean
        get() = status == PermissionGrantStatus.GRANTED ||
            status == PermissionGrantStatus.ZERO_PERMISSION_SYSTEM_PICKER ||
            status == PermissionGrantStatus.HARDWARE_SUPPORTED

    val isDenied: Boolean
        get() = status == PermissionGrantStatus.DENIED_CAN_RETRY ||
            status == PermissionGrantStatus.PERMANENTLY_DENIED
}

data class GpsFixReading(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val provider: String = "",
    val timestampMs: Long = 0L,
    val isPrecise: Boolean = false
)

enum class AudioRouteKind {
    BLUETOOTH,
    WIRED,
    USB,
    SPEAKER
}

data class AudioOutputRouteInfo(
    val id: Int,
    val productName: String,
    val typeLabel: String,
    val kind: AudioRouteKind
)

data class BluetoothHardwareDevice(
    val name: String,
    val address: String,
    val isBonded: Boolean,
    val isConnected: Boolean,
    val isAudioDevice: Boolean,
    val isBleCapable: Boolean
)

data class ImportedFlightFileSummary(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedTokens: List<String>,
    val previewSnippet: String
)

data class VoiceRecognitionUiState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val recognizedQuery: String? = null,
    val rmsDb: Float = 0f,
    val errorMessage: String? = null,
    val isRecognizerAvailable: Boolean = true
)

data class DeviceHardwareUiState(
    val permissions: List<DevicePermissionEntry> = emptyList(),
    val isLocationEnabledInOs: Boolean = false,
    val isFetchingGps: Boolean = false,
    val latestGpsFix: GpsFixReading? = null,
    val gpsErrorMessage: String? = null,
    val audioOutputRoutes: List<AudioOutputRouteInfo> = emptyList(),
    val bluetoothSupported: Boolean = false,
    val bluetoothEnabled: Boolean = false,
    val isBluetoothScanning: Boolean = false,
    val bluetoothDevices: List<BluetoothHardwareDevice> = emptyList(),
    val bluetoothStatusMessage: String? = null,
    val latestImportedFile: ImportedFlightFileSummary? = null,
    val latestSelectedMediaUri: String? = null,
    val latestCapturedPhotoUri: String? = null,
    val fileImportErrorMessage: String? = null,
    val notificationStatusMessage: String? = null,
    val vibrationSupported: Boolean = false,
    val vibrationStatusMessage: String? = null,
    val voiceState: VoiceRecognitionUiState = VoiceRecognitionUiState()
)
