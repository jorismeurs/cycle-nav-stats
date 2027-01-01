package com.example.bikecomp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import java.util.UUID

enum class PowerMeterConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED
}

@SuppressLint("MissingPermission")
class BlePowerMeterManager(
    private val context: Context,
    private val onWatts: (Int) -> Unit,
    private val onStateChange: (PowerMeterConnectionState, String?) -> Unit
) {
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private var gatt: BluetoothGatt? = null
    private var isScanning = false
    private var isConnected = false

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            stopScan()
            onStateChange(PowerMeterConnectionState.CONNECTING, device.name ?: "Power meter")
            gatt = device.connectGatt(context, false, gattCallback)
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            onStateChange(PowerMeterConnectionState.DISCONNECTED, null)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeConnection(gatt)
            } else if (newState == BluetoothProfile.STATE_CONNECTED) {
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                closeConnection(gatt)
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val measurement = if (status == BluetoothGatt.GATT_SUCCESS) {
                gatt.getService(CYCLING_POWER_SERVICE_UUID)
                    ?.getCharacteristic(POWER_MEASUREMENT_UUID)
            } else {
                null
            }
            val descriptor = measurement?.getDescriptor(CCCD_UUID)
            if (measurement == null || descriptor == null) {
                closeConnection(gatt)
                return
            }

            if (!gatt.setCharacteristicNotification(measurement, true)) {
                closeConnection(gatt)
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (descriptor.uuid != CCCD_UUID || this@BlePowerMeterManager.gatt !== gatt) return
            if (status == BluetoothGatt.GATT_SUCCESS) {
                isConnected = true
                onStateChange(
                    PowerMeterConnectionState.CONNECTED,
                    gatt.device?.name ?: "Power meter"
                )
            } else {
                closeConnection(gatt)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (this@BlePowerMeterManager.gatt === gatt && isConnected &&
                characteristic.uuid == POWER_MEASUREMENT_UUID
            ) {
                parsePowerWatts(value)?.let(onWatts)
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (this@BlePowerMeterManager.gatt === gatt && isConnected &&
                characteristic.uuid == POWER_MEASUREMENT_UUID
            ) {
                @Suppress("DEPRECATION")
                characteristic.value?.let { parsePowerWatts(it)?.let(onWatts) }
            }
        }
    }

    fun startScanAndConnect() {
        val scanner = adapter?.bluetoothLeScanner ?: run {
            onStateChange(PowerMeterConnectionState.DISCONNECTED, null)
            return
        }
        if (isScanning) return

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(CYCLING_POWER_SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        isScanning = true
        onStateChange(PowerMeterConnectionState.SCANNING, null)
        scanner.startScan(listOf(filter), settings, scanCallback)
    }

    fun stopScan() {
        if (!isScanning) return
        isScanning = false
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
    }

    fun disconnect() {
        stopScan()
        isConnected = false
        gatt?.let {
            it.disconnect()
            it.close()
        }
        gatt = null
        onStateChange(PowerMeterConnectionState.DISCONNECTED, null)
    }

    private fun closeConnection(connection: BluetoothGatt) {
        connection.close()
        if (gatt === connection) {
            isConnected = false
            gatt = null
            onStateChange(PowerMeterConnectionState.DISCONNECTED, null)
        }
    }

    companion object {
        val CYCLING_POWER_SERVICE_UUID: UUID =
            UUID.fromString("00001818-0000-1000-8000-00805f9b34fb")
        val POWER_MEASUREMENT_UUID: UUID =
            UUID.fromString("00002a63-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        internal fun parsePowerWatts(data: ByteArray): Int? {
            if (data.size < 4) return null
            val rawWatts = (data[3].toInt() shl 8) or (data[2].toInt() and 0xFF)
            return rawWatts.toShort().toInt()
        }
    }
}
