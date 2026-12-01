package com.hikari.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale

class RingActivity : ComponentActivity() {

    private val dismissReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kalau tidak ada alarm yang sedang bunyi (misalnya layar ini terbuka dari sisa riwayat), tutup saja.
        if (!RingService.ringing) {
            finish()
            return
        }

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()

        ContextCompat.registerReceiver(
            this, dismissReceiver, IntentFilter(RingService.ACTION_DISMISSED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        val alarm = AlarmStore.get(this, intent.getIntExtra(EXTRA_ALARM_ID, -1))
        val timeText = alarm?.timeText ?: java.time.LocalTime.now().let {
            String.format(Locale.US, "%02d:%02d", it.hour, it.minute)
        }
        val label = alarm?.label?.ifBlank { null } ?: "Waktunya bangun!"
        val snoozeMin = AlarmStore.snoozeMinutes(this)

        setContent {
            HikariTheme {
                RingScreen(
                    time = timeText,
                    label = label,
                    snoozeMinutes = snoozeMin,
                    onStop = { sendToService(RingService.ACTION_STOP) },
                    onSnooze = { sendToService(RingService.ACTION_SNOOZE) },
                )
            }
        }
    }

    private fun sendToService(action: String) {
        startService(Intent(this, RingService::class.java).setAction(action))
    }

    override fun onDestroy() {
        try { unregisterReceiver(dismissReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }
}

@Composable
fun RingScreen(
    time: String,
    label: String,
    snoozeMinutes: Int,
    onStop: () -> Unit,
    onSnooze: () -> Unit,
) {
    val c = Hikari.c
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    0f to c.accent.copy(alpha = 0.28f),
                    0.65f to c.bg,
                )
            )
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Pulse()
            Text("目覚まし", color = c.accent, fontSize = 13.sp, letterSpacing = 2.sp)
            Text(time, color = c.fg, style = tnumStyle(88.sp))
            Text(
                label,
                color = c.fg,
                fontSize = 22.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            HButton("Matikan", onStop, Modifier.fillMaxWidth(), primary = true, height = 56.dp)
            HButton("Tunda $snoozeMinutes menit", onSnooze, Modifier.fillMaxWidth(), height = 56.dp)
        }
    }
}

@Composable
private fun Pulse() {
    val color = Hikari.c.accent
    val t = rememberInfiniteTransition(label = "pulse")
    val p1 by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "ripple",
    )
    val p2 = (p1 + 0.5f) % 1f
    Canvas(Modifier.size(96.dp)) {
        drawCircle(color, radius = 6.dp.toPx(), center = center)
        for (p in listOf(p1, p2)) {
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.8f),
                radius = 6.dp.toPx() + p * 42.dp.toPx(),
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}
