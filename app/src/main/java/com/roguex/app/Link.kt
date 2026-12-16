package com.roguex.app

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** Low-level link to an ELM327 adapter: send a command, read until the '>' prompt. */
interface Link {
    suspend fun open()
    suspend fun exchange(cmd: String, timeoutMs: Long = 2500): String
    fun close()
}

@SuppressLint("MissingPermission")
class ClassicLink(private val device: BluetoothDevice) : Link {
    private var socket: BluetoothSocket? = null

    override suspend fun open() {
        withContext(Dispatchers.IO) {
            try { BluetoothAdapter.getDefaultAdapter()?.cancelDiscovery() } catch (_: Throwable) {}
            val s = device.createRfcommSocketToServiceRecord(
                UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            )
            s.connect()
            socket = s
        }
    }

    override suspend fun exchange(cmd: String, timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val s = socket ?: error("غير متصل")
        val inp = s.inputStream
        val out = s.outputStream
        while (inp.available() > 0) inp.read()
        out.write((cmd + "\r").toByteArray())
        out.flush()
        val sb = StringBuilder()
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (inp.available() > 0) {
                val b = inp.read()
                if (b < 0) throw java.io.IOException("closed")
                if (b == '>'.code) break
                sb.append(b.toChar())
            } else delay(8)
        }
        sb.toString()
    }

    override fun close() {
        try { socket?.close() } catch (_: Throwable) {}
        socket = null
    }
}

@SuppressLint("MissingPermission")
class BleLink(private val ctx: Context, private val device: BluetoothDevice) : Link {
    private var gatt: BluetoothGatt? = null
    private var wr: BluetoothGattCharacteristic? = null
    private val rx = Channel<String>(Channel.UNLIMITED)
    private val ready = CompletableDeferred<Unit>()
    private val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private val cb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) g.discoverServices()
            else if (!ready.isCompleted) ready.completeExceptionally(IllegalStateException("انقطع اتصال BLE"))
        }

        @Suppress("DEPRECATION")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val notifyFlag = BluetoothGattCharacteristic.PROPERTY_NOTIFY
            val writeFlags = BluetoothGattCharacteristic.PROPERTY_WRITE or
                BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
            val svcs = g.services.filter {
                val u = it.uuid.toString()
                !u.startsWith("00001800") && !u.startsWith("00001801")
            }
            val svc = svcs.firstOrNull { s -> s.characteristics.any { (it.properties and notifyFlag) != 0 } }
            val n = svc?.characteristics?.firstOrNull { (it.properties and notifyFlag) != 0 }
            val w = svc?.characteristics?.firstOrNull { (it.properties and writeFlags) != 0 }
            if (n == null || w == null) {
                ready.completeExceptionally(IllegalStateException("لم أجد قناة بيانات BLE مناسبة"))
                return
            }
            wr = w
            g.setCharacteristicNotification(n, true)
            val d = n.getDescriptor(cccd)
            if (d != null) {
                d.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                g.writeDescriptor(d)
            } else ready.complete(Unit)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            ready.complete(Unit)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray
        ) {
            rx.trySend(String(value))
        }

        @Suppress("DEPRECATION")
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            c.value?.let { rx.trySend(String(it)) }
        }
    }

    override suspend fun open() {
        gatt = device.connectGatt(ctx, false, cb, BluetoothDevice.TRANSPORT_LE)
        withTimeout(12000) { ready.await() }
    }

    @Suppress("DEPRECATION")
    override suspend fun exchange(cmd: String, timeoutMs: Long): String {
        while (rx.tryReceive().isSuccess) { /* flush */ }
        val g = gatt ?: error("غير متصل")
        val w = wr ?: error("لا توجد قناة كتابة")
        val bytes = (cmd + "\r").toByteArray()
        for (chunk in bytes.toList().chunked(20)) {
            w.writeType = if ((w.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            w.value = chunk.toByteArray()
            g.writeCharacteristic(w)
            delay(30)
        }
        val sb = StringBuilder()
        withTimeoutOrNull(timeoutMs) {
            while (true) {
                val s = rx.receive()
                val i = s.indexOf('>')
                if (i >= 0) { sb.append(s.substring(0, i)); break }
                sb.append(s)
            }
        }
        return sb.toString()
    }

    override fun close() {
        try { gatt?.disconnect(); gatt?.close() } catch (_: Throwable) {}
        gatt = null
    }
}
