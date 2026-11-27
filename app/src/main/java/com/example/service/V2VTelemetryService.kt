package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.AdvertisingSet
import android.bluetooth.le.AdvertisingSetCallback
import android.bluetooth.le.AdvertisingSetParameters
import android.bluetooth.le.BluetoothLeAdvertiser
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.util.HazardMeshPacket
import com.example.util.V2VPacketCodec
import com.example.util.V2VRadioMessage
import com.example.util.VehiclePacket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

data class V2VBleServiceState(
    val isRunning: Boolean = false,
    val isAdvertising: Boolean = false,
    val isScanning: Boolean = false,
    val isExtendedPhyActive: Boolean = false,
    val nearbyVehicleCount: Int = 0,
    val queuedHazardCount: Int = 0,
    val packetsTransmitted: Long = 0L,
    val packetsReceived: Long = 0L,
    val statusMessage: String = "BLE V2V radar idle"
)

/**
 * Foreground Service managing connectionless BLE 5.0 Extended (Coded PHY fallback to Legacy)
 * V2V telemetry advertising and nearby vehicle/hazard scanning with an 80% telemetry / 20% hazard
 * duty cycle and offline native GPS tracking.
 */
class V2VTelemetryService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var locationManager: LocationManager? = null
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var leAdvertiser: BluetoothLeAdvertiser? = null
    private var leScanner: BluetoothLeScanner? = null

    private var dutyCycleJob: Job? = null
    private var activeExtendedSet: AdvertisingSet? = null
    private var isLegacyAdvertising = false
    private var isScanningActive = false
    private var isForegroundPromoted = false

    private val localVehicleId: Int by lazy {
        val prefs = getSharedPreferences("v2v_radio_prefs", Context.MODE_PRIVATE)
        val existing = prefs.getInt("local_vehicle_id", 0)
        if (existing != 0) existing else Random.nextInt(100_000, Int.MAX_VALUE).also {
            prefs.edit().putInt("local_vehicle_id", it).apply()
        }
    }

    @Volatile
    private var latestVehiclePacket: VehiclePacket? = null

    private val outboundHazards = ArrayDeque<HazardMeshPacket>()
    private val discoveredVehiclesMap = ConcurrentHashMap<Int, VehiclePacket>()
    private val discoveredHazardsMap = ConcurrentHashMap<Int, HazardMeshPacket>()

    private val gpsListener = LocationListener { location ->
        updateLatestGpsPacket(location)
    }

    private val legacyAdvertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            isLegacyAdvertising = true
            _serviceState.value = _serviceState.value.copy(
                isAdvertising = true,
                isExtendedPhyActive = false,
                statusMessage = "V2V Legacy BLE broadcasting"
            )
        }

        override fun onStartFailure(errorCode: Int) {
            isLegacyAdvertising = false
            _serviceState.value = _serviceState.value.copy(
                isAdvertising = false,
                statusMessage = "BLE advertise error ($errorCode)"
            )
        }
    }

    private var extendedAdvertiseCallback: Any? = null

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val payload = result.scanRecord?.getManufacturerSpecificData(V2VPacketCodec.MANUFACTURER_ID)
                ?: return
            handleIncomingPayload(payload)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach { res ->
                val payload = res.scanRecord?.getManufacturerSpecificData(V2VPacketCodec.MANUFACTURER_ID)
                if (payload != null) handleIncomingPayload(payload)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanningActive = false
            _serviceState.value = _serviceState.value.copy(
                isScanning = false,
                statusMessage = "BLE scan error ($errorCode)"
            )
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val btManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        bluetoothAdapter = btManager?.adapter
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_V2V -> {
                if (!promoteToForegroundSafely()) {
                    _serviceState.value = _serviceState.value.copy(
                        isRunning = false,
                        statusMessage = "Grant location or Bluetooth permissions to run V2V radar"
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
                val startLat = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
                val startLng = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
                if (!startLat.isNaN() && !startLng.isNaN()) {
                    latestVehiclePacket = VehiclePacket(
                        vehicleId = localVehicleId,
                        latitude = startLat,
                        longitude = startLng,
                        speedMps = intent.getFloatExtra(EXTRA_SPEED_MPS, 0f),
                        bearingDeg = intent.getFloatExtra(EXTRA_BEARING_DEG, 0f)
                    )
                }
                startGpsUpdates()
                startBleStack()
                startDutyCycleLoop()
                _serviceState.value = _serviceState.value.copy(
                    isRunning = true,
                    statusMessage = "V2V BLE radar active"
                )
                return START_STICKY
            }

            ACTION_UPDATE_TELEMETRY -> {
                val lat = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
                val lng = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
                if (!lat.isNaN() && !lng.isNaN()) {
                    latestVehiclePacket = VehiclePacket(
                        vehicleId = localVehicleId,
                        latitude = lat,
                        longitude = lng,
                        speedMps = intent.getFloatExtra(EXTRA_SPEED_MPS, 0f),
                        bearingDeg = intent.getFloatExtra(EXTRA_BEARING_DEG, 0f)
                    )
                }
                return if (_serviceState.value.isRunning) START_STICKY else START_NOT_STICKY
            }

            ACTION_QUEUE_HAZARD -> {
                val id = intent.getStringExtra(EXTRA_HAZARD_ID).orEmpty().ifBlank { "hz_${System.currentTimeMillis()}" }
                val label = intent.getStringExtra(EXTRA_HAZARD_TYPE).orEmpty().ifBlank { "Road Hazard" }
                val lat = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
                val lng = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
                if (!lat.isNaN() && !lng.isNaN()) {
                    enqueueHazardPacket(
                        HazardMeshPacket(
                            hazardHashId = id.hashCode(),
                            hazardTypeCode = V2VPacketCodec.typeToCode(label),
                            latitude = lat,
                            longitude = lng,
                            reportedAgeMinutes = 0
                        )
                    )
                }
                return if (_serviceState.value.isRunning) START_STICKY else START_NOT_STICKY
            }

            ACTION_STOP_V2V -> {
                stopV2VInternal()
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun enqueueHazardPacket(packet: HazardMeshPacket) {
        synchronized(outboundHazards) {
            if (outboundHazards.none { it.hazardHashId == packet.hazardHashId }) {
                if (outboundHazards.size >= MAX_OUTBOUND_HAZARDS) {
                    outboundHazards.removeFirst()
                }
                outboundHazards.addLast(packet)
            }
            _serviceState.value = _serviceState.value.copy(queuedHazardCount = outboundHazards.size)
        }
    }

    private fun promoteToForegroundSafely(): Boolean {
        val hasLocation = hasLocationPermission()
        val hasBleConnect = hasBluetoothConnectPermission()
        if (!hasLocation && !hasBleConnect) {
            return false
        }
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var mask = 0
            if (hasLocation) mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            if (hasBleConnect) mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            mask
        } else {
            0
        }

        ensureNotificationChannel()
        val notification = buildNotification("V2V BLE radar active", "Scanning & broadcasting nearby vehicle telemetry")
        return try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            isForegroundPromoted = true
            true
        } catch (e: Exception) {
            Log.e(TAG, "Unable to promote V2VTelemetryService to foreground: ${e.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun startGpsUpdates() {
        if (!hasLocationPermission()) return
        try {
            val lm = locationManager ?: return
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { updateLatestGpsPacket(it) }
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    500L,
                    1.0f,
                    gpsListener,
                    Looper.getMainLooper()
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "GPS permission unavailable: ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "GPS listener init error: ${e.message}")
        }
    }

    private fun updateLatestGpsPacket(location: Location) {
        latestVehiclePacket = VehiclePacket(
            vehicleId = localVehicleId,
            latitude = location.latitude,
            longitude = location.longitude,
            speedMps = if (location.hasSpeed()) location.speed.coerceAtLeast(0f) else 0f,
            bearingDeg = if (location.hasBearing()) location.bearing else 0f,
            timestampSec = (System.currentTimeMillis() / 1000L).toInt()
        )
    }

    private fun startBleStack() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _serviceState.value = _serviceState.value.copy(
                isAdvertising = false,
                isScanning = false,
                statusMessage = "Bluetooth disabled; GPS telemetry stays active"
            )
            return
        }
        leAdvertiser = adapter.bluetoothLeAdvertiser
        leScanner = adapter.bluetoothLeScanner
        startBleScanning()
    }

    @SuppressLint("MissingPermission")
    private fun startBleScanning() {
        if (isScanningActive || !hasBluetoothScanPermission()) return
        val scanner = leScanner ?: return
        try {
            val filter = ScanFilter.Builder()
                .setManufacturerData(V2VPacketCodec.MANUFACTURER_ID, ByteArray(0), ByteArray(0))
                .build()

            val settingsBuilder = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bluetoothAdapter?.isLeExtendedAdvertisingSupported == true) {
                settingsBuilder.setLegacy(false)
                settingsBuilder.setPhy(ScanSettings.PHY_LE_ALL_SUPPORTED)
            }

            scanner.startScan(listOf(filter), settingsBuilder.build(), scanCallback)
            isScanningActive = true
            _serviceState.value = _serviceState.value.copy(isScanning = true)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing BLUETOOTH_SCAN permission: ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start BLE scan: ${e.message}")
        }
    }

    private fun startDutyCycleLoop() {
        dutyCycleJob?.cancel()
        dutyCycleJob = serviceScope.launch {
            var tick = 0
            while (isActive) {
                pruneStaleVehicles()

                // 80% Vehicle Telemetry (ticks 0..3) / 20% Hazard Mesh Relay (tick 4)
                val transmitHazard = (tick % 5 == 4)
                val payload = if (transmitHazard) {
                    nextHazardFrameOrNull() ?: currentVehicleFrameOrNull()
                } else {
                    currentVehicleFrameOrNull() ?: nextHazardFrameOrNull()
                }

                if (payload != null) {
                    broadcastFrame(payload)
                }

                tick = (tick + 1) % 10_000
                delay(ADVERTISE_INTERVAL_MS)
            }
        }
    }

    private fun currentVehicleFrameOrNull(): ByteArray? {
        val pkt = latestVehiclePacket ?: return null
        return V2VPacketCodec.encodeVehicle(
            pkt.copy(timestampSec = (System.currentTimeMillis() / 1000L).toInt())
        )
    }

    private fun nextHazardFrameOrNull(): ByteArray? {
        val nextHazard = synchronized(outboundHazards) {
            if (outboundHazards.isEmpty()) return null
            val head = outboundHazards.removeFirst()
            outboundHazards.addLast(head)
            head
        }
        return V2VPacketCodec.encodeHazard(nextHazard)
    }

    @SuppressLint("MissingPermission")
    private fun broadcastFrame(payload: ByteArray) {
        if (!hasBluetoothAdvertisePermission()) return
        val adapter = bluetoothAdapter ?: return
        val advertiser = leAdvertiser ?: return
        if (!adapter.isEnabled) return

        val advData = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addManufacturerData(V2VPacketCodec.MANUFACTURER_ID, payload)
            .build()

        val useExtended = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && adapter.isLeExtendedAdvertisingSupported

        try {
            if (useExtended) {
                val activeSet = activeExtendedSet
                if (activeSet != null) {
                    activeSet.setAdvertisingData(advData)
                    incrementTxCount()
                    return
                }

                val codedSupported = adapter.isLeCodedPhySupported
                val params = AdvertisingSetParameters.Builder()
                    .setLegacyMode(!codedSupported)
                    .setConnectable(false)
                    .setInterval(AdvertisingSetParameters.INTERVAL_LOW)
                    .setTxPowerLevel(AdvertisingSetParameters.TX_POWER_MAX)
                    .apply {
                        if (codedSupported) {
                            setPrimaryPhy(BluetoothDevice.PHY_LE_CODED)
                            setSecondaryPhy(BluetoothDevice.PHY_LE_CODED)
                        }
                    }
                    .build()

                val callback = object : AdvertisingSetCallback() {
                    override fun onAdvertisingSetStarted(
                        advertisingSet: AdvertisingSet?,
                        txPower: Int,
                        status: Int
                    ) {
                        if (status == ADVERTISE_SUCCESS) {
                            activeExtendedSet = advertisingSet
                            _serviceState.value = _serviceState.value.copy(
                                isAdvertising = true,
                                isExtendedPhyActive = codedSupported,
                                statusMessage = if (codedSupported) "BLE 5.0 Coded PHY Long-Range active" else "BLE 5.0 Extended active"
                            )
                        } else {
                            activeExtendedSet = null
                            fallbackToLegacyAdvertising(advertiser, advData)
                        }
                    }

                    override fun onAdvertisingSetStopped(advertisingSet: AdvertisingSet?) {
                        activeExtendedSet = null
                    }
                }
                extendedAdvertiseCallback = callback
                advertiser.startAdvertisingSet(params, advData, null, null, null, callback)
                incrementTxCount()
            } else {
                fallbackToLegacyAdvertising(advertiser, advData)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing BLUETOOTH_ADVERTISE permission: ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Extended BLE advertise failed, falling back to legacy: ${e.message}")
            fallbackToLegacyAdvertising(advertiser, advData)
        }
    }

    @SuppressLint("MissingPermission")
    private fun fallbackToLegacyAdvertising(advertiser: BluetoothLeAdvertiser, advData: AdvertiseData) {
        if (!hasBluetoothAdvertisePermission()) return
        try {
            if (isLegacyAdvertising) {
                advertiser.stopAdvertising(legacyAdvertiseCallback)
            }
            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(false)
                .setTimeout(0)
                .build()
            advertiser.startAdvertising(settings, advData, legacyAdvertiseCallback)
            incrementTxCount()
        } catch (e: Exception) {
            Log.w(TAG, "Legacy BLE advertise failed: ${e.message}")
        }
    }

    private fun incrementTxCount() {
        _serviceState.value = _serviceState.value.copy(
            packetsTransmitted = _serviceState.value.packetsTransmitted + 1L
        )
    }

    private fun handleIncomingPayload(bytes: ByteArray) {
        val message = V2VPacketCodec.decode(bytes) ?: return
        when (message) {
            is V2VRadioMessage.LiveVehicle -> {
                if (message.packet.vehicleId == localVehicleId) return
                discoveredVehiclesMap[message.packet.vehicleId] = message.packet
                _nearbyVehicles.value = discoveredVehiclesMap.toMap()
                _serviceState.value = _serviceState.value.copy(
                    nearbyVehicleCount = discoveredVehiclesMap.size,
                    packetsReceived = _serviceState.value.packetsReceived + 1L
                )
            }
            is V2VRadioMessage.SharedHazard -> {
                val isNew = !discoveredHazardsMap.containsKey(message.packet.hazardHashId)
                discoveredHazardsMap[message.packet.hazardHashId] = message.packet
                if (isNew) {
                    _discoveredHazards.value = discoveredHazardsMap.values.toList()
                }
                _serviceState.value = _serviceState.value.copy(
                    packetsReceived = _serviceState.value.packetsReceived + 1L
                )
            }
        }
        _incomingMessages.tryEmit(message)
    }

    private fun pruneStaleVehicles() {
        val nowSec = (System.currentTimeMillis() / 1000L).toInt()
        var removed = false
        val iterator = discoveredVehiclesMap.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowSec - entry.value.timestampSec > STALE_VEHICLE_TTL_SEC) {
                iterator.remove()
                removed = true
            }
        }
        if (removed) {
            _nearbyVehicles.value = discoveredVehiclesMap.toMap()
            _serviceState.value = _serviceState.value.copy(nearbyVehicleCount = discoveredVehiclesMap.size)
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopBleStack() {
        try {
            if (hasBluetoothScanPermission() && isScanningActive) {
                leScanner?.stopScan(scanCallback)
            }
        } catch (_: Exception) {
        }
        isScanningActive = false

        try {
            if (hasBluetoothAdvertisePermission()) {
                if (isLegacyAdvertising) {
                    leAdvertiser?.stopAdvertising(legacyAdvertiseCallback)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    (extendedAdvertiseCallback as? AdvertisingSetCallback)?.let { cb ->
                        leAdvertiser?.stopAdvertisingSet(cb)
                    }
                }
            }
        } catch (_: Exception) {
        }
        isLegacyAdvertising = false
        activeExtendedSet = null
        extendedAdvertiseCallback = null
    }

    private fun stopV2VInternal() {
        dutyCycleJob?.cancel()
        dutyCycleJob = null
        try {
            locationManager?.removeUpdates(gpsListener)
        } catch (_: Exception) {
        }
        stopBleStack()
        if (isForegroundPromoted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundPromoted = false
        }
        _serviceState.value = V2VBleServiceState(isRunning = false, statusMessage = "V2V BLE radar stopped")
        stopSelf()
    }

    override fun onDestroy() {
        dutyCycleJob?.cancel()
        try {
            locationManager?.removeUpdates(gpsListener)
        } catch (_: Exception) {
        }
        stopBleStack()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hasBluetoothAdvertisePermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun hasBluetoothScanPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun hasBluetoothConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "V2V BLE Road Radar",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Vehicle-to-Vehicle BLE telemetry broadcasting & scanning"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            301,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val TAG = "V2VTelemetryService"
        private const val CHANNEL_ID = "v2v_ble_telemetry_channel"
        private const val NOTIFICATION_ID = 4409
        private const val ADVERTISE_INTERVAL_MS = 350L
        private const val STALE_VEHICLE_TTL_SEC = 5
        private const val MAX_OUTBOUND_HAZARDS = 24

        const val ACTION_START_V2V = "com.example.service.action.START_V2V"
        const val ACTION_STOP_V2V = "com.example.service.action.STOP_V2V"
        const val ACTION_UPDATE_TELEMETRY = "com.example.service.action.UPDATE_TELEMETRY"
        const val ACTION_QUEUE_HAZARD = "com.example.service.action.QUEUE_HAZARD"

        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
        const val EXTRA_SPEED_MPS = "extra_speed_mps"
        const val EXTRA_BEARING_DEG = "extra_bearing_deg"
        const val EXTRA_HAZARD_ID = "extra_hazard_id"
        const val EXTRA_HAZARD_TYPE = "extra_hazard_type"

        private val _serviceState = MutableStateFlow(V2VBleServiceState())
        val serviceState: StateFlow<V2VBleServiceState> = _serviceState.asStateFlow()

        private val _nearbyVehicles = MutableStateFlow<Map<Int, VehiclePacket>>(emptyMap())
        val nearbyVehicles: StateFlow<Map<Int, VehiclePacket>> = _nearbyVehicles.asStateFlow()

        private val _discoveredHazards = MutableStateFlow<List<HazardMeshPacket>>(emptyList())
        val discoveredHazards: StateFlow<List<HazardMeshPacket>> = _discoveredHazards.asStateFlow()

        private val _incomingMessages = MutableSharedFlow<V2VRadioMessage>(extraBufferCapacity = 32)
        val incomingMessages: SharedFlow<V2VRadioMessage> = _incomingMessages.asSharedFlow()

        fun startService(context: Context, lat: Double? = null, lng: Double? = null) {
            val intent = Intent(context, V2VTelemetryService::class.java).apply {
                action = ACTION_START_V2V
                if (lat != null && lng != null) {
                    putExtra(EXTRA_LATITUDE, lat)
                    putExtra(EXTRA_LONGITUDE, lng)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, V2VTelemetryService::class.java).apply {
                action = ACTION_STOP_V2V
            }
            context.startService(intent)
        }
    }
}
