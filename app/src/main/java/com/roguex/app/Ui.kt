package com.roguex.app

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFF050B18)
private val CardBg = Color(0xFF0C1A33)
private val Accent = Color(0xFF2DB8FF)
private val Good = Color(0xFF39E36B)
private val Warn = Color(0xFFFFA726)
private val Bad = Color(0xFFFF5252)
private val Dim = Color(0xFF8FA6C4)
private const val MY_VIN = "5N1AT2MV4KC809849"

private fun fmtDate(t: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    arrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF10264A), Color(0xFF081428))))
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xB32F8CFF), Color(0x80123A73))), shape)
            .padding(14.dp),
        verticalArrangement = arrangement,
        content = content
    )
}

@Composable
fun Empty(msg: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(msg, color = Dim, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

// ------------------------------------------------------------------ shell
private val NAV = listOf(
    "🏠" to "الرئيسية", "🚗" to "وضع القيادة", "🧭" to "الرحلات", "⛽" to "المصاريف", "⚙️" to "بيانات المحرك",
    "⚠️" to "الأعطال", "❤️" to "الصحة", "🩺" to "الأعراض", "🛠️" to "الصيانة", "📚" to "المكتبة",
    "🎛️" to "التطبيقات", "🕘" to "السجل", "📡" to "الاتصال", "🔧" to "الإعدادات"
)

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
                val ctx = LocalContext.current
                var tab by remember { mutableIntStateOf(12) }
                var driveFull by remember { mutableStateOf(false) }
                val connected by vm.connected.collectAsState()
                val pendingDoc by vm.pendingOpen.collectAsState()
                val st by vm.settings.collectAsState()
                val compact = LocalConfiguration.current.screenWidthDp < 700
                val exportMessage by vm.exportMsg.collectAsState()
                LaunchedEffect(exportMessage) {
                    if (exportMessage.isNotBlank()) {
                        Toast.makeText(ctx, exportMessage, Toast.LENGTH_LONG).show()
                        vm.exportMsg.value = ""
                    }
                }
                LaunchedEffect(connected) { if (connected && tab == 12) tab = 0 }
                LaunchedEffect(pendingDoc) { if (pendingDoc != null) tab = 9 }
                LaunchedEffect(Unit) { if (st.overlayOn && Overlay.canDraw(ctx)) Overlay.start(ctx) }
                AiDialogHost(vm)
                val cfgNow = LocalConfiguration.current
                val tile = cfgNow.screenHeightDp < 300 && cfgNow.screenWidthDp < 900
                if (tile) {
                    // نافذة صغيرة (مربع في الواجهة أو نصف شاشة): عرض مدمج فقط
                    Box(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF040913), Color(0xFF0A1B3A))))
                            .padding(6.dp)
                    ) { DriveTile(vm) }
                } else if (tab == 1 && driveFull) {
                    Column(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color(0xFF040913), Color(0xFF0A1B3A))))
                    ) {
                        AlertBanner(vm.alerts)
                        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp)) { DriveScreen(vm, true) { driveFull = false } }
                    }
                } else Column(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF040913), Color(0xFF0A1B3A))))
                ) {
                    TopBar(vm, compact)
                    AlertBanner(vm.alerts)
                    val content: @Composable () -> Unit = {
                        when (tab) {
                            0 -> Dashboard(vm)
                            1 -> DriveScreen(vm, false) { driveFull = true }
                            2 -> TripsScreen(vm)
                            3 -> ExpensesScreen(vm)
                            4 -> EngineScreen(vm)
                            5 -> FaultsScreen(vm)
                            6 -> HealthScreen(vm)
                            7 -> SymptomsScreen()
                            8 -> MaintScreen(vm)
                            9 -> LibraryScreen(vm)
                            10 -> AppsScreen(vm)
                            11 -> HistoryScreen(vm)
                            12 -> ConnectScreen(vm)
                            else -> SettingsScreen(vm)
                        }
                    }
                    if (compact) {
                        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp)) { content() }
                        BottomNav(tab) { tab = it }
                    } else {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            NavRail(tab) { tab = it }
                            Box(Modifier.weight(1f).fillMaxHeight().padding(10.dp)) { content() }
                        }
                    }
                    if (st.appsBar) AppsBar(vm, compact) { tab = 10 }
                }
            }
        }
    }
}

