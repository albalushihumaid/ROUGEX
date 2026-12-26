package com.roguex.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AColor
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.pdf.PdfRenderer
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

// =====================================================================
//  الإعدادات
// =====================================================================
data class AppSettings(
    val soundOn: Boolean = true,
    val voiceOn: Boolean = true,
    val startupChime: Boolean = true,
    val welcomeOnConnect: Boolean = true,
    val fuelAlert: Boolean = true,
    val maintAlert: Boolean = true,
    val speedLimit: Int = 0,
    val severe: Boolean = true,
    val overlayOn: Boolean = false,
    val appsBar: Boolean = true,
    val pinned: List<String> = emptyList(),
    val pinsInit: Boolean = false,
    val apiKey: String = "",
    val aiModel: String = "claude-sonnet-5-5",
    val speedCal: Double = 0.0,
    val lastDevice: String = "",
    val autoConnect: Boolean = true,
    val audioRoute: Int = 0,
    val ttsEngine: String = "",
    val gpsOn: Boolean = false
)

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("roguex_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            soundOn = sp.getBoolean("sound", d.soundOn),
            voiceOn = sp.getBoolean("voice", d.voiceOn),
            startupChime = sp.getBoolean("startup", d.startupChime),
            welcomeOnConnect = sp.getBoolean("welcome", d.welcomeOnConnect),
            fuelAlert = sp.getBoolean("fuel", d.fuelAlert),
            maintAlert = sp.getBoolean("maintAlert", d.maintAlert),
            speedLimit = sp.getInt("speedLimit", d.speedLimit),
            severe = sp.getBoolean("severe", d.severe),
            overlayOn = sp.getBoolean("overlay", d.overlayOn),
            appsBar = sp.getBoolean("appsBar", d.appsBar),
            pinned = (sp.getString("pinned", "") ?: "").split(',').filter { it.isNotBlank() },
            pinsInit = sp.getBoolean("pinsInit", d.pinsInit),
            apiKey = sp.getString("apiKey", "") ?: "",
            aiModel = sp.getString("aiModel", d.aiModel) ?: d.aiModel,
            speedCal = sp.getFloat("speedCal", 0f).toDouble(),
            lastDevice = sp.getString("lastDevice", "") ?: "",
            autoConnect = sp.getBoolean("autoConnect", true),
            audioRoute = sp.getInt("audioRoute", 0),
            ttsEngine = sp.getString("ttsEngine", "") ?: "",
            gpsOn = sp.getBoolean("gpsOn", false)
        )
    }

    fun save(s: AppSettings) {
        sp.edit()
            .putBoolean("sound", s.soundOn).putBoolean("voice", s.voiceOn)
            .putBoolean("startup", s.startupChime).putBoolean("welcome", s.welcomeOnConnect)
            .putBoolean("fuel", s.fuelAlert).putBoolean("maintAlert", s.maintAlert)
            .putInt("speedLimit", s.speedLimit).putBoolean("severe", s.severe)
            .putBoolean("overlay", s.overlayOn).putBoolean("appsBar", s.appsBar)
            .putString("pinned", s.pinned.joinToString(",")).putBoolean("pinsInit", s.pinsInit)
            .putString("apiKey", s.apiKey).putString("aiModel", s.aiModel)
            .putFloat("speedCal", s.speedCal.toFloat()).putString("lastDevice", s.lastDevice)
            .putBoolean("autoConnect", s.autoConnect)
            .putInt("audioRoute", s.audioRoute).putString("ttsEngine", s.ttsEngine)
            .putBoolean("gpsOn", s.gpsOn)
            .apply()
    }
}

// =====================================================================
//  بيانات من كتيّب المالك 2019 Rogue (أرقام الصفحات = صفحات ملف PDF)
// =====================================================================
data class WarnLight(val en: String, val ar: String, val meaning: String, val action: String, val level: Int, val page: Int)
data class SpecRow(val label: String, val value: String, val page: Int)
data class ManualPage(val title: String, val page: Int)

object ManualData {
    const val MANUAL_PAGES = 564

    fun maint(): List<MaintItem> = listOf(
        MaintItem("oil", "زيت المحرك والفلتر", 8000, 6, 0, 0L, "الكتيّب: كل 8,000 كم أو 6 أشهر. زيت 0W-20 SN، والسعة 4.6 لتر مع الفلتر"),
        MaintItem("air", "فلتر الهواء", 48000, 36, 0, 0L, "الكتيّب: كل 48,000 كم. وفي الغبار أكثر تكراراً"),
        MaintItem("cabin", "فلتر المكيف", 24000, 18, 0, 0L, "الكتيّب: كل 24,000 كم أو 18 شهراً"),
        MaintItem("plugs", "البواجي (FXE20HE-11C)", 168000, 126, 0, 0L, "الكتيّب: كل 168,000 كم، وتُبدَّل إذا زادت الفجوة عن 1.4 مم"),
        MaintItem("cvt", "زيت ناقل CVT (NS-3 فقط)", 96000, 72, 0, 0L, "الكتيّب: فحص كل 16,000 كم، وتبديل كل 96,000 كم أو حسب فحص الوكالة. لا تخلطه بزيت آخر"),
        MaintItem("brakef", "زيت الفرامل", 32000, 24, 0, 0L, "الكتيّب: كل 32,000 كم أو 24 شهراً. في الظروف الشاقة كل 16,000 كم أو 12 شهراً"),
        MaintItem("coolant", "ماء التبريد (أول تبديل)", 168000, 84, 0, 0L, "الكتيّب: أول تبديل 168,000 كم أو 84 شهراً، ثم كل 120,000 كم أو 60 شهراً. Nissan Long Life الأزرق 50/50 مع ماء مقطّر"),
        MaintItem("tires", "تدوير الإطارات", 8000, 6, 0, 0L, "الكتيّب: كل 8,000 كم. ضغط الهواء البارد 33 psi (230 kPa)"),
        MaintItem("pads", "فحص تيل وأقراص الفرامل", 16000, 12, 0, 0L, "الكتيّب: فحص كل 16,000 كم. في الظروف الشاقة كل 8,000 كم"),
        MaintItem("chassis", "فحص التوجيه والتعليق والعادم", 32000, 24, 0, 0L, "الكتيّب: كل 32,000 كم. في الظروف الشاقة كل 8,000 كم"),
        MaintItem("prop", "فحص عمود الدفع الرباعي AWD", 16000, 12, 0, 0L, "الكتيّب: كل 16,000 كم. في الظروف الشاقة كل 8,000 كم"),
        MaintItem("belt", "فحص سير الدينمو", 16000, 12, 0, 0L, "الكتيّب: بعد 64,000 كم يُفحص كل 16,000 كم"),
        MaintItem("key", "بطارية المفتاح الذكي CR2032", 48000, 36, 0, 0L, "الكتيّب: فحص عند 24,000 كم وتبديل عند 48,000 كم ثم كل 24,000 كم"),
        MaintItem("battery", "فحص بطارية 12V", 0, 36, 0, 0L, "افحص الجهد والأطراف (ليست من جدول الكتيّب)"),
        MaintItem("ac", "صيانة المكيف", 0, 24, 0, 0L, "ليست من جدول الكتيّب. R-134a وزيت ND-OIL8")
    )

    /** الظروف الشاقة (حر وزحمة، غبار): فترات أقصر حسب الكتيّب ص515 */
    fun effective(m: MaintItem, severe: Boolean): MaintItem {
        if (!severe) return m
        return when (m.id) {
            "brakef" -> m.copy(everyKm = 16000, everyMonths = 12)
            "pads", "chassis", "prop" -> m.copy(everyKm = 8000, everyMonths = 6)
            else -> m
        }
    }

