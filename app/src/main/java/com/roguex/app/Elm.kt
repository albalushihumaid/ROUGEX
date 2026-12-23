package com.roguex.app

fun Byte.u(): Int = toInt() and 0xFF

data class PidDef(
    val id: String,
    val name: String,
    val unit: String,
    val decimals: Int = 0,
    val warnHigh: Double? = null,
    val warnLow: Double? = null,
    val calc: (ByteArray) -> Double?
)

/** PIDs polled on every cycle; the rest are polled every 4th cycle. */
val FAST = setOf("0C", "0D", "05", "04", "11", "42")

private fun wd(b: ByteArray): Double? = if (b.size >= 2) (b[0].u() * 256 + b[1].u()).toDouble() else null
private fun ad(b: ByteArray): Double? = if (b.isNotEmpty()) b[0].u().toDouble() else null

val PIDS: List<PidDef> = listOf(
    PidDef("0C", "سرعة المحرك", "rpm") { b -> wd(b)?.let { it / 4 } },
    PidDef("0D", "سرعة السيارة", "km/h") { b -> ad(b) },
    PidDef("05", "حرارة المحرك", "°C", warnHigh = 108.0) { b -> ad(b)?.let { it - 40 } },
    PidDef("04", "حمل المحرك", "%") { b -> ad(b)?.let { it * 100 / 255 } },
    PidDef("11", "الخانق Throttle", "%") { b -> ad(b)?.let { it * 100 / 255 } },
    PidDef("49", "دواسة البنزين", "%") { b -> ad(b)?.let { it * 100 / 255 } },
    PidDef("42", "جهد النظام", "V", 1, warnLow = 11.8) { b -> wd(b)?.let { it / 1000 } },
    PidDef("06", "تصحيح الوقود القصير STFT", "%", 1) { b -> ad(b)?.let { it * 100 / 128 - 100 } },
    PidDef("07", "تصحيح الوقود الطويل LTFT", "%", 1) { b -> ad(b)?.let { it * 100 / 128 - 100 } },
    PidDef("0B", "ضغط المانيفولد MAP", "kPa") { b -> ad(b) },
    PidDef("0F", "حرارة الهواء الداخل", "°C") { b -> ad(b)?.let { it - 40 } },
    PidDef("10", "تدفق الهواء MAF", "g/s", 1) { b -> wd(b)?.let { it / 100 } },
    PidDef("0E", "توقيت الإشعال", "°", 1) { b -> ad(b)?.let { it / 2 - 64 } },
    PidDef("14", "حساس الأكسجين الخلفي B1S2", "V", 2) { b -> ad(b)?.let { it / 200 } },
    PidDef("3C", "حرارة الكتلست B1S1", "°C") { b -> wd(b)?.let { it / 10 - 40 } },
    PidDef("2F", "مستوى الوقود", "%") { b -> ad(b)?.let { it * 100 / 255 } },
    PidDef("33", "الضغط الجوي", "kPa") { b -> ad(b) },
    PidDef("46", "حرارة الجو", "°C") { b -> ad(b)?.let { it - 40 } },
    PidDef("5C", "حرارة زيت المحرك", "°C", warnHigh = 125.0) { b -> ad(b)?.let { it - 40 } },
    PidDef("5E", "معدل استهلاك الوقود", "L/h", 1) { b -> wd(b)?.let { it / 20 } },
    PidDef("1F", "زمن تشغيل المحرك", "s") { b -> wd(b) },
    PidDef("21", "مسافة منذ ظهور اللمبة", "km") { b -> wd(b) },
    PidDef("31", "مسافة منذ مسح الأعطال", "km") { b -> wd(b) },
)