@Composable
fun NavRail(sel: Int, onSel: (Int) -> Unit) {
    Column(
        Modifier.width(128.dp).fillMaxHeight().padding(horizontal = 8.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NAV.forEachIndexed { i, (ic, lb) ->
            val on = i == sel
            val shape = RoundedCornerShape(14.dp)
            val fill = if (on) Brush.verticalGradient(listOf(Color(0xFF2E9BFF), Color(0xFF0B5AD6)))
            else Brush.verticalGradient(listOf(Color(0xFF10213F), Color(0xFF0A1630)))
            Column(
                Modifier.fillMaxWidth().clip(shape).background(fill)
                    .border(1.dp, if (on) Color(0xFF8CD3FF) else Color(0xFF1B3A6B), shape)
                    .clickable { onSel(i) }.padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(ic, fontSize = 36.sp)
                Text(lb, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun BottomNav(sel: Int, onSel: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF0F151D)).horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)
    ) {
        NAV.forEachIndexed { i, (ic, lb) ->
            val on = i == sel
            Column(
                Modifier.width(80.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Color(0x332DB8FF) else Color.Transparent)
                    .clickable { onSel(i) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(ic, fontSize = 24.sp)
                Text(lb, fontSize = 11.sp, color = if (on) Accent else Dim, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun TopBar(vm: AppVm, compact: Boolean = false) {
    val st by vm.status.collectAsState()
    val c by vm.connected.collectAsState()
    val mil by vm.mil.collectAsState()
    val odo by vm.odo.collectAsState()
    val busy by vm.busy.collectAsState()
    val time by produceState("") {
        while (true) {
            value = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            delay(15_000)
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF0D1E3D), Color(0xFF060F20))))
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(time, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("ROGUE ", fontSize = if (compact) 20.sp else 26.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)
                    Text("X", fontSize = if (compact) 24.sp else 30.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, color = Bad)
                }
                Text("NISSAN ROGUE 2019", fontSize = 11.sp, letterSpacing = 3.sp, color = Dim)
            }
        }
        Spacer(Modifier.weight(1f))
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        if (mil == true) {
            Text(if (compact) "🔴" else "🔴 لمبة المحرك", color = Bad, fontSize = 12.sp)
            Spacer(Modifier.width(10.dp))
        }
        if (!compact) {
            Text("$odo كم", color = Dim, fontSize = 12.sp)
            Spacer(Modifier.width(12.dp))
        }
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (c) Good else Bad))
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            Text(st, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 230.dp))
        }
    }
}

