package com.hikari.alarm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

const val EXTRA_ALARM_ID = "alarm_id"

/** Nama hari singkat, indeks 0 = Senin (sesuai java.time.DayOfWeek.value - 1). */
val DAY_SHORT = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    /** Nilai DayOfWeek 1..7 (Senin..Minggu). Kosong berarti sekali saja. */
    val days: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    val soundUri: String? = null,
    val soundName: String? = null,
    val vibrate: Boolean = true,
    val fadeIn: Boolean = true,
    val snoozeUntil: Long = 0L,
) {
    val timeText: String get() = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun nextTrigger(now: Long = System.currentTimeMillis()): Long {
        if (snoozeUntil > now) return snoozeUntil
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        for (offset in 0L..7L) {
            val date = today.plusDays(offset)
            if (days.isNotEmpty() && date.dayOfWeek.value !in days) continue
            val at = LocalDateTime.of(date, LocalTime.of(hour, minute))
                .atZone(zone).toInstant().toEpochMilli()
            if (at > now) return at
        }
        return now + 86_400_000L
    }

    fun repeatText(): String = when {
        days.isEmpty() -> "Sekali"
        days.size == 7 -> "Setiap hari"
        else -> days.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
    }
}

fun fmtDuration(ms: Long): String {
    val m = (ms + 59_999L) / 60_000L
    if (m <= 1) return "kurang dari semenit"
    val d = m / 1440
    val h = (m % 1440) / 60
    val mm = m % 60
    return when {
        d > 0 -> "$d hari $h jam"
        h > 0 -> "$h jam $mm menit"
        else -> "$mm menit"
    }
}

fun dayWord(trigger: Long): String {
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(trigger).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "Hari ini"
        today.plusDays(1) -> "Besok"
        else -> DAY_SHORT[date.dayOfWeek.value - 1]
    }
}

object AlarmStore {
    private const val PREFS = "hikari_alarm"
    private const val KEY_ALARMS = "alarms"
    private const val KEY_SNOOZE = "snooze_minutes"
    private const val KEY_NEXT_ID = "next_id"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun all(ctx: Context): List<Alarm> {
        val p = prefs(ctx)
        if (!p.contains(KEY_ALARMS)) {
            // Contoh awal, mati secara bawaan, supaya daftar tidak kosong saat pertama dibuka.
            val sample = Alarm(
                id = 1, hour = 6, minute = 0, label = "Contoh: bangun pagi",
                days = (1..7).toSet(), enabled = false,
            )
            p.edit().putString(KEY_ALARMS, encode(listOf(sample))).putInt(KEY_NEXT_ID, 2).apply()
            return listOf(sample)
        }
        return decode(p.getString(KEY_ALARMS, "[]") ?: "[]")
            .sortedWith(compareBy({ it.hour }, { it.minute }))
    }

    @Synchronized
    fun get(ctx: Context, id: Int): Alarm? = all(ctx).firstOrNull { it.id == id }

    @Synchronized
    fun upsert(ctx: Context, alarm: Alarm) {
        val list = all(ctx).filter { it.id != alarm.id } + alarm
        prefs(ctx).edit().putString(KEY_ALARMS, encode(list)).apply()
    }

    @Synchronized
    fun remove(ctx: Context, id: Int) {
        val list = all(ctx).filter { it.id != id }
        prefs(ctx).edit().putString(KEY_ALARMS, encode(list)).apply()
    }

    @Synchronized
    fun nextId(ctx: Context): Int {
        val p = prefs(ctx)
        val id = p.getInt(KEY_NEXT_ID, 2)
        p.edit().putInt(KEY_NEXT_ID, id + 1).apply()
        return id
    }

    fun snoozeMinutes(ctx: Context): Int = prefs(ctx).getInt(KEY_SNOOZE, 5)

    fun setSnoozeMinutes(ctx: Context, minutes: Int) {
        prefs(ctx).edit().putInt(KEY_SNOOZE, minutes).apply()
    }

    private fun encode(list: List<Alarm>): String {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("label", a.label)
                    put("days", JSONArray(a.days.sorted()))
                    put("enabled", a.enabled)
                    put("soundUri", a.soundUri ?: JSONObject.NULL)
                    put("soundName", a.soundName ?: JSONObject.NULL)
                    put("vibrate", a.vibrate)
                    put("fadeIn", a.fadeIn)
                    put("snoozeUntil", a.snoozeUntil)
                }
            )
        }
        return arr.toString()
    }

    private fun decode(json: String): List<Alarm> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val daysArr = o.optJSONArray("days") ?: JSONArray()
            Alarm(
                id = o.getInt("id"),
                hour = o.getInt("hour"),
                minute = o.getInt("minute"),
                label = o.optString("label", ""),
                days = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet(),
                enabled = o.optBoolean("enabled", true),
                soundUri = if (o.isNull("soundUri")) null else o.optString("soundUri"),
                soundName = if (o.isNull("soundName")) null else o.optString("soundName"),
                vibrate = o.optBoolean("vibrate", true),
                fadeIn = o.optBoolean("fadeIn", true),
                snoozeUntil = o.optLong("snoozeUntil", 0L),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}