    fun isDue(m: MaintItem, odo: Int, now: Long): Boolean {
        if (m.lastDate == 0L && m.lastKm == 0) return false
        val kmDue = m.everyKm > 0 && m.lastKm + m.everyKm - odo <= 0
        val dateDue = m.everyMonths > 0 && m.lastDate > 0 &&
            (m.lastDate + (m.everyMonths * 30.4 * 86_400_000.0).toLong()) <= now
        return kmDue || dateDue
    }

    val specs = listOf(
        SpecRow("المحرك", "QR25DE بنزين 4 أسطوانات DOHC، 2,488 سم³", 528),
        SpecRow("ترتيب الإشعال", "1-3-4-2", 528),
        SpecRow("البوجيه", "FXE20HE-11C، الفجوة الاسمية 1.1 مم (حد الاستبدال 1.4 مم)", 528),
        SpecRow("زيت المحرك", "0W-20 SN (Nissan أو مكافئ). 4.6 لتر مع الفلتر / 4.3 لتر بدونه", 522),
        SpecRow("ماء التبريد", "Nissan Long Life Antifreeze الأزرق (جاهز التخفيف). 8.1 لتر مع الخزان", 522),
        SpecRow("زيت ناقل CVT", "Nissan CVT Fluid NS-3 فقط. لا يُخلط مع غيره", 522),
        SpecRow("الوقود", "بنزين عادي 87 AKI (91 RON). لا تزيد نسبة الإيثانول عن 15%. الخزان 55 لتراً", 523),
        SpecRow("سائل المساحات", "5 لتر", 523),
        SpecRow("المكيف", "غاز R-134a، زيت ND-OIL8", 523),
        SpecRow("ضغط الإطارات (باردة)", "33 psi (230 kPa) لكل المقاسات. الاحتياطي 60 psi (420 kPa)", 493),
        SpecRow("مقاسات الإطارات", "225/65R17 أو 225/60R18 أو 225/55R19. الجنوط 17x7J و18x7J و19x7J", 529),
        SpecRow("الأبعاد", "الطول 4,686 مم، العرض 1,840 مم، قاعدة العجلات 2,706 مم، الارتفاع (AWD) 1,741 مم", 529),
        SpecRow("بطارية المفتاح الذكي", "CR2032", 484),
        SpecRow("صندوق الفيوزات", "في المقصورة تحت لوحة القيادة من جهة السائق، وصندوق ثانٍ في حجرة المحرك. وأرقام الفيوزات على غطاء الصندوق", 481),
        SpecRow("بطاقة ضغط الإطارات", "على ملصق Tire and Loading Information في فتحة باب السائق", 532)
    )

    val warnings = listOf(
        WarnLight("Malfunction Indicator Light (MIL)", "لمبة المحرك (Check Engine)",
            "ثابتة: عطل في نظام الانبعاثات، وقد يكون غطاء الوقود مرتخياً. وامضة: احتراق ناقص قد يضر نظام العادم.",
            "ثابتة: تأكد من إحكام غطاء الوقود وأن في الخزان 11 لتراً على الأقل، وإن بقيت بعد عدة رحلات افحص السيارة. وامضة: خفّف السرعة والحمل وراجع الورشة.", 1, 107),
        WarnLight("Brake warning (red)", "لمبة الفرامل الحمراء",
            "مستوى زيت الفرامل منخفض أو عطل في نظام الفرامل.",
            "أوقف السيارة بأمان وافحص مستوى زيت الفرامل. إن كان الفرامل ضعيفة لا تقد السيارة واطلب سحبها.", 2, 101),
        WarnLight("Charge warning", "لمبة الشحن (البطارية)",
            "نظام الشحن لا يعمل جيداً أثناء دوران المحرك.",
            "أطفئ المحرك وافحص سير الدينمو. إن كان مرتخياً أو مقطوعاً أو بقيت اللمبة افحص النظام.", 2, 101),
        WarnLight("ABS warning", "لمبة ABS",
            "نظام منع انغلاق العجلات غير يعمل. الفرامل العادية تعمل بدون ABS.",
            "قد بحذر وافحص النظام بأقرب فرصة.", 1, 100),
        WarnLight("Low tire pressure (TPMS)", "ضغط الإطارات منخفض",
            "ضغط أحد الإطارات منخفض. إذا وَمضت اللمبة دقيقة ثم بقيت ثابتة فهناك عطل في نظام TPMS.",
            "أوقف وافحص ضغط الإطارات الأربعة على الضغط البارد 33 psi، ثم قد فوق 25 كم/س لإطفائها. تجنب الحركات المفاجئة.", 2, 102),
        WarnLight("Master warning", "اللمبة التحذيرية الرئيسية",
            "تضيء مع رسائل مثل عطل الدفع الرباعي AWD أو حرارته العالية أو مقاس إطار خاطئ أو مفتاح غير موجود أو وقود قليل.",
            "اقرأ الرسالة على شاشة معلومات السيارة. وإذا كانت AWD High Temp: توقف وأبقِ المحرك على الخمول حتى تنطفئ.", 1, 104),
        WarnLight("Power steering warning", "لمبة المقود",
            "لا يوجد مساعدة كهربائية للمقود. تبقى السيطرة على السيارة لكن المقود أثقل.",
            "قد بحذر خاصة في المنعطفات وبسرعات بطيئة، وافحص النظام.", 2, 104),
        WarnLight("Seat belt warning", "حزام الأمان",
            "حزام السائق (أو الراكب إن كان المقعد مشغولاً) غير مربوط.",
            "اربط الحزام.", 0, 105),
        WarnLight("Supplemental air bag (SRS)", "لمبة الوسائد الهوائية",
            "إذا بقيت بعد 7 ثوانٍ أو وَمضت أو لم تُضئ إطلاقاً فقد لا تعمل الوسائد.",
            "افحص النظام بأسرع وقت.", 2, 105),
        WarnLight("Electronic parking brake (yellow)", "لمبة فرامل اليد الكهربائية",
            "قد يكون نظام فرامل اليد الكهربائي لا يعمل جيداً.",
            "افحص النظام. وتأكد أنها انطفأت قبل القيادة.", 1, 102),
        WarnLight("Automatic brake hold", "تثبيت الفرامل الأوتوماتيكي",
            "أخضر: النظام يعمل. أبيض: النظام في وضع الاستعداد.",
            "لا إجراء. وإن أضاءت لمبة الفرامل الصفراء معها فافحص النظام.", 0, 106),
        WarnLight("AWD LOCK", "قفل الدفع الرباعي",
            "تضيء عند اختيار وضع AWD LOCK، وتنطفئ بعد التشغيل.",
            "لا إجراء.", 0, 106),
        WarnLight("VDC OFF / Slip indicator", "التحكم بالثبات VDC",
            "VDC OFF: تم إيقاف النظام. ولمبة الانزلاق تومض عند عمل النظام (طبيعي على أرض زلقة).",
            "أعد تشغيل النظام بزر VDC OFF. وإن بقيت مضيئة أثناء القيادة افحص النظام.", 1, 108),
        WarnLight("Security indicator", "لمبة الأمان",
            "تومض والمحرك مطفأ لتدل أن نظام الأمان يعمل.",
            "لا إجراء.", 0, 108),
        WarnLight("Brake pad wear (audible)", "صوت تيل الفرامل",
            "صوت صرير حاد أثناء الحركة يدل أن التيل بحاجة للتبديل.",
            "افحص الفرامل بأسرع وقت.", 2, 109)
    )