// ------------------------------------------------------------------ gauges
@Composable
fun Gauge(
    label: String, value: Double?, min: Double, max: Double, unit: String, color: Color,
    dia: Dp = 150.dp, decimals: Int = 0, color2: Color = color, icon: String = ""
) {
    val frac = (((value ?: min) - min) / (max - min)).coerceIn(0.0, 1.0).toFloat()
    Box(Modifier.size(dia), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = dia.toPx() * 0.09f
            val pad = stroke * 0.8f
            val d = this.size.minDimension - pad * 2
            val tl = Offset(pad, pad)
            val ctr = Offset(this.size.width / 2, this.size.height / 2)
            drawArc(
                Color(0xFF22324D), 135f, 270f, false, topLeft = tl, size = Size(d, d),
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            if (frac > 0f) {
                rotate(135f, pivot = ctr) {
                    val br = Brush.sweepGradient(0f to color, 0.75f to color2, 1f to color2, center = ctr)
                    drawArc(
                        brush = br, startAngle = 0f, sweepAngle = 270f * frac, useCenter = false,
                        topLeft = tl, size = Size(d, d), alpha = 0.28f,
                        style = Stroke(stroke * 1.6f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = br, startAngle = 0f, sweepAngle = 270f * frac, useCenter = false,
                        topLeft = tl, size = Size(d, d),
                        style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (value == null) "—" else "%.${decimals}f".format(value),
                fontSize = (dia.value * 0.21f).sp, fontWeight = FontWeight.Bold
            )
            Text(
                "($unit) $label", fontSize = (dia.value * 0.085f).coerceAtLeast(10f).sp,
                color = Color(0xFFD8E1EC), textAlign = TextAlign.Center
            )
            if (icon.isNotEmpty()) Text(icon, fontSize = (dia.value * 0.14f).sp)
        }
    }
}

@Composable
fun Sparkline(values: List<Double>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        if (values.size < 2) return@Canvas
        val lo = values.min(); val hi = values.max()
        val span = if (hi - lo < 1e-6) 1.0 else hi - lo
        val line = Path()
        values.forEachIndexed { i, v ->
            val x = size.width * i / (values.size - 1)
            val y = size.height - (((v - lo) / span).toFloat() * size.height * 0.9f) - size.height * 0.05f
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent)))
        drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun RogueInsight(vm: AppVm) {
    val live by vm.live.collectAsState()
    val stored by vm.stored.collectAsState()
    val pending by vm.pending.collectAsState()
    val connected by vm.connected.collectAsState()
    val mil by vm.mil.collectAsState()

    val insight = remember(live, stored, pending, connected, mil) {
        val coolant = live["05"]
        val voltage = live["42"]
        val ltft = live["07"]
        val codes = (stored + pending).distinct()
        when {
            !connected -> Triple("بانتظار الاتصال", "صل جهاز OBD لبدء التحليل الحي.", Dim)
            coolant != null && coolant >= 112.0 -> Triple("أوقف السيارة وافحص التبريد", "حرارة المحرك ${coolant.toInt()}°م مرتفعة جداً. لا تواصل القيادة حتى تبرد السيارة وتتحقق من مستوى سائل التبريد.", Bad)
            voltage != null && voltage < 12.2 && (live["0C"] ?: 0.0) > 400.0 -> Triple("افحص نظام الشحن قريباً", "الجهد ${"%.1f".format(voltage)}V أثناء التشغيل أقل من الطبيعي؛ افحص البطارية والدينامو والأطراف.", Warn)
            codes.isNotEmpty() -> Triple("يوجد ${codes.size} تنبيه يحتاج متابعة", "ابدأ بالكود ${codes.first()} ثم احفظ لقطة قبل مسح الأعطال. المسح وحده لا يعالج السبب.", Warn)
            ltft != null && kotlin.math.abs(ltft) > 10.0 -> Triple("راقب خليط الوقود", "تصحيح الوقود الطويل ${"%.1f".format(ltft)}% بعيد عن الطبيعي؛ افحص تسريب الهواء وحساس MAF.", Warn)
            mil == true -> Triple("لمبة المحرك مضيئة", "لمبة المحرك ظاهرة رغم عدم وجود كود مقروء حالياً. أعد فحص الأعطال وسجّل لقطة.", Warn)
            else -> Triple("كل المؤشرات تبدو مستقرة", "لا يوجد تنبيه حرج الآن. استمر في مراقبة الاتجاهات وليس الرقم اللحظي فقط.", Good)
        }
    }

    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(insight.third))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("ROGUE INSIGHT", color = insight.third, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(insight.first, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Text("تحليل حي", color = Dim, fontSize = 11.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(insight.second, color = Color(0xFFD8E1EC), fontSize = 13.sp)
    }
}

// ---------------------------------------------------------------- dashboard
private val SENSOR_CARDS = listOf(
    "11" to "🎚️", "04" to "📊", "06" to "⛽", "07" to "⛽", "0B" to "🧭",
    "10" to "💨", "0E" to "⏱️", "0F" to "🌡️", "2F" to "⛽", "33" to "⛰️"
)

private fun iconFor(id: String): String = when (id) {
    "0C" -> "⚙️"; "0D" -> "⏱️"; "05", "0F", "46", "5C", "3C" -> "🌡️"; "04", "43" -> "📊"
    "11", "49" -> "🎚️"; "06", "07", "2F", "5E" -> "⛽"; "0B", "33" -> "🧭"; "10" -> "💨"
    "42" -> "🔋"; "14" -> "🧪"; "0E" -> "⏱️"; else -> "📈"
}

@Composable
fun SensorCard(p: PidDef?, icon: String, v: Double?, h: List<Double>) {
    val bad = p != null && v != null &&
        ((p.warnHigh != null && v > p.warnHigh) || (p.warnLow != null && v < p.warnLow))
    Panel(Modifier.fillMaxWidth().height(124.dp)) {
        Text(p?.name ?: "—", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Text(
                if (v == null || p == null) "—" else "%.${p.decimals}f".format(v),
                fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (bad) Bad else Color.White
            )
            if (v != null && p != null) Text(" " + p.unit, fontSize = 13.sp, color = Dim)
        }
        Sparkline(h, if (bad) Bad else Accent)
    }
}

@Composable
fun Dashboard(vm: AppVm) {
    val live by vm.live.collectAsState()
    val hist by vm.hist.collectAsState()
    val conn by vm.connected.collectAsState()
    val stored by vm.stored.collectAsState()
    val pending by vm.pending.collectAsState()
    val mil by vm.mil.collectAsState()
    val vin by vm.vin.collectAsState()
    val dev by vm.deviceName.collectAsState()
    val h = HealthScorer.score((stored + pending).distinct(), live, mil == true)
    val cool = live["05"]; val volt = live["42"]
    val narrow = LocalConfiguration.current.screenWidthDp < 700

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cols = (maxWidth / 175.dp).toInt().coerceIn(2, 5)
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                if (narrow) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CarCard(Modifier.fillMaxWidth().height(150.dp))
                        ConnCard(Modifier.fillMaxWidth().height(132.dp), conn, dev, vin)
                        StatusCard(Modifier.fillMaxWidth().height(120.dp), conn, h.total)
                    }
                } else {
                    Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusCard(Modifier.weight(1.2f).fillMaxHeight(), conn, h.total)
                        ConnCard(Modifier.weight(1.5f).fillMaxHeight(), conn, dev, vin)
                        CarCard(Modifier.weight(1.1f).fillMaxHeight())
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                val gd = if (narrow) 140.dp else 165.dp
                val g1: @Composable () -> Unit = { Gauge("الدورات", live["0C"], 0.0, 7000.0, "rpm", Color(0xFF00E5FF), gd, 0, Color(0xFF2979FF), "⚙️") }
                val g2: @Composable () -> Unit = { Gauge("السرعة", live["0D"], 0.0, 220.0, "km/h", Color(0xFF29B6F6), gd, 0, Color(0xFF1565C0), "⏱️") }
                val g3: @Composable () -> Unit = {
                    Gauge("الحرارة", cool, 40.0, 130.0, "°C", Color(0xFFFFCA28), gd, 0,
                        if (cool != null && cool > 108) Bad else Color(0xFFFF6D00), "🌡️")
                }
                val g4: @Composable () -> Unit = {
                    Gauge("البطارية", volt, 10.0, 16.0, "V", Color(0xFF69F0AE), gd, 1,
                        if (volt != null && (volt < 11.8 || volt > 15.2)) Bad else Color(0xFF00C853), "🔋")
                }
                Panel(Modifier.fillMaxWidth()) {
                    if (narrow) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { g1(); g2() }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { g3(); g4() }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { g1(); g2(); g3(); g4() }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { RogueInsight(vm) }
            gridItems(SENSOR_CARDS) { (id, icon) ->
                SensorCard(PIDS.firstOrNull { it.id == id }, icon, live[id], hist[id] ?: emptyList())
            }
        }
    }
}

@Composable
fun StatusCard(modifier: Modifier, conn: Boolean, total: Int) {
    Panel(modifier, Arrangement.Center) {
        val col = if (!conn) Dim else if (total >= 80) Good else if (total >= 55) Warn else Bad
        val word = if (!conn) "—" else if (total >= 80) "جيدة" else if (total >= 55) "تحتاج انتباه" else "سيئة"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🚘", fontSize = 40.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("حالة السيارة", color = Dim, fontSize = 13.sp)
                Text(word, color = col, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF22324D))) {
            Box(
                Modifier.fillMaxWidth(if (conn) total / 100f else 0f).fillMaxHeight()
                    .background(Brush.horizontalGradient(listOf(col, col.copy(alpha = 0.6f))))
            )
        }
    }
}

