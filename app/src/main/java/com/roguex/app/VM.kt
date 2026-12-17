package com.roguex.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF0A0E14)
private val CardBg = Color(0xFF131A24)
private val Accent = Color(0xFF00D1FF)
private val Good = Color(0xFF3DDC84)
private val Warn = Color(0xFFFFB300)
private val Bad = Color(0xFFFF5252)
private val Dim = Color(0xFF8A97A8)
private const val MY_VIN = "5N1AT2MV4KC809849"

private fun fmtDate(t: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(CardBg).padding(14.dp), content = content)
}

@Composable
fun Empty(msg: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(msg, color = Dim, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun RogueApp(vm: AppVm) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent, background = Bg, surface = CardBg,
            onBackground = Color.White, onSurface = Color.White
        )
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = Bg, contentColor = Color.White) {
                var tab by remember { mutableIntStateOf(0) }
                val navItems = listOf(
                    "▦" to "الرئيسية", "⚠" to "الأعطال", "♥" to "الصحة", "⌕" to "الأعراض",
                    "⚒" to "الصيانة", "◷" to "السجل", "⌁" to "الاتصال"
                )
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(104.dp).fillMaxHeight()
                            .background(Color(0xFF0B111B))
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            Modifier.padding(bottom = 8.dp).size(54.dp)
                                .clip(RoundedCornerShape(17.dp)).background(Color(0xFF102B40)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("RX", color = Accent, fontWeight = FontWeight.Black, fontSize = 21.sp)
                        }
                        Text("ROGUE X", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("VEHICLE SYSTEM", color = Dim, fontSize = 7.sp, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = Color(0xFF202D3C), thickness = 1.dp)
                        Spacer(Modifier.height(4.dp))
                        navItems.forEachIndexed { i, (ic, lb) ->
                            RogueNavButton(icon = ic, label = lb, selected = tab == i) { tab = i }
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().padding(top = 5.dp), contentAlignment = Alignment.Center) {
                            Text("2019 • AWD", color = Dim, fontSize = 8.sp)
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().padding(12.dp)) {
                        Header(vm)
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.weight(1f)) {
                            when (tab) {
                                0 -> Dashboard(vm)
                                1 -> FaultsScreen(vm)
                                2 -> HealthScreen(vm)
                                3 -> SymptomsScreen()
                                4 -> MaintScreen(vm)
                                5 -> HistoryScreen(vm)
                                else -> ConnectScreen(vm)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RogueNavButton(icon: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val tile = if (selected) Color(0xFF12334A) else Color.Transparent
    val iconBg = if (selected) Color(0xFF07506A) else Color(0xFF172231)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
            .background(tile).clickable(onClick = onClick).padding(vertical = 9.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            Modifier.size(37.dp).clip(RoundedCornerShape(12.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, color = if (selected) Color.White else Color(0xFF9AAABD), fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            label,
            color = if (selected) Color(0xFF55DFFF) else Color(0xFF9AAABD),
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        if (selected) Box(Modifier.size(width = 17.dp, height = 3.dp).clip(CircleShape).background(Accent))
    }
}

@Composable
fun Header(vm: AppVm) {
    val st by vm.status.collectAsState()
    val c by vm.connected.collectAsState()
    val mil by vm.mil.collectAsState()
    val odo by vm.odo.collectAsState()
    val busy by vm.busy.collectAsState()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardBg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (c) Good else Bad))
        Spacer(Modifier.width(8.dp))
        Text(st, Modifier.weight(1f), fontSize = 13.sp)
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        if (mil == true) {
            Text("🔴 لمبة المحرك", color = Bad, fontSize = 12.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text("$odo كم", color = Dim, fontSize = 12.sp)
    }
}

// ------------------------------------------------------------------ gauges
@Composable
fun Gauge(label: String, value: Double?, min: Double, max: Double, unit: String, color: Color, dia: Dp = 150.dp, decimals: Int = 0) {
    val frac = (((value ?: min) - min) / (max - min)).coerceIn(0.0, 1.0).toFloat()
    Box(Modifier.size(dia), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val d = this.size.minDimension - stroke
            val tl = Offset(stroke / 2, stroke / 2)
            drawArc(Color(0x22FFFFFF), 135f, 270f, false, topLeft = tl, size = Size(d, d),
                style = Stroke(stroke, cap = StrokeCap.Round))
            if (frac > 0f) drawArc(color, 135f, 270f * frac, false, topLeft = tl, size = Size(d, d),
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (value == null) "—" else "%.${decimals}f".format(value), fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("$label ($unit)", fontSize = 11.sp, color = Dim, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun Sparkline(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        if (values.size < 2) return@Canvas
        val lo = values.min(); val hi = values.max()
        val span = if (hi - lo < 1e-6) 1.0 else hi - lo
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = size.width * i / (values.size - 1)
            val y = size.height - (((v - lo) / span).toFloat() * size.height)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx()))
    }
}

@Composable
fun Dashboard(vm: AppVm) {
    val live by vm.live.collectAsState()
    val hist by vm.hist.collectAsState()
    val sup by vm.supported.collectAsState()
    val conn by vm.connected.collectAsState()
    if (!conn) { Empty("اتصل بالسيارة أولاً من تبويب «الاتصال»"); return }
    val main = setOf("0C", "0D", "05", "42")
    val cool = live["05"]; val volt = live["42"]
    LazyVerticalGrid(
        columns = GridCells.Adaptive(180.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Panel(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Gauge("الدورات", live["0C"], 0.0, 7000.0, "rpm", Accent)
                    Gauge("السرعة", live["0D"], 0.0, 220.0, "km/h", Good)
                    Gauge("الحرارة", cool, 40.0, 130.0, "°C", if (cool != null && cool > 108) Bad else Warn)
                    Gauge("البطارية", volt, 10.0, 16.0, "V",
                        if (volt != null && (volt < 11.8 || volt > 15.2)) Bad else Good, decimals = 1)
                }
            }
        }
        gridItems(PIDS.filter { it.id in sup && it.id !in main }) { p ->
            val v = live[p.id]
            val bad = v != null && ((p.warnHigh != null && v > p.warnHigh) || (p.warnLow != null && v < p.warnLow))
            Panel(Modifier.fillMaxWidth()) {
                Text(p.name, fontSize = 12.sp, color = Dim)
                Text(
                    if (v == null) "—" else "%.${p.decimals}f".format(v) + " " + p.unit,
                    fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (bad) Bad else Color.White
                )
                Sparkline(hist[p.id] ?: emptyList(), if (bad) Bad else Accent)
            }
        }
    }
}

// ------------------------------------------------------------------ connect
private fun perms(): Array<String> =
    if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

private fun hasPerms(ctx: Context) =
    perms().all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

@SuppressLint("MissingPermission")
private fun devName(d: BluetoothDevice): String = (try { d.name } catch (_: Throwable) { null }) ?: d.address

@Composable
fun ConnectScreen(vm: AppVm) {
    val ctx = LocalContext.current
    val devices by vm.devices.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val conn by vm.connected.collectAsState()
    val vin by vm.vin.collectAsState()
    var granted by remember { mutableStateOf(hasPerms(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasPerms(ctx)
    }
    LaunchedEffect(granted) { if (granted) vm.refreshBonded() }
    val hints = listOf("obd", "elm", "kuulaa", "vlink", "v-link", "vgate", "icar")
    val sorted = devices.sortedBy { d -> if (hints.any { devName(d).lowercase().contains(it) }) 0 else 1 }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("الاتصال بجهاز ELM327", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("شغّل السيارة (أو ضع المفتاح ON)، تأكد أن إضاءة الجهاز تعمل، ثم اختر جهازك من القائمة. " +
                    "إن لم يظهر ابحث عن أجهزة بلوتوث.", color = Dim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (!granted) launcher.launch(perms()) else vm.scanBle() }) {
                        Text(if (!granted) "منح صلاحيات البلوتوث" else if (scanning) "جارِ البحث..." else "بحث عن أجهزة")
                    }
                    if (conn) OutlinedButton(onClick = { vm.disconnect() }) { Text("قطع الاتصال") }
                }
            }
        }
        if (vin != null) item {
            Panel(Modifier.fillMaxWidth()) {
                Text("VIN المقروء من السيارة: $vin")
                Text(
                    if (vin == MY_VIN) "✔ مطابق لسيارتك" else "⚠ يختلف عن VIN المسجّل ($MY_VIN)",
                    color = if (vin == MY_VIN) Good else Warn, fontSize = 13.sp
                )
            }
        }
        items(sorted) { d ->
            Panel(Modifier.fillMaxWidth().clickable { vm.connect(d) }) {
                Text(devName(d), fontWeight = FontWeight.Bold)
                Text(d.address, color = Dim, fontSize = 12.sp)
            }
        }
    }
}

// ------------------------------------------------------------------- faults
@Composable
fun Line(title: String, body: String) {
    Text(title, color = Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    Text(body, fontSize = 14.sp)
}

@Composable
fun DtcCard(code: String) {
    val info = remember(code) { Knowledge.dtc(code) }
    var open by remember { mutableStateOf(false) }
    Panel(Modifier.fillMaxWidth().clickable { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(code, color = Accent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.width(12.dp))
            Text(info.title, Modifier.weight(1f))
            Text(if (open) "▲" else "▼", color = Dim)
        }
        if (open) {
            Line("ما المشكلة؟", info.plain)
            Line("الأعراض", info.symptoms)
            Line("الأسباب المحتملة", info.causes.joinToString("\n") { "• $it" })
            Line("الأدوات المطلوبة", info.tools)
            Line("الصعوبة", info.difficulty)
            Line("القطعة المحتملة", info.part)
            Text("🔩 رقم القطعة OEM والصور والمخطط: تُضاف من الكتالوج عند توفر الإنترنت (المرحلة 2)",
                color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

private fun LazyListScope.codeSection(title: String, codes: List<String>) {
    if (codes.isEmpty()) return
    item { Text(title, color = Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
    items(codes) { DtcCard(it) }
}

@Composable
fun FaultsScreen(vm: AppVm) {
    val st by vm.stored.collectAsState()
    val pe by vm.pending.collectAsState()
    val pm by vm.permanent.collectAsState()
    val conn by vm.connected.collectAsState()
    val scanned by vm.scanned.collectAsState()
    var confirm by remember { mutableStateOf(false) }
    if (!conn) { Empty("اتصل بالسيارة أولاً من تبويب «الاتصال»"); return }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        confirmButton = { TextButton(onClick = { confirm = false; vm.clearDtcs() }) { Text("نعم، احفظ نسخة ثم امسح") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("إلغاء") } },
        title = { Text("مسح الأعطال؟") },
        text = { Text("سيتم حفظ لقطة كاملة بالأعطال والقراءات قبل المسح لتقارن بعد الإصلاح. المسح يصفّر جاهزية الانبعاثات ولا يعالج السبب.") }
    )
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.scanDtcs() }) { Text("🔍 فحص الأعطال") }
                OutlinedButton(onClick = { confirm = true }) { Text("🗑 مسح مع حفظ نسخة") }
            }
        }
        if (scanned && st.isEmpty() && pe.isEmpty() && pm.isEmpty()) item {
            Panel(Modifier.fillMaxWidth()) { Text("✅ لا توجد أعطال", color = Good, fontSize = 18.sp) }
        }
        codeSection("مخزّنة (مؤكدة)", st)
        codeSection("معلّقة (ظهرت مؤخراً ولم تتأكد)", pe)
        codeSection("دائمة (لا تُمسح إلا بعد الإصلاح)", pm)
    }
}

// ------------------------------------------------------------------- health
@Composable
fun HealthScreen(vm: AppVm) {
    val st by vm.stored.collectAsState()
    val pe by vm.pending.collectAsState()
    val live by vm.live.collectAsState()
    val mil by vm.mil.collectAsState()
    val conn by vm.connected.collectAsState()
    if (!conn) { Empty("اتصل بالسيارة أولاً من تبويب «الاتصال»"); return }
    val h = HealthScorer.score((st + pe).distinct(), live, mil == true)
    fun col(v: Int) = if (v >= 80) Good else if (v >= 55) Warn else Bad
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Text("صحة السيارة العامة", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Gauge("الإجمالي", h.total.toDouble(), 0.0, 100.0, "/100", col(h.total), 170.dp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Gauge("المحرك", h.engine.toDouble(), 0.0, 100.0, "/100", col(h.engine), 120.dp)
                Gauge("الناقل", h.trans.toDouble(), 0.0, 100.0, "/100", col(h.trans), 120.dp)
                Gauge("الكهرباء", h.elec.toDouble(), 0.0, 100.0, "/100", col(h.elec), 120.dp)
                Gauge("الانبعاثات", h.emis.toDouble(), 0.0, 100.0, "/100", col(h.emis), 120.dp)
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Text("سبب الدرجات", fontWeight = FontWeight.Bold)
            if (h.notes.isEmpty()) Text("لا توجد خصومات حالياً.", color = Good)
            h.notes.forEach { Text("• $it", fontSize = 13.sp) }
            Spacer(Modifier.height(6.dp))
            Text("التقييم تقديري من الأكواد والقراءات الحية، وليس بديلاً عن الفحص الفعلي.", color = Dim, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { vm.saveSnapshot("تقرير صحة: ${h.total}/100") }) { Text("📸 احفظ تقرير الحالة في السجل") }
        }
    }
}

// ----------------------------------------------------------------- symptoms
@Composable
fun SymptomsScreen() {
    var sel by remember { mutableIntStateOf(0) }
    val s = Knowledge.symptoms[sel]
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Text("اختر العرَض", fontWeight = FontWeight.Bold)
            Knowledge.symptoms.forEachIndexed { i, x ->
                Text(
                    (if (i == sel) "● " else "○ ") + x.title,
                    color = if (i == sel) Accent else Color.White,
                    modifier = Modifier.fillMaxWidth().clickable { sel = i }.padding(vertical = 8.dp)
                )
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Text("ماذا تراقب في لوحة القيادة", color = Accent, fontWeight = FontWeight.Bold)
            s.watch.forEach { Text("• $it", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
            Spacer(Modifier.height(10.dp))
            Text("الأسباب المحتملة", color = Accent, fontWeight = FontWeight.Bold)
            s.causes.forEach { Text("• $it", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

// -------------------------------------------------------------- maintenance
private fun maintStatus(m: MaintItem, odo: Int): Triple<Float, String, Color> {
    if (m.lastDate == 0L && m.lastKm == 0) return Triple(0f, "غير مسجّل — اضغط «تم اليوم» أو «تعديل»", Dim)
    val now = System.currentTimeMillis()
    val kmLeft = if (m.everyKm > 0) m.lastKm + m.everyKm - odo else null
    val daysLeft = if (m.everyMonths > 0 && m.lastDate > 0)
        (((m.lastDate + m.everyMonths * 30.4 * 86_400_000.0) - now) / 86_400_000.0).toInt() else null
    val usedKm = if (kmLeft != null) 1f - kmLeft.toFloat() / m.everyKm else 0f
    val usedDays = if (daysLeft != null) 1f - daysLeft.toFloat() / (m.everyMonths * 30.4f) else 0f
    val used = maxOf(usedKm, usedDays).coerceIn(0f, 1f)
    val parts = mutableListOf<String>()
    if (kmLeft != null) parts += if (kmLeft >= 0) "متبقي $kmLeft كم" else "متأخر ${-kmLeft} كم"
    if (daysLeft != null) parts += if (daysLeft >= 0) "$daysLeft يوم" else "متأخر ${-daysLeft} يوم"
    val color = if (used >= 1f) Bad else if (used > 0.85f) Warn else Good
    return Triple(used, parts.joinToString(" / "), color)
}

@Composable
fun MaintScreen(vm: AppVm) {
    val list by vm.maint.collectAsState()
    val odo by vm.odo.collectAsState()
    var editing by remember { mutableStateOf<MaintItem?>(null) }
    var odoDlg by remember { mutableStateOf(false) }
    editing?.let { m -> MaintDialog(m, onDismiss = { editing = null }, onSave = { vm.upsertMaint(it); editing = null }, onDelete = { vm.deleteMaint(m.id); editing = null }) }
    if (odoDlg) {
        var t by remember { mutableStateOf(odo.toString()) }
        AlertDialog(
            onDismissRequest = { odoDlg = false },
            title = { Text("عداد المسافة (كم)") },
            text = {
                Column {
                    Text("اكتب قراءة العداد الحالية من لوحة السيارة. التطبيق يضيف المسافة تلقائياً أثناء القيادة.", fontSize = 13.sp)
                    OutlinedTextField(t, { t = it.filter { c -> c.isDigit() } }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { t.toIntOrNull()?.let { vm.setOdo(it) }; odoDlg = false }) { Text("حفظ") } },
            dismissButton = { TextButton(onClick = { odoDlg = false }) { Text("إلغاء") } }
        )
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("العداد الحالي", color = Dim, fontSize = 12.sp)
                        Text("$odo كم", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { odoDlg = true }) { Text("تعديل العداد") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { editing = MaintItem("c${System.currentTimeMillis()}", "", 0, 0, odo, System.currentTimeMillis(), "") }) { Text("+ بند") }
                }
                Text("القيم الافتراضية تقريبية، عدّلها حسب دليل المالك والاستخدام (الحر الشديد = فترات أقصر).", color = Dim, fontSize = 12.sp)
            }
        }
        items(list) { m ->
            val (used, text, color) = maintStatus(m, odo)
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(text, color = color, fontSize = 12.sp)
                }
                LinearProgressIndicator(
                    progress = { used }, color = color, trackColor = Color(0x22FFFFFF),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
                if (m.note.isNotBlank()) Text(m.note, color = Dim, fontSize = 12.sp)
                if (m.lastDate > 0) Text("آخر مرة: ${fmtDate(m.lastDate)} عند ${m.lastKm} كم", color = Dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.markDone(m) }) { Text("✔ تم اليوم") }
                    OutlinedButton(onClick = { editing = m }) { Text("تعديل") }
                }
            }
        }
    }
}

@Composable
fun MaintDialog(m: MaintItem, onDismiss: () -> Unit, onSave: (MaintItem) -> Unit, onDelete: () -> Unit) {
    var name by remember { mutableStateOf(m.name) }
    var km by remember { mutableStateOf(m.everyKm.toString()) }
    var mo by remember { mutableStateOf(m.everyMonths.toString()) }
    var last by remember { mutableStateOf(m.lastKm.toString()) }
    var note by remember { mutableStateOf(m.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("بند صيانة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true)
                OutlinedTextField(km, { km = it.filter { c -> c.isDigit() } }, label = { Text("كل كم (0 = بدون)") }, singleLine = true)
                OutlinedTextField(mo, { mo = it.filter { c -> c.isDigit() } }, label = { Text("كل كم شهر (0 = بدون)") }, singleLine = true)
                OutlinedTextField(last, { last = it.filter { c -> c.isDigit() } }, label = { Text("آخر تنفيذ عند (كم)") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("ملاحظات") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val date = if (m.lastDate > 0) m.lastDate else System.currentTimeMillis()
                onSave(m.copy(name = name.ifBlank { "بند" }, everyKm = km.toIntOrNull() ?: 0,
                    everyMonths = mo.toIntOrNull() ?: 0, lastKm = last.toIntOrNull() ?: 0, lastDate = date, note = note))
            }) { Text("حفظ") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("حذف", color = Bad) }
                TextButton(onClick = onDismiss) { Text("إلغاء") }
            }
        }
    )
}

// ------------------------------------------------------------------ history
@Composable
fun HistoryScreen(vm: AppVm) {
    val snaps by vm.snaps.collectAsState()
    val events by vm.events.collectAsState()
    var picked by remember { mutableStateOf(setOf<Long>()) }
    val pair = snaps.filter { it.id in picked }.sortedBy { it.timeMs }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("اللقطات المحفوظة", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Button(onClick = { vm.saveSnapshot("لقطة يدوية") }) { Text("📸 لقطة الآن") }
                }
                Text("اختر لقطتين للمقارنة (قبل / بعد الإصلاح).", color = Dim, fontSize = 12.sp)
            }
        }
        if (pair.size == 2) item { CompareCard(pair[0], pair[1]) }
        items(snaps) { s ->
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = s.id in picked, onCheckedChange = {
                        picked = if (it) (picked + s.id).toList().takeLast(2).toSet() else picked - s.id
                    })
                    Column(Modifier.weight(1f)) {
                        Text(s.label, fontWeight = FontWeight.Bold)
                        Text("${fmtDate(s.timeMs)} • ${s.odo} كم • أعطال: ${if (s.dtcs.isEmpty()) "لا يوجد" else s.dtcs.joinToString(" ")}",
                            color = Dim, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("سجل ظهور الأعطال", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (events.isEmpty()) Text("لم يُسجَّل أي عطل بعد.", color = Dim, fontSize = 13.sp)
            }
        }
        items(events) { e ->
            Panel(Modifier.fillMaxWidth()) {
                Row {
                    Text(e.code, color = Accent, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Text(Knowledge.dtc(e.code).title, Modifier.weight(1f), fontSize = 13.sp)
                }
                Text("${fmtDate(e.timeMs)} • ${e.odo} كم" +
                    (e.coolant?.let { " • حرارة ${it.toInt()}°" } ?: "") +
                    (e.rpm?.let { " • ${it.toInt()} rpm" } ?: "") +
                    (e.speed?.let { " • ${it.toInt()} km/h" } ?: ""), color = Dim, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun CompareCard(a: Snapshot, b: Snapshot) {
    val gone = a.dtcs - b.dtcs.toSet()
    val added = b.dtcs - a.dtcs.toSet()
    val same = a.dtcs.filter { it in b.dtcs }
    Panel(Modifier.fillMaxWidth()) {
        Text("مقارنة: ${a.label} ← ${b.label}", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("✅ اختفت (أُصلحت): ${if (gone.isEmpty()) "—" else gone.joinToString(" ")}", color = Good, fontSize = 14.sp)
        Text("🆕 ظهرت: ${if (added.isEmpty()) "—" else added.joinToString(" ")}", color = if (added.isEmpty()) Dim else Bad, fontSize = 14.sp)
        Text("⏳ باقية: ${if (same.isEmpty()) "—" else same.joinToString(" ")}", color = if (same.isEmpty()) Dim else Warn, fontSize = 14.sp)
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color(0x22FFFFFF))
        PIDS.filter { it.id in a.values && it.id in b.values }.forEach { p ->
            val x = a.values.getValue(p.id); val y = b.values.getValue(p.id)
            Text(p.name + ": " + "%.${p.decimals}f".format(x) + " → " + "%.${p.decimals}f".format(y) + " " + p.unit, fontSize = 13.sp)
        }
    }
}