    val index = listOf(
        ManualPage("لمبات التحذير والمؤشرات", 99),
        ManualPage("شاشة معلومات السيارة والرسائل", 110),
        ManualPage("ضغط الإطارات TPMS", 268),
        ManualPage("القيادة وناقل CVT", 283),
        ManualPage("فرامل اليد الكهربائية", 290),
        ManualPage("الدفع الرباعي AWD", 411),
        ManualPage("نظام الفرامل", 416),
        ManualPage("الإطار المثقوب", 435),
        ManualPage("تشغيل بالتوصيل (جامب ستارت)", 443),
        ManualPage("ارتفاع حرارة المحرك", 445),
        ManualPage("سحب السيارة", 446),
        ManualPage("احتياطات الصيانة", 460),
        ManualPage("زيت المحرك", 464),
        ManualPage("زيت الفرامل", 469),
        ManualPage("البطارية", 471),
        ManualPage("الفيوزات", 481),
        ManualPage("بطارية المفتاح الذكي", 483),
        ManualPage("المصابيح", 486),
        ManualPage("الجنوط والإطارات وضغط الهواء", 490),
        ManualPage("متطلبات الصيانة", 504),
        ManualPage("الصيانة العامة", 505),
        ManualPage("جدول الصيانة العادية", 511),
        ManualPage("الصيانة في الظروف الشاقة", 515),
        ManualPage("سجل الصيانة", 516),
        ManualPage("السوائل والسعات", 522),
        ManualPage("الوقود", 523),
        ManualPage("المواصفات", 528),
        ManualPage("ملصق الإطارات والحمولة", 532)
    )
}

// =====================================================================
//  الخطورة والتحليل بدون إنترنت
// =====================================================================
object Advisor {
    /** 0 منخفضة، 1 متوسطة، 2 عالية */
    fun severity(code: String): Int = when {
        code.startsWith("P030") -> 2
        code == "P0335" || code == "P0340" -> 2
        code.startsWith("P07") || code == "P0868" || code.startsWith("P17") -> 2
        code == "P0562" || code == "P0563" -> 2
        code.startsWith("U0") -> 2
        code.startsWith("P04") || code == "P0128" -> 0
        else -> 1
    }

    fun driveAdvice(level: Int): String = when (level) {
        0 -> "يمكن مواصلة القيادة مع المتابعة، وافحصها في أقرب صيانة."
        1 -> "يمكن القيادة بحذر لمسافات قصيرة، وافحصها قريباً."
        else -> "تجنّب المسافات الطويلة والسرعات العالية والحمولة الثقيلة، وراجع الورشة بأسرع وقت. وإذا كانت لمبة المحرك تومض أو ظهرت رجّة قوية فتوقف في مكان آمن."
    }

    fun levelName(level: Int) = when (level) { 0 -> "منخفضة"; 1 -> "متوسطة"; else -> "عالية" }

    fun offline(codes: List<String>, live: Map<String, Double>, notes: List<String>): String {
        val sb = StringBuilder()
        if (codes.isEmpty()) {
            sb.append("لا توجد أعطال مسجلة حالياً.\n")
        } else {
            for (c in codes) {
                val i = Knowledge.dtc(c)
                val lv = severity(c)
                sb.append("● $c — ${i.title}\n")
                sb.append("المعنى: ${i.plain}\n")
                sb.append("الخطورة: ${levelName(lv)}\n")
                sb.append("هل أكمل القيادة؟ ${driveAdvice(lv)}\n")
                sb.append("الأعراض المحتملة: ${i.symptoms}\n")
                sb.append("افحص بهذا الترتيب:\n")
                i.causes.forEachIndexed { n, s -> sb.append("  ${n + 1}. $s\n") }
                sb.append("الأدوات: ${i.tools}\n\n")
            }
        }
        val ev = mutableListOf<String>()
        live["05"]?.let { ev += "حرارة المحرك ${it.toInt()}°م" }
        live["42"]?.let { ev += "جهد النظام ${"%.1f".format(it)}V" }
        live["06"]?.let { ev += "STFT ${"%.1f".format(it)}%" }
        live["07"]?.let { ev += "LTFT ${"%.1f".format(it)}%" }
        live["10"]?.let { ev += "MAF ${"%.1f".format(it)} g/s" }
        if (ev.isNotEmpty()) sb.append("القراءات الحالية: ${ev.joinToString(" • ")}\n")
        if (notes.isNotEmpty()) sb.append("ملاحظات التقييم: ${notes.joinToString("؛ ")}\n")
        sb.append("\nهذا تحليل مبني على قاعدة بيانات التطبيق، وهو إرشادي ولا يغني عن الفحص الفعلي.")
        return sb.toString()
    }
}

object AiClient {
    private const val SYSTEM =
        "أنت مساعد تشخيص سيارات خبير بسيارة Nissan Rogue موديل 2019 (محرك QR25DE بسعة 2.5 لتر وناقل CVT). " +
            "تكتب بالعربية البسيطة. أجب بهذه الأقسام القصيرة: المعنى، الخطورة وهل يمكن مواصلة القيادة، " +
            "خطوات الفحص مرتبة من الأسهل، وما الذي لا يمكن الجزم به من القراءات. " +
            "لا تختلق أرقام قطع ولا قيماً مرجعية، وإذا لم تكن متأكداً فاذكر ذلك. حد أقصى 250 كلمة."

    suspend fun analyze(key: String, model: String, prompt: String, web: Boolean = false): String = withContext(Dispatchers.IO) {
        val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 120000
            c.setRequestProperty("content-type", "application/json")
            c.setRequestProperty("x-api-key", key)
            c.setRequestProperty("anthropic-version", "2023-06-01")
            c.doOutput = true
            val body = JSONObject()
                .put("model", model)
                .put("max_tokens", 900)
                .put("system", SYSTEM)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            if (web) {
                body.put("max_tokens", 1800)
                body.put("tools", JSONArray().put(JSONObject().put("type", "web_search_20250305").put("name", "web_search").put("max_uses", 3)))
            }
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IllegalStateException("خطأ $code: " + text.take(160))
            val arr = JSONObject(text).getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("type") == "text") sb.append(o.getString("text"))
            }
            sb.toString()
        } finally {
            c.disconnect()
        }
    }
}

// =====================================================================
//  الصوت والتنبيهات
// =====================================================================
data class Banner(val text: String, val level: Int, val id: Long)

class AlertCenter(private val ctx: Context) {
    @Volatile var settings: AppSettings = AppSettings()
    @Volatile var arabicOk = false
    @Volatile var ttsReady = false
    @Volatile var lastError = ""
    /** شريط تنبيه مرئي يظهر حتى لو الصوت لا يعمل */
    val banner = MutableStateFlow<Banner?>(null)
    private var tts: TextToSpeech? = null
    private var arLocale: Locale = Locale("ar")
    private val last = ConcurrentHashMap<String, Long>()
    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @Volatile var currentEngine = ""

    /** مسار الصوت: 0 وسائط، 1 ملاحة، 2 منبّه، 3 إشعارات، 4 نظام. يختلف المسار الذي يسمعه السائق من شاشة لأخرى */
    private fun usageFor(route: Int) = when (route) {
        1 -> AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE
        2 -> AudioAttributes.USAGE_ALARM
        3 -> AudioAttributes.USAGE_NOTIFICATION
        4 -> AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
        else -> AudioAttributes.USAGE_MEDIA
    }

    private fun streamFor(route: Int) = when (route) {
        2 -> AudioManager.STREAM_ALARM
        3 -> AudioManager.STREAM_NOTIFICATION
        4 -> AudioManager.STREAM_SYSTEM
        else -> AudioManager.STREAM_MUSIC
    }

