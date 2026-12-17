package com.roguex.app

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@SuppressLint("MissingPermission")
class AppVm(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    val store = Store(ctx)

    private var link: Link? = null
    private var elm: Elm? = null
    private val mutex = Mutex()
    private var poll: Job? = null
    @Volatile private var odoExact = store.odoExact

    val status = MutableStateFlow("غير متصل")
    val connected = MutableStateFlow(false)
    val busy = MutableStateFlow(false)
    val live = MutableStateFlow<Map<String, Double>>(emptyMap())
    val hist = MutableStateFlow<Map<String, List<Double>>>(emptyMap())
    val supported = MutableStateFlow<Set<String>>(emptySet())
    val vin = MutableStateFlow<String?>(null)
    val deviceName = MutableStateFlow("")
    val stored = MutableStateFlow<List<String>>(emptyList())
    val pending = MutableStateFlow<List<String>>(emptyList())
    val permanent = MutableStateFlow<List<String>>(emptyList())
    val mil = MutableStateFlow<Boolean?>(null)
    val scanned = MutableStateFlow(false)

    val maint = MutableStateFlow(store.loadMaint())
    val snaps = MutableStateFlow(store.loadSnaps())
    val events = MutableStateFlow(store.loadEvents())
    val odo = MutableStateFlow(odoExact.toInt())

    val devices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val scanning = MutableStateFlow(false)

    // ---------------------------------------------------------------- devices
    fun refreshBonded() {
        val ad = BluetoothAdapter.getDefaultAdapter() ?: return
        try {
            val bonded = ad.bondedDevices.toList()
            devices.value = (bonded + devices.value).distinctBy { it.address }
        } catch (_: SecurityException) {}
    }

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val d = result.device
            if (devices.value.none { it.address == d.address }) devices.value = devices.value + d
        }
    }

    fun scanBle() {
        val ad = BluetoothAdapter.getDefaultAdapter() ?: return
        val scanner = (try { ad.bluetoothLeScanner } catch (_: Throwable) { null }) ?: run {
            status.value = "فعّل البلوتوث أولاً"; return
        }
        if (scanning.value) return
        scanning.value = true
        try { scanner.startScan(scanCb) } catch (t: Throwable) { scanning.value = false; return }
        viewModelScope.launch {
            delay(8000)
            try { scanner.stopScan(scanCb) } catch (_: Throwable) {}
            scanning.value = false
        }
    }

    // ------------------------------------------------------------- connection
    fun disconnect() {
        poll?.cancel(); poll = null
        link?.close(); link = null; elm = null
        connected.value = false
        deviceName.value = ""
        status.value = "غير متصل"
    }

    fun connect(device: BluetoothDevice) {
        viewModelScope.launch(Dispatchers.Default) {
            disconnect()
            busy.value = true
            val name = (try { device.name } catch (_: Throwable) { null }) ?: device.address
            status.value = "جارِ الاتصال بـ $name ..."
            val type = try { device.type } catch (_: Throwable) { BluetoothDevice.DEVICE_TYPE_UNKNOWN }
            val cands: List<() -> Link> = when (type) {
                BluetoothDevice.DEVICE_TYPE_LE -> listOf({ BleLink(ctx, device) })
                BluetoothDevice.DEVICE_TYPE_CLASSIC -> listOf({ ClassicLink(device) })
                else -> listOf({ ClassicLink(device) }, { BleLink(ctx, device) })
            }
            var err = ""
            for (mk in cands) {
                val l = mk()
                try {
                    l.open()
                    val e = Elm(l)
                    e.init()
                    link = l; elm = e
                    break
                } catch (c: CancellationException) {
                    l.close(); throw c
                } catch (t: Throwable) {
                    l.close(); err = t.message ?: t.toString()
                }
            }
            val e = elm
            if (e == null) {
                status.value = "فشل الاتصال: $err"
                busy.value = false
                return@launch
            }
            try {
                supported.value = mutex.withLock { e.supported() }
                vin.value = mutex.withLock { e.vin() }
            } catch (_: Throwable) {}
            connected.value = true
            deviceName.value = name
            status.value = "متصل ✔ $name"
            busy.value = false
            startPoll(e)
            scanDtcs()
        }
    }

    private fun startPoll(e: Elm) {
        poll?.cancel()
        poll = viewModelScope.launch(Dispatchers.Default) {
            val ids = PIDS.filter { it.id in supported.value }
            if (ids.isEmpty()) { status.value = "متصل، لكن لم أجد حساسات مدعومة"; return@launch }
            var cycle = 0
            var errs = 0
            var lastSpeedT = System.currentTimeMillis()
            var lastSave = 0L
            var lastBox = 0L
            while (isActive) {
                for (p in ids) {
                    if (p.id !in FAST && cycle % 4 != 0) continue
                    var failed = false
                    val b = try {
                        mutex.withLock { e.pid(p.id) }
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        failed = true; null
                    }
                    if (failed) {
                        errs++
                        if (errs > 6) { status.value = "انقطع الاتصال بالجهاز"; disconnect(); return@launch }
                        continue
                    } else errs = 0
                    val v = b?.let { p.calc(it) } ?: continue
                    live.value = live.value + (p.id to v)
                    val old = hist.value[p.id] ?: emptyList()
                    hist.value = hist.value + (p.id to (old + v).takeLast(60))
                    if (p.id == "0D") {
                        val now = System.currentTimeMillis()
                        val dtH = (now - lastSpeedT) / 3_600_000.0
                        if (dtH < 0.003) odoExact += v * dtH
                        lastSpeedT = now
                        odo.value = odoExact.toInt()
                        if (now - lastSave > 10_000) { store.odoExact = odoExact; lastSave = now }
                    }
                }
                // الصندوق الأسود: حفظ لقطة عند حالات خطرة
                val now = System.currentTimeMillis()
                val l = live.value
                if (now - lastBox > 300_000) {
                    val cool = l["05"]; val volt = l["42"]; val rpm = l["0C"]
                    if (cool != null && cool > 110) {
                        saveSnapshot("صندوق أسود: حرارة المحرك ${cool.toInt()}°"); lastBox = now
                    } else if (volt != null && rpm != null && rpm > 500 && volt < 11.8) {
                        saveSnapshot("صندوق أسود: جهد منخفض ${"%.1f".format(volt)}V"); lastBox = now
                    }
                }
                cycle++
                delay(40)
            }
        }
    }

    // ----------------------------------------------------------------- faults
    fun scanDtcs() {
        val e = elm ?: return
        viewModelScope.launch(Dispatchers.Default) {
            busy.value = true
            try {
                mutex.withLock {
                    stored.value = e.dtcs("03")
                    pending.value = e.dtcs("07")
                    permanent.value = e.dtcs("0A")
                    mil.value = e.mil()
                }
                scanned.value = true
                logNew()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                status.value = "خطأ في قراءة الأعطال: ${t.message}"
            }
            busy.value = false
        }
    }

    private fun logNew() {
        val now = (stored.value + pending.value).distinct()
        val active = store.active().toSet()
        val l = live.value
        for (c in now.filter { it !in active }) {
            store.addEvent(FaultEvent(System.currentTimeMillis(), c, odo.value, l["05"], l["0C"], l["0D"]))
        }
        store.setActive(now)
        events.value = store.loadEvents()
    }

    fun clearDtcs() {
        val e = elm ?: return
        viewModelScope.launch(Dispatchers.Default) {
            busy.value = true
            saveSnapshot("قبل مسح الأعطال (تلقائي)")
            try { mutex.withLock { e.clear() } } catch (c: CancellationException) { throw c } catch (_: Throwable) {}
            delay(1500)
            busy.value = false
            scanDtcs()
        }
    }

    // -------------------------------------------------------------- snapshots
    fun saveSnapshot(label: String) {
        val t = System.currentTimeMillis()
        store.addSnap(Snapshot(t, label, t, odo.value, (stored.value + pending.value).distinct(), live.value))
        snaps.value = store.loadSnaps()
    }

    // ------------------------------------------------------------ maintenance
    fun setOdo(km: Int) {
        odoExact = km.toDouble(); store.odoExact = odoExact; odo.value = km
    }

    fun upsertMaint(m: MaintItem) {
        val cur = maint.value
        val list = if (cur.any { it.id == m.id }) cur.map { if (it.id == m.id) m else it } else cur + m
        store.saveMaint(list); maint.value = list
    }

    fun deleteMaint(id: String) {
        val list = maint.value.filter { it.id != id }
        store.saveMaint(list); maint.value = list
    }

    fun markDone(m: MaintItem) = upsertMaint(m.copy(lastKm = odo.value, lastDate = System.currentTimeMillis()))

    override fun onCleared() {
        store.odoExact = odoExact
        disconnect()
        super.onCleared()
    }
}