@Composable
fun ConnCard(modifier: Modifier, conn: Boolean, dev: String, vin: String?) {
    Panel(modifier, Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(54.dp).clip(CircleShape).background(if (conn) Good else Bad),
                contentAlignment = Alignment.Center
            ) { Text(if (conn) "✓" else "✕", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White) }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    if (conn) "${dev.ifBlank { "OBD" }} ✓ متصل" else "غير متصل — افتح «الاتصال»",
                    fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (conn) Color.White else Warn
                )
                Text("ROGUE 2019", fontSize = 13.sp, color = Dim)
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = Color(0x332F8CFF))
        Spacer(Modifier.height(6.dp))
        Text("🚗  ${vin ?: MY_VIN}", fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CarCard(modifier: Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, Color(0x802F8CFF), RoundedCornerShape(18.dp))
    ) {
        val car = remember { CarImage.bitmap() }
        Image(bitmap = car, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun EngineScreen(vm: AppVm) {
    val live by vm.live.collectAsState()
    val hist by vm.hist.collectAsState()
    val sup by vm.supported.collectAsState()
    val conn by vm.connected.collectAsState()
    if (!conn) { Empty("اتصل بالسيارة أولاً من تبويب «الاتصال»"); return }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(190.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { RecordPanel(vm) }
        gridItems(PIDS.filter { it.id in sup }) { p ->
            SensorCard(p, iconFor(p.id), live[p.id], hist[p.id] ?: emptyList())
        }
    }
}

// ----------------------------------------------------------- دليل السيارة
private fun openSearch(ctx: Context, q: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))))
    } catch (_: Throwable) {}
}