    private fun mediaAttrs(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(usageFor(settings.audioRoute))
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

    private fun speechAttrs(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(usageFor(settings.audioRoute))
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    @Volatile var ttsInitStatus = -99
    @Volatile var langInfo = ""
    @Volatile private var focusReq: AudioFocusRequest? = null

    private fun ttsErr(code: Int): String = when (code) {
        TextToSpeech.ERROR_SYNTHESIS -> "فشل توليد الصوت"
        TextToSpeech.ERROR_SERVICE -> "خدمة النطق متوقفة"
        TextToSpeech.ERROR_OUTPUT -> "فشل إخراج الصوت"
        TextToSpeech.ERROR_NETWORK -> "يحتاج إنترنت"
        TextToSpeech.ERROR_NETWORK_TIMEOUT -> "انتهت مهلة الشبكة"
        TextToSpeech.ERROR_INVALID_REQUEST -> "طلب غير صالح"
        TextToSpeech.ERROR_NOT_INSTALLED_YET -> "بيانات الصوت غير محمّلة بعد"
        else -> "كود الخطأ $code"
    }

    private val utter = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        override fun onDone(utteranceId: String?) { releaseFocus() }
        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) { lastError = "خطأ نطق"; releaseFocus() }
        override fun onError(utteranceId: String?, errorCode: Int) { lastError = "خطأ نطق: " + ttsErr(errorCode); releaseFocus() }
        private fun releaseFocus() { try { focusReq?.let { am.abandonAudioFocusRequest(it) } } catch (_: Throwable) {} }
    }

    private fun createTts(engine: String) {
        try { tts?.stop(); tts?.shutdown() } catch (_: Throwable) {}
        ttsReady = false
        arabicOk = false
        val listener = TextToSpeech.OnInitListener { status ->
            ttsInitStatus = status
            if (status == TextToSpeech.SUCCESS) {
                tts?.let { t ->
                    langInfo = "ar=" + t.isLanguageAvailable(Locale("ar")) + "، en=" + t.isLanguageAvailable(Locale.US) +
                        " (0 أو 1 أو 2 = متوفرة، سالب = غير متوفرة)"
                    t.setOnUtteranceProgressListener(utter)
                    val cands = listOf(Locale("ar"), Locale("ar", "SA"), Locale("ar", "EG"), Locale("ar", "AE"))
                    for (l in cands) {
                        val r = t.isLanguageAvailable(l)
                        if (r == TextToSpeech.LANG_AVAILABLE || r == TextToSpeech.LANG_COUNTRY_AVAILABLE || r == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE) {
                            if (t.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE) { arLocale = l; arabicOk = true; break }
                        }
                    }
                    t.setAudioAttributes(speechAttrs())
                    ttsReady = true
                }
            } else lastError = "محرك النطق لم يبدأ (الحالة $status)"
        }
        tts = if (engine.isBlank()) TextToSpeech(ctx.applicationContext, listener)
        else TextToSpeech(ctx.applicationContext, listener, engine)
    }

    init { createTts("") }

    /** تبديل محرك النطق (مفيد إذا كان المحرك الافتراضي في الشاشة بلا عربية) */
    fun useEngine(pkg: String) {
        if (pkg == currentEngine) return
        currentEngine = pkg
        createTts(pkg)
    }

    fun engines(): List<Pair<String, String>> = try {
        tts?.engines?.map { it.label.toString() to it.name } ?: emptyList()
    } catch (_: Throwable) { emptyList() }

    // ---- نغمات
    val startupSeq = listOf(523 to 140, 659 to 140, 784 to 140, 1047 to 320)
    val infoSeq = listOf(880 to 160)
    val warnSeq = listOf(740 to 170, 0 to 40, 988 to 240)
    val dangerSeq = listOf(1000 to 130, 0 to 60, 1000 to 130, 0 to 60, 1000 to 130, 0 to 60, 1000 to 320)
    // نغمات مميزة لكل نوع تنبيه، ليعرف السائق نوعه من الصوت حتى بدون نطق
    private val voltSeq = listOf(500 to 140, 0 to 50, 800 to 140, 0 to 50, 500 to 140, 0 to 50, 800 to 220)
    private val fuelSeq = listOf(988 to 170, 784 to 170, 587 to 280)
    private val speedSeq = listOf(1200 to 90, 0 to 70, 1200 to 90)
    private val faultSeq = listOf(988 to 200, 0 to 40, 659 to 340)
    private val lostSeq = listOf(440 to 220, 0 to 60, 330 to 440)
    private val oilSeq = listOf(660 to 150, 0 to 50, 660 to 150, 0 to 50, 880 to 260)

    private fun seqFor(level: Int) = when (level) { 2 -> dangerSeq; 1 -> warnSeq; else -> infoSeq }

