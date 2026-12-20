package com.example.data.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.example.data.model.BluetoothHardwareDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BluetoothControllerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val devices: List<BluetoothHardwareDevice> = emptyList(),
    val statusMessage: String? = null
)

class BluetoothController(
    context: Context,
    private val permissionsManager: DevicePermissionsManager
) {
    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BluetoothControllerState())
    val state: StateFlow<BluetoothControllerState> = _state.asStateFlow()

    private val discoveredMap = LinkedHashMap<String, BluetoothHardwareDevice>()
    private val connectedAddresses = mutableSetOf<String>()
    private var receiverRegistered = false
    private var activeGatt: BluetoothGatt? = null

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    refreshState()
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                    _state.value = _state.value.copy(isScanning = true)
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _state.value = _state.value.copy(isScanning = false)
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device = extractBluetoothDevice(intent) ?: return
                    if (permissionsManager.hasBluetoothConnectPermission()) {
                        upsertDevice(device, isConnected = device.address in connectedAddresses)
                        publishCombinedDevices()
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = extractBluetoothDevice(intent) ?: return
                    if (permissionsManager.hasBluetoothConnectPermission()) {
                        upsertDevice(device, isConnected = device.address in connectedAddresses)
                        publishCombinedDevices()
                    }
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = extractBluetoothDevice(intent) ?: return
                    connectedAddresses.add(device.address)
                    if (permissionsManager.hasBluetoothConnectPermission()) {
                        upsertDevice(device, isConnected = true)
                        publishCombinedDevices()
                    }
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = extractBluetoothDevice(intent) ?: return
                    connectedAddresses.remove(device.address)
                    if (permissionsManager.hasBluetoothConnectPermission()) {
                        upsertDevice(device, isConnected = false)
                        publishCombinedDevices()
                    }
                }
            }
        }
    }

    fun startObserving() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(receiver, filter)
            }
            receiverRegistered = true
        }
        refreshState()
    }

    @SuppressLint("MissingPermission")
    fun stopObserving() {
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        if (permissionsManager.hasBluetoothScanPermission()) {
            runCatching {
                if (adapter?.isDiscovering == true) adapter?.cancelDiscovery()
            }
        }
        runCatching { activeGatt?.close() }
        activeGatt = null
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val btAdapter = adapter
        val supported = permissionsManager.isBluetoothHardwareSupported() && btAdapter != null
        val enabled = supported && runCatching { btAdapter.isEnabled }.getOrDefault(false)

        if (!supported || !enabled || !permissionsManager.hasBluetoothConnectPermission()) {
            _state.value = _state.value.copy(
                isSupported = supported,
                isEnabled = enabled,
                isScanning = false,
                devices = if (!enabled) emptyList() else _state.value.devices
            )
            return
        }

        // Load real bonded devices
        runCatching { btAdapter.bondedDevices }.getOrNull()?.forEach { device ->
            upsertDevice(device, isConnected = device.address in connectedAddresses)
        }

        // Query real connected A2DP / Headset audio devices
        queryConnectedProfileDevices(btAdapter, BluetoothProfile.A2DP)
        queryConnectedProfileDevices(btAdapter, BluetoothProfile.HEADSET)

        publishCombinedDevices(isSupported = supported, isEnabled = enabled)
    }

    @SuppressLint("MissingPermission")
    private fun queryConnectedProfileDevices(btAdapter: BluetoothAdapter, profile: Int) {
        runCatching {
            btAdapter.getProfileProxy(
                appContext,
                object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(prof: Int, proxy: BluetoothProfile?) {
                        runCatching {
                            proxy?.connectedDevices?.forEach { device ->
                                connectedAddresses.add(device.address)
                                upsertDevice(device, isConnected = true)
                            }
                            publishCombinedDevices()
                        }
                        runCatching { btAdapter.closeProfileProxy(prof, proxy) }
                    }

                    override fun onServiceDisconnected(prof: Int) = Unit
                },
                profile
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(): Result<Unit> {
        val btAdapter = adapter
            ?: return Result.failure(IllegalStateException("Bluetooth hardware is not supported on this device"))
        if (!btAdapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth is currently turned off"))
        }
        if (!permissionsManager.hasBluetoothScanPermission() ||
            !permissionsManager.hasBluetoothConnectPermission()
        ) {
            return Result.failure(SecurityException("Bluetooth scan/connect permissions not granted"))
        }

        if (btAdapter.isDiscovering) {
            btAdapter.cancelDiscovery()
        }
        val started = btAdapter.startDiscovery()
        return if (started) {
            _state.value = _state.value.copy(isScanning = true, statusMessage = null)
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Unable to start Bluetooth discovery"))
        }
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        val btAdapter = adapter ?: return
        if (permissionsManager.hasBluetoothScanPermission() && btAdapter.isDiscovering) {
            runCatching { btAdapter.cancelDiscovery() }
        }
        _state.value = _state.value.copy(isScanning = false)
    }

    /**
     * Attempts real native connection/pairing for a discovered Bluetooth device:
     * - Unbonded devices initiate `createBond()`
     * - BLE-capable devices initiate real `connectGatt()`
     * - Bonded classic audio devices open Android Bluetooth settings if system routing is required.
     */
    @SuppressLint("MissingPermission")
    fun connectOrPairDevice(address: String): BluetoothConnectOutcome {
        val btAdapter = adapter ?: return BluetoothConnectOutcome.Failed("Bluetooth unavailable")
        if (!permissionsManager.hasBluetoothConnectPermission()) {
            return BluetoothConnectOutcome.PermissionRequired
        }
        val device = runCatching { btAdapter.getRemoteDevice(address) }.getOrNull()
            ?: return BluetoothConnectOutcome.Failed("Device not found")

        if (permissionsManager.hasBluetoothScanPermission() && btAdapter.isDiscovering) {
            runCatching { btAdapter.cancelDiscovery() }
        }

        if (device.bondState == BluetoothDevice.BOND_NONE) {
            val bondStarted = runCatching { device.createBond() }.getOrDefault(false)
            return if (bondStarted) {
                BluetoothConnectOutcome.PairingStarted(device.name ?: address)
            } else {
                BluetoothConnectOutcome.OpenSystemBluetoothSettings
            }
        }

        val isBle = device.type == BluetoothDevice.DEVICE_TYPE_LE ||
            device.type == BluetoothDevice.DEVICE_TYPE_DUAL
        if (isBle) {
            runCatching { activeGatt?.close() }
            activeGatt = device.connectGatt(
                appContext,
                false,
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(
                        gatt: BluetoothGatt?,
                        status: Int,
                        newState: Int
                    ) {
                        if (newState == BluetoothProfile.STATE_CONNECTED) {
                            connectedAddresses.add(address)
                            upsertDevice(device, isConnected = true)
                            publishCombinedDevices(statusMessage = "Connected GATT: ${device.name ?: address}")
                        } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                            connectedAddresses.remove(address)
                            upsertDevice(device, isConnected = false)
                            publishCombinedDevices(statusMessage = "Disconnected: ${device.name ?: address}")
                        }
                    }
                }
            )
            return BluetoothConnectOutcome.GattConnecting(device.name ?: address)
        }

        // Classic A2DP / HFP routing on Android requires system Bluetooth settings / user confirmation
        return BluetoothConnectOutcome.OpenSystemBluetoothSettings
    }

    @SuppressLint("MissingPermission")
    private fun upsertDevice(device: BluetoothDevice, isConnected: Boolean) {
        val address = device.address ?: return
        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: address
        val bonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
        val majorClass = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
        val isAudio = majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO
        val type = runCatching { device.type }.getOrDefault(BluetoothDevice.DEVICE_TYPE_UNKNOWN)
        val isBle = type == BluetoothDevice.DEVICE_TYPE_LE || type == BluetoothDevice.DEVICE_TYPE_DUAL

        discoveredMap[address] = BluetoothHardwareDevice(
            name = name,
            address = address,
            isBonded = bonded,
            isConnected = isConnected,
            isAudioDevice = isAudio,
            isBleCapable = isBle
        )
    }

    private fun publishCombinedDevices(
        isSupported: Boolean = _state.value.isSupported,
        isEnabled: Boolean = _state.value.isEnabled,
        statusMessage: String? = _state.value.statusMessage
    ) {
        val sorted = discoveredMap.values.sortedWith(
            compareByDescending<BluetoothHardwareDevice> { it.isConnected }
                .thenByDescending { it.isBonded }
                .thenByDescending { it.isAudioDevice }
                .thenBy { it.name.lowercase() }
        )
        _state.value = _state.value.copy(
            isSupported = isSupported,
            isEnabled = isEnabled,
            devices = sorted,
            statusMessage = statusMessage
        )
    }

    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }
}

sealed interface BluetoothConnectOutcome {
    data class PairingStarted(val deviceName: String) : BluetoothConnectOutcome
    data class GattConnecting(val deviceName: String) : BluetoothConnectOutcome
    data object OpenSystemBluetoothSettings : BluetoothConnectOutcome
    data object PermissionRequired : BluetoothConnectOutcome
    data class Failed(val reason: String) : BluetoothConnectOutcome
}
