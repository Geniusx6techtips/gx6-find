// GX6 Find — nearby Bluetooth tracker scan (Items tab).
//
// Honest limit: Apple does not let any Android app into the Find My
// network, so an AirTag far away cannot be located or made to play a
// sound from here. What Bluetooth CAN do is hear the tag when it is
// physically near this phone and show how strong the signal is — walk
// around and the signal grows as you get closer, like a metal detector.
// Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
package com.geniusx6.gx6find

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import kotlin.math.pow

data class BleItem(
    val address: String,
    var name: String,
    var kind: String,
    var rssi: Int,
    var txPower: Int,
    var lastSeenMs: Long,
    val trackerLike: Boolean
) {
    fun proximityLabel(): String = when {
        rssi >= -55 -> "Very close"
        rssi >= -68 -> "Close"
        rssi >= -82 -> "Nearby"
        else -> "Far"
    }

    /** Rough metres from signal strength. Walls and pockets lie; treat as a hint. */
    fun approxMetres(): Double {
        val tx = if (txPower in -100..0) txPower else -59
        return 10.0.pow((tx - rssi) / 25.0)
    }
}

class BleScanner(context: Context) {
    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var scanner: BluetoothLeScanner? = null
    private var callback: ScanCallback? = null
    val items = LinkedHashMap<String, BleItem>()
    var scanning = false
        private set

    fun bluetoothOn(): Boolean = manager?.adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun start(onUpdate: () -> Unit): Boolean {
        val adapter = manager?.adapter ?: return false
        if (!adapter.isEnabled) return false
        scanner = adapter.bluetoothLeScanner ?: return false
        stop()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handle(result)
                onUpdate()
            }
            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handle(it) }
                onUpdate()
            }
        }
        callback = cb
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        return try {
            scanner?.startScan(null, settings, cb)
            scanning = true
            true
        } catch (e: Exception) {
            scanning = false
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        try { callback?.let { scanner?.stopScan(it) } } catch (e: Exception) { }
        callback = null
        scanning = false
    }

    @SuppressLint("MissingPermission")
    private fun handle(result: ScanResult) {
        val record = result.scanRecord
        val address = result.device?.address ?: return
        var kind = "Bluetooth device"
        var tracker = false

        // Apple manufacturer data (company 0x004C). First byte = message type:
        // 0x12 offline finding (AirTag / Find My accessory), 0x07 AirPods,
        // 0x10 nearby (iPhone/iPad), 0x0C handoff.
        val apple = record?.getManufacturerSpecificData(0x004C)
        if (apple != null && apple.isNotEmpty()) {
            when (apple[0].toInt() and 0xFF) {
                0x12 -> { kind = "AirTag / Find My item"; tracker = true }
                0x07 -> { kind = "AirPods"; tracker = true }
                0x10 -> kind = "iPhone / iPad nearby"
                0x0C -> kind = "Apple device nearby"
                else -> kind = "Apple device"
            }
        }
        // Samsung (0x0075) SmartTag advertisements.
        if (record?.getManufacturerSpecificData(0x0075) != null && kind == "Bluetooth device") {
            kind = "Samsung device / SmartTag"; tracker = true
        }
        // Tile service UUID 0xFEED, Chipolo 0xFE63-ish service adverts.
        val uuids: List<ParcelUuid> = record?.serviceUuids ?: emptyList()
        for (u in uuids) {
            val s = u.uuid.toString().lowercase()
            if (s.startsWith("0000feed")) { kind = "Tile tracker"; tracker = true }
            if (s.startsWith("0000fe63")) { kind = "Chipolo tracker"; tracker = true }
        }

        val advName = record?.deviceName?.takeIf { it.isNotBlank() }
        val devName = try { result.device?.name } catch (e: Exception) { null }
        val name = advName ?: devName ?: kind

        val existing = items[address]
        if (existing == null) {
            items[address] = BleItem(
                address = address,
                name = name,
                kind = kind,
                rssi = result.rssi,
                txPower = record?.txPowerLevel ?: Int.MIN_VALUE,
                lastSeenMs = System.currentTimeMillis(),
                trackerLike = tracker
            )
        } else {
            existing.rssi = result.rssi
            existing.lastSeenMs = System.currentTimeMillis()
            if (existing.name == existing.kind && name != kind) existing.name = name
            if (tracker) existing.kind = kind
        }
        // Drop things not heard for 30 seconds.
        val cutoff = System.currentTimeMillis() - 30_000
        items.entries.removeAll { it.value.lastSeenMs < cutoff }
    }
}