    fun tone(seq: List<Pair<Int, Int>>, gain: Double = 0.8): Boolean {
        val rate = 44100
        var total = 0
        for ((_, ms) in seq) total += rate * ms / 1000
        val buf = ShortArray(total)
        var pos = 0
        for ((f, ms) in seq) {
            val n = rate * ms / 1000
            for (i in 0 until n) {
                val env = minOf(1.0, i / (rate * 0.01), (n - i) / (rate * 0.02))
                val v = if (f == 0) 0.0 else Math.sin(2 * Math.PI * f * i / rate) * env * gain
                buf[pos++] = (v * Short.MAX_VALUE).toInt().toShort()
            }
        }
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            track = AudioTrack.Builder()
                .setAudioAttributes(mediaAttrs())
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, 16384))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                lastError = "AudioTrack لم يُهيّأ"
                return false
            }
            track.play()
            track.write(buf, 0, buf.size)
            Thread.sleep(total * 1000L / rate + 200)
            return true
        } catch (t: Throwable) {
            lastError = "AudioTrack: " + (t.message ?: t.toString())
            return false
        } finally {
            try { track?.stop() } catch (_: Throwable) {}
            try { track?.release() } catch (_: Throwable) {}
        }
    }

    fun beepFallback(level: Int) {
        try {
            val tg = ToneGenerator(streamFor(settings.audioRoute), 100)
            val n = if (level == 2) 3 else if (level == 1) 2 else 1
            for (i in 0 until n) { tg.startTone(ToneGenerator.TONE_PROP_BEEP, 220); Thread.sleep(340) }
            tg.release()
        } catch (t: Throwable) {
            lastError = "ToneGenerator: " + (t.message ?: t.toString())
        }
    }

    private fun playLevel(level: Int, pattern: List<Pair<Int, Int>>? = null) {
        if (!tone(pattern ?: seqFor(level))) beepFallback(level)
    }

    fun startup() {
        if (!settings.soundOn || !settings.startupChime) return
        thread { if (!tone(startupSeq)) beepFallback(0) }
    }

    // ---- كلام
    fun speak(text: String): Boolean {
        val t = tts
        if (t == null || !ttsReady) { lastError = "محرك النطق غير جاهز"; return false }
        if (!arabicOk) { lastError = "اللغة العربية غير مثبتة في محرك النطق"; return false }
        return try {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(speechAttrs()).build()
            focusReq = req
            am.requestAudioFocus(req)
            t.setAudioAttributes(speechAttrs())
            val p = android.os.Bundle()
            p.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            val r = t.speak(text, TextToSpeech.QUEUE_ADD, p, "rx" + System.nanoTime())
            if (r != TextToSpeech.SUCCESS) lastError = "فشل إرسال طلب النطق"
            r == TextToSpeech.SUCCESS
        } catch (t2: Throwable) {
            lastError = "النطق: " + (t2.message ?: t2.toString())
            false
        }
    }

    /** تنبيه: شريط مرئي + نغمة + جملة. level: 0 معلومة، 1 تحذير، 2 خطر */
    fun say(key: String, text: String, level: Int, cooldownMs: Long = 60_000, force: Boolean = false, pattern: List<Pair<Int, Int>>? = null) {
        val s = settings
        val now = System.currentTimeMillis()
        if (!force) {
            val prev = last[key]
            if (prev != null && now - prev < cooldownMs) return
        }
        last[key] = now
        banner.value = Banner(text, level, System.nanoTime())
        if (!s.soundOn) return
        thread {
            playLevel(level, pattern)
            if (s.voiceOn) speak(text)
        }
    }

    fun welcome(statusWord: String, dueNames: List<String>) {
        val s = settings
        val msg = "مرحباً، تم الاتصال بالسيارة. حالة السيارة $statusWord"
        banner.value = Banner(msg, 0, System.nanoTime())
        if (!s.soundOn || !s.welcomeOnConnect) return
        thread {
            if (!tone(startupSeq)) beepFallback(0)
            if (s.voiceOn) {
                speak(msg)
                if (s.maintAlert && dueNames.isNotEmpty())
                    speak("تنبيه صيانة: " + dueNames.take(3).joinToString("، "))
            }
        }
    }

    fun newFault(code: String, title: String) {
        val spaced = code.toCharArray().joinToString(" ")
        say("dtc$code", "تم اكتشاف عطل جديد، الرمز $spaced. $title", 1, 3_600_000, pattern = faultSeq)
    }

    fun connectionLost() = say("lost", "انقطع الاتصال بجهاز الفحص", 1, 30_000, pattern = lostSeq)

    /** يُستدعى مع كل دورة قراءة */
    fun check(live: Map<String, Double>) {
        val s = settings
        val cool = live["05"]; val volt = live["42"]; val rpm = live["0C"]
        val spd = live["0D"]; val fuel = live["2F"]; val oil = live["5C"]
        if (cool != null) {
            if (cool > 115) say("cool2", "خطر، حرارة المحرك مرتفعة جداً. أوقف السيارة في مكان آمن", 2, 45_000)
            else if (cool > 108) say("cool1", "تنبيه، حرارة المحرك مرتفعة", 1, 120_000)
        }
        if (volt != null && rpm != null && rpm > 500) {
            if (volt < 12.2) say("volt2", "خطر، الشحن ضعيف جداً", 2, 90_000, pattern = voltSeq)
            else if (volt < 13.0) say("volt1", "تنبيه، شحن البطارية ضعيف", 1, 180_000, pattern = voltSeq)
            else if (volt > 15.2) say("volt3", "تنبيه، جهد الشحن مرتفع", 1, 180_000, pattern = voltSeq)
        }
        if (oil != null && oil > 125) say("oil1", "تنبيه، حرارة زيت المحرك مرتفعة", 1, 120_000, pattern = oilSeq)
        if (s.speedLimit > 0 && spd != null && spd > s.speedLimit)
            say("spd", "تنبيه، تجاوزت السرعة المحددة", 1, 60_000, pattern = speedSeq)
        if (s.fuelAlert && fuel != null && fuel < 12)
            say("fuel", "تنبيه، مستوى الوقود منخفض", 1, 600_000, pattern = fuelSeq)
    }

    // ---- تشخيص الصوت
    fun diagnose(): String {
        val sb = StringBuilder()
        try {
            val names = listOf("وسائط", "ملاحة", "منبّه", "إشعارات", "نظام")
            val route = settings.audioRoute.coerceIn(0, 4)
            val st = streamFor(route)
            val mx = am.getStreamMaxVolume(st)
            val cur = am.getStreamVolume(st)
            sb.append("مسار الصوت الحالي: ${names[route]}\n")
            sb.append("مستوى صوته: $cur من $mx\n")
            if (cur == 0) sb.append("⚠ مستوى هذا المسار صفر! ارفعه من إعدادات الشاشة أو بدّل المسار.\n")
        } catch (_: Throwable) {}
        sb.append("محرك النطق الافتراضي: ${try { tts?.defaultEngine ?: "؟" } catch (_: Throwable) { "؟" }}، المستخدم: ${if (currentEngine.isBlank()) "الافتراضي" else currentEngine}\n")
        sb.append("حالة تهيئة النطق: $ttsInitStatus (0 = نجاح)\n")
        if (langInfo.isNotBlank()) sb.append("توفر اللغات: $langInfo\n")
        sb.append("محرك النطق: ").append(if (ttsReady) "جاهز" else "غير جاهز").append("\n")
        sb.append("اللغة العربية: ").append(if (arabicOk) "متوفرة" else "غير متوفرة").append("\n")
        try {
            val engines = tts?.engines?.joinToString("، ") { it.label } ?: ""
            sb.append("محركات النطق المثبتة: ").append(if (engines.isBlank()) "لا يوجد" else engines).append("\n")
        } catch (_: Throwable) {}
        sb.append("الصوت مفعّل: ${settings.soundOn} • النطق: ${settings.voiceOn}\n")
        if (lastError.isNotBlank()) sb.append("آخر خطأ: $lastError\n")
        return sb.toString()
    }

    fun testSystemSound(): String {
        return try {
            val uri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
            val r = android.media.RingtoneManager.getRingtone(ctx, uri)
            if (r == null) "لا يوجد صوت إشعار في النظام" else { r.play(); "تم تشغيل صوت إشعار النظام" }
        } catch (t: Throwable) { "فشل: " + (t.message ?: "") }
    }

    fun testSpeakEnglish(): String {
        val t = tts ?: return "محرك النطق غير موجود"
        if (!ttsReady) return "محرك النطق غير جاهز"
        val avail = t.isLanguageAvailable(Locale.US)
        if (avail < TextToSpeech.LANG_AVAILABLE) return "الإنجليزية غير متوفرة في محرك النطق (الكود $avail)"
        thread {
            try {
                t.setAudioAttributes(speechAttrs())
                t.setLanguage(Locale.US)
                t.speak("This is a sound test", TextToSpeech.QUEUE_FLUSH, null, "rxen")
                Thread.sleep(3500)
                if (arabicOk) t.setLanguage(arLocale)
            } catch (_: Throwable) {}
        }
        return "تم إرسال جملة إنجليزية للنطق (إن لم تسمعها فاضغط تحديث النتائج لترى الخطأ)"
    }

    fun shutdown() {
        try { tts?.stop(); tts?.shutdown() } catch (_: Throwable) {}
    }
}

// =====================================================================
//  العدادات العائمة
// =====================================================================
object LiveBus {
    val live = MutableStateFlow<Map<String, Double>>(emptyMap())
}

object Overlay {
    fun canDraw(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(ctx)

    fun start(ctx: Context) {
        try {
            val i = Intent(ctx, FloatingGaugesService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        } catch (_: Throwable) {}
    }

    fun stop(ctx: Context) {
        try { ctx.stopService(Intent(ctx, FloatingGaugesService::class.java)) } catch (_: Throwable) {}
    }

    fun permissionIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName))
}

