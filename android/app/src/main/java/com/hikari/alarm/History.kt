package com.hikari.alarm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Satu kali alarm berbunyi. result: "stopped", "snoozed", atau "missed". */
data class RingEvent(
    val ts: Long,
    val alarmId: Int,
    val label: String,
    val hour: Int,
    val minute: Int,
    val result: String,
    val seconds: Int,
)

object HistoryStore {
    private const val KEY = "history"
    private const val MAX = 200

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("hikari_history", Context.MODE_PRIVATE)

    /** Terbaru di depan. */
    @Synchronized
    fun all(ctx: Context): List<RingEvent> = try {
        val arr = JSONArray(prefs(ctx).getString(KEY, "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            RingEvent(
                ts = o.getLong("ts"),
                alarmId = o.getInt("alarmId"),
                label = o.optString("label", ""),
                hour = o.optInt("hour", 0),
                minute = o.optInt("minute", 0),
                result = o.optString("result", "stopped"),
                seconds = o.optInt("seconds", 0),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    @Synchronized
    fun add(ctx: Context, e: RingEvent) {
        val list = (listOf(e) + all(ctx)).take(MAX)
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().apply {
                    put("ts", it.ts)
                    put("alarmId", it.alarmId)
                    put("label", it.label)
                    put("hour", it.hour)
                    put("minute", it.minute)
                    put("result", it.result)
                    put("seconds", it.seconds)
                }
            )
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY).apply()
    }
}

object Stats {
    private fun day(ts: Long): LocalDate =
        Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()

    /** Jumlah alarm berbunyi per hari, dari n-1 hari lalu sampai hari ini. */
    fun lastDays(events: List<RingEvent>, today: LocalDate, n: Int = 7): List<Pair<LocalDate, Int>> {
        val byDay = events.groupingBy { day(it.ts) }.eachCount()
        return (n - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            d to (byDay[d] ?: 0)
        }
    }

    /** Hari berturut-turut yang punya alarm dimatikan. Hari ini boleh belum ada. */
    fun streak(events: List<RingEvent>, today: LocalDate): Int {
        val ok = events.filter { it.result == "stopped" }.map { day(it.ts) }.toSet()
        var d = if (today in ok) today else today.minusDays(1)
        var n = 0
        while (d in ok) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    /** Persen alarm yang langsung dimatikan tanpa tunda, 30 hari terakhir. */
    fun onTimeRate(events: List<RingEvent>, nowMs: Long): Int? {
        val e = events.filter { it.ts >= nowMs - 30L * 86_400_000L }
        if (e.isEmpty()) return null
        return 100 * e.count { it.result == "stopped" } / e.size
    }

    /** Rata-rata detik dari berbunyi sampai dimatikan, 30 hari terakhir. */
    fun avgResponse(events: List<RingEvent>, nowMs: Long): Int? {
        val e = events.filter { it.result == "stopped" && it.ts >= nowMs - 30L * 86_400_000L }
        if (e.isEmpty()) return null
        return e.sumOf { it.seconds } / e.size
    }
}