@Composable
fun PartsScreen() {
    val ctx = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("قطع الغيار والمواصفات", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(Rogue2019Guide.vehicleName, color = Accent, fontSize = 14.sp)
                Text("VIN: ${Rogue2019Guide.vin}", color = Dim, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Text("الأرقام مرجعية. طابقها مع الـVIN وملصق السيارة قبل الشراء، لأن التجهيزات تختلف حسب السوق والفئة.", color = Dim, fontSize = 12.sp)
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("المواصفات الأساسية", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Rogue2019Guide.specs.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(s.label, color = Dim, modifier = Modifier.weight(0.42f), fontSize = 13.sp)
                        Text(s.value, modifier = Modifier.weight(0.58f), fontSize = 13.sp)
                    }
                }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("قطع وأرقام مرجعية", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("اضغط على أي قطعة لتبحث عنها في الإنترنت (يحتاج اتصالاً ومتصفحاً على الشاشة).", color = Dim, fontSize = 12.sp)
                Rogue2019Guide.parts.forEach { p ->
                    Column(Modifier.fillMaxWidth().clickable { openSearch(ctx, "Nissan Rogue 2019 " + p.number) }.padding(top = 10.dp)) {
                        Text(p.name, color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(p.number, fontSize = 13.sp)
                        Text(p.note, color = Dim, fontSize = 12.sp)
                        Text("🔎 بحث في الإنترنت", color = Accent, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun FusesScreen() {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("الكهرباء والفيوزات", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("مرجع أولي. طابق غطاء الفيوزات الموجود في سيارتك قبل الاستبدال، فبعض الأرقام تختلف حسب التجهيز. مخطط الأسلاك الكامل يحتاج دليل الخدمة الرسمي (المرحلة 3).", color = Dim, fontSize = 12.sp)
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("صناديق الفيوزات", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Rogue2019Guide.fuseBoxes.forEachIndexed { i, b ->
                    Column(Modifier.padding(top = 9.dp)) {
                        Text("${i + 1}. ${b.name}", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("الموقع: ${b.location}", fontSize = 13.sp)
                        Text(b.purpose, color = Dim, fontSize = 12.sp)
                    }
                }
            }
        }
        Rogue2019Guide.fuses.groupBy { it.box }.forEach { (box, list) ->
            item {
                Panel(Modifier.fillMaxWidth()) {
                    Text(box, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Accent)
                    list.forEach { f ->
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(f.number, fontWeight = FontWeight.Bold, modifier = Modifier.width(70.dp))
                            Text(f.rating, color = Warn, modifier = Modifier.width(60.dp), fontSize = 13.sp)
                            Text(f.circuit, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SensorsScreen() {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("الحساسات ومواقعها", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("مواقع مرجعية للفحص الأولي، وتختلف قليلاً حسب التجهيز.", color = Dim, fontSize = 12.sp)
                Rogue2019Guide.sensors.forEach { s ->
                    Column(Modifier.padding(top = 10.dp)) {
                        Text(s.name, color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(s.location, fontSize = 13.sp)
                        Text("أكواد مرتبطة: ${s.relatedCodes}", color = Dim, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("مسارات تشخيص جاهزة", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("من الكود إلى الفحص الأول ثم الإجراء المقترح.", color = Dim, fontSize = 12.sp)
                Rogue2019Guide.playbooks.forEach { p ->
                    Column(Modifier.padding(top = 10.dp)) {
                        Text("${p.code} — ${p.title}", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("ابدأ بـ: ${p.firstChecks}", fontSize = 13.sp)
                        Text("فيوز/دائرة مرتبطة: ${p.relatedFuse}", color = Dim, fontSize = 12.sp)
                        Text("الخطوة التالية: ${p.nextAction}", color = Dim, fontSize = 12.sp)
                    }
                }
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
                    if (conn) OutlinedButton(onClick = { vm.userDisconnect() }) { Text("قطع الاتصال") }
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
            Panel(Modifier.fillMaxWidth().clickable { vm.manualConnect(d) }) {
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
fun DtcCard(code: String, vm: AppVm) {
    val info = remember(code) { Knowledge.dtc(code) }
    var expanded by remember { mutableStateOf(false) }
    val marks by vm.marks.collectAsState()
    val linked = marks.filter { it.code.equals(code, ignoreCase = true) }
    val sev = Advisor.severity(code)
    val ctx = LocalContext.current
    Panel(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(code, color = Accent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.width(12.dp))
            Text(info.title, Modifier.weight(1f))
            Text(Advisor.levelName(sev), color = if (sev == 2) Bad else if (sev == 1) Warn else Good, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Text(if (expanded) "▲" else "▼", color = Dim)
        }
        if (expanded) {
            Line("ما المشكلة؟", info.plain)
            Line("هل أكمل القيادة؟", Advisor.driveAdvice(sev))
            Line("الأعراض", info.symptoms)
            Line("الأسباب المحتملة", info.causes.joinToString("\n") { "• $it" })
            Line("الأدوات المطلوبة", info.tools)
            Line("الصعوبة", info.difficulty)
            Line("القطعة المحتملة", info.part)
            if (linked.isNotEmpty()) {
                Text("📖 مخططاتك المرتبطة بهذا الكود", color = Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                linked.forEach { m ->
                    Text("• ${m.label} (ص ${m.page})", modifier = Modifier.clickable {
                        vm.pendingOpen.value = DocTarget(m.docId, m.page)
                    }.padding(vertical = 4.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                OutlinedButton(onClick = { openSearch(ctx, "$code Nissan Rogue 2019") }) { Text("🌐 بحث في المتصفح") }
                Button(onClick = { vm.cloudSearch(code) }) { Text("☁️ بحث سحابي ذكي") }
            }
            Text("🔩 أرقام القطع الأصلية: من تبويب المكتبة ثم قطع الغيار، مع البحث في الإنترنت",
                color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

private fun LazyListScope.codeSection(title: String, codes: List<String>, vm: AppVm) {
    if (codes.isEmpty()) return
    item { Text(title, color = Dim, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
    items(codes) { DtcCard(it, vm) }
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
                Button(onClick = { vm.analyzeFaults() }) { Text("🤖 تحليل ذكي") }
            }
        }
        item { ReadinessPanel(vm) }
        item { FreezePanel(vm) }
        if (scanned && st.isEmpty() && pe.isEmpty() && pm.isEmpty()) item {
            Panel(Modifier.fillMaxWidth()) { Text("✅ لا توجد أعطال", color = Good, fontSize = 18.sp) }
        }
        codeSection("مخزّنة (مؤكدة)", st, vm)
        codeSection("معلّقة (ظهرت مؤخراً ولم تتأكد)", pe, vm)
        codeSection("دائمة (لا تُمسح إلا بعد الإصلاح)", pm, vm)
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
    val small = if (LocalConfiguration.current.screenWidthDp < 700) 78.dp else 120.dp
    fun col(v: Int) = if (v >= 80) Good else if (v >= 55) Warn else Bad
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Text("صحة السيارة العامة", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Gauge("الإجمالي", h.total.toDouble(), 0.0, 100.0, "/100", col(h.total), 170.dp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Gauge("المحرك", h.engine.toDouble(), 0.0, 100.0, "/100", col(h.engine), small)
                Gauge("الناقل", h.trans.toDouble(), 0.0, 100.0, "/100", col(h.trans), small)
                Gauge("الكهرباء", h.elec.toDouble(), 0.0, 100.0, "/100", col(h.elec), small)
                Gauge("الانبعاثات", h.emis.toDouble(), 0.0, 100.0, "/100", col(h.emis), small)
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
        HealthSystemsPanel(vm)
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
    val settings by vm.settings.collectAsState()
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
                Text("الفترات الافتراضية من كتيّب المالك الرسمي. ${if (settings.severe) "وضع الظروف الشاقة (حر وزحمة وغبار) مفعّل: فترات الفرامل والتيل والفحوصات أقصر." else "وضع الظروف الشاقة مطفأ."} يمكن تغييره من الإعدادات.", color = Dim, fontSize = 12.sp)
            }
        }
        items(list) { m ->
            val e = ManualData.effective(m, settings.severe)
            val (used, text, color) = maintStatus(e, odo)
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
                if (e != m) Text("⚠ ظروف شاقة: كل ${e.everyKm} كم أو ${e.everyMonths} شهر", color = Warn, fontSize = 12.sp)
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
