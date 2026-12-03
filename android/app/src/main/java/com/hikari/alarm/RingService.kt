package com.hikari.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

class RingService : Service() {

    companion object {
        const val ACTION_START = "com.hikari.alarm.START"
        const val ACTION_STOP = "com.hikari.alarm.STOP"
        const val ACTION_SNOOZE = "com.hikari.alarm.SNOOZE"
        const val ACTION_DISMISSED = "com.hikari.alarm.DISMISSED"

        private const val CHANNEL = "ring"
        private const val NOTIF_ID = 42
        private const val FADE_STEP_MS = 500L

        @Volatile
        var ringing = false
            private set

        fun start(ctx: Context, id: Int) {
            val i = Intent(ctx, RingService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_ALARM_ID, id)
            ContextCompat.startForegroundService(ctx, i)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var currentId = -1
    private var ringStart = 0L
    private var volume = 1f
    private var fadeRunnable: Runnable? = null
    private val timeoutRunnable = Runnable { dismiss(snooze = false, missed = true) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> dismiss(snooze = false)
            ACTION_SNOOZE -> dismiss(snooze = true)
            else -> begin(intent?.getIntExtra(EXTRA_ALARM_ID, -1) ?: -1)
        }
        return START_NOT_STICKY
    }

    private fun begin(id: Int) {
        val alarm = AlarmStore.get(this, id)
        if (alarm == null) {
            // Wajib memanggil startForeground sebelum berhenti, karena dimulai lewat startForegroundService.
            startForegroundCompat(placeholderNotification())
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        stopPlayback()
        ringing = true
        currentId = id
        ringStart = System.currentTimeMillis()
        startForegroundCompat(buildNotification(alarm))

        // Alarm sekali dimatikan, alarm berulang dijadwalkan ke kemunculan berikutnya.
        // Bunyi dari tunda mempertahankan hitungan tunda; bunyi baru mulai dari nol.
        val fromSnooze = alarm.snoozeUntil > 0L
        val updated = alarm.copy(
            snoozeUntil = 0L, enabled = alarm.days.isNotEmpty(),
            snoozeCount = if (fromSnooze) alarm.snoozeCount else 0,
        )
        AlarmStore.upsert(this, updated)
        Scheduler.schedule(this, updated)

        startSound(alarm)
        if (alarm.vibrate) startVibration()
        handler.removeCallbacks(timeoutRunnable)
        handler.postDelayed(timeoutRunnable, AlarmStore.int(this, Pref.TIMEOUT, 10) * 60_000L)
    }

    private fun startSound(alarm: Alarm) {
        val pick = if (alarm.randomSound) AlarmStore.pool(this).randomOrNull()?.first else null
        val mp = SoundPlayer.create(this, pick ?: alarm.soundUri, true) ?: return
        player = mp
        if (alarm.fadeIn) {
            volume = 0.15f
            mp.setVolume(volume, volume)
            val steps = (AlarmStore.int(this, Pref.FADE, 30) * 1000L / FADE_STEP_MS).coerceAtLeast(1L)
            val step = (1f - 0.15f) / steps
            val r = object : Runnable {
                override fun run() {
                    volume = (volume + step).coerceAtMost(1f)
                    try { player?.setVolume(volume, volume) } catch (_: Exception) {}
                    if (volume < 1f) handler.postDelayed(this, FADE_STEP_MS)
                }
            }
            fadeRunnable = r
            handler.postDelayed(r, FADE_STEP_MS)
        } else {
            mp.setVolume(1f, 1f)
        }
        mp.start()
    }

    private fun startVibration() {
        val v = vibrator() ?: return
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0))
    }

    @Suppress("DEPRECATION")
    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private fun stopPlayback() {
        handler.removeCallbacks(timeoutRunnable)
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        player?.let {
            try { it.stop() } catch (_: Exception) {}
            try { it.release() } catch (_: Exception) {}
        }
        player = null
        try { vibrator()?.cancel() } catch (_: Exception) {}
    }

    private fun dismiss(snooze: Boolean, missed: Boolean = false) {
        val id = currentId
        val pre = if (id >= 0) AlarmStore.get(this, id) else null
        val canSnooze = snooze && AlarmStore.snoozeLimit(this).let { lim -> lim == 0 || (pre?.snoozeCount ?: 0) < lim }
        stopPlayback()
        ringing = false
        if (id >= 0) {
            val a = AlarmStore.get(this, id)
            val now = System.currentTimeMillis()
            HistoryStore.add(
                this,
                RingEvent(
                    ts = ringStart,
                    alarmId = id,
                    label = a?.label ?: "",
                    hour = a?.hour ?: 0,
                    minute = a?.minute ?: 0,
                    result = if (missed) "missed" else if (canSnooze) "snoozed" else "stopped",
                    seconds = ((now - ringStart) / 1000L).toInt(),
                ),
            )
        }
        if (canSnooze && id >= 0) {
            AlarmStore.get(this, id)?.let { a ->
                val minutes = AlarmStore.snoozeMinutes(this)
                val u = a.copy(
                    enabled = true,
                    snoozeUntil = System.currentTimeMillis() + minutes * 60_000L,
                    snoozeCount = a.snoozeCount + 1,
                )
                AlarmStore.upsert(this, u)
                Scheduler.schedule(this, u)
            }
        }
        currentId = -1
        sendBroadcast(Intent(ACTION_DISMISSED).setPackage(packageName))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopPlayback()
        ringing = false
        super.onDestroy()
    }

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val ch = NotificationChannel(CHANNEL, "Alarm berbunyi", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Notifikasi saat alarm sedang berbunyi"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    private fun placeholderNotification(): Notification {
        ensureChannel()
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle("Alarm")
            .build()
    }

    private fun buildNotification(a: Alarm): Notification {
        ensureChannel()
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val ring = PendingIntent.getActivity(
            this, 100,
            Intent(this, RingActivity::class.java)
                .putExtra(EXTRA_ALARM_ID, a.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags,
        )
        val stop = PendingIntent.getService(
            this, 101, Intent(this, RingService::class.java).setAction(ACTION_STOP), flags,
        )
        val snooze = PendingIntent.getService(
            this, 102, Intent(this, RingService::class.java).setAction(ACTION_SNOOZE), flags,
        )
        val minutes = AlarmStore.snoozeMinutes(this)
        val canSnooze = AlarmStore.snoozeLimit(this).let { it == 0 || a.snoozeCount < it }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(a.label.ifBlank { "Alarm" })
            .setContentText(a.displayTime(AlarmStore.is24h(this)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(ring, true)
            .setContentIntent(ring)
            .apply {
                // Dengan tantangan bangun, alarm hanya bisa berhenti lewat layar tantangan.
                if (a.challenge == "none") {
                    if (canSnooze) addAction(0, "スヌーズ · Tunda $minutes menit", snooze)
                    addAction(0, "止める · Matikan", stop)
                }
            }
            .build()
    }
}
