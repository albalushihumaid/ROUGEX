package com.roguex.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class MaintItem(
    val id: String, val name: String, val everyKm: Int, val everyMonths: Int,
    val lastKm: Int, val lastDate: Long, val note: String
)

data class Snapshot(
    val id: Long, val label: String, val timeMs: Long, val odo: Int,
    val dtcs: List<String>, val values: Map<String, Double>
)

data class FaultEvent(
    val timeMs: Long, val code: String, val odo: Int,
    val coolant: Double?, val rpm: Double?, val speed: Double?
)

class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("roguex", Context.MODE_PRIVATE)

    var odoExact: Double
        get() = sp.getString("odo", "0")?.toDoubleOrNull() ?: 0.0
        set(v) { sp.edit().putString("odo", v.toString()).apply() }

    // ---- maintenance
    private fun parseMaint(s: String): List<MaintItem> {
        val a = JSONArray(s)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            MaintItem(o.getString("id"), o.getString("name"), o.getInt("km"), o.getInt("mo"),
                o.getInt("lastKm"), o.getLong("lastDate"), o.optString("note"))
        }
    }

    fun loadMaint(): List<MaintItem> {
        val s = sp.getString("maint", null)
        val base = if (s == null) ManualData.maint() else parseMaint(s)
        if (sp.getInt("maint_ver", 0) < 2) {
            // ترحيل: تحديث الفترات بأرقام كتيّب المالك مع الإبقاء على آخر تنفيذ سجّله المستخدم
            val defs = ManualData.maint()
            val merged = base.map { e ->
                val d = defs.firstOrNull { it.id == e.id }
                if (d != null) e.copy(name = d.name, everyKm = d.everyKm, everyMonths = d.everyMonths, note = d.note) else e
            } + defs.filter { d -> base.none { it.id == d.id } }
            saveMaint(merged)
            sp.edit().putInt("maint_ver", 2).apply()
            return merged
        }
        return base
    }

    fun saveMaint(list: List<MaintItem>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("km", it.everyKm).put("mo", it.everyMonths)
                .put("lastKm", it.lastKm).put("lastDate", it.lastDate).put("note", it.note))
        }
        sp.edit().putString("maint", a.toString()).apply()
    }

    // ---- snapshots
    fun loadSnaps(): List<Snapshot> {
        val s = sp.getString("snaps", null) ?: return emptyList()
        val a = JSONArray(s)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            val d = o.getJSONArray("dtcs")
            val v = o.getJSONObject("vals")
            Snapshot(o.getLong("id"), o.getString("label"), o.getLong("t"), o.getInt("odo"),
                (0 until d.length()).map { i -> d.getString(i) },
                v.keys().asSequence().associateWith { k -> v.getDouble(k) })
        }
    }

    fun addSnap(s: Snapshot) {
        val list = (listOf(s) + loadSnaps()).take(100)
        val a = JSONArray()
        list.forEach {
            val v = JSONObject(); it.values.forEach { (k, x) -> v.put(k, x) }
            a.put(JSONObject().put("id", it.id).put("label", it.label).put("t", it.timeMs).put("odo", it.odo)
                .put("dtcs", JSONArray(it.dtcs)).put("vals", v))
        }
        sp.edit().putString("snaps", a.toString()).apply()
    }

    // ---- fault events
    fun loadEvents(): List<FaultEvent> {
        val s = sp.getString("events", null) ?: return emptyList()
        val a = JSONArray(s)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            FaultEvent(o.getLong("t"), o.getString("code"), o.getInt("odo"),
                if (o.has("c")) o.getDouble("c") else null,
                if (o.has("r")) o.getDouble("r") else null,
                if (o.has("s")) o.getDouble("s") else null)
        }
    }

    fun addEvent(e: FaultEvent) {
        val list = (listOf(e) + loadEvents()).take(300)
        val a = JSONArray()
        list.forEach {
            val o = JSONObject().put("t", it.timeMs).put("code", it.code).put("odo", it.odo)
            it.coolant?.let { v -> o.put("c", v) }
            it.rpm?.let { v -> o.put("r", v) }
            it.speed?.let { v -> o.put("s", v) }
            a.put(o)
        }
        sp.edit().putString("events", a.toString()).apply()
    }

    fun active(): List<String> = sp.getString("active", "")!!.split(',').filter { it.isNotBlank() }
    fun setActive(l: List<String>) { sp.edit().putString("active", l.joinToString(",")).apply() }
}
