package com.hikari.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.time.LocalTime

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
        // Latar layar ini selalu gelap, jadi ikon status bar dibuat terang.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )

        // Layar bunyi dibuat penuh: bilah status dan navigasi disembunyikan, muncul lagi kalau digeser.
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        ContextCompat.registerReceiver(
            this, dismissReceiver, IntentFilter(RingService.ACTION_DISMISSED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        val alarm = AlarmStore.get(this, intent.getIntExtra(EXTRA_ALARM_ID, -1))
        val now = LocalTime.now()
        val hour = alarm?.hour ?: now.hour
        val minute = alarm?.minute ?: now.minute
        val is24h = AlarmStore.is24h(this)
        val (hello, helloId) = greetingJp(hour)
        val label = alarm?.label?.ifBlank { null }
        val challenge = alarm?.challenge ?: "none"
        val snoozeMin = AlarmStore.snoozeMinutes(this)
        val canSnooze = AlarmStore.snoozeLimit(this).let { it == 0 || (alarm?.snoozeCount ?: 0) < it }

        setContent {
            HikariTheme(resolveDark(AlarmStore.int(this@RingActivity, Pref.THEME, 0))) {
                RingScreen(
                    time = formatClock(hour, minute, is24h),
                    ampmText = if (is24h) null else ampm(hour),
                    hello = hello,
                    helloId = helloId,
                    label = label,
                    snoozeMinutes = snoozeMin,
                    challenge = challenge,
                    canSnooze = canSnooze,
                    motive = if (AlarmStore.bool(this@RingActivity, Pref.MORNING_MOTIVE, true)) morningLine() else null,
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
    ampmText: String?,
    hello: String,
    helloId: String,
    label: String?,
    snoozeMinutes: Int,
    challenge: String,
    canSnooze: Boolean,
    motive: Phrase?,
    onStop: () -> Unit,
    onSnooze: () -> Unit,
) {
    val c = Hikari.c
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(c.heroA, c.heroB)))
    ) {
        Seigaiha(Modifier.fillMaxSize(), alpha = 0.08f)
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Sun()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(hello, color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(helloId, color = c.heroMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 3.dp))
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(time, color = c.heroFg, style = tnumStyle(92.sp))
                    if (ampmText != null) {
                        Text(
                            ampmText,
                            color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                            modifier = Modifier.padding(start = 6.dp, bottom = 14.dp),
                        )
                    }
                }
                Text(
                    label ?: "Waktunya bangun!",
                    color = c.heroFg, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
                Text("起きる時間です", color = c.heroMuted, fontFamily = Mincho, fontSize = 16.sp)
                motive?.let {
                    Text(it.jp, color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center)
                    Text(it.id, color = c.heroMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                Box(Modifier.size(8.dp))
                when (challenge) {
                    "tap" -> TapChallenge(onStop)
                    "math" -> MathChallenge(onStop)
                    else -> HButton("Matikan", onStop, Modifier.fillMaxWidth(), primary = true, jp = "止める", height = 58.dp)
                }
                if (challenge == "none" && canSnooze) {
                    HButton(
                        "Tunda $snoozeMinutes menit", onSnooze, Modifier.fillMaxWidth(),
                        onDark = true, jp = "スヌーズ", height = 58.dp,
                    )
                }
            }
        }
    }
}

/** Matahari 光 dengan riak yang menyebar. */
@Composable
private fun Sun() {
    val color = Hikari.c.accent
    val t = rememberInfiniteTransition(label = "sun")
    val p1 by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
        label = "ripple",
    )
    val p2 = (p1 + 0.5f) % 1f
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            for (p in listOf(p1, p2)) {
                drawCircle(
                    color = color.copy(alpha = (1f - p) * 0.7f),
                    radius = 28.dp.toPx() + p * 38.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        SunBadge(size = 56.dp)
    }
}

/** Tantangan: ketuk 10 kali untuk berhenti. */
@Composable
private fun TapChallenge(onDone: () -> Unit) {
    val c = Hikari.c
    var taps by remember { mutableIntStateOf(0) }
    val goal = 10
    Text("$taps / $goal", color = c.heroMuted, fontSize = 15.sp)
    HButton(
        "Ketuk di sini", { taps++; if (taps >= goal) onDone() },
        Modifier.fillMaxWidth(), primary = true, jp = "タップ", height = 68.dp,
    )
}

/** Tantangan: jawab 3 soal perkalian sederhana untuk berhenti. */
@Composable
private fun MathChallenge(onDone: () -> Unit) {
    val c = Hikari.c
    var step by remember { mutableIntStateOf(0) }
    var a by remember { mutableIntStateOf((2..9).random()) }
    var b by remember { mutableIntStateOf((2..9).random()) }
    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val total = 3

    Text("$a × $b = ?", color = c.heroFg, fontSize = 36.sp, fontWeight = FontWeight.Bold)
    OutlinedTextField(
        value = input,
        onValueChange = { input = it.filter(Char::isDigit).take(4) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.heroFg,
            unfocusedTextColor = c.heroFg,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.heroMuted,
            cursorColor = c.accent,
        ),
    )
    HButton(
        "Jawab", {
            if (input.toIntOrNull() == a * b) {
                wrong = false
                if (step + 1 >= total) {
                    onDone()
                } else {
                    step++
                    a = (2..9).random(); b = (2..9).random(); input = ""
                }
            } else {
                wrong = true
                a = (2..9).random(); b = (2..9).random(); input = ""
            }
        },
        Modifier.fillMaxWidth(), primary = true, jp = "計算", height = 60.dp,
    )
    Text("Soal ${step + 1} dari $total", color = c.heroMuted, fontSize = 14.sp)
    if (wrong) Text("Salah, coba soal baru.", color = c.heroFg, fontSize = 14.sp)
}
