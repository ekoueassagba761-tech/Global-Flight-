package com.example.ui

import android.app.Activity
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.hardware.AviationNotificationManager
import com.example.data.hardware.BluetoothConnectOutcome
import com.example.data.hardware.BluetoothController
import com.example.data.hardware.DevicePermissionsManager
import com.example.data.hardware.VoiceRecognitionHelper
import com.example.data.model.DeviceCapabilityId
import com.example.data.model.DeviceHardwareUiState
import com.example.data.model.FlightState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DeviceHardwareViewModel(application: Application) : AndroidViewModel(application) {
    val permissionsManager = DevicePermissionsManager(application)
    val bluetoothController = BluetoothController(application, permissionsManager)
    val notificationManager = AviationNotificationManager(application, permissionsManager)
    val voiceHelper = VoiceRecognitionHelper(application, permissionsManager)

    private val _uiState = MutableStateFlow(
        DeviceHardwareUiState(
            permissions = permissionsManager.buildPermissionSnapshot(null),
            isLocationEnabledInOs = permissionsManager.isLocationEnabledInOs(),
            audioOutputRoutes = permissionsManager.getActiveAudioOutputRoutes(),
            bluetoothSupported = permissionsManager.isBluetoothHardwareSupported(),
            vibrationSupported = permissionsManager.isVibratorSupported()
        )
    )
    val uiState: StateFlow<DeviceHardwareUiState> = _uiState.asStateFlow()

    init {
        notificationManager.ensureNotificationChannel()
        bluetoothController.startObserving()

        permissionsManager.observeAudioOutputRoutes()
            .onEach { routes ->
                _uiState.update { it.copy(audioOutputRoutes = routes) }
            }
            .launchIn(viewModelScope)

        bluetoothController.state
            .onEach { bt ->
                _uiState.update {
                    it.copy(
                        bluetoothSupported = bt.isSupported,
                        bluetoothEnabled = bt.isEnabled,
                        isBluetoothScanning = bt.isScanning,
                        bluetoothDevices = bt.devices,
                        bluetoothStatusMessage = bt.statusMessage ?: it.bluetoothStatusMessage
                    )
                }
            }
            .launchIn(viewModelScope)

        voiceHelper.state
            .onEach { voice ->
                _uiState.update { it.copy(voiceState = voice) }
            }
            .launchIn(viewModelScope)
    }

    fun refreshPermissions(activity: Activity? = null) {
        bluetoothController.refreshState()
        _uiState.update {
            it.copy(
                permissions = permissionsManager.buildPermissionSnapshot(activity),
                isLocationEnabledInOs = permissionsManager.isLocationEnabledInOs(),
                audioOutputRoutes = permissionsManager.getActiveAudioOutputRoutes(),
                vibrationSupported = permissionsManager.isVibratorSupported()
            )
        }
    }

    fun recordPermissionRequestAttempt(
        capabilityId: DeviceCapabilityId,
        activity: Activity?
    ) {
        permissionsManager.markPermissionRequested(capabilityId)
        refreshPermissions(activity)
    }

    fun fetchCurrentGpsFix(onCoordinatesResolved: ((Double, Double) -> Unit)? = null) {
        if (!permissionsManager.hasAnyLocationPermission()) {
            _uiState.update {
                it.copy(
                    isFetchingGps = false,
                    gpsErrorMessage = "Location permission is not granted"
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingGps = true, gpsErrorMessage = null) }
            val result = permissionsManager.fetchCurrentGpsLocation()
            result.fold(
                onSuccess = { fix ->
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            latestGpsFix = fix,
                            gpsErrorMessage = null,
                            isLocationEnabledInOs = permissionsManager.isLocationEnabledInOs()
                        )
                    }
                    onCoordinatesResolved?.invoke(fix.latitude, fix.longitude)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            gpsErrorMessage = err.localizedMessage ?: "Unable to obtain GPS fix",
                            isLocationEnabledInOs = permissionsManager.isLocationEnabledInOs()
                        )
                    }
                }
            )
        }
    }

    fun startBluetoothScan() {
        val result = bluetoothController.startDiscovery()
        result.onFailure { err ->
            _uiState.update {
                it.copy(bluetoothStatusMessage = err.localizedMessage)
            }
        }
    }

    fun stopBluetoothScan() {
        bluetoothController.stopDiscovery()
    }

    fun connectOrPairBluetoothDevice(
        address: String,
        onRequireSystemBluetoothSettings: () -> Unit
    ) {
        when (val outcome = bluetoothController.connectOrPairDevice(address)) {
            is BluetoothConnectOutcome.PairingStarted -> {
                _uiState.update {
                    it.copy(bluetoothStatusMessage = "Pairing requested with ${outcome.deviceName}")
                }
            }
            is BluetoothConnectOutcome.GattConnecting -> {
                _uiState.update {
                    it.copy(bluetoothStatusMessage = "Connecting BLE GATT to ${outcome.deviceName}…")
                }
            }
            is BluetoothConnectOutcome.OpenSystemBluetoothSettings -> {
                _uiState.update {
                    it.copy(bluetoothStatusMessage = "Opening Android Bluetooth audio settings")
                }
                onRequireSystemBluetoothSettings()
            }
            is BluetoothConnectOutcome.PermissionRequired -> {
                _uiState.update {
                    it.copy(bluetoothStatusMessage = "Bluetooth permission required to connect")
                }
            }
            is BluetoothConnectOutcome.Failed -> {
                _uiState.update {
                    it.copy(bluetoothStatusMessage = outcome.reason)
                }
            }
        }
    }

    fun importAuthorizedDocument(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(fileImportErrorMessage = null) }
            val result = permissionsManager.importFlightDocumentFromUri(uri)
            result.fold(
                onSuccess = { summary ->
                    _uiState.update {
                        it.copy(
                            latestImportedFile = summary,
                            fileImportErrorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            fileImportErrorMessage = err.localizedMessage ?: "File import failed"
                        )
                    }
                }
            )
        }
    }

    fun recordSelectedMedia(uri: Uri) {
        _uiState.update { it.copy(latestSelectedMediaUri = uri.toString()) }
    }

    fun recordCapturedPhoto(uri: Uri) {
        _uiState.update { it.copy(latestCapturedPhotoUri = uri.toString()) }
    }

    fun handleLiveEmergencySquawks(flights: List<FlightState>) {
        val emergencies = flights.filter { it.isEmergencySquawk }
        if (emergencies.isNotEmpty()) {
            notificationManager.notifyEmergencySquawkIfNew(emergencies)
        }
    }

    fun sendLiveSummaryNotification(trackedCount: Int, emergencyCount: Int) {
        val sent = notificationManager.sendLiveAirspaceSummaryNotification(
            trackedCount = trackedCount,
            emergencyCount = emergencyCount
        )
        _uiState.update {
            it.copy(
                notificationStatusMessage = if (sent) {
                    "Aviation summary notification dispatched"
                } else {
                    "Notification permission required to dispatch alerts"
                }
            )
        }
    }

    fun triggerHardwareVibration(isAlertPattern: Boolean = false) {
        val ok = permissionsManager.triggerHapticPulse(isAlertPattern = isAlertPattern)
        _uiState.update {
            it.copy(
                vibrationStatusMessage = if (ok) {
                    "Hardware haptic feedback triggered"
                } else {
                    "Hardware vibrator unavailable on this device"
                }
            )
        }
    }

    fun startVoiceRecognition(onRecognizedQuery: (String) -> Unit) {
        voiceHelper.startListening(onRecognizedQuery)
    }

    fun stopVoiceRecognition() {
        voiceHelper.stopListening()
    }

    override fun onCleared() {
        super.onCleared()
        bluetoothController.stopObserving()
        voiceHelper.stopListening()
    }
}
