package com.roguex.app

data class Health(val engine: Int, val trans: Int, val elec: Int, val emis: Int, val notes: List<String>) {
    val total: Int get() = ((engine * 3 + trans * 2 + elec * 2 + emis * 2) / 9.0).toInt()
}

/** تقييم تقريبي مبني على الأكواد والقراءات الحية — ليس بديلاً عن الفحص الفعلي. */
object HealthScorer {
    fun score(dtcs: List<String>, live: Map<String, Double>, mil: Boolean): Health {
        var eng = 100; var tr = 100; var el = 100; var em = 100
        val notes = mutableListOf<String>()

        for (c in dtcs.distinct()) {
            val g = if (c.length >= 3) c[1] else '0'
            when {
                c.startsWith("P030") -> { eng -= 20; notes += "$c: احتراق ناقص (−20 للمحرك)" }
                c in setOf("P0171", "P0172", "P0174", "P0175") -> { eng -= 12; notes += "$c: خليط الوقود (−12 للمحرك)" }
                c == "P0868" || c.startsWith("P07") || c.startsWith("P08") || c.startsWith("P17") -> { tr -= 20; notes += "$c: الناقل (−20)" }
                c == "P0562" || c == "P0563" || c.startsWith("P06") -> { el -= 20; notes += "$c: كهرباء/جهد (−20)" }
                c.startsWith("U") -> { el -= 15; notes += "$c: اتصال بين الوحدات (−15 للكهرباء)" }
                c.startsWith("P04") -> { em -= if (c == "P0420" || c == "P0430") 30 else 12; notes += "$c: انبعاثات (−)" }
                c.startsWith("P") && (g in "0123" || c.startsWith("P2")) -> { eng -= 8; notes += "$c: محرك (−8)" }
                c.startsWith("P05") -> { eng -= 6; notes += "$c: خمول/سرعة (−6)" }
                else -> { el -= 3 }
            }
        }

        val cool = live["05"]; val rpm = live["0C"]; val v = live["42"]
        val lt = live["07"]
        if (cool != null && cool > 112) { eng -= 30; notes += "حرارة المحرك ${cool.toInt()}° مرتفعة جداً (−30)" }
        else if (cool != null && cool > 105) { eng -= 15; notes += "حرارة المحرك ${cool.toInt()}° مرتفعة (−15)" }
        if (lt != null && Math.abs(lt) > 20) { eng -= 15; notes += "LTFT ${"%.1f".format(lt)}% بعيد جداً عن الصفر (−15)" }
        else if (lt != null && Math.abs(lt) > 10) { eng -= 8; notes += "LTFT ${"%.1f".format(lt)}% (−8)" }
        if (v != null && rpm != null && rpm > 400) {
            if (v < 12.2) { el -= 30; notes += "الشحن ضعيف جداً ${"%.1f".format(v)}V (−30)" }
            else if (v < 13.0) { el -= 15; notes += "الشحن ضعيف ${"%.1f".format(v)}V (−15)" }
            else if (v > 15.2) { el -= 15; notes += "جهد الشحن مرتفع ${"%.1f".format(v)}V (−15)" }
        } else if (v != null && v < 12.0) { el -= 10; notes += "بطارية منخفضة ${"%.1f".format(v)}V (−10)" }
        if (mil && dtcs.isEmpty()) { em -= 10; notes += "لمبة المحرك مضيئة بدون كود ظاهر (−10 للانبعاثات)" }

        if (dtcs.none { it.startsWith("P07") || it.startsWith("P08") })
            notes += "ملاحظة: تقييم الناقل CVT يعتمد على الأكواد فقط حالياً (لا توجد حرارة زيت ناقل عبر OBD العام)"

        fun cl(x: Int) = x.coerceIn(0, 100)
        return Health(cl(eng), cl(tr), cl(el), cl(em), notes)
    }
}
