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

/** Hari dalam kanji: 月火水木金土日. */
val DAY_JP = listOf("月", "火", "水", "木", "金", "土", "日")

fun formatClock(hour: Int, minute: Int, is24h: Boolean): String =
    if (is24h) String.format(Locale.US, "%02d:%02d", hour, minute)
    else String.format(Locale.US, "%d:%02d", if (hour % 12 == 0) 12 else hour % 12, minute)

/** 午前 (sebelum tengah hari) atau 午後 (sesudahnya). */
fun ampm(hour: Int): String = if (hour < 12) "午前" else "午後"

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
    /** "none", "tap" (ketuk 10 kali), atau "math" (jawab 3 soal). */
    val challenge: String = "none",
    /** Pilih salah satu nada dari daftar acak setiap kali bunyi. */
    val randomSound: Boolean = false,
    /** Jumlah tunda yang sudah dipakai untuk satu kali bunyi. */
    val snoozeCount: Int = 0,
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

    fun displayTime(is24h: Boolean): String =
        formatClock(hour, minute, is24h) + if (is24h) "" else " " + ampm(hour)

    /** Label ulang singkat dalam bahasa Jepang, atau null kalau hari dipilih satu per satu. */
    fun repeatShort(): String? = when {
        days.isEmpty() -> "一回"
        days.size == 7 -> "毎日"
        days == setOf(1, 2, 3, 4, 5) -> "平日"
        days == setOf(6, 7) -> "週末"
        else -> null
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
        today -> "今日 Hari ini"
        today.plusDays(1) -> "明日 Besok"
        else -> DAY_JP[date.dayOfWeek.value - 1] + "曜日 " + DAY_SHORT[date.dayOfWeek.value - 1]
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
                id = 1, hour = 6, minute = 0, label = "Contoh: 朝活 (bangun pagi)",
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

    /** Daftar nada untuk mode acak: pasangan (uri, nama). */
    @Synchronized
    fun pool(ctx: Context): List<Pair<String, String>> = try {
        val arr = JSONArray(prefs(ctx).getString("sound_pool", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            o.getString("uri") to o.optString("name", "Nada")
        }
    } catch (e: Exception) {
        emptyList()
    }

    @Synchronized
    fun savePool(ctx: Context, list: List<Pair<String, String>>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("uri", it.first).put("name", it.second)) }
        prefs(ctx).edit().putString("sound_pool", arr.toString()).apply()
    }

    fun int(ctx: Context, key: String, def: Int): Int = prefs(ctx).getInt(key, def)

    fun putInt(ctx: Context, key: String, v: Int) {
        prefs(ctx).edit().putInt(key, v).apply()
    }

    fun bool(ctx: Context, key: String, def: Boolean): Boolean = prefs(ctx).getBoolean(key, def)

    fun putBool(ctx: Context, key: String, v: Boolean) {
        prefs(ctx).edit().putBoolean(key, v).apply()
    }

    fun str(ctx: Context, key: String): String? = prefs(ctx).getString(key, null)

    fun putStr(ctx: Context, key: String, v: String?) {
        val e = prefs(ctx).edit()
        if (v == null) e.remove(key) else e.putString(key, v)
        e.apply()
    }

    fun is24h(ctx: Context): Boolean = prefs(ctx).getBoolean("use_24h", true)

    fun setIs24h(ctx: Context, value: Boolean) {
        prefs(ctx).edit().putBoolean("use_24h", value).apply()
    }

    fun snoozeMinutes(ctx: Context): Int = prefs(ctx).getInt(KEY_SNOOZE, 5)

    /** Batas tunda per kali bunyi. 0 berarti tanpa batas. */
    fun snoozeLimit(ctx: Context): Int = int(ctx, Pref.SNOOZE_LIMIT, 0)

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
                    put("challenge", a.challenge)
                    put("randomSound", a.randomSound)
                    put("snoozeCount", a.snoozeCount)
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
                challenge = o.optString("challenge", "none"),
                randomSound = o.optBoolean("randomSound", false),
                snoozeCount = o.optInt("snoozeCount", 0),
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}

/** Kunci pengaturan. */
object Pref {
    const val THEME = "theme_mode" // 0 ikuti sistem, 1 terang, 2 gelap
    const val TIMEOUT = "ring_timeout_min"
    const val FADE = "fade_seconds"
    const val DEF_VIBRATE = "def_vibrate"
    const val DEF_FADE = "def_fade"
    const val DEF_CHALLENGE = "def_challenge"
    const val MORNING_MOTIVE = "morning_motive"
    const val SNOOZE_LIMIT = "snooze_limit"
    const val DEF_SOUND_URI = "def_sound_uri"
    const val DEF_SOUND_NAME = "def_sound_name"
    const val SLEEP_ON = "sleep_on"
    const val SLEEP_TIME = "sleep_time" // "HH:mm"
}
