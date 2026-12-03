package com.hikari.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Pengingat tidur harian (おやすみ) pada jam yang diatur di Setelan. */
object SleepReminder {
    const val REQ = 900_001
    private const val CHANNEL = "sleep"

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ, Intent(ctx, SleepReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Waktu tidur hari ini (atau besok, bila sudah lewat) dalam milidetik. */
    private fun bedtimeMs(ctx: Context, from: Long = System.currentTimeMillis()): Long {
        val p = (AlarmStore.str(ctx, Pref.SLEEP_TIME) ?: "22:30").split(":")
        val zone = ZoneId.systemDefault()
        val day = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        return LocalDateTime.of(day, LocalTime.of(p[0].toInt(), p[1].toInt()))
            .atZone(zone).toInstant().toEpochMilli()
    }

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pending(ctx))
        if (!AlarmStore.bool(ctx, Pref.SLEEP_ON, false)) return
        var at = bedtimeMs(ctx)
        if (at <= System.currentTimeMillis()) at += 86_400_000L
        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx))
    }

    /** Ringkasan untuk layar Setelan: jam bangun pertama setelah waktu tidur, dan lama tidurnya. */
    fun summary(ctx: Context, is24h: Boolean): String {
        val bed = bedtimeMs(ctx)
        val next = AlarmStore.all(ctx).filter { it.enabled }.minByOrNull { it.nextTrigger(bed) }
            ?: return "Belum ada alarm aktif untuk dihitung."
        val wake = next.nextTrigger(bed)
        return "Bangun ${formatClock(next.hour, next.minute, is24h)} · tidur ${fmtDuration(wake - bed)}"
    }
}

class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pengingat tidur", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Mengingatkan waktunya tidur"
                }
            )
        }
        val wake = AlarmStore.all(context).filter { it.enabled }.minByOrNull { it.nextTrigger() }
        val text = if (wake != null) {
            "Alarm berikutnya ${formatClock(wake.hour, wake.minute, AlarmStore.is24h(context))}"
        } else {
            "Selamat tidur"
        }
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("おやすみ · Waktunya tidur")
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(SleepReminder.REQ, n)
        } catch (_: SecurityException) {
        }
        SleepReminder.schedule(context)
    }

    companion object {
        private const val CHANNEL_ID = "sleep"
    }
}