fun hexToBytes(h: String): ByteArray? {
    if (h.length % 2 != 0) return null
    return try {
        ByteArray(h.length / 2) { h.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    } catch (_: NumberFormatException) { null }
}

fun decodeDtc(h: String): String {
    val v = h.toInt(16)
    val t = "PCBU"[v shr 14]
    val d1 = (v shr 12) and 3
    return "$t$d1${"%03X".format(v and 0xFFF)}"
}

class Elm(private val link: Link) {
    var isCan = true
    var protocol = ""

    suspend fun lines(cmd: String, t: Long = 2500): List<String> =
        link.exchange(cmd, t).split('\r', '\n')
            .map { it.replace(" ", "").trim().uppercase() }
            .filter { it.isNotEmpty() && !it.startsWith("SEARCHING") }

    private fun isErr(l: String) =
        l in setOf("NODATA", "?", "UNABLETOCONNECT", "CANERROR", "BUSERROR", "BUSBUSY", "STOPPED", "ERROR") ||
            l.startsWith("BUSINIT")

    suspend fun init() {
        link.exchange("ATZ", 4000)
        for (c in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0")) link.exchange(c, 1500)
        var ok = false
        for (i in 0 until 2) {
            val r = lines("0100", 10000)
            if (r.any { it.startsWith("4100") }) { ok = true; break }
        }
        if (!ok) throw IllegalStateException("السيارة لا ترد. شغّل المحرك أو ضع المفتاح على ON ثم أعد المحاولة")
        protocol = lines("ATDPN", 1500).firstOrNull() ?: ""
        isCan = protocol.removePrefix("A").firstOrNull() in listOf('6', '7', '8', '9')
    }

    suspend fun pid(pidHex: String): ByteArray? {
        val prefix = "41$pidHex"
        val hit = lines("01$pidHex").firstOrNull { it.startsWith(prefix) } ?: return null
        return hexToBytes(hit.substring(prefix.length))
    }

    suspend fun supported(): Set<String> {
        val out = mutableSetOf<String>()
        var base = 0
        while (base <= 0xC0) {
            val b = pid("%02X".format(base)) ?: break
            if (b.size < 4) break
            for (i in 0 until 32) {
                if (((b[i / 8].toInt() shr (7 - i % 8)) and 1) == 1) out += "%02X".format(base + i + 1)
            }
            if ((b[3].toInt() and 1) == 0) break
            base += 0x20
        }
        return out
    }

    suspend fun mil(): Boolean? {
        val b = pid("01") ?: return null
        return b.isNotEmpty() && (b[0].u() and 0x80) != 0
    }

    /** mode: "03" stored, "07" pending, "0A" permanent */
    suspend fun dtcs(mode: String): List<String> {
        val resp = "4" + mode.substring(1)
        val msgs = mutableListOf<StringBuilder>()
        for (l in lines(mode, 4000)) {
            if (isErr(l)) continue
            if (l.indexOf(':') == 1) msgs.lastOrNull()?.append(l.substring(2))
            else if (l.length == 3 && !l.startsWith(resp)) msgs.add(StringBuilder())
            else msgs.add(StringBuilder(l))
        }
        val out = mutableListOf<String>()
        for (m in msgs) {
            val s = m.toString()
            if (!s.startsWith(resp)) continue
            var body = s.substring(2)
            if (isCan && body.length >= 2) body = body.substring(2)
            for (chunk in body.chunked(4)) {
                if (chunk.length == 4 && chunk != "0000" && chunk.all { it in "0123456789ABCDEF" }) out += decodeDtc(chunk)
            }
        }
        return out.distinct()
    }

    suspend fun clear(): Boolean = lines("04", 4000).any { it.startsWith("44") }

    suspend fun vin(): String? {
        val sb = StringBuilder()
        for (l in lines("0902", 4000)) {
            if (isErr(l)) continue
            if (l.indexOf(':') == 1) sb.append(l.substring(2)) else if (l.length > 3) sb.append(l)
        }
        val s = sb.toString()
        val i = s.indexOf("4902")
        if (i < 0) return null
        val bytes = hexToBytes(s.substring(i + 4)) ?: return null
        val txt = bytes.map { it.u() }
            .filter { (it in 0x30..0x39) || (it in 0x41..0x5A) }
            .map { it.toChar() }.joinToString("")
        return if (txt.length >= 17) txt.takeLast(17) else null
    }
}


// ---------------------------------------------------------------------
data class Monitor(val name: String, val supported: Boolean, val ready: Boolean)
data class FreezeFrame(val code: String, val values: Map<String, Double>)

/** جاهزية مونيتورات الانبعاثات (الوضع 01 PID 01) */
suspend fun Elm.readiness(): List<Monitor>? {
    val b = pid("01") ?: return null
    if (b.size < 4) return null
    val bB = b[1].u(); val bC = b[2].u(); val bD = b[3].u()
    val out = mutableListOf<Monitor>()
    val cont = listOf(Triple("الاحتراق الناقص", 0, 4), Triple("نظام الوقود", 1, 5), Triple("المكونات الشاملة", 2, 6))
    for ((n, a, i) in cont) out += Monitor(n, (bB and (1 shl a)) != 0, (bB and (1 shl i)) == 0)
    val names = listOf(
        "المحول الحفاز", "المحول الحفاز المسخّن", "نظام تبخر الوقود EVAP", "الهواء الثانوي",
        "غاز المكيف", "حساسات الأكسجين", "سخانات الأكسجين", "EGR / VVT"
    )
    for (i in 0 until 8) out += Monitor(names[i], (bC and (1 shl i)) != 0, (bD and (1 shl i)) == 0)
    return out
}

/** لقطة العطل Freeze Frame (الوضع 02) */
suspend fun Elm.freezeFrame(): FreezeFrame? {
    val hit = lines("020200", 3000).firstOrNull { it.startsWith("420200") } ?: return null
    val d = hit.substring(6)
    if (d.length < 4 || d.substring(0, 4) == "0000") return null
    val code = try { decodeDtc(d.substring(0, 4)) } catch (_: NumberFormatException) { return null }
    val m = mutableMapOf<String, Double>()
    for (id in listOf("04", "05", "06", "07", "0B", "0C", "0D", "0E", "0F", "10", "11")) {
        val p = PIDS.firstOrNull { it.id == id } ?: continue
        val r = lines("02${id}00", 2000).firstOrNull { it.startsWith("42${id}00") } ?: continue
        val bytes = hexToBytes(r.substring(6)) ?: continue
        p.calc(bytes)?.let { m[id] = it }
    }
    return FreezeFrame(code, m)
}