class FloatingGaugesService : Service() {
    private var wm: WindowManager? = null
    private var root: LinearLayout? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tRpm: TextView? = null
    private var tSpd: TextView? = null
    private var tTemp: TextView? = null
    private var tVolt: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()
        if (root == null) build()
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun startFg() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val n: Notification
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel("rx_float", "ROGUE X", NotificationManager.IMPORTANCE_LOW))
                n = Notification.Builder(this, "rx_float").setContentTitle("ROGUE X")
                    .setContentText("العدادات العائمة تعمل").setSmallIcon(android.R.drawable.ic_menu_compass).build()
            } else {
                n = Notification.Builder(this).setContentTitle("ROGUE X")
                    .setContentText("العدادات العائمة تعمل").setSmallIcon(android.R.drawable.ic_menu_compass).build()
            }
            if (Build.VERSION.SDK_INT >= 34) startForeground(1001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(1001, n)
        } catch (_: Throwable) {}
    }

    @Suppress("DEPRECATION")
    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun build() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.setPadding(dp(12), dp(6), dp(12), dp(6))
        val bg = GradientDrawable()
        bg.setColor(0xCC081428.toInt())
        bg.cornerRadius = dp(18).toFloat()
        bg.setStroke(dp(1), 0xFF2F8CFF.toInt())
        layout.background = bg

        fun tv(): TextView {
            val t = TextView(this)
            t.setTextColor(AColor.WHITE)
            t.textSize = 20f
            t.typeface = Typeface.DEFAULT_BOLD
            t.setPadding(dp(8), 0, dp(8), 0)
            return t
        }
        val a = tv(); val b = tv(); val c = tv(); val d = tv()
        b.textSize = 30f
        tRpm = a; tSpd = b; tTemp = c; tVolt = d
        layout.addView(a); layout.addView(b); layout.addView(c); layout.addView(d)

        val type = overlayType()
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = dp(20)
        lp.y = dp(80)

        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f
        layout.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (e.rawX - tx).toInt(); lp.y = sy + (e.rawY - ty).toInt()
                    try { wm?.updateViewLayout(layout, lp) } catch (_: Throwable) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (Math.abs(e.rawX - tx) < 12 && Math.abs(e.rawY - ty) < 12) {
                        packageManager.getLaunchIntentForPackage(packageName)?.let {
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            startActivity(it)
                        }
                    }
                    true
                }
                else -> false
            }
        }

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        try {
            wm?.addView(layout, lp)
            root = layout
        } catch (_: Throwable) {
            stopSelf()
            return
        }
        scope.launch { LiveBus.live.collect { m -> render(m) } }
    }

    private fun render(m: Map<String, Double>) {
        val cool = m["05"]; val volt = m["42"]
        tRpm?.text = "⚙ " + (m["0C"]?.toInt()?.toString() ?: "—")
        tSpd?.text = "⏱ " + (m["0D"]?.toInt()?.toString() ?: "—")
        tTemp?.text = "🌡 " + (cool?.toInt()?.toString() ?: "—") + "°"
        tTemp?.setTextColor(if (cool != null && cool > 108) 0xFFFF5252.toInt() else AColor.WHITE)
        tVolt?.text = "🔋 " + (volt?.let { "%.1f".format(it) } ?: "—") + "V"
        tVolt?.setTextColor(if (volt != null && (volt < 11.8 || volt > 15.2)) 0xFFFF5252.toInt() else AColor.WHITE)
    }

    override fun onDestroy() {
        scope.cancel()
        try { root?.let { wm?.removeView(it) } } catch (_: Throwable) {}
        root = null
        super.onDestroy()
    }
}

// =====================================================================
//  مكتبة الدليل والمخططات
// =====================================================================
data class LibDoc(val id: String, val title: String, val category: String, val file: String, val isPdf: Boolean, val pages: Int)
data class LibMark(val docId: String, val page: Int, val label: String, val code: String)
data class LibPin(val docId: String, val page: Int, val x: Float, val y: Float, val note: String)
data class DocTarget(val docId: String, val page: Int)

class LibraryStore(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("roguex_library", Context.MODE_PRIVATE)
    private val dir = File(ctx.filesDir, "library").also { it.mkdirs() }

    fun file(d: LibDoc) = File(dir, d.file)

    fun docs(): List<LibDoc> {
        val a = JSONArray(sp.getString("docs", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            LibDoc(o.getString("id"), o.getString("title"), o.optString("cat"), o.getString("file"), o.getBoolean("pdf"), o.getInt("pages"))
        }
    }

    private fun saveDocs(l: List<LibDoc>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("cat", it.category).put("file", it.file).put("pdf", it.isPdf).put("pages", it.pages)) }
        sp.edit().putString("docs", a.toString()).apply()
    }

    fun marks(): List<LibMark> {
        val a = JSONArray(sp.getString("marks", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            LibMark(o.getString("doc"), o.getInt("page"), o.getString("label"), o.optString("code"))
        }
    }

    fun saveMarks(l: List<LibMark>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("doc", it.docId).put("page", it.page).put("label", it.label).put("code", it.code)) }
        sp.edit().putString("marks", a.toString()).apply()
    }

    fun pins(): List<LibPin> {
        val a = JSONArray(sp.getString("pins", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            LibPin(o.getString("doc"), o.getInt("page"), o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.optString("note"))
        }
    }

    fun savePins(l: List<LibPin>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("doc", it.docId).put("page", it.page).put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("note", it.note)) }
        sp.edit().putString("pins", a.toString()).apply()
    }

    fun displayName(uri: Uri): String {
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) return c.getString(i)
            }
        } catch (_: Throwable) {}
        return "ملف"
    }

    fun importFile(uri: Uri, title: String, category: String): LibDoc? {
        return try {
            val mime = ctx.contentResolver.getType(uri) ?: ""
            val isPdf = mime.contains("pdf") || displayName(uri).lowercase().endsWith(".pdf")
            val id = UUID.randomUUID().toString().take(8)
            val name = id + (if (isPdf) ".pdf" else ".img")
            val out = File(dir, name)
            ctx.contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } } ?: return null
            val pages = if (isPdf) pageCount(out) else 1
            val doc = LibDoc(id, title.ifBlank { displayName(uri) }, category, name, isPdf, pages)
            saveDocs(docs() + doc)
            doc
        } catch (_: Throwable) { null }
    }

    fun delete(id: String) {
        val list = docs()
        list.firstOrNull { it.id == id }?.let { file(it).delete() }
        saveDocs(list.filter { it.id != id })
        saveMarks(marks().filter { it.docId != id })
        savePins(pins().filter { it.docId != id })
    }

    private fun pageCount(f: File): Int {
        val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
        val r = PdfRenderer(pfd)
        try { return r.pageCount } finally { r.close(); pfd.close() }
    }

    fun render(doc: LibDoc, page: Int): ImageBitmap? {
        return try {
            val f = file(doc)
            if (doc.isPdf) {
                val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                val r = PdfRenderer(pfd)
                try {
                    val idx = (page - 1).coerceIn(0, r.pageCount - 1)
                    val p = r.openPage(idx)
                    try {
                        val w = 2000
                        val h = (p.height * (w.toFloat() / p.width)).toInt().coerceAtLeast(1)
                        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        b.eraseColor(AColor.WHITE)
                        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b.asImageBitmap()
                    } finally { p.close() }
                } finally { r.close(); pfd.close() }
            } else {
                val o = BitmapFactory.Options()
                o.inJustDecodeBounds = true
                BitmapFactory.decodeFile(f.path, o)
                var s = 1
                while (maxOf(o.outWidth, o.outHeight) / s > 3000) s *= 2
                val o2 = BitmapFactory.Options()
                o2.inSampleSize = s
                BitmapFactory.decodeFile(f.path, o2)?.asImageBitmap()
            }
        } catch (_: Throwable) { null }
    }
}

// =====================================================================
//  مركز صحة السيارة (تقييم لكل نظام)
// =====================================================================
data class SysStatus(
    val name: String, val score: Int?, val verdict: String,
    val codes: List<String>, val readings: List<String>, val missing: List<String>
)

object HealthSystems {
    private fun verdict(score: Int?) = when {
        score == null -> "غير كافية البيانات"
        score >= 80 -> "سليم"
        score >= 55 -> "يحتاج متابعة"
        else -> "يحتاج فحصاً"
    }

