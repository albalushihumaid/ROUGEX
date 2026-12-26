package com.roguex.app

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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

    // الإعدادات والتنبيهات والمكتبة
    val settingsStore = SettingsStore(ctx)
    val settings = MutableStateFlow(settingsStore.load())
    val alerts = AlertCenter(ctx)
    val lib = LibraryStore(ctx)
    val gps = GpsTracker(ctx)
    private var lastGpsT = 0L
    private var lastGpsSave = 0L
    val docs = MutableStateFlow(lib.docs())
    val marks = MutableStateFlow(lib.marks())
    val pins = MutableStateFlow(lib.pins())
    val pendingOpen = MutableStateFlow<DocTarget?>(null)
    val aiText = MutableStateFlow<String?>(null)
    val aiBusy = MutableStateFlow(false)
    val lastScan = MutableStateFlow(0L)
    val soundLog = MutableStateFlow("")
    val cloud = MutableStateFlow<CloudInfo?>(null)
    val cloudBusy = MutableStateFlow(false)
    val expenseStore = ExpenseStore(ctx)
    val expenses = MutableStateFlow(expenseStore.load())
    val tripStore = TripStore(ctx)
    val trips = MutableStateFlow(tripStore.load())
    val tripLive = MutableStateFlow<TripLive?>(null)
    val readiness = MutableStateFlow<List<Monitor>?>(null)
    val freeze = MutableStateFlow<FreezeFrame?>(null)
    val recording = MutableStateFlow(false)
    val recRows = MutableStateFlow(0)
    val exportMsg = MutableStateFlow("")
    @Volatile var rawSpeed = 0.0
    @Volatile private var rec: StringBuilder? = null
    @Volatile private var recIds: List<PidDef> = emptyList()
    private val recFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    private var tripStart = 0L
    private var tripKm = 0.0
    private var tripMoving = 0L
    private var tripMax = 0.0
    private var tripFuel = 0.0
    private var tripHasFuel = false
    private var lastTripT = 0L
    private var stoppedSince = 0L
    private var welcomed = false

    init {
        alerts.settings = settings.value
        if (settings.value.ttsEngine.isNotBlank()) alerts.useEngine(settings.value.ttsEngine)
        if (settings.value.gpsOn && gps.hasPermission()) gps.start()
        // عند عدم الاتصال بجهاز الفحص: نحسب المسافة والرحلات من GPS
        viewModelScope.launch {
            while (true) {
                delay(1000)
                if (!connected.value) gpsTick()
            }
        }
        alerts.startup()
        // اتصال تلقائي بآخر جهاز فحص، مع إعادة المحاولة كل 30 ثانية ما دام غير متصل
        viewModelScope.launch {
            delay(2500)
            while (true) {
                autoConnect()
                delay(30_000)
            }
        }
    }

    @Volatile private var userDisconnected = false

    fun setGps(on: Boolean) {
        updateSettings { it.copy(gpsOn = on) }
        if (on) {
            if (!gps.start()) exportMsg.value = "تعذر تشغيل GPS. تحقق من إذن الموقع"
        } else gps.stop()
    }

    private fun gpsTick() {
        val now = System.currentTimeMillis()
        val spd = gps.fresh()
        val dt = if (lastGpsT == 0L) 0L else now - lastGpsT
        lastGpsT = now
        if (spd != null && dt in 1..5000) {
            odoExact += spd * (dt / 3_600_000.0)
            odo.value = odoExact.toInt()
            if (now - lastGpsSave > 10_000) { store.odoExact = odoExact; lastGpsSave = now }
        }
        updateTrip(now)
    }

    /** معايرة السرعة على سرعة GPS (الأقرب للحقيقية): يقيس نسبة GPS إلى سرعة السيارة الخام على سرعة ثابتة */
    fun calibrateWithGps() {
        viewModelScope.launch(Dispatchers.Default) {
            if (!connected.value) { exportMsg.value = "اتصل بجهاز الفحص أولاً"; return@launch }
            if (!gps.running.value) { exportMsg.value = "فعّل GPS من الإعدادات أولاً"; return@launch }
            exportMsg.value = "قد بسرعة ثابتة فوق 40 كم/س لمدة 15 ثانية..."
            val ratios = mutableListOf<Double>()
            var prev = -1.0
            for (i in 0 until 30) {
                delay(500)
                val g = gps.fresh()
                val raw = rawSpeed
                if (g != null && raw > 40 && (prev < 0 || Math.abs(raw - prev) < 1.5)) ratios += g / raw
                prev = raw
            }
            if (ratios.size < 10) {
                exportMsg.value = "قراءات غير كافية. قد بسرعة ثابتة فوق 40 كم/س وأعد المحاولة"
                return@launch
            }
            val pct = ((ratios.average() - 1.0) * 100.0).coerceIn(-10.0, 15.0)
            val r = Math.round(pct * 10) / 10.0
            updateSettings { it.copy(speedCal = r) }
            exportMsg.value = "تمت المعايرة على سرعة GPS: " + (if (r >= 0) "+" else "") + r + "%"
        }
    }

    fun setAudioRoute(i: Int) = updateSettings { it.copy(audioRoute = i) }

    fun setTtsEngine(pkg: String) {
        updateSettings { it.copy(ttsEngine = pkg) }
        alerts.useEngine(pkg)
    }

    fun manualConnect(d: BluetoothDevice) { userDisconnected = false; connect(d) }
    fun userDisconnect() { userDisconnected = true; disconnect() }

    fun autoConnect() {
        val s = settings.value
        if (!s.autoConnect || userDisconnected || s.lastDevice.isBlank() || connected.value || busy.value) return
        try {
            val ad = BluetoothAdapter.getDefaultAdapter() ?: return
            if (!ad.isEnabled) return
            connect(ad.getRemoteDevice(s.lastDevice))
        } catch (_: Throwable) {}
    }

    // ---- معايرة السرعة
    fun calibrateSpeed(actual: Double): String {
        val raw = rawSpeed
        if (raw < 20) return "قد السيارة بسرعة ثابتة فوق 20 كم/س ثم أعد المحاولة"
        val pct = (((actual / raw) - 1.0) * 100.0).coerceIn(-10.0, 15.0)
        val r = Math.round(pct * 10) / 10.0
        updateSettings { it.copy(speedCal = r) }
        return "تمت المعايرة: " + (if (r >= 0) "+" else "") + r + "%"
    }

    // ---- المصاريف
    fun addExpense(e: Expense) { val l = listOf(e) + expenses.value; expenseStore.save(l); expenses.value = l }
    fun deleteExpense(id: Long) { val l = expenses.value.filter { it.id != id }; expenseStore.save(l); expenses.value = l }

    // ---- التصدير
    private fun exportText(name: String, text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val p = Exporter.save(ctx, name, text)
            exportMsg.value = if (p != null) "تم الحفظ في: $p" else "تعذر حفظ الملف"
        }
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    fun exportExpenses() {
        val sb = StringBuilder("date,type,odometer_km,cost,liters,note\n")
        expenses.value.forEach {
            sb.append(recFmt.format(Date(it.time))).append(',').append(it.type).append(',').append(it.odo).append(',')
                .append(it.cost).append(',').append(it.liters).append(',').append(it.note.replace(',', ' ')).append('\n')
        }
        exportText("rogue_expenses_${stamp()}.csv", sb.toString())
    }

    fun exportTrips() {
        val sb = StringBuilder("start,end,km,moving_min,avg_kmh,max_kmh,fuel_l,l_per_100km\n")
        trips.value.forEach {
            val h = it.movingSec / 3600.0
            val avg = if (h > 0) it.km / h else 0.0
            val lp = if (it.hasFuel && it.km > 0) it.fuelL / it.km * 100 else 0.0
            sb.append(recFmt.format(Date(it.start))).append(',').append(recFmt.format(Date(it.end))).append(',')
                .append("%.2f".format(it.km)).append(',').append(it.movingSec / 60).append(',')
                .append("%.1f".format(avg)).append(',').append("%.0f".format(it.maxKph)).append(',')
                .append("%.2f".format(it.fuelL)).append(',').append("%.1f".format(lp)).append('\n')
        }
        exportText("rogue_trips_${stamp()}.csv", sb.toString())
    }

    fun startRecording() {
        val ids = PIDS.filter { it.id in supported.value }
        if (ids.isEmpty()) { exportMsg.value = "لا توجد حساسات مدعومة للتسجيل"; return }
        recIds = ids
        rec = StringBuilder("time," + ids.joinToString(",") { it.name.replace(',', ' ') + " (" + it.unit + ")" } + "\n")
        recRows.value = 0
        recording.value = true
    }

    fun stopRecording() {
        val text = rec?.toString()
        rec = null
        recording.value = false
        if (text != null && recRows.value > 0) exportText("rogue_readings_${stamp()}.csv", text)
    }

    private fun recordRow(now: Long) {
        val sb = rec ?: return
        if (recRows.value >= 20000) { stopRecording(); return }
        val l = live.value
        sb.append(recFmt.format(Date(now)))
        for (p in recIds) {
            sb.append(',')
            l[p.id]?.let { sb.append("%.2f".format(it)) }
        }
        sb.append('\n')
        recRows.value = recRows.value + 1
    }

    // ---- الرحلات
    private fun updateTrip(now: Long) {
        val l = live.value
        val spd = l["0D"] ?: gps.fresh() ?: return
        val dt = if (lastTripT == 0L) 0L else now - lastTripT
        lastTripT = now
        if (tripStart == 0L) {
            if (spd > 5) {
                tripStart = now; tripKm = 0.0; tripMoving = 0L; tripMax = spd
                tripFuel = 0.0; tripHasFuel = false; stoppedSince = 0L
            } else return
        }
        val step = if (dt in 1..10_000) dt else 0L
        tripKm += spd * (step / 3_600_000.0)
        if (spd > 3) { tripMoving += step; stoppedSince = 0L } else if (stoppedSince == 0L) stoppedSince = now
        if (spd > tripMax) tripMax = spd
        FuelMath.rateLph(l)?.let { tripFuel += it * (step / 3_600_000.0); tripHasFuel = true }
        tripLive.value = TripLive(tripStart, tripKm, tripMoving / 1000, tripMax, tripFuel, tripHasFuel)
        if (stoppedSince != 0L && now - stoppedSince > 180_000) endTrip(now)
    }

    private fun endTrip(now: Long) {
        if (tripStart == 0L) return
        if (tripKm >= 0.3) {
            tripStore.add(TripRec(tripStart, now, tripKm, tripMoving / 1000, tripMax, tripFuel, tripHasFuel))
            trips.value = tripStore.load()
        }
        tripStart = 0L
        lastTripT = 0L
        tripLive.value = null
    }

    fun updateSettings(f: (AppSettings) -> AppSettings) {
        val n = f(settings.value)
        settings.value = n
        alerts.settings = n
        settingsStore.save(n)
    }

    fun importDoc(uri: Uri, title: String, category: String) {
        viewModelScope.launch(Dispatchers.IO) {
            lib.importFile(uri, title, category)
            docs.value = lib.docs()
        }
    }

    fun deleteDoc(id: String) {
        lib.delete(id)
        docs.value = lib.docs(); marks.value = lib.marks(); pins.value = lib.pins()
    }

    fun addMark(m: LibMark) { val l = marks.value + m; lib.saveMarks(l); marks.value = l }
    fun deleteMark(m: LibMark) { val l = marks.value.filter { it != m }; lib.saveMarks(l); marks.value = l }
    fun addPin(p: LibPin) { val l = pins.value + p; lib.savePins(l); pins.value = l }
    fun deletePin(p: LibPin) { val l = pins.value.filter { it != p }; lib.savePins(l); pins.value = l }

    /** يفتح صفحة من كتيّب المالك إذا كان مضافاً إلى المكتبة */
    fun openManualPage(page: Int): Boolean {
        val d = docs.value.firstOrNull { it.isPdf && it.pages == ManualData.MANUAL_PAGES } ?: return false
        pendingOpen.value = DocTarget(d.id, page)
        return true
    }

    fun refreshSoundLog() { soundLog.value = alerts.diagnose() }

    fun soundTest(kind: Int) {
        viewModelScope.launch(Dispatchers.Default) {
            val r = when (kind) {
                0 -> if (alerts.tone(alerts.infoSeq)) "نغمة AudioTrack: أُرسلت" else "نغمة AudioTrack: فشلت"
                1 -> { alerts.beepFallback(1); "نغمة ToneGenerator: أُرسلت" }
                2 -> alerts.testSystemSound()
                3 -> if (alerts.speak("مرحباً، هذا اختبار الصوت العربي")) "النطق العربي: أُرسل" else "النطق العربي: غير متاح"
                else -> alerts.testSpeakEnglish()
            }
            soundLog.value = alerts.diagnose() + "\nآخر اختبار: " + r + "\n(هل سمعت الصوت؟ هذا يحدد أي طريقة تعمل على شاشتك)"
        }
    }

    fun loadCloud() {
        viewModelScope.launch(Dispatchers.Default) {
            cloudBusy.value = true
            try {
                cloud.value = Cloud.load(vin.value ?: "5N1AT2MV4KC809849")
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                cloud.value = CloudInfo(emptyList(), emptyList(), 0, emptyList(), "تعذر الاتصال بالإنترنت: ${t.message}")
            }
            cloudBusy.value = false
        }
    }

    /** بحث سحابي عن عطل عبر Claude مع البحث في الإنترنت */
    fun cloudSearch(code: String) {
        val c = code.trim().uppercase()
        if (c.isBlank()) { aiText.value = "اكتب كود العطل أولاً، مثل P0420."; return }
        val s = settings.value
        if (s.apiKey.isBlank()) {
            aiText.value = "البحث السحابي يحتاج مفتاح API (من الإعدادات). وفي الأثناء استخدم زر «🌐 بحث في المتصفح» في بطاقة العطل."
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            aiBusy.value = true
            val info = Knowledge.dtc(c)
            val prompt = "ابحث في الإنترنت عن الكود $c في سيارة Nissan Rogue موديل 2019 (محرك 2.5 لتر وناقل CVT). " +
                "لخّص بالعربية البسيطة: المشاكل الشائعة عند ملاك هذه السيارة، الأسباب الأكثر احتمالاً، الإصلاحات المجرّبة، " +
                "وهل توجد نشرات فنية أو استدعاءات مرتبطة. ميّز بين المؤكد من مصدر موثوق وبين ما يتداوله الملاك. " +
                "اذكر المصادر بالاسم. ما نعرفه محلياً عن الكود: ${info.title}. القراءات الحالية: " +
                PIDS.filter { live.value[it.id] != null }.joinToString("، ") { it.name + " " + "%.1f".format(live.value[it.id]) }
            aiText.value = try {
                AiClient.analyze(s.apiKey, s.aiModel, prompt, web = true)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                "تعذر البحث السحابي: ${t.message}"
            }
            aiBusy.value = false
        }
    }

    fun analyzeFaults() {
        viewModelScope.launch(Dispatchers.Default) {
            aiBusy.value = true
            val codes = (stored.value + pending.value).distinct()
            val l = live.value
            val h = HealthScorer.score(codes, l, mil.value == true)
            val offline = Advisor.offline(codes, l, h.notes)
            val s = settings.value
            if (s.apiKey.isBlank()) {
                aiText.value = offline + "\n\nللحصول على تحليل أعمق بالذكاء الاصطناعي أضف مفتاح API في الإعدادات."
                aiBusy.value = false
                return@launch
            }
            val sb = StringBuilder()
            sb.append("الأعطال الحالية:\n")
            if (codes.isEmpty()) sb.append("لا يوجد\n") else codes.forEach { sb.append("- $it: ${Knowledge.dtc(it).title}\n") }
            sb.append("\nالقراءات الحية:\n")
            PIDS.forEach { p -> l[p.id]?.let { sb.append("- ${p.name}: " + "%.1f".format(it) + " ${p.unit}\n") } }
            sb.append("\nلمبة المحرك: ${if (mil.value == true) "مضيئة" else "مطفأة"}\nالعداد: ${odo.value} كم\n")
            sb.append("\nحلّل الوضع واشرحه لسائق غير متخصص.")
            aiText.value = try {
                AiClient.analyze(s.apiKey, s.aiModel, sb.toString())
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                offline + "\n\n(تعذر التحليل عبر الإنترنت: ${t.message})"
            }
            aiBusy.value = false
        }
    }

    private fun announceWelcome() {
        if (welcomed) return
        welcomed = true
        val codes = (stored.value + pending.value).distinct()
        val h = HealthScorer.score(codes, live.value, mil.value == true)
        var word = if (h.total >= 80) "جيدة" else if (h.total >= 55) "تحتاج انتباه" else "سيئة"
        if (codes.isNotEmpty()) word += "، ويوجد ${codes.size} عطل مسجل"
        val now = System.currentTimeMillis()
        val sev = settings.value.severe
        val due = maint.value.map { ManualData.effective(it, sev) }
            .filter { ManualData.isDue(it, odo.value, now) }.map { it.name }
        alerts.welcome(word, due)
    }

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
        endTrip(System.currentTimeMillis())
        poll?.cancel(); poll = null
        link?.close(); link = null; elm = null
        welcomed = false
        LiveBus.live.value = emptyMap()
        live.value = emptyMap()
        rawSpeed = 0.0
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
            updateSettings { it.copy(lastDevice = device.address) }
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
                        if (errs > 6) { status.value = "انقطع الاتصال بالجهاز"; alerts.connectionLost(); disconnect(); return@launch }
                        continue
                    } else errs = 0
                    val v0 = b?.let { p.calc(it) } ?: continue
                    val v = if (p.id == "0D") { rawSpeed = v0; v0 * (1.0 + settings.value.speedCal / 100.0) } else v0
                    live.value = live.value + (p.id to v)
                    LiveBus.live.value = live.value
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
                alerts.check(live.value)
                val nowMs = System.currentTimeMillis()
                updateTrip(nowMs)
                recordRow(nowMs)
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
                    readiness.value = try { e.readiness() } catch (c: CancellationException) { throw c } catch (_: Throwable) { null }
                    freeze.value = if (stored.value.isNotEmpty()) {
                        try { e.freezeFrame() } catch (c: CancellationException) { throw c } catch (_: Throwable) { null }
                    } else null
                }
                scanned.value = true
                logNew()
                lastScan.value = System.currentTimeMillis()
                announceWelcome()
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
            if (welcomed) alerts.newFault(c, Knowledge.dtc(c).title)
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
        alerts.shutdown()
        gps.stop()
        Overlay.stop(ctx)
        super.onCleared()
    }
}
