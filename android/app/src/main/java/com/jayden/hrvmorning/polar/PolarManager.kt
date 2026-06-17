package com.jayden.hrvmorning.polar

import android.content.Context
import android.util.Log
import com.polar.androidcommunications.api.ble.model.DisInfo
import com.polar.sdk.api.PolarBleApi
import com.polar.sdk.api.PolarBleApiCallback
import com.polar.sdk.api.PolarBleApiDefaultImpl
import com.polar.sdk.api.errors.PolarInvalidArgument
import com.polar.sdk.api.model.PolarDeviceInfo
import com.polar.sdk.api.model.PolarHealthThermometerData
import com.polar.sdk.api.model.PolarHrData
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.schedulers.Schedulers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import java.util.UUID

class PolarManager private constructor(context: Context) {

    companion object {
        private const val TAG = "PolarManager"
        private val VERITY_SENSE_PREFIX = "Polar Sense"

        @Volatile
        private var INSTANCE: PolarManager? = null

        fun getInstance(context: Context): PolarManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PolarManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val api: PolarBleApi = PolarBleApiDefaultImpl.defaultImplementation(
        context.applicationContext,
        setOf(
            PolarBleApi.PolarBleSdkFeature.FEATURE_POLAR_ONLINE_STREAMING
        )
    )

    private val disposables = CompositeDisposable()
    private var ppiDisposable: io.reactivex.rxjava3.disposables.Disposable? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _connectedDeviceId = MutableStateFlow<String?>(null)
    val connectedDeviceId: StateFlow<String?> = _connectedDeviceId.asStateFlow()

    private var currentDeviceId: String? = null

    init {
        api.setApiCallback(object : PolarBleApiCallback() {
            override fun blePowerStateChanged(powered: Boolean) {
                Log.d(TAG, "BLE power state changed: $powered")
                if (!powered) {
                    _connectionState.value = ConnectionState.BluetoothOff
                }
            }

            override fun deviceConnected(polarDeviceInfo: PolarDeviceInfo) {
                Log.d(TAG, "Device connected: ${polarDeviceInfo.deviceId}")
                currentDeviceId = polarDeviceInfo.deviceId
                _connectedDeviceId.value = polarDeviceInfo.deviceId
                _connectionState.value = ConnectionState.Connected(polarDeviceInfo.deviceId)
            }

            override fun deviceConnecting(polarDeviceInfo: PolarDeviceInfo) {
                Log.d(TAG, "Device connecting: ${polarDeviceInfo.deviceId}")
                _connectionState.value = ConnectionState.Connecting(polarDeviceInfo.deviceId)
            }

            override fun deviceDisconnected(polarDeviceInfo: PolarDeviceInfo) {
                Log.d(TAG, "Device disconnected: ${polarDeviceInfo.deviceId}")
                currentDeviceId = null
                _connectedDeviceId.value = null
                _connectionState.value = ConnectionState.Disconnected
            }

            override fun bleSdkFeatureReady(identifier: String, feature: PolarBleApi.PolarBleSdkFeature) {
                Log.d(TAG, "Feature ready: $feature for device: $identifier")
                if (feature == PolarBleApi.PolarBleSdkFeature.FEATURE_POLAR_ONLINE_STREAMING) {
                    _connectionState.value = ConnectionState.Ready(identifier)
                }
            }

            override fun disInformationReceived(identifier: String, uuid: UUID, value: String) {
                Log.d(TAG, "DIS info: $uuid = $value")
            }

            override fun disInformationReceived(identifier: String, disInfo: DisInfo) {
                Log.d(TAG, "DIS info received from $identifier")
            }

            override fun batteryLevelReceived(identifier: String, level: Int) {
                Log.d(TAG, "Battery level: $level% for device: $identifier")
            }

            override fun hrNotificationReceived(identifier: String, data: PolarHrData.PolarHrSample) {
                // HR data received - we primarily use PPI for HRV calculation
            }

            override fun htsNotificationReceived(identifier: String, data: PolarHealthThermometerData) {
                Log.d(TAG, "HTS notification received from $identifier")
            }
        })
    }

    fun connectToDevice(deviceId: String) {
        try {
            _connectionState.value = ConnectionState.Connecting(deviceId)
            api.connectToDevice(deviceId)
        } catch (e: PolarInvalidArgument) {
            Log.e(TAG, "Invalid device ID: $deviceId", e)
            _connectionState.value = ConnectionState.Error("Invalid device ID")
        }
    }

    fun disconnectFromDevice() {
        // Stop any active streaming first
        stopPpiStreaming()

        currentDeviceId?.let { deviceId ->
            try {
                api.disconnectFromDevice(deviceId)
            } catch (e: PolarInvalidArgument) {
                Log.e(TAG, "Error disconnecting", e)
            }
        }
        currentDeviceId = null
        _connectedDeviceId.value = null
        _connectionState.value = ConnectionState.Disconnected
    }

    fun searchForDevices(): Flow<PolarDeviceInfo> = callbackFlow {
        val disposable = api.searchForDevice()
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .filter { deviceInfo ->
                deviceInfo.name.startsWith(VERITY_SENSE_PREFIX)
            }
            .subscribe(
                { deviceInfo ->
                    trySend(deviceInfo)
                },
                { error ->
                    Log.e(TAG, "Error searching for devices", error)
                    close(error)
                },
                {
                    close()
                }
            )

        awaitClose {
            disposable.dispose()
        }
    }

    fun startPpiStreaming(deviceId: String): Flow<PPIData> = callbackFlow {
        // Stop any existing PPI stream first
        ppiDisposable?.dispose()
        ppiDisposable = null

        ppiDisposable = api.startPpiStreaming(deviceId)
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { ppiData ->
                    ppiData.samples.forEach { sample ->
                        val data = PPIData(
                            ppi = sample.ppi,
                            errorEstimate = sample.errorEstimate,
                            hr = sample.hr,
                            blockerBit = sample.blockerBit,
                            skinContactStatus = sample.skinContactStatus,
                            skinContactSupported = sample.skinContactSupported
                        )
                        trySend(data)
                    }
                },
                { error ->
                    Log.e(TAG, "Error streaming PPI", error)
                    close(error)
                },
                {
                    close()
                }
            )

        awaitClose {
            ppiDisposable?.dispose()
            ppiDisposable = null
        }
    }

    fun stopPpiStreaming() {
        ppiDisposable?.dispose()
        ppiDisposable = null
        disposables.clear()
    }

    fun shutdown() {
        disconnectFromDevice()
        disposables.dispose()
        api.shutDown()
    }

    fun foregroundEntered() {
        api.foregroundEntered()
    }
}

sealed class ConnectionState {
    data object Disconnected : ConnectionState()
    data object BluetoothOff : ConnectionState()
    class Connecting(val deviceId: String) : ConnectionState()
    class Connected(val deviceId: String) : ConnectionState()
    class Ready(val deviceId: String) : ConnectionState()
    class Error(val message: String) : ConnectionState()
}

data class PPIData(
    val ppi: Int,
    val errorEstimate: Int,
    val hr: Int,
    val blockerBit: Boolean,
    val skinContactStatus: Boolean,
    val skinContactSupported: Boolean
)