    fun compute(dtcs: List<String>, live: Map<String, Double>, sup: Set<String>, connected: Boolean, mil: Boolean): List<SysStatus> {
        fun has(id: String) = id in sup
        fun codes(vararg pre: String) = dtcs.filter { c -> pre.any { c.startsWith(it) } }
        fun f1(v: Double) = "%.1f".format(v)

        // المحرك
        val engC = codes("P030", "P000", "P001", "P002", "P003", "P033", "P034")
        val engR = mutableListOf<String>(); val engM = mutableListOf<String>()
        live["0C"]?.let { engR += "الدورات ${it.toInt()}" }; live["04"]?.let { engR += "الحمل ${it.toInt()}%" }
        live["0E"]?.let { engR += "التوقيت ${f1(it)}°" }
        engM += "عدّاد الاحتراق الناقص لكل أسطوانة غير متاح عبر OBD العام"
        var eng: Int? = if (!connected || (engR.isEmpty() && engC.isEmpty())) null else 100
        if (eng != null) eng -= engC.map { if (it.startsWith("P030")) 25 else 15 }.sum()

        // الوقود
        val fuC = codes("P017", "P018", "P019", "P020", "P021")
        val fuR = mutableListOf<String>(); val fuM = mutableListOf<String>()
        val lt = live["07"]; val st = live["06"]
        st?.let { fuR += "STFT ${f1(it)}%" }; lt?.let { fuR += "LTFT ${f1(it)}%" }
        if (!has("0A")) fuM += "ضغط الوقود غير مدعوم"
        var fu: Int? = if (!connected || (lt == null && st == null && fuC.isEmpty())) null else 100
        if (fu != null) {
            fu -= fuC.size * 15
            if (lt != null) { val a = Math.abs(lt); if (a > 20) fu -= 25 else if (a > 10) fu -= 10 }
        }

        // الهواء
        val aiC = codes("P010", "P011", "P012", "P013")
            .filter { !it.startsWith("P0115") && !it.startsWith("P0116") && !it.startsWith("P0117") && !it.startsWith("P0118") && !it.startsWith("P0119") && !it.startsWith("P0125") && !it.startsWith("P0128") && !it.startsWith("P0131") && !it.startsWith("P0137") && !it.startsWith("P0138") }
        val aiR = mutableListOf<String>(); val aiM = mutableListOf<String>()
        live["10"]?.let { aiR += "MAF ${f1(it)} g/s" }; live["0B"]?.let { aiR += "MAP ${it.toInt()} kPa" }
        live["0F"]?.let { aiR += "هواء الداخل ${it.toInt()}°" }; live["11"]?.let { aiR += "الخانق ${it.toInt()}%" }
        if (!has("10")) aiM += "حساس MAF غير مدعوم"
        var ai: Int? = if (!connected || (aiR.isEmpty() && aiC.isEmpty())) null else 100
        if (ai != null) ai -= aiC.size * 15

        // التبريد
        val coC = codes("P0115", "P0116", "P0117", "P0118", "P0119", "P0125", "P0128")
        val coR = mutableListOf<String>(); val coM = mutableListOf<String>()
        val cool = live["05"]
        cool?.let { coR += "حرارة المحرك ${it.toInt()}°" }
        coM += "حالة المروحة والثرموستات لا تُقرأ مباشرة"
        var co: Int? = if (!connected || (cool == null && coC.isEmpty())) null else 100
        if (co != null) {
            co -= coC.size * 15
            if (cool != null) { if (cool > 112) co -= 40 else if (cool > 105) co -= 20 }
        }

        // الانبعاثات
        val emC = codes("P04", "P013", "P014", "P015", "P016")
        val emR = mutableListOf<String>(); val emM = mutableListOf<String>()
        live["14"]?.let { emR += "أكسجين خلفي ${"%.2f".format(it)}V" }; live["3C"]?.let { emR += "حرارة الكتلست ${it.toInt()}°" }
        if (!has("14")) emM += "حساس الأكسجين الخلفي غير مدعوم"
        emM += "حالة جاهزية المونيتورات لم تُقرأ بعد"
        var em: Int? = if (!connected) null else 100
        if (em != null) {
            em -= emC.map { if (it == "P0420" || it == "P0430") 30 else 12 }.sum()
            if (mil && emC.isEmpty()) em -= 10
        }

        // الشحن والبطارية
        val elC = codes("P0562", "P0563", "P056", "P06", "U0")
        val elR = mutableListOf<String>(); val elM = mutableListOf<String>()
        val volt = live["42"]; val rpm = live["0C"]
        volt?.let { elR += "الجهد ${f1(it)}V" }
        elM += "تيار الدينمو وصحة البطارية (CCA) لا تُقرأ عبر OBD العام"
        var el: Int? = if (!connected || (volt == null && elC.isEmpty())) null else 100
        if (el != null) {
            el -= elC.size * 15
            if (volt != null) {
                if (rpm != null && rpm > 400) { if (volt < 12.2) el -= 40 else if (volt < 13.0) el -= 20 else if (volt > 15.2) el -= 20 }
                else if (volt < 12.0) el -= 15
            }
        }

        // ناقل CVT
        val trC = codes("P07", "P08", "P17")
        val trR = mutableListOf<String>(); val trM = mutableListOf<String>()
        val rr = live["0C"]; val vv = live["0D"]
        if (rr != null && vv != null) trR += "الدورات ${rr.toInt()} عند ${vv.toInt()} كم/س"
        trM += "حرارة زيت CVT وضغطه غير متاحين عبر OBD العام (يحتاجان بروتوكول نيسان)"
        val tr: Int? = if (trC.isEmpty()) null else (100 - trC.size * 25)

        // الفرامل
        val brC = codes("C")
        val brM = listOf("لا تتوفر بيانات الفرامل وABS عبر OBD العام. راجع لمبات التحذير")
        val br: Int? = if (brC.isEmpty()) null else (100 - brC.size * 25)

        fun sys(n: String, s: Int?, c: List<String>, r: List<String>, m: List<String>): SysStatus {
            val sc = s?.coerceIn(0, 100)
            return SysStatus(n, sc, verdict(sc), c, r, m)
        }
        return listOf(
            sys("المحرك", eng, engC, engR, engM), sys("الوقود", fu, fuC, fuR, fuM),
            sys("الهواء والسحب", ai, aiC, aiR, aiM), sys("التبريد", co, coC, coR, coM),
            sys("الانبعاثات", em, emC, emR, emM), sys("الشحن والبطارية", el, elC, elR, elM),
            sys("ناقل CVT", tr, trC, trR, trM), sys("الفرامل وABS", br, brC, emptyList(), brM)
        )
    }
}


// =====================================================================
//  بيانات الإنترنت الرسمية (NHTSA) — مجانية بدون مفتاح
// =====================================================================
data class Recall(val id: String, val component: String, val summary: String, val remedy: String, val date: String)
data class CloudInfo(
    val vinFields: List<Pair<String, String>>,
    val recalls: List<Recall>,
    val complaintCount: Int,
    val topComponents: List<Pair<String, Int>>,
    val error: String
)

