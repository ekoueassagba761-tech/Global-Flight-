package com.example.data.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import android.os.CancellationSignal
import com.example.data.model.AudioOutputRouteInfo
import com.example.data.model.AudioRouteKind
import com.example.data.model.DeviceCapabilityId
import com.example.data.model.DevicePermissionEntry
import com.example.data.model.GpsFixReading
import com.example.data.model.ImportedFlightFileSummary
import com.example.data.model.PermissionGrantStatus
import com.example.data.model.sanitizeSearchToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class DevicePermissionsManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun locationPermissions(): Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun microphonePermissions(): Array<String> = arrayOf(
        Manifest.permission.RECORD_AUDIO
    )

    fun bluetoothPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }

    fun notificationPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyArray()
        }

    fun cameraPermissions(): Array<String> = arrayOf(
        Manifest.permission.CAMERA
    )

    fun markPermissionRequested(id: DeviceCapabilityId) {
        prefs.edit().putBoolean(KEY_REQ_PREFIX + id.name, true).apply()
    }

    private fun wasRequestedBefore(id: DeviceCapabilityId): Boolean =
        prefs.getBoolean(KEY_REQ_PREFIX + id.name, false)

    fun hasAnyLocationPermission(): Boolean =
        isPermissionGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isPermissionGranted(Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasFineLocationPermission(): Boolean =
        isPermissionGranted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasMicrophonePermission(): Boolean =
        isPermissionGranted(Manifest.permission.RECORD_AUDIO)

    fun hasBluetoothPermissions(): Boolean =
        bluetoothPermissions().all { isPermissionGranted(it) }

    fun hasBluetoothConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isPermissionGranted(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true
        }

    fun hasBluetoothScanPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isPermissionGranted(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            hasAnyLocationPermission()
        }

    fun hasNotificationPermission(): Boolean {
        val runtimeOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isPermissionGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        return runtimeOk && NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    fun hasCameraPermission(): Boolean =
        isPermissionGranted(Manifest.permission.CAMERA)

    fun isLocationEnabledInOs(): Boolean {
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(lm) }.getOrDefault(false)
    }

    fun isVibratorSupported(): Boolean {
        val vibrator = resolveVibrator() ?: return false
        return runCatching { vibrator.hasVibrator() }.getOrDefault(false)
    }

    fun isBluetoothHardwareSupported(): Boolean {
        val pm = appContext.packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) ||
            pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
    }

    fun isMicrophoneHardwareSupported(): Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

    fun isCameraHardwareSupported(): Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    fun buildPermissionSnapshot(activity: Activity?): List<DevicePermissionEntry> {
        val locationStatus = when {
            hasAnyLocationPermission() -> PermissionGrantStatus.GRANTED
            else -> resolveDeniedStatus(DeviceCapabilityId.LOCATION, locationPermissions(), activity)
        }
        val micStatus = when {
            !isMicrophoneHardwareSupported() -> PermissionGrantStatus.HARDWARE_UNSUPPORTED
            hasMicrophonePermission() -> PermissionGrantStatus.GRANTED
            else -> resolveDeniedStatus(DeviceCapabilityId.MICROPHONE, microphonePermissions(), activity)
        }
        val btStatus = when {
            !isBluetoothHardwareSupported() -> PermissionGrantStatus.HARDWARE_UNSUPPORTED
            hasBluetoothPermissions() -> PermissionGrantStatus.GRANTED
            else -> resolveDeniedStatus(DeviceCapabilityId.BLUETOOTH, bluetoothPermissions(), activity)
        }
        val notifStatus = when {
            hasNotificationPermission() -> PermissionGrantStatus.GRANTED
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                if (isPermissionGranted(Manifest.permission.POST_NOTIFICATIONS) &&
                    !NotificationManagerCompat.from(appContext).areNotificationsEnabled()
                ) {
                    PermissionGrantStatus.PERMANENTLY_DENIED
                } else {
                    resolveDeniedStatus(
                        DeviceCapabilityId.NOTIFICATIONS,
                        notificationPermissions(),
                        activity
                    )
                }
            }
            else -> PermissionGrantStatus.PERMANENTLY_DENIED
        }
        val cameraStatus = when {
            !isCameraHardwareSupported() -> PermissionGrantStatus.HARDWARE_UNSUPPORTED
            hasCameraPermission() -> PermissionGrantStatus.GRANTED
            else -> resolveDeniedStatus(DeviceCapabilityId.CAMERA, cameraPermissions(), activity)
        }
        val vibStatus = if (isVibratorSupported()) {
            PermissionGrantStatus.HARDWARE_SUPPORTED
        } else {
            PermissionGrantStatus.HARDWARE_UNSUPPORTED
        }

        return listOf(
            DevicePermissionEntry(
                id = DeviceCapabilityId.LOCATION,
                manifestPermissions = locationPermissions().toList(),
                status = locationStatus,
                isHardwareSupported = true,
                detailNote = if (hasFineLocationPermission()) "GPS Precise" else if (hasAnyLocationPermission()) "Coarse" else ""
            ),
            DevicePermissionEntry(
                id = DeviceCapabilityId.MICROPHONE,
                manifestPermissions = microphonePermissions().toList(),
                status = micStatus,
                isHardwareSupported = isMicrophoneHardwareSupported()
            ),
            DevicePermissionEntry(
                id = DeviceCapabilityId.BLUETOOTH,
                manifestPermissions = bluetoothPermissions().toList(),
                status = btStatus,
                isHardwareSupported = isBluetoothHardwareSupported()
            ),
            DevicePermissionEntry(
                id = DeviceCapabilityId.NOTIFICATIONS,
                manifestPermissions = notificationPermissions().toList(),
                status = notifStatus,
                isHardwareSupported = true
            ),
            DevicePermissionEntry(
                id = DeviceCapabilityId.CAMERA,
                manifestPermissions = cameraPermissions().toList(),
                status = cameraStatus,
                isHardwareSupported = isCameraHardwareSupported()
            ),
            DevicePermissionEntry(
                id = DeviceCapabilityId.FILE_IMPORT,
                manifestPermissions = emptyList(),
                status = PermissionGrantStatus.ZERO_PERMISSION_SYSTEM_PICKER,
                isHardwareSupported = true
            ),
            DevicePermissionEntry(
                id = DeviceCapabilityId.VIBRATION,
                manifestPermissions = listOf(Manifest.permission.VIBRATE),
                status = vibStatus,
                isHardwareSupported = isVibratorSupported()
            )
        )
    }

    private fun resolveDeniedStatus(
        id: DeviceCapabilityId,
        permissions: Array<String>,
        activity: Activity?
    ): PermissionGrantStatus {
        val shouldShowRationale = activity != null && permissions.any { perm ->
            !isPermissionGranted(perm) &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
        }
        return when {
            shouldShowRationale -> PermissionGrantStatus.DENIED_CAN_RETRY
            wasRequestedBefore(id) -> PermissionGrantStatus.PERMANENTLY_DENIED
            else -> PermissionGrantStatus.NOT_REQUESTED
        }
    }

    private fun isPermissionGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    fun createAppSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", appContext.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createLocationSettingsIntent(): Intent =
        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createBluetoothSettingsIntent(): Intent =
        Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentGpsLocation(timeoutMs: Long = 6_000L): Result<GpsFixReading> {
        if (!hasAnyLocationPermission()) {
            return Result.failure(SecurityException("Location permission not granted"))
        }
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return Result.failure(IllegalStateException("LocationManager unavailable"))
        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            return Result.failure(IllegalStateException("Location services are turned off in Android settings"))
        }

        val isPrecise = hasFineLocationPermission()
        val orderedProviders = buildList {
            if (isPrecise && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
            if (lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                add(LocationManager.PASSIVE_PROVIDER)
            }
        }

        for (provider in orderedProviders) {
            val fresh = withTimeoutOrNull(timeoutMs) {
                requestSingleLocationFromProvider(lm, provider)
            }
            if (fresh != null) {
                return Result.success(fresh.toGpsFixReading(isPrecise))
            }
        }

        // Fall back to real cached hardware last-known location if live satellite lock timed out
        val lastKnown = orderedProviders.firstNotNullOfOrNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }
        return if (lastKnown != null) {
            Result.success(lastKnown.toGpsFixReading(isPrecise))
        } else {
            Result.failure(IllegalStateException("Waiting for hardware GPS fix"))
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocationFromProvider(
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancellationSignal = CancellationSignal()
        cont.invokeOnCancellation { cancellationSignal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                cancellationSignal,
                ContextCompat.getMainExecutor(appContext)
            ) { location ->
                if (cont.isActive) {
                    cont.resume(location)
                }
            }
        } catch (_: Throwable) {
            if (cont.isActive) cont.resume(null)
        }
    }

    private fun Location.toGpsFixReading(isPrecise: Boolean): GpsFixReading =
        GpsFixReading(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else null,
            altitudeMeters = if (hasAltitude()) altitude else null,
            provider = provider ?: "gps",
            timestampMs = time,
            isPrecise = isPrecise
        )

    fun getActiveAudioOutputRoutes(): List<AudioOutputRouteInfo> {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return emptyList()
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return devices.mapNotNull { info -> mapAudioDevice(info) }
            .distinctBy { "${it.kind}_${it.productName}_${it.typeLabel}" }
    }

    fun observeAudioOutputRoutes(): Flow<List<AudioOutputRouteInfo>> = callbackFlow {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                trySend(getActiveAudioOutputRoutes())
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                trySend(getActiveAudioOutputRoutes())
            }
        }
        audioManager.registerAudioDeviceCallback(callback, null)
        trySend(getActiveAudioOutputRoutes())
        awaitClose { audioManager.unregisterAudioDeviceCallback(callback) }
    }

    private fun mapAudioDevice(info: AudioDeviceInfo): AudioOutputRouteInfo? {
        val (kind, typeLabel) = when (info.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> AudioRouteKind.BLUETOOTH to "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> AudioRouteKind.BLUETOOTH to "Bluetooth SCO"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> AudioRouteKind.BLUETOOTH to "Bluetooth LE Headset"
            AudioDeviceInfo.TYPE_BLE_SPEAKER -> AudioRouteKind.BLUETOOTH to "Bluetooth LE Speaker"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> AudioRouteKind.WIRED to "Wired Headset"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> AudioRouteKind.WIRED to "Wired Headphones"
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE -> AudioRouteKind.USB to "USB Audio"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioRouteKind.SPEAKER to "Built-in Speaker"
            else -> return null
        }
        val rawName = info.productName?.toString()?.trim().orEmpty()
        val displayName = rawName.ifBlank { typeLabel }
        return AudioOutputRouteInfo(
            id = info.id,
            productName = displayName,
            typeLabel = typeLabel,
            kind = kind
        )
    }

    fun triggerHapticPulse(durationMs: Long = 45L, isAlertPattern: Boolean = false): Boolean {
        val vibrator = resolveVibrator() ?: return false
        if (!runCatching { vibrator.hasVibrator() }.getOrDefault(false)) return false

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (isAlertPattern) {
                    VibrationEffect.createWaveform(longArrayOf(0L, 65L, 70L, 95L), -1)
                } else {
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                if (isAlertPattern) {
                    vibrator.vibrate(longArrayOf(0L, 65L, 70L, 95L), -1)
                } else {
                    vibrator.vibrate(durationMs)
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    suspend fun importFlightDocumentFromUri(uri: Uri): Result<ImportedFlightFileSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = appContext.contentResolver
                var displayName = uri.lastPathSegment ?: "imported_file"
                var sizeBytes = 0L

                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let {
                                    displayName = it
                                }
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                sizeBytes = cursor.getLong(sizeIdx)
                            }
                        }
                    }

                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                val rawBytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(MAX_IMPORT_READ_BYTES)
                    val read = input.read(buffer)
                    if (read > 0) buffer.copyOf(read) else ByteArray(0)
                } ?: throw IllegalStateException("Unable to open selected document stream")

                if (sizeBytes == 0L) {
                    sizeBytes = rawBytes.size.toLong()
                }
                val text = rawBytes.toString(Charsets.UTF_8)
                val extractedTokens = extractAviationTokensFromText(text)
                val snippet = text
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(180)

                ImportedFlightFileSummary(
                    uriString = uri.toString(),
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    extractedTokens = extractedTokens,
                    previewSnippet = snippet
                )
            }
        }

    companion object {
        private const val PREFS_NAME = "device_perm_prefs"
        private const val KEY_REQ_PREFIX = "requested_"
        private const val MAX_IMPORT_READ_BYTES = 262_144

        internal fun extractAviationTokensFromText(rawText: String): List<String> {
            val callsignOrHexRegex = Regex("\\b(?:[A-Z]{2,3}[0-9]{1,4}[A-Z]?|[0-9a-fA-F]{6})\\b")
            return callsignOrHexRegex.findAll(rawText)
                .map { sanitizeSearchToken(it.value) }
                .filter { it.length >= 4 }
                .distinct()
                .take(40)
                .toList()
        }
    }
}
