package com.roguex.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Accent = Color(0xFF2DB8FF)
private val Good = Color(0xFF39E36B)
private val Warn = Color(0xFFFFA726)
private val Bad = Color(0xFFFF5252)
private val Dim = Color(0xFF8FA6C4)

private fun stamp(t: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

// ------------------------------------------------------------------ مساعدات
@Composable
fun Chips(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, t ->
            val on = i == sel
            Text(
                t, color = if (on) Color.White else Dim, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (on) Color(0xFF1565C0) else Color(0xFF10213F))
                    .clickable { onSel(i) }.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (desc.isNotBlank()) Text(desc, color = Dim, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ------------------------------------------------------------------ المكتبة
@Composable
fun LibraryScreen(vm: AppVm) {
    var sub by remember { mutableIntStateOf(0) }
    val pending by vm.pendingOpen.collectAsState()
    LaunchedEffect(pending) { if (pending != null) sub = 0 }
    Column(Modifier.fillMaxSize()) {
        Chips(listOf("📚 الدليل والمخططات", "📋 المواصفات والسوائل", "💡 رموز التنبيه", "📦 قطع الغيار", "⚡ الفيوزات", "📍 الحساسات", "☁️ الإنترنت"), sub) { sub = it }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f)) {
            when (sub) {
                0 -> DocsTab(vm)
                1 -> SpecsTab(vm)
                2 -> WarningsTab(vm)
                3 -> PartsScreen()
                4 -> FusesScreen()
                5 -> SensorsScreen()
                else -> CloudTab(vm)
            }
        }
    }
}

@Composable
fun DocsTab(vm: AppVm) {
    val docs by vm.docs.collectAsState()
    val marks by vm.marks.collectAsState()
    val pending by vm.pendingOpen.collectAsState()
    var viewing by remember { mutableStateOf<DocTarget?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var delDoc by remember { mutableStateOf<LibDoc?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) importUri = u
    }
    LaunchedEffect(pending) {
        val t = pending
        if (t != null) { viewing = t; vm.pendingOpen.value = null }
    }
    val v = viewing
    val vd = if (v != null) docs.firstOrNull { it.id == v.docId } else null
    if (v != null && vd != null) {
        DocViewer(vm, vd, v.page) { viewing = null }
        return
    }

    importUri?.let { u ->
        var title by remember(u) { mutableStateOf(vm.lib.displayName(u).removeSuffix(".pdf")) }
        var cat by remember(u) { mutableStateOf("كتيّب") }
        AlertDialog(
            onDismissRequest = { importUri = null },
            title = { Text("إضافة إلى المكتبة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("الاسم") }, singleLine = true)
                    OutlinedTextField(cat, { cat = it }, label = { Text("النوع (كتيّب، مخطط كهرباء، دليل خدمة...)") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { vm.importDoc(u, title, cat); importUri = null }) { Text("إضافة") } },
            dismissButton = { TextButton(onClick = { importUri = null }) { Text("إلغاء") } }
        )
    }
    delDoc?.let { d ->
        AlertDialog(
            onDismissRequest = { delDoc = null },
            title = { Text("حذف من المكتبة؟") },
            text = { Text("سيُحذف الملف وإشاراته ودبابيسه من التطبيق فقط، وملفك الأصلي لا يتأثر.") },
            confirmButton = { TextButton(onClick = { vm.deleteDoc(d.id); delDoc = null }) { Text("حذف", color = Bad) } },
            dismissButton = { TextButton(onClick = { delDoc = null }) { Text("إلغاء") } }
        )
    }

    val manual = docs.firstOrNull { it.isPdf && it.pages == ManualData.MANUAL_PAGES }
    val linked = marks.filter { it.code.isNotBlank() }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("مكتبتي", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "أضف كتيّب المالك أو أي مخططات تملكها (PDF أو صور) من فلاشة أو ذاكرة الشاشة. تُفتح داخل التطبيق مع تكبير " +
                        "وتنقل بين الصفحات وإشارات مرجعية ودبابيس لتحديد المكان على المخطط، ويمكنك ربط صفحة بكود عطل.",
                    color = Dim, fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { launcher.launch(arrayOf("application/pdf", "image/*")) }) { Text("➕ إضافة ملف") }
            }
        }
        items(docs) { d ->
            Panel(Modifier.fillMaxWidth().clickable { viewing = DocTarget(d.id, 1) }) {
                Text(d.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${d.category} • " + (if (d.isPdf) "${d.pages} صفحة" else "صورة"), color = Dim, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Button(onClick = { viewing = DocTarget(d.id, 1) }) { Text("فتح") }
                    OutlinedButton(onClick = { delDoc = d }) { Text("حذف") }
                }
            }
        }
        if (manual != null) item {
            Panel(Modifier.fillMaxWidth()) {
                Text("فهرس سريع لكتيّب المالك", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                ManualData.index.forEach { m ->
                    Text(
                        "📖 ${m.title}  (ص ${m.page})",
                        modifier = Modifier.fillMaxWidth().clickable { viewing = DocTarget(manual.id, m.page) }.padding(vertical = 7.dp),
                        fontSize = 14.sp
                    )
                }
            }
        }
        if (linked.isNotEmpty()) item {
            Panel(Modifier.fillMaxWidth()) {
                Text("مخططات مرتبطة بأعطال", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                linked.forEach { m ->
                    Text(
                        "${m.code} — ${m.label} (ص ${m.page})",
                        modifier = Modifier.fillMaxWidth().clickable { viewing = DocTarget(m.docId, m.page) }.padding(vertical = 7.dp)
                    )
                }
            }
        }
        if (docs.isEmpty()) item {
            Panel(Modifier.fillMaxWidth()) {
                Text("لا توجد ملفات بعد. ابدأ بإضافة كتيّب المالك لروج 2019 (PDF) لتفتح فهرسه السريع.", color = Warn, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun DocViewer(vm: AppVm, doc: LibDoc, startPage: Int, onClose: () -> Unit) {
    var page by remember(doc.id) { mutableIntStateOf(startPage.coerceIn(1, doc.pages.coerceAtLeast(1))) }
    var bmp by remember { mutableStateOf<ImageBitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    var pinMode by remember { mutableStateOf(false) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var gotoDlg by remember { mutableStateOf(false) }
    var markDlg by remember { mutableStateOf(false) }
    var marksDlg by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf<Offset?>(null) }
    var openPin by remember { mutableStateOf<LibPin?>(null) }
    val pins by vm.pins.collectAsState()
    val marks by vm.marks.collectAsState()
    val pagePins = pins.filter { it.docId == doc.id && it.page == page }
    val last = doc.pages.coerceAtLeast(1)

    LaunchedEffect(doc.id, page) {
        bmp = null
        bmp = withContext(Dispatchers.IO) { vm.lib.render(doc, page) }
        scale = 1f
        off = Offset.Zero
    }

    if (gotoDlg) {
        var t by remember { mutableStateOf(page.toString()) }
        AlertDialog(
            onDismissRequest = { gotoDlg = false },
            title = { Text("انتقال إلى صفحة") },
            text = {
                OutlinedTextField(t, { t = it.filter { c -> c.isDigit() } }, singleLine = true,
                    label = { Text("1 - $last") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = { TextButton(onClick = { t.toIntOrNull()?.let { page = it.coerceIn(1, last) }; gotoDlg = false }) { Text("انتقال") } },
            dismissButton = { TextButton(onClick = { gotoDlg = false }) { Text("إلغاء") } }
        )
    }
    if (markDlg) {
        var label by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { markDlg = false },
            title = { Text("إشارة مرجعية للصفحة $page") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(label, { label = it }, label = { Text("الوصف (مثال: مخطط المحرك)") }, singleLine = true)
                    OutlinedTextField(code, { code = it }, label = { Text("كود عطل مرتبط (اختياري، مثل P0420)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.addMark(LibMark(doc.id, page, label.ifBlank { "صفحة $page" }, code.trim().uppercase()))
                    markDlg = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { markDlg = false }) { Text("إلغاء") } }
        )
    }
    if (marksDlg) {
        val mine = marks.filter { it.docId == doc.id }
        AlertDialog(
            onDismissRequest = { marksDlg = false },
            title = { Text("الإشارات المرجعية") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (mine.isEmpty()) Text("لا توجد إشارات بعد.", color = Dim)
                    mine.forEach { m ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "ص ${m.page} — ${m.label}" + (if (m.code.isNotBlank()) "  [${m.code}]" else ""),
                                modifier = Modifier.weight(1f).clickable { page = m.page; marksDlg = false }
                            )
                            TextButton(onClick = { vm.deleteMark(m) }) { Text("🗑") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { marksDlg = false }) { Text("إغلاق") } }
        )
    }
    newPin?.let { f ->
        var note by remember(f) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newPin = null },
            title = { Text("دبوس جديد") },
            text = { OutlinedTextField(note, { note = it }, label = { Text("ملاحظة (مثال: هنا موصل الحساس)") }) },
            confirmButton = {
                TextButton(onClick = { vm.addPin(LibPin(doc.id, page, f.x, f.y, note)); newPin = null }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { newPin = null }) { Text("إلغاء") } }
        )
    }
    openPin?.let { p ->
        AlertDialog(
            onDismissRequest = { openPin = null },
            title = { Text("📍 دبوس") },
            text = { Text(p.note.ifBlank { "بدون ملاحظة" }) },
            confirmButton = { TextButton(onClick = { openPin = null }) { Text("إغلاق") } },
            dismissButton = { TextButton(onClick = { vm.deletePin(p); openPin = null }) { Text("حذف الدبوس", color = Bad) } }
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onClose) { Text("✕ إغلاق") }
            Spacer(Modifier.width(10.dp))
            Text(doc.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
            Text("$page / $last", color = Dim)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { if (page > 1) page-- }) { Text("السابقة") }
            OutlinedButton(onClick = { if (page < last) page++ }) { Text("التالية") }
            OutlinedButton(onClick = { gotoDlg = true }) { Text("انتقال") }
            OutlinedButton(onClick = { markDlg = true }) { Text("➕ إشارة") }
            OutlinedButton(onClick = { marksDlg = true }) { Text("🔖 الإشارات") }
            if (pinMode) Button(onClick = { pinMode = false }) { Text("📍 الدبوس: يعمل (اضغط على المخطط)") }
            else OutlinedButton(onClick = { pinMode = true }) { Text("📍 دبوس") }
            OutlinedButton(onClick = { scale = (scale + 0.5f).coerceAtMost(6f) }) { Text("🔍＋") }
            OutlinedButton(onClick = { scale = (scale - 0.5f).coerceAtLeast(1f) }) { Text("🔍－") }
            OutlinedButton(onClick = { scale = 1f; off = Offset.Zero }) { Text("↺") }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White)
                .onSizeChanged { box = it }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 6f)
                        off += pan
                    }
                }
        ) {
            val b = bmp
            if (b == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                val sc = minOf(box.width.toFloat() / b.width, box.height.toFloat() / b.height)
                val dw = b.width * sc
                val dh = b.height * sc
                val left = (box.width - dw) / 2f
                val top = (box.height - dh) / 2f
                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer(scaleX = scale, scaleY = scale, translationX = off.x, translationY = off.y)
                        .pointerInput(pinMode, b, box) {
                            detectTapGestures { o ->
                                if (pinMode && dw > 0f && dh > 0f) {
                                    newPin = Offset(((o.x - left) / dw).coerceIn(0f, 1f), ((o.y - top) / dh).coerceIn(0f, 1f))
                                }
                            }
                        }
                ) {
                    Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    pagePins.forEach { p ->
                        Text(
                            "📍", fontSize = 26.sp,
                            modifier = Modifier.offset { IntOffset((left + p.x * dw).toInt() - 14, (top + p.y * dh).toInt() - 34) }
                                .clickable { openPin = p }
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ المواصفات
@Composable
fun SpecsTab(vm: AppVm) {
    val ctx = LocalContext.current
    val openPage = { page: Int ->
        if (!vm.openManualPage(page)) Toast.makeText(ctx, "أضف كتيّب المالك (PDF) من تبويب الدليل أولاً", Toast.LENGTH_SHORT).show()
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("المواصفات والسوائل", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("من كتيّب المالك الرسمي لروج 2019. رقم الصفحة هو رقمها في ملف PDF، ويُفتح مباشرة إذا أضفت الكتيّب إلى المكتبة.", color = Dim, fontSize = 12.sp)
                Text("ملاحظة: «دليل السيارة» القديم يذكر سعة التبريد 7.1 qt تقريباً، والكتيّب يذكر 8.1 لتر مع الخزان، ويُعتمد الكتيّب.", color = Warn, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        items(ManualData.specs) { s ->
            Panel(Modifier.fillMaxWidth().clickable { openPage(s.page) }) {
                Text(s.label, color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(s.value, fontSize = 15.sp)
                Text("📖 كتيّب المالك ص ${s.page}", color = Dim, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun WarningsTab(vm: AppVm) {
    val ctx = LocalContext.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("رموز لمبات التحذير", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("تفسير بالعربي لأهم اللمبات من كتيّب المالك. الأيقونات المصورة نفسها تجدها في صفحات الكتيّب المشار إليها.", color = Dim, fontSize = 12.sp)
            }
        }
        items(ManualData.warnings) { w ->
            val c = if (w.level == 2) Bad else if (w.level == 1) Warn else Good
            Panel(Modifier.fillMaxWidth().clickable {
                if (!vm.openManualPage(w.page)) Toast.makeText(ctx, "أضف كتيّب المالك (PDF) من تبويب الدليل أولاً", Toast.LENGTH_SHORT).show()
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(c))
                    Spacer(Modifier.width(8.dp))
                    Text(w.ar, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(if (w.level == 2) "خطر" else if (w.level == 1) "تنبيه" else "معلومة", color = c, fontSize = 12.sp)
                }
                Text(w.en, color = Dim, fontSize = 11.sp)
                Text("المعنى: ${w.meaning}", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                Text("ماذا أفعل: ${w.action}", fontSize = 13.sp, color = Color(0xFFD8E1EC))
                Text("📖 كتيّب المالك ص ${w.page}", color = Dim, fontSize = 11.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ مركز الصحة
@Composable
fun HealthSystemsPanel(vm: AppVm) {
    val st by vm.stored.collectAsState()
    val pe by vm.pending.collectAsState()
    val live by vm.live.collectAsState()
    val sup by vm.supported.collectAsState()
    val conn by vm.connected.collectAsState()
    val mil by vm.mil.collectAsState()
    val last by vm.lastScan.collectAsState()
    val list = HealthSystems.compute((st + pe).distinct(), live, sup, conn, mil == true)
    Panel(Modifier.fillMaxWidth()) {
        Text("حالة كل نظام", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(if (last > 0) "آخر فحص للأعطال: ${stamp(last)}" else "لم يتم فحص الأعطال بعد", color = Dim, fontSize = 12.sp)
        Text("تظهر النسبة فقط عند توفر بيانات فعلية، وإلا تُكتب «غير كافية البيانات» بدل رقم مخترع.", color = Dim, fontSize = 12.sp)
    }
    list.forEach { s ->
        val c = when {
            s.score == null -> Dim
            s.score >= 80 -> Good
            s.score >= 55 -> Warn
            else -> Bad
        }
        Panel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(if (s.score == null) "—" else "${s.score}/100", color = c, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text(s.verdict, color = c, fontSize = 13.sp)
            }
            if (s.codes.isNotEmpty()) Text("أعطال مرتبطة: ${s.codes.joinToString(" ")}", color = Bad, fontSize = 13.sp)
            if (s.readings.isNotEmpty()) Text("قراءات: ${s.readings.joinToString(" • ")}", fontSize = 13.sp)
            s.missing.forEach { Text("• لم يُفحص: $it", color = Dim, fontSize = 12.sp) }
        }
    }
}

// ------------------------------------------------------------------ الذكاء
@Composable
fun AiDialogHost(vm: AppVm) {
    val text by vm.aiText.collectAsState()
    val busy by vm.aiBusy.collectAsState()
    if (busy) AlertDialog(
        onDismissRequest = {}, confirmButton = {},
        title = { Text("جارِ التحليل...") },
        text = { CircularProgressIndicator() }
    )
    text?.let { t ->
        AlertDialog(
            onDismissRequest = { vm.aiText.value = null },
            title = { Text("🤖 تحليل الأعطال") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(t, fontSize = 14.sp) } },
            confirmButton = { TextButton(onClick = { vm.aiText.value = null }) { Text("إغلاق") } },
            dismissButton = { TextButton(onClick = { vm.alerts.speak(t.take(600)) }) { Text("🔊 اقرأ") } }
        )
    }
}

// ------------------------------------------------------------------ التطبيقات
data class AppInfo(val pkg: String, val label: String, val icon: ImageBitmap?)

fun loadApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return try {
        pm.queryIntentActivities(i, 0).map { ri ->
            AppInfo(
                ri.activityInfo.packageName, ri.loadLabel(pm).toString(),
                try { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() } catch (_: Throwable) { null }
            )
        }.filter { it.pkg != ctx.packageName }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
    } catch (_: Throwable) { emptyList() }
}

fun launchApp(ctx: Context, pkg: String) {
    try {
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(it)
        }
    } catch (_: Throwable) {}
}

fun mediaKey(ctx: Context, code: Int) {
    try {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    } catch (_: Throwable) {}
}

fun volume(ctx: Context, dir: Int) {
    try {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
    } catch (_: Throwable) {}
}

@Composable
private fun BarBtn(text: String, compact: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(if (compact) 46.dp else 60.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF10213F)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(text, fontSize = if (compact) 22.sp else 28.sp) }
}

@Composable
private fun PinnedApp(a: AppInfo, compact: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable { onClick() }.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (a.icon != null) Image(a.icon, null, Modifier.size(if (compact) 40.dp else 52.dp)) else Text("📱", fontSize = 32.sp)
        Text(a.label, fontSize = if (compact) 10.sp else 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(if (compact) 64.dp else 84.dp), textAlign = TextAlign.Center)
    }
}

@Composable
fun AppsBar(vm: AppVm, compact: Boolean = false, onMore: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val apps by produceState(emptyList<AppInfo>()) { value = withContext(Dispatchers.IO) { loadApps(ctx) } }
    LaunchedEffect(apps) {
        if (!s.pinsInit && apps.isNotEmpty()) {
            val known = listOf(
                "com.google.android.apps.maps", "com.waze", "com.spotify.music",
                "com.google.android.apps.youtube.music", "com.google.android.youtube"
            )
            val have = known.filter { k -> apps.any { it.pkg == k } }
            vm.updateSettings { it.copy(pinned = if (it.pinned.isEmpty()) have else it.pinned, pinsInit = true) }
        }
    }
    val pinned = s.pinned.mapNotNull { p -> apps.firstOrNull { it.pkg == p } }
    Row(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF0D1E3D), Color(0xFF060F20))))
            .let { if (compact) it.horizontalScroll(rememberScrollState()) else it }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        BarBtn("⏮", compact) { mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        BarBtn("⏯", compact) { mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        BarBtn("⏭", compact) { mediaKey(ctx, KeyEvent.KEYCODE_MEDIA_NEXT) }
        BarBtn("🔉", compact) { volume(ctx, AudioManager.ADJUST_LOWER) }
        BarBtn("🔊", compact) { volume(ctx, AudioManager.ADJUST_RAISE) }
        if (compact) {
            pinned.forEach { a -> PinnedApp(a, true) { launchApp(ctx, a.pkg) } }
            BarBtn("⋯", true) { onMore() }
        } else {
            Spacer(Modifier.width(6.dp))
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                items(pinned) { a -> PinnedApp(a, false) { launchApp(ctx, a.pkg) } }
            }
            BarBtn("⋯", false) { onMore() }
        }
    }
}

@Composable
fun OverlayToggle(vm: AppVm) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Overlay.canDraw(ctx)) {
            vm.updateSettings { it.copy(overlayOn = true) }
            Overlay.start(ctx)
        }
    }
    SwitchRow(
        "العدادات العائمة فوق التطبيقات",
        "تعرض الدورات والسرعة والحرارة والبطارية فوق الخريطة أو المسجل. اسحبها لتحريكها، واضغط عليها للرجوع للتطبيق. تحتاج إذن «الظهور فوق التطبيقات».",
        s.overlayOn
    ) { on ->
        if (on) {
            if (Overlay.canDraw(ctx)) {
                vm.updateSettings { it.copy(overlayOn = true) }
                Overlay.start(ctx)
            } else {
                try { permLauncher.launch(Overlay.permissionIntent(ctx)) }
                catch (_: Throwable) { Toast.makeText(ctx, "الشاشة لا تدعم هذا الإذن من الإعدادات", Toast.LENGTH_LONG).show() }
            }
        } else {
            vm.updateSettings { it.copy(overlayOn = false) }
            Overlay.stop(ctx)
        }
    }
}

@Composable
fun AppsScreen(vm: AppVm) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val apps by produceState(emptyList<AppInfo>()) { value = withContext(Dispatchers.IO) { loadApps(ctx) } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(130.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Panel(Modifier.fillMaxWidth()) {
                Text("التطبيقات والتحكم بالوسائط", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    "ثبّت المسجل والخرائط والموسيقى هنا لتظهر في الشريط السفلي. أزرار التشغيل والصوت في الشريط تعمل مع أي مشغّل وسائط شغّال.",
                    color = Dim, fontSize = 12.sp
                )
                OverlayToggle(vm)
                SwitchRow("إظهار الشريط السفلي", "شريط الوسائط والتطبيقات المثبتة", s.appsBar) { on ->
                    vm.updateSettings { it.copy(appsBar = on) }
                }
            }
        }
        gridItems(apps) { a ->
            val pinned = a.pkg in s.pinned
            Panel(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (a.icon != null) Image(a.icon, null, Modifier.size(48.dp).clickable { launchApp(ctx, a.pkg) })
                    Text(a.label, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    TextButton(onClick = {
                        vm.updateSettings { st ->
                            st.copy(pinned = if (pinned) st.pinned.filter { it != a.pkg } else st.pinned + a.pkg)
                        }
                    }) { Text(if (pinned) "📌 إزالة" else "📌 تثبيت", fontSize = 12.sp) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ الإعدادات
@Composable
fun SettingsScreen(vm: AppVm) {
    val s by vm.settings.collectAsState()
    var key by remember { mutableStateOf(s.apiKey) }
    var model by remember { mutableStateOf(s.aiModel) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("الصوت والتنبيهات", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                SwitchRow("تفعيل الصوت", "المفتاح الرئيسي لكل الأصوات", s.soundOn) { on -> vm.updateSettings { it.copy(soundOn = on) } }
                SwitchRow("نغمة عند فتح التطبيق", "", s.startupChime) { on -> vm.updateSettings { it.copy(startupChime = on) } }
                SwitchRow("ترحيب صوتي عند الاتصال", "يقول حالة السيارة والأعطال وتنبيهات الصيانة", s.welcomeOnConnect) { on -> vm.updateSettings { it.copy(welcomeOnConnect = on) } }
                SwitchRow("نطق التنبيهات بالعربي", "بالإضافة إلى النغمة", s.voiceOn) { on -> vm.updateSettings { it.copy(voiceOn = on) } }
                SwitchRow("تنبيه الوقود المنخفض", "", s.fuelAlert) { on -> vm.updateSettings { it.copy(fuelAlert = on) } }
                SwitchRow("تنبيه مواعيد الصيانة", "عند الاتصال", s.maintAlert) { on -> vm.updateSettings { it.copy(maintAlert = on) } }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("حد السرعة", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(if (s.speedLimit == 0) "معطّل" else "${s.speedLimit} كم/س", color = Dim, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { vm.updateSettings { it.copy(speedLimit = (it.speedLimit - 10).let { v -> if (v < 60) 0 else v }) } }) { Text("−10") }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { vm.updateSettings { it.copy(speedLimit = (it.speedLimit + 10).coerceAtMost(240).let { v -> if (v < 60) 60 else v }) } }) { Text("+10") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Button(onClick = { vm.alerts.say("test", "هذا اختبار للتنبيهات الصوتية", 1, 0, true) }) { Text("🔔 اختبار تنبيه") }
                    Button(onClick = { vm.alerts.say("test2", "تنبيه خطر، هذا اختبار", 2, 0, true) }) { Text("🚨 اختبار خطر") }
                    OutlinedButton(onClick = { vm.alerts.startup() }) { Text("🎵 نغمة التشغيل") }
                }
                if (!vm.alerts.arabicOk) Text(
                    "الصوت العربي غير مثبّت أو لم يجهز بعد. ستعمل النغمات فقط. ثبّت بيانات الصوت العربي من إعدادات الشاشة (تحويل النص إلى كلام).",
                    color = Warn, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        item { SpeedConnPanel(vm) }
        item { SoundDiagPanel(vm) }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("الصيانة", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                SwitchRow(
                    "ظروف القيادة الشاقة",
                    "حر وزحمة متقطعة وغبار: فترات أقصر لزيت الفرامل والتيل والفحوصات، حسب كتيّب المالك ص515",
                    s.severe
                ) { on -> vm.updateSettings { it.copy(severe = on) } }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("الشاشة والتطبيقات", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                OverlayToggle(vm)
                SwitchRow("الشريط السفلي للوسائط والتطبيقات", "", s.appsBar) { on -> vm.updateSettings { it.copy(appsBar = on) } }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("التحليل الذكي بالإنترنت (اختياري)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    "بدون مفتاح يعمل زر «تحليل ذكي» بقاعدة بيانات التطبيق. ولتحليل أعمق أضف مفتاح Anthropic API من console.anthropic.com. " +
                        "المفتاح يُحفظ على الشاشة فقط ويُرسل إلى Anthropic عند الضغط على الزر مع الأعطال والقراءات (لا يُرسل رقم VIN).",
                    color = Dim, fontSize = 12.sp
                )
                OutlinedTextField(
                    key, { key = it }, label = { Text("مفتاح API") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(model, { model = it }, label = { Text("اسم النموذج") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Button(onClick = { vm.updateSettings { it.copy(apiKey = key.trim(), aiModel = model.trim().ifBlank { "claude-sonnet-5-5" }) } }) { Text("حفظ") }
            }
        }
    }
}


// ------------------------------------------------------------------ شريط التنبيه المرئي
@Composable
fun AlertBanner(alerts: AlertCenter) {
    val b by alerts.banner.collectAsState()
    LaunchedEffect(b?.id) {
        val id = b?.id
        if (id != null) {
            delay(9000)
            if (alerts.banner.value?.id == id) alerts.banner.value = null
        }
    }
    val cur = b
    if (cur != null) {
        val c = if (cur.level == 2) Bad else if (cur.level == 1) Warn else Accent
        Row(
            Modifier.fillMaxWidth().background(c).clickable { alerts.banner.value = null }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (cur.level == 2) "🚨" else if (cur.level == 1) "⚠️" else "ℹ️", fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Text(cur.text, color = Color(0xFF08101D), fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
        }
    }
}

// ------------------------------------------------------------------ تشخيص الصوت
fun openTtsSettings(ctx: Context) {
    val tries = listOf(
        Intent("com.android.settings.TTS_SETTINGS"),
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (i in tries) {
        try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i); return } catch (_: Throwable) {}
    }
}

fun openUrl(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        Toast.makeText(ctx, "لا يوجد متصفح على الشاشة", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SoundDiagPanel(vm: AppVm) {
    val ctx = LocalContext.current
    val log by vm.soundLog.collectAsState()
    val st by vm.settings.collectAsState()
    var engines by remember { mutableStateOf(vm.alerts.engines()) }
    Panel(Modifier.fillMaxWidth()) {
        Text("🔊 تشخيص الصوت", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("مسار الصوت: شاشات السيارات توجّه الأصوات لقنوات مختلفة. إن لم تسمع شيئاً جرّب مساراً آخر ثم اضغط أزرار الاختبار.", color = Dim, fontSize = 12.sp)
        Chips(listOf("وسائط", "ملاحة", "منبّه", "إشعارات", "نظام"), st.audioRoute) { vm.setAudioRoute(it) }
        Spacer(Modifier.height(6.dp))
        Text("اضغط كل زر واستمع. الزر الذي تسمعه يخبرنا أي طريقة تعمل في شاشتك، وأرسل لي النتيجة.", color = Dim, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.soundTest(0) }) { Text("1) نغمة") }
            Button(onClick = { vm.soundTest(1) }) { Text("2) نغمة نظام") }
            Button(onClick = { vm.soundTest(2) }) { Text("3) صوت إشعار") }
            Button(onClick = { vm.soundTest(3) }) { Text("4) نطق عربي") }
            Button(onClick = { vm.soundTest(4) }) { Text("5) نطق إنجليزي") }
            OutlinedButton(onClick = { vm.refreshSoundLog() }) { Text("🔄 تحديث النتائج") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            OutlinedButton(onClick = { volume(ctx, AudioManager.ADJUST_RAISE) }) { Text("🔊 رفع الصوت") }
            OutlinedButton(onClick = { openTtsSettings(ctx) }) { Text("⚙ إعدادات النطق / تثبيت العربية") }
        }
        Text("محرك النطق (إن كان الافتراضي بلا عربية جرّب محركاً آخر أو ثبّت Google TTS):", color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { engines = vm.alerts.engines() }) { Text("🔄 المحركات المثبتة") }
            OutlinedButton(onClick = { installGoogleTts(ctx) }) { Text("⬇ تثبيت Google TTS") }
        }
        if (engines.isEmpty()) Text("لا توجد محركات ظاهرة بعد. اضغط تحديث.", color = Warn, fontSize = 12.sp)
        engines.forEach { (label, pkg) ->
            Text(
                (if (st.ttsEngine == pkg) "✅ " else "○ ") + label + " ($pkg)", fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clickable { vm.setTtsEngine(pkg) }.padding(vertical = 6.dp)
            )
        }
        if (log.isNotBlank()) Text(log, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

fun installGoogleTts(ctx: Context) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.tts")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Throwable) {
        openUrl(ctx, "https://play.google.com/store/apps/details?id=com.google.android.tts")
    }
}

// ------------------------------------------------------------------ الإنترنت (السحابة)
@Composable
fun CloudTab(vm: AppVm) {
    val ctx = LocalContext.current
    val info by vm.cloud.collectAsState()
    val busy by vm.cloudBusy.collectAsState()
    val s by vm.settings.collectAsState()
    val st by vm.stored.collectAsState()
    var code by remember { mutableStateOf("") }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("☁️ الإنترنت والسحابة", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("بيانات رسمية مجانية من NHTSA (الاستدعاءات والشكاوى وفك رقم الشاصي لروج 2019)، وبحث ذكي عن الأعطال عبر Claude إذا أضفت مفتاح API.", color = Dim, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.loadCloud() }) { Text(if (busy) "جارِ التحميل..." else "🔄 تحميل من الإنترنت") }
                    OutlinedButton(onClick = { openUrl(ctx, "https://www.nhtsa.gov/recalls") }) { Text("🌐 فحص استدعاءات الـVIN في موقع NHTSA") }
                }
            }
        }
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("بحث سحابي عن عطل", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    if (s.apiKey.isBlank()) "يحتاج مفتاح API من الإعدادات. ملاحظة: اشتراك تطبيق Claude لا يشمل API، والمفتاح يُحاسَب حسب الاستخدام (كلفة الطلب الواحد قليلة)."
                    else "المفتاح موجود. سيبحث Claude في الإنترنت ويلخّص المصادر بالعربي.",
                    color = if (s.apiKey.isBlank()) Warn else Good, fontSize = 12.sp
                )
                OutlinedTextField(
                    code, { code = it.uppercase() }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("كود العطل (مثال: P0420)" + (st.firstOrNull()?.let { " — الحالي: $it" } ?: "")) }
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.cloudSearch(code.ifBlank { st.firstOrNull() ?: "" }) }) { Text("☁️ ابحث وحلّل") }
                    OutlinedButton(onClick = {
                        val q = code.ifBlank { st.firstOrNull() ?: "" }
                        if (q.isNotBlank()) openUrl(ctx, "https://www.google.com/search?q=" + Uri.encode("$q Nissan Rogue 2019"))
                    }) { Text("🌐 بحث في المتصفح") }
                }
            }
        }
        info?.let { ci ->
            if (ci.error.isNotBlank()) item { Panel(Modifier.fillMaxWidth()) { Text(ci.error, color = Warn, fontSize = 13.sp) } }
            if (ci.vinFields.isNotEmpty()) item {
                Panel(Modifier.fillMaxWidth()) {
                    Text("فك رقم الشاصي (رسمي)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    ci.vinFields.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(k, color = Dim, modifier = Modifier.weight(0.4f), fontSize = 13.sp)
                            Text(v, modifier = Modifier.weight(0.6f), fontSize = 13.sp)
                        }
                    }
                }
            }
            item {
                Panel(Modifier.fillMaxWidth()) {
                    Text("استدعاءات روج 2019 (${ci.recalls.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("استدعاءات عامة للطراز والسنة وليست خاصة بسيارتك. للتأكد من سيارتك افحص الـVIN في موقع NHTSA أو الوكالة. النصوص بالإنجليزية كما هي.", color = Dim, fontSize = 12.sp)
                }
            }
            items(ci.recalls.take(25)) { r ->
                Panel(Modifier.fillMaxWidth()) {
                    Text("${r.id} • ${r.component}", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(r.summary.take(420), fontSize = 12.sp)
                    if (r.remedy.isNotBlank()) Text("الإصلاح: " + r.remedy.take(280), color = Dim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (ci.complaintCount > 0) item {
                Panel(Modifier.fillMaxWidth()) {
                    Text("شكاوى الملاك (${ci.complaintCount})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("أكثر الأنظمة المذكورة في شكاوى روج 2019 المسجلة لدى NHTSA:", color = Dim, fontSize = 12.sp)
                    ci.topComponents.forEach { (k, n) -> Text("• $k — $n", fontSize = 13.sp) }
                }
            }
        }
    }
}


// =====================================================================
//  جاهزية الفحص ولقطة العطل
// =====================================================================
@Composable
fun ReadinessPanel(vm: AppVm) {
    val r by vm.readiness.collectAsState()
    val mil by vm.mil.collectAsState()
    val list = r ?: return
    val supported = list.filter { it.supported }
    val notReady = supported.filter { !it.ready }
    val ok = notReady.isEmpty() && mil != true
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("جاهزية الفحص الفني", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text(if (ok) "✅ جاهزة" else "⏳ غير جاهزة", color = if (ok) Good else Warn, fontWeight = FontWeight.Bold)
        }
        if (mil == true) Text("لمبة المحرك مضيئة، وهذا وحده يمنع النجاح عادة.", color = Bad, fontSize = 13.sp)
        if (notReady.isNotEmpty()) Text("غير مكتملة: " + notReady.joinToString("، ") { it.name }, color = Warn, fontSize = 13.sp)
        list.forEach { m ->
            val icon = if (!m.supported) "➖" else if (m.ready) "✅" else "⏳"
            Text("$icon ${m.name}" + (if (!m.supported) " (غير مدعوم)" else ""), fontSize = 13.sp,
                color = if (!m.supported) Dim else Color.White, modifier = Modifier.padding(top = 3.dp))
        }
        Text(
            "المونيتورات تُصفَّر بعد مسح الأعطال أو فصل البطارية، وتحتاج عادة أياماً من القيادة المتنوعة (طريق سريع وزحمة) لتكتمل. " +
                "شروط النجاح تحددها جهة الفحص، فاعتبر هذه الصفحة مؤشراً أولياً.",
            color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
fun FreezePanel(vm: AppVm) {
    val f by vm.freeze.collectAsState()
    val fr = f ?: return
    Panel(Modifier.fillMaxWidth()) {
        Text("📸 لقطة العطل (Freeze Frame)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("حالة المحرك لحظة تسجيل العطل ${fr.code} — ${Knowledge.dtc(fr.code).title}", color = Dim, fontSize = 12.sp)
        PIDS.filter { it.id in fr.values }.forEach { p ->
            val v = fr.values.getValue(p.id)
            Text("• ${p.name}: " + "%.${p.decimals}f".format(v) + " " + p.unit, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Text("تفيد في معرفة الظروف: هل ظهر العطل على بارد أم على ساخن، وعلى سرعة عالية أم عند الخمول.", color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun RecordPanel(vm: AppVm) {
    val rec by vm.recording.collectAsState()
    val rows by vm.recRows.collectAsState()
    Panel(Modifier.fillMaxWidth()) {
        Text("🎙 تسجيل القراءات وتصديرها (CSV)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("يسجل كل الحساسات المدعومة أثناء القيادة. عند الإيقاف يُحفظ ملف في مجلد التنزيلات/RogueX، تفتحه بإكسل أو ترسله للورشة.", color = Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        if (rec) Button(onClick = { vm.stopRecording() }) { Text("⏹ إيقاف وحفظ ($rows صف)") }
        else Button(onClick = { vm.startRecording() }) { Text("⏺ بدء التسجيل") }
    }
}

// =====================================================================
//  المصاريف
// =====================================================================
@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Text(label, color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun ExpenseDialog(odo: Int, onDismiss: () -> Unit, onSave: (Expense) -> Unit) {
    var type by remember { mutableStateOf("وقود") }
    var cost by remember { mutableStateOf("") }
    var liters by remember { mutableStateOf("") }
    var od by remember { mutableStateOf(if (odo > 0) odo.toString() else "") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة مصروف") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Chips(EXPENSE_TYPES, EXPENSE_TYPES.indexOf(type)) { type = EXPENSE_TYPES[it] }
                OutlinedTextField(cost, { cost = it }, label = { Text("التكلفة") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (type == "وقود") OutlinedTextField(liters, { liters = it }, label = { Text("اللترات") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(od, { od = it.filter { c -> c.isDigit() } }, label = { Text("عداد الكيلومترات") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(note, { note = it }, label = { Text("ملاحظة") })
                if (type == "وقود") Text("لحساب الاستهلاك بدقة: املأ الخزان بالكامل في كل تعبئة وسجّل عداد الكيلومترات.", color = Dim, fontSize = 11.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val c = cost.replace(',', '.').toDoubleOrNull() ?: 0.0
                val l = if (type == "وقود") (liters.replace(',', '.').toDoubleOrNull() ?: 0.0) else 0.0
                val t = System.currentTimeMillis()
                onSave(Expense(t, t, type, od.toIntOrNull() ?: 0, c, l, note))
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun ExpensesScreen(vm: AppVm) {
    val list by vm.expenses.collectAsState()
    val odo by vm.odo.collectAsState()
    var dlg by remember { mutableStateOf(false) }
    val avg = FuelMath.avgL100(list)
    val cpk = FuelMath.costPerKm(list)
    if (dlg) ExpenseDialog(odo, { dlg = false }) { vm.addExpense(it); dlg = false }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("⛽ الوقود والمصاريف", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("%.2f".format(FuelMath.monthCost(list)), "هذا الشهر")
                    Stat("%.2f".format(list.sumOf { it.cost }), "الإجمالي")
                    Stat(avg?.let { "%.1f".format(it) } ?: "—", "لتر/100كم")
                    Stat(cpk?.let { "%.3f".format(it) } ?: "—", "وقود/كم")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { dlg = true }) { Text("➕ إضافة") }
                    OutlinedButton(onClick = { vm.exportExpenses() }) { Text("📤 تصدير CSV") }
                }
            }
        }
        items(list) { e ->
            Panel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.type + " — " + "%.2f".format(e.cost), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            stamp(e.time) + (if (e.odo > 0) " • ${e.odo} كم" else "") +
                                (if (e.liters > 0) " • " + "%.1f".format(e.liters) + " لتر" else ""),
                            color = Dim, fontSize = 12.sp
                        )
                        if (e.note.isNotBlank()) Text(e.note, fontSize = 13.sp)
                    }
                    TextButton(onClick = { vm.deleteExpense(e.id) }) { Text("🗑") }
                }
            }
        }
        if (list.isEmpty()) item { Panel(Modifier.fillMaxWidth()) { Text("لا توجد مصاريف بعد. سجّل أول تعبئة وقود لتبدأ المتابعة.", color = Dim) } }
    }
}

// =====================================================================
//  الرحلات
// =====================================================================
private fun fmtDur(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) "${h}س ${m}د" else "${m}د ${sec % 60}ث"
}

@Composable
fun TripsScreen(vm: AppVm) {
    val trips by vm.trips.collectAsState()
    val tl by vm.tripLive.collectAsState()
    val live by vm.live.collectAsState()
    val exp by vm.expenses.collectAsState()
    val price = FuelMath.lastPricePerLiter(exp)
    val rate = FuelMath.rateLph(live)
    val spd = live["0D"]
    val instant = if (rate != null && spd != null && spd > 5) rate / spd * 100 else null
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel(Modifier.fillMaxWidth()) {
                Text("🧭 الرحلة الحالية", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                val t = tl
                if (t == null) {
                    Text("لا توجد رحلة جارية. تبدأ تلقائياً عند التحرك وتنتهي بعد توقف 3 دقائق أو قطع الاتصال.", color = Dim, fontSize = 13.sp)
                } else {
                    val h = t.movingSec / 3600.0
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("%.1f".format(t.km), "كم")
                        Stat(fmtDur(t.movingSec), "المدة")
                        Stat(if (h > 0) "%.0f".format(t.km / h) else "—", "المتوسط كم/س")
                        Stat("%.0f".format(t.maxKph), "الأعلى")
                    }
                    if (t.hasFuel && t.km > 0.2) {
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Stat("%.2f".format(t.fuelL), "لتر")
                            Stat("%.1f".format(t.fuelL / t.km * 100), "لتر/100كم")
                            if (price != null) Stat("%.2f".format(t.fuelL * price), "التكلفة")
                        }
                    }
                }
                if (instant != null) Text("الاستهلاك اللحظي: " + "%.1f".format(instant) + " لتر/100كم", color = Accent, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                Text("الوقود تقديري من حساس معدل الوقود إن وُجد، وإلا من تدفق الهواء MAF، وقد يختلف عن الواقع. صحّحه بمقارنته مع سجل التعبئة.", color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { vm.exportTrips() }) { Text("📤 تصدير الرحلات CSV") }
            }
        }
        items(trips) { t ->
            val h = t.movingSec / 3600.0
            Panel(Modifier.fillMaxWidth()) {
                Text(stamp(t.start), fontWeight = FontWeight.Bold)
                Text(
                    "%.1f".format(t.km) + " كم • " + fmtDur(t.movingSec) + " • متوسط " + (if (h > 0) "%.0f".format(t.km / h) else "—") +
                        " • أعلى " + "%.0f".format(t.maxKph) + " كم/س",
                    fontSize = 13.sp
                )
                if (t.hasFuel && t.km > 0.2) {
                    var line = "%.2f".format(t.fuelL) + " لتر • " + "%.1f".format(t.fuelL / t.km * 100) + " لتر/100كم"
                    if (price != null) line += " • تكلفة تقديرية " + "%.2f".format(t.fuelL * price)
                    Text(line, color = Dim, fontSize = 12.sp)
                }
            }
        }
    }
}

// =====================================================================
//  وضع القيادة المبسّط
// =====================================================================
@Composable
private fun BigStat(label: String, value: String, unit: String, color: Color, modifier: Modifier) {
    Panel(modifier, Arrangement.Center) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = Dim, fontSize = 15.sp)
            Text(value, color = color, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
            Text(unit, color = Dim, fontSize = 14.sp)
        }
    }
}

fun Context.findActivity(): android.app.Activity? {
    var c: Context = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}

/** يفتح الخريطة في النافذة المجاورة، وهذا لا يعمل إلا إذا كان التطبيق نفسه في وضع الشاشة المقسومة */
fun openMapsSplit(ctx: Context) {
    try {
        val act = ctx.findActivity()
        if (act == null || !act.isInMultiWindowMode) {
            Toast.makeText(
                ctx,
                "التطبيق ليس في نافذة مقسومة. افتحه في نافذة مقسومة من نظام الشاشة أولاً، أو استخدم زر «خريطة + عدادات عائمة»",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val i = ctx.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
        if (i == null) {
            Toast.makeText(ctx, "خرائط Google غير مثبتة", Toast.LENGTH_SHORT).show()
            return
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        ctx.startActivity(i)
    } catch (_: Throwable) {}
}

/** الحل الأضمن: تشغيل العدادات العائمة ثم فتح خرائط Google، فتظهر العدادات فوق الخريطة */
fun mapsWithOverlay(ctx: Context, vm: AppVm) {
    if (!Overlay.canDraw(ctx)) {
        Toast.makeText(ctx, "امنح إذن «الظهور فوق التطبيقات» ثم اضغط الزر مرة ثانية", Toast.LENGTH_LONG).show()
        try { ctx.startActivity(Overlay.permissionIntent(ctx).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
        return
    }
    vm.updateSettings { it.copy(overlayOn = true) }
    Overlay.start(ctx)
    launchApp(ctx, "com.google.android.apps.maps")
}

@Composable
fun DriveScreen(vm: AppVm, full: Boolean = false, onToggleFull: () -> Unit = {}) {
    val ctx = LocalContext.current
    val live by vm.live.collectAsState()
    val conn by vm.connected.collectAsState()
    val tl by vm.tripLive.collectAsState()
    val gSpeed by vm.gps.speedKmh.collectAsState()
    val gAcc by vm.gps.accuracyM.collectAsState()
    val gRun by vm.gps.running.collectAsState()
    val cfg = LocalConfiguration.current
    val narrow = cfg.screenWidthDp < 700
    val short = cfg.screenHeightDp < 420
    val obd = live["0D"]
    val spd: Double? = obd ?: gSpeed
    if (!conn && gSpeed == null) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Empty("اتصل بالسيارة من تبويب «الاتصال»، أو فعّل GPS من الإعدادات")
            if (full) OutlinedButton(onClick = onToggleFull) { Text("⛶ تصغير") }
        }
        return
    }
    val rpm = live["0C"]; val cool = live["05"]; val volt = live["42"]
    val rate = FuelMath.rateLph(live)
    val lp = if (rate != null && spd != null && spd > 5) rate / spd * 100 else null
    val hot = cool != null && cool > 108
    val lowV = volt != null && (volt < 11.8 || volt > 15.2)
    val speedSize = if (short) 80.sp else if (narrow) 110.sp else 170.sp
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { mapsWithOverlay(ctx, vm) }) { Text("🗺 خريطة + عدادات عائمة") }
            OutlinedButton(onClick = { openMapsSplit(ctx) }) { Text("🗺 الخريطة بجانبي") }
            OutlinedButton(onClick = onToggleFull) { Text(if (full) "⛶ تصغير" else "⛶ ملء الشاشة") }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(spd?.let { "%.0f".format(it) } ?: "—", fontSize = speedSize, fontWeight = FontWeight.ExtraBold)
            Text(" km/h", fontSize = 22.sp, color = Dim, modifier = Modifier.padding(bottom = 18.dp))
        }
        Text(
            (if (obd != null) "المصدر: السيارة" else "المصدر: GPS") +
                (if (gRun) " • 🛰 GPS " + (gSpeed?.let { "%.0f".format(it) } ?: "—") + (gAcc?.let { " (±" + it.toInt() + " م)" } ?: "") else ""),
            color = Dim, fontSize = 13.sp
        )
        if (conn) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigStat("الدورات", rpm?.let { "%.0f".format(it) } ?: "—", "rpm", Accent, Modifier.weight(1f))
                BigStat("الحرارة", cool?.let { "%.0f".format(it) } ?: "—", "°C", if (hot) Bad else Good, Modifier.weight(1f))
                BigStat("البطارية", volt?.let { "%.1f".format(it) } ?: "—", "V", if (lowV) Bad else Good, Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (conn) BigStat("الاستهلاك", lp?.let { "%.1f".format(it) } ?: "—", "لتر/100كم", Warn, Modifier.weight(1f))
            BigStat("مسافة الرحلة", tl?.let { "%.1f".format(it.km) } ?: "0.0", "كم", Accent, Modifier.weight(1f))
        }
        Text("للعرض مع الخريطة: «خريطة + عدادات عائمة» تفتح الخريطة وتبقي القراءات فوقها. أو شغّل التطبيق في نافذة صغيرة (تقسيم الشاشة أو مربع الواجهة) فيتحول تلقائياً لعرض مدمج.", color = Dim, fontSize = 11.sp)
    }
}

// =====================================================================
//  السرعة والاتصال التلقائي (الإعدادات)
// =====================================================================
@Composable
fun SpeedConnPanel(vm: AppVm) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val live by vm.live.collectAsState()
    var dlg by remember { mutableStateOf(false) }
    if (dlg) {
        var t by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dlg = false },
            title = { Text("معايرة السرعة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("قد بسرعة ثابتة (فوق 20 كم/س)، واكتب ما يظهر الآن على عداد السيارة. السرعة الخام من السيارة: " + "%.0f".format(vm.rawSpeed) + " كم/س.", fontSize = 13.sp)
                    OutlinedTextField(t, { t = it }, label = { Text("قراءة عداد السيارة") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val a = t.replace(',', '.').toDoubleOrNull()
                    if (a != null) Toast.makeText(ctx, vm.calibrateSpeed(a), Toast.LENGTH_LONG).show()
                    dlg = false
                }) { Text("معايرة") }
            },
            dismissButton = { TextButton(onClick = { dlg = false }) { Text("إلغاء") } }
        )
    }
    Panel(Modifier.fillMaxWidth()) {
        Text("السرعة والاتصال", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            "السرعة في التطبيق الآن: " + (live["0D"]?.let { "%.0f".format(it) } ?: "—") + " كم/س • التصحيح الحالي: " +
                (if (s.speedCal >= 0) "+" else "") + s.speedCal + "%",
            fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)
        )
        Text(
            "عداد السيارة يقرأ عادة أعلى من السرعة الحقيقية بنحو 2 إلى 5% (لا يُسمح له نظامياً بأن يقرأ أقل). والسرعة القادمة من الـOBD أقرب للحقيقية، " +
                "فيظهر لك التطبيق أقل من العداد. إن أردت أن يطابق التطبيق عداد سيارتك استخدم المعايرة. والتصحيح يؤثر أيضاً على المسافة المحسوبة.",
            color = Dim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp)
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.updateSettings { it.copy(speedCal = Math.round((it.speedCal - 0.5) * 10) / 10.0) } }) { Text("−0.5%") }
            OutlinedButton(onClick = { vm.updateSettings { it.copy(speedCal = Math.round((it.speedCal + 0.5) * 10) / 10.0) } }) { Text("+0.5%") }
            Button(onClick = { dlg = true }) { Text("معايرة بعداد السيارة") }
            OutlinedButton(onClick = { vm.updateSettings { it.copy(speedCal = 0.0) } }) { Text("إلغاء التصحيح") }
        }
        GpsSection(vm)
        SwitchRow("اتصال تلقائي بآخر جهاز فحص", "يتصل عند فتح التطبيق ويعيد المحاولة كل 30 ثانية. إن ضغطت «قطع الاتصال» يتوقف حتى تتصل يدوياً.", s.autoConnect) { on ->
            vm.updateSettings { it.copy(autoConnect = on) }
        }
    }
}


@Composable
fun GpsSection(vm: AppVm) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsState()
    val gs by vm.gps.speedKmh.collectAsState()
    val acc by vm.gps.accuracyM.collectAsState()
    val run by vm.gps.running.collectAsState()
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.setGps(true) else Toast.makeText(ctx, "لم يُمنح إذن الموقع", Toast.LENGTH_LONG).show()
    }
    val g = gs
    SwitchRow(
        "استخدام GPS الشاشة",
        "يقرأ السرعة والمسافة من مستقبل GPS في الجهاز نفسه (بدون إنترنت، ولا يُرسل الموقع لأي جهة). يعمل كسرعة احتياطية ولتسجيل الرحلات عند غياب الاتصال بجهاز الفحص.",
        s.gpsOn
    ) { on ->
        if (on) {
            if (vm.gps.hasPermission()) vm.setGps(true) else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else vm.setGps(false)
    }
    if (s.gpsOn) {
        Text(
            if (!run) "GPS: لم يبدأ (تحقق من إذن الموقع)"
            else if (g == null) "GPS: بانتظار الإشارة (قد يحتاج دقيقة في مكان مكشوف)"
            else "GPS: " + "%.0f".format(g) + " كم/س" + (acc?.let { " • الدقة ±" + it.toInt() + " م" } ?: ""),
            color = if (g != null) Good else Warn, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp)
        )
        Button(onClick = { vm.calibrateWithGps() }) { Text("معايرة السرعة على GPS (الحقيقية)") }
    }
}


// =====================================================================
//  عرض النافذة الصغيرة (مربع في الواجهة الرئيسية أو نصف شاشة)
// =====================================================================
@Composable
private fun TileStat(icon: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 14.sp)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
fun DriveTile(vm: AppVm) {
    val live by vm.live.collectAsState()
    val conn by vm.connected.collectAsState()
    val gSpeed by vm.gps.speedKmh.collectAsState()
    val tl by vm.tripLive.collectAsState()
    val obd = live["0D"]
    val spd: Double? = obd ?: gSpeed
    val rpm = live["0C"]; val cool = live["05"]; val volt = live["42"]
    val hot = cool != null && cool > 108
    val lowV = volt != null && (volt < 11.8 || volt > 15.2)
    val rate = FuelMath.rateLph(live)
    val lp = if (rate != null && spd != null && spd > 5) rate / spd * 100 else null
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
            .background(if (hot) Color(0x33FF5252) else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(spd?.let { "%.0f".format(it) } ?: "—", fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
            Text("km/h" + (if (obd == null && gSpeed != null) " • GPS" else ""), color = Dim, fontSize = 12.sp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                TileStat("⚙️", if (conn) (rpm?.let { "%.0f".format(it) } ?: "—") else "—", Accent)
                TileStat("🌡️", if (conn) (cool?.let { "%.0f°".format(it) } ?: "—") else "—", if (hot) Bad else Good)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                TileStat("🔋", if (conn) (volt?.let { "%.1f".format(it) } ?: "—") else "—", if (lowV) Bad else Good)
                if (lp != null) TileStat("⛽", "%.1f".format(lp), Warn)
                else TileStat("📏", tl?.let { "%.1f".format(it.km) } ?: "0.0", Accent)
            }
        }
    }
}