object Cloud {
    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000
            c.readTimeout = 30000
            c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            body
        } finally {
            c.disconnect()
        }
    }

    suspend fun load(vin: String): CloudInfo {
        val errors = mutableListOf<String>()
        val fields = mutableListOf<Pair<String, String>>()
        try {
            val j = JSONObject(get("https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValues/$vin?format=json"))
            val r = j.getJSONArray("Results").getJSONObject(0)
            val map = listOf(
                "Make" to "الشركة", "Model" to "الطراز", "ModelYear" to "السنة", "Trim" to "الفئة",
                "BodyClass" to "نوع الهيكل", "DriveType" to "الدفع", "EngineModel" to "موديل المحرك",
                "DisplacementL" to "سعة المحرك (لتر)", "EngineCylinders" to "الأسطوانات",
                "FuelTypePrimary" to "الوقود", "TransmissionStyle" to "الناقل",
                "PlantCity" to "مدينة المصنع", "PlantCountry" to "بلد المصنع", "ErrorText" to "ملاحظة فك الرقم"
            )
            for ((k, label) in map) {
                val v = r.optString(k).trim()
                if (v.isNotEmpty() && v != "null") fields += label to v
            }
        } catch (t: Throwable) { errors += "فك الـVIN: " + (t.message ?: "") }

        val recalls = mutableListOf<Recall>()
        try {
            val j = JSONObject(get("https://api.nhtsa.gov/recalls/recallsByVehicle?make=nissan&model=rogue&modelYear=2019"))
            val a = j.optJSONArray("results") ?: JSONArray()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                recalls += Recall(
                    o.optString("NHTSACampaignNumber"), o.optString("Component"), o.optString("Summary"),
                    o.optString("Remedy"), o.optString("ReportReceivedDate")
                )
            }
        } catch (t: Throwable) { errors += "الاستدعاءات: " + (t.message ?: "") }

        var count = 0
        val comps = HashMap<String, Int>()
        try {
            val j = JSONObject(get("https://api.nhtsa.gov/complaints/complaintsByVehicle?make=nissan&model=rogue&modelYear=2019"))
            val a = j.optJSONArray("results") ?: JSONArray()
            count = a.length()
            for (i in 0 until a.length()) {
                val cs = a.getJSONObject(i).optString("components")
                for (c in cs.split(',')) {
                    val k = c.trim()
                    if (k.isNotEmpty()) comps[k] = (comps[k] ?: 0) + 1
                }
            }
        } catch (t: Throwable) { errors += "الشكاوى: " + (t.message ?: "") }

        val top = comps.entries.sortedByDescending { it.value }.take(8).map { it.key to it.value }
        return CloudInfo(fields, recalls, count, top, errors.joinToString("\n"))
    }
}


// =====================================================================
//  المصاريف والرحلات والتصدير
// =====================================================================
data class Expense(val id: Long, val time: Long, val type: String, val odo: Int, val cost: Double, val liters: Double, val note: String)
data class TripRec(val start: Long, val end: Long, val km: Double, val movingSec: Long, val maxKph: Double, val fuelL: Double, val hasFuel: Boolean)
data class TripLive(val startMs: Long, val km: Double, val movingSec: Long, val maxKph: Double, val fuelL: Double, val hasFuel: Boolean)

val EXPENSE_TYPES = listOf("وقود", "صيانة", "إصلاح", "تأمين", "أخرى")

class ExpenseStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("roguex_expenses", Context.MODE_PRIVATE)

    fun load(): List<Expense> {
        val a = JSONArray(sp.getString("list", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Expense(o.getLong("id"), o.getLong("t"), o.getString("type"), o.getInt("odo"),
                o.getDouble("cost"), o.getDouble("l"), o.optString("note"))
        }
    }

    fun save(l: List<Expense>) {
        val a = JSONArray()
        l.forEach {
            a.put(JSONObject().put("id", it.id).put("t", it.time).put("type", it.type).put("odo", it.odo)
                .put("cost", it.cost).put("l", it.liters).put("note", it.note))
        }
        sp.edit().putString("list", a.toString()).apply()
    }
}

class TripStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("roguex_trips", Context.MODE_PRIVATE)

    fun load(): List<TripRec> {
        val a = JSONArray(sp.getString("list", "[]"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            TripRec(o.getLong("s"), o.getLong("e"), o.getDouble("km"), o.getLong("mv"), o.getDouble("mx"),
                o.getDouble("f"), o.getBoolean("hf"))
        }
    }

    fun add(t: TripRec) {
        val l = (listOf(t) + load()).take(60)
        val a = JSONArray()
        l.forEach {
            a.put(JSONObject().put("s", it.start).put("e", it.end).put("km", it.km).put("mv", it.movingSec)
                .put("mx", it.maxKph).put("f", it.fuelL).put("hf", it.hasFuel))
        }
        sp.edit().putString("list", a.toString()).apply()
    }
}

object FuelMath {
    /** معدل الوقود باللتر/ساعة: من حساس معدل الوقود إن وُجد، وإلا تقدير من تدفق الهواء */
    fun rateLph(l: Map<String, Double>): Double? {
        l["5E"]?.let { return it }
        val maf = l["10"] ?: return null
        return maf * 3600.0 / (14.7 * 745.0)
    }

    fun avgL100(list: List<Expense>): Double? {
        val f = list.filter { it.type == "وقود" && it.liters > 0 && it.odo > 0 }.sortedBy { it.odo }
        if (f.size < 2) return null
        var liters = 0.0
        var km = 0.0
        for (i in 1 until f.size) {
            val d = f[i].odo - f[i - 1].odo
            if (d > 0) { km += d; liters += f[i].liters }
        }
        return if (km > 0) liters / km * 100.0 else null
    }

    fun lastPricePerLiter(list: List<Expense>): Double? =
        list.filter { it.type == "وقود" && it.liters > 0 && it.cost > 0 }.maxByOrNull { it.time }?.let { it.cost / it.liters }

    fun costPerKm(list: List<Expense>): Double? {
        val f = list.filter { it.type == "وقود" && it.cost > 0 && it.odo > 0 }.sortedBy { it.odo }
        if (f.size < 2) return null
        val km = f.last().odo - f.first().odo
        val cost = f.drop(1).sumOf { it.cost }
        return if (km > 0) cost / km else null
    }

    fun monthCost(list: List<Expense>): Double {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH)
        return list.filter {
            val c = Calendar.getInstance()
            c.timeInMillis = it.time
            c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
        }.sumOf { it.cost }
    }
}

object Exporter {
    /** يحفظ ملف CSV في مجلد التنزيلات/RogueX ويعيد وصف المكان */
    fun save(ctx: Context, name: String, text: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val cv = ContentValues()
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/RogueX")
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return null
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(("\uFEFF" + text).toByteArray()) }
                "Downloads/RogueX/$name"
            } else {
                val dir = ctx.getExternalFilesDir("exports") ?: return null
                dir.mkdirs()
                File(dir, name).writeText("\uFEFF" + text)
                dir.path + "/" + name
            }
        } catch (_: Throwable) { null }
    }
}


// =====================================================================
//  GPS الجهاز (السرعة والموقع داخل الجهاز فقط، بدون إنترنت ولا رفع)
// =====================================================================
class GpsTracker(private val ctx: Context) {
    val speedKmh = MutableStateFlow<Double?>(null)
    val accuracyM = MutableStateFlow<Float?>(null)
    val running = MutableStateFlow(false)
    @Volatile var lastFixMs = 0L
    private val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val handler = Handler(Looper.getMainLooper())

    private val watchdog: Runnable = object : Runnable {
        override fun run() {
            if (running.value) {
                if (System.currentTimeMillis() - lastFixMs > 5000) speedKmh.value = null
                handler.postDelayed(this, 2000)
            }
        }
    }

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            lastFixMs = System.currentTimeMillis()
            accuracyM.value = if (location.hasAccuracy()) location.accuracy else null
            speedKmh.value = if (location.hasSpeed()) location.speed * 3.6 else null
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running.value) return true
        if (!hasPermission()) return false
        return try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            running.value = true
            handler.postDelayed(watchdog, 2000)
            true
        } catch (_: Throwable) { false }
    }

    fun stop() {
        try { lm.removeUpdates(listener) } catch (_: Throwable) {}
        running.value = false
        speedKmh.value = null
        accuracyM.value = null
        handler.removeCallbacks(watchdog)
    }

    /** السرعة الحالية إن كان آخر تحديث حديثاً (أقل من 4 ثوانٍ) */
    fun fresh(): Double? {
        val s = speedKmh.value ?: return null
        return if (System.currentTimeMillis() - lastFixMs < 4000) s else null
    }
}
