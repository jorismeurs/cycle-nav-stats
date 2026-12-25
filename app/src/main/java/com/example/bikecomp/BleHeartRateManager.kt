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

enum class HrConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    CONNECTED
}

@SuppressLint("MissingPermission")
class BleHeartRateManager(
    private val context: Context,
    private val onBpm: (Int) -> Unit,
    private val onStateChange: (HrConnectionState, String?) -> Unit
) {
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private var gatt: BluetoothGatt? = null
    private var isScanning = false

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            stopScan()
            val name = device.name ?: "HR Monitor"
            onStateChange(HrConnectionState.CONNECTING, name)
            gatt = device.connectGatt(context, false, gattCallback)
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            onStateChange(HrConnectionState.DISCONNECTED, null)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                onStateChange(HrConnectionState.DISCONNECTED, null)
                gatt.close()
                if (this@BleHeartRateManager.gatt === gatt) {
                    this@BleHeartRateManager.gatt = null
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                onStateChange(HrConnectionState.DISCONNECTED, null)
                return
            }
            val hrService = gatt.getService(HR_SERVICE_UUID) ?: run {
                onStateChange(HrConnectionState.DISCONNECTED, null)
                return
            }
            val hrChar = hrService.getCharacteristic(HR_MEASUREMENT_UUID) ?: run {
                onStateChange(HrConnectionState.DISCONNECTED, null)
                return
            }

            gatt.setCharacteristicNotification(hrChar, true)
            val descriptor = hrChar.getDescriptor(CCCD_UUID)
            if (descriptor != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(descriptor)
                }
            }
            onStateChange(HrConnectionState.CONNECTED, gatt.device?.name ?: "Coros HR")
        }

        // Android 13+ (API 33+)
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                parseBpm(value)?.let(onBpm)
            }
        }

        // Android 12 and below
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (characteristic.uuid == HR_MEASUREMENT_UUID) {
                @Suppress("DEPRECATION")
                characteristic.value?.let { parseBpm(it)?.let(onBpm) }
            }
        }
    }

    fun startScanAndConnect() {
        val scanner = adapter?.bluetoothLeScanner ?: run {
            onStateChange(HrConnectionState.DISCONNECTED, null)
            return
        }
        if (isScanning) return

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(HR_SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        isScanning = true
        onStateChange(HrConnectionState.SCANNING, null)
        scanner.startScan(listOf(filter), settings, scanCallback)
    }

    fun stopScan() {
        if (!isScanning) return
        isScanning = false
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
    }

    fun disconnect() {
        stopScan()
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        onStateChange(HrConnectionState.DISCONNECTED, null)
    }

    private fun parseBpm(data: ByteArray): Int? {
        if (data.size < 2) return null
        val flags = data[0].toInt() and 0xFF
        val is16Bit = (flags and 0x01) != 0
        return if (is16Bit) {
            if (data.size < 3) null
            else ((data[2].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
        } else {
            data[1].toInt() and 0xFF
        }
    }

    companion object {
        val HR_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
        val HR_MEASUREMENT_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
