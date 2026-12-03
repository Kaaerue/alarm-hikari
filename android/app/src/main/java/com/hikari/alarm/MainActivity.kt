package com.hikari.alarm

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var mode by remember { mutableIntStateOf(AlarmStore.int(this@MainActivity, Pref.THEME, 0)) }
            val dark = resolveDark(mode)
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                this@MainActivity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            HikariTheme(dark) {
                AlarmApp(
                    themeMode = mode,
                    onThemeMode = {
                        mode = it
                        AlarmStore.putInt(this@MainActivity, Pref.THEME, it)
                    },
                )
            }
        }
    }
}

fun canUseFullScreen(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 34 ||
        ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

fun displayName(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
} catch (e: Exception) {
    null
}

@Composable
fun AlarmApp(themeMode: Int, onThemeMode: (Int) -> Unit) {
    val ctx = LocalContext.current
    val c = Hikari.c
    var alarms by remember { mutableStateOf(AlarmStore.all(ctx)) }
    var history by remember { mutableStateOf(HistoryStore.all(ctx)) }
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var is24h by remember { mutableStateOf(AlarmStore.is24h(ctx)) }
    var fsiOk by remember { mutableStateOf(canUseFullScreen(ctx)) }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                alarms = AlarmStore.all(ctx)
                history = HistoryStore.all(ctx)
                fsiOk = canUseFullScreen(ctx)
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = editing != null) { editing = null }
    BackHandler(enabled = editing == null && tab != 0) { tab = 0 }

    fun toast(a: Alarm) {
        val ms = a.nextTrigger() - System.currentTimeMillis()
        Toast.makeText(ctx, "Alarm berbunyi dalam ${fmtDuration(ms)}", Toast.LENGTH_SHORT).show()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding(),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val current = editing
            if (current != null) {
                EditorScreen(
                    initial = current,
                    is24h = is24h,
                    onSave = { a ->
                        val id = if (a.id < 0) AlarmStore.nextId(ctx) else a.id
                        val saved = a.copy(id = id, enabled = true, snoozeUntil = 0L)
                        AlarmStore.upsert(ctx, saved)
                        Scheduler.schedule(ctx, saved)
                        alarms = AlarmStore.all(ctx)
                        editing = null
                        toast(saved)
                    },
                    onDelete = if (current.id >= 0) {
                        {
                            Scheduler.cancel(ctx, current.id)
                            AlarmStore.remove(ctx, current.id)
                            alarms = AlarmStore.all(ctx)
                            editing = null
                        }
                    } else null,
                    onCancel = { editing = null },
                )
            } else when (tab) {
                1 -> DashboardScreen(alarms, history, is24h)
                2 -> SettingsScreen(
                    is24h = is24h,
                    onSet24h = {
                        is24h = it
                        AlarmStore.setIs24h(ctx, it)
                    },
                    themeMode = themeMode,
                    onThemeMode = onThemeMode,
                    onClearHistory = {
                        HistoryStore.clear(ctx)
                        history = emptyList()
                    },
                )
                else -> ListScreen(
                    alarms = alarms,
                    is24h = is24h,
                    fsiOk = fsiOk,
                    onNew = {
                        editing = Alarm(
                            id = -1, hour = 6, minute = 0, days = emptySet(),
                            vibrate = AlarmStore.bool(ctx, Pref.DEF_VIBRATE, true),
                            fadeIn = AlarmStore.bool(ctx, Pref.DEF_FADE, true),
                            challenge = AlarmStore.str(ctx, Pref.DEF_CHALLENGE) ?: "none",
                            soundUri = AlarmStore.str(ctx, Pref.DEF_SOUND_URI),
                            soundName = AlarmStore.str(ctx, Pref.DEF_SOUND_NAME),
                        )
                    },
                    onEdit = { editing = it },
                    onToggle = { a, on ->
                        val u = a.copy(enabled = on, snoozeUntil = 0L)
                        AlarmStore.upsert(ctx, u)
                        Scheduler.schedule(ctx, u)
                        alarms = AlarmStore.all(ctx)
                        if (on) toast(u)
                    },
                    onOpenFsiSettings = {
                        if (Build.VERSION.SDK_INT >= 34) {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                    Uri.parse("package:${ctx.packageName}"),
                                )
                            )
                        }
                    },
                )
            }
        }
        if (editing == null) {
            BottomBar(tab, Modifier.align(Alignment.BottomCenter)) { tab = it }
        }
    }
}

@Composable
fun ListScreen(
    alarms: List<Alarm>,
    is24h: Boolean,
    fsiOk: Boolean,
    onNew: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onOpenFsiSettings: () -> Unit,
) {
    val c = Hikari.c
    val phrase = remember { phraseOfToday() }
    LazyColumn(
        Modifier.widthIn(max = 560.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                Text("目覚まし", color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 3.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Text("Alarm Hikari", color = c.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("光", color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                }
            }
        }
        item { HeroCard(alarms, is24h) }
        item { HButton("Alarm baru", onNew, Modifier.fillMaxWidth(), primary = true, jp = "新規", height = 56.dp) }
        if (!fsiOk) {
            item {
                Panel {
                    SectionTitle("許可", "Izinkan layar alarm di lock screen")
                    Muted("Tanpa izin ini, alarm tetap bunyi tapi layar Matikan/Tunda tidak muncul otomatis saat HP terkunci.")
                    HButton("Buka pengaturan", onOpenFsiSettings, Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Panel {
                SectionTitle("アラーム一覧", "Alarm kamu")
                if (alarms.isEmpty()) {
                    Muted("アラームがありません。Tekan Alarm baru untuk membuat yang pertama.", 15.sp)
                } else {
                    alarms.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = c.line)
                        AlarmRow(a, is24h, onClick = { onEdit(a) }, onToggle = { onToggle(a, it) })
                    }
                }
            }
        }
        item {
            Panel {
                SectionTitle("今日のことば", "Kata hari ini")
                Text(phrase.jp, color = c.fg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp)
                Text(phrase.romaji, color = c.accent, fontSize = 13.sp, fontStyle = FontStyle.Italic)
                Muted(phrase.id, 15.sp)
            }
        }
        item {
            Muted(
                "Alarm tetap bunyi walau aplikasi ditutup dan setelah HP restart. Beberapa HP punya penghemat baterai " +
                    "yang mematikan aplikasi di latar belakang. Kalau alarm tidak bunyi, izinkan Alarm Hikari " +
                    "berjalan tanpa pembatasan baterai.",
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun AlarmRow(a: Alarm, is24h: Boolean, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val c = Hikari.c
    val status = when {
        !a.enabled -> "オフ Mati"
        a.snoozeUntil > System.currentTimeMillis() -> {
            val t = Instant.ofEpochMilli(a.snoozeUntil).atZone(ZoneId.systemDefault())
            "スヌーズ中 " + formatClock(t.hour, t.minute, is24h)
        }
        else -> dayWord(a.nextTrigger())
    }
    val meta = listOfNotNull(a.repeatShort(), status).joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatClock(a.hour, a.minute, is24h),
                    color = if (a.enabled) c.fg else c.muted,
                    style = tnumStyle(34.sp),
                )
                if (!is24h) {
                    Text(
                        ampm(a.hour), color = c.muted, fontFamily = Mincho, fontWeight = FontWeight.Bold,
                        fontSize = 14.sp, modifier = Modifier.padding(start = 5.dp, bottom = 5.dp),
                    )
                }
            }
            Text(
                a.label.ifBlank { "Tanpa nama" },
                color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DAY_JP.forEachIndexed { i, d ->
                    val on = (i + 1) in a.days
                    Text(
                        d,
                        color = if (on) c.accent else c.muted.copy(alpha = 0.4f),
                        fontFamily = Mincho,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 14.sp,
                    )
                }
            }
            Muted(meta)
        }
        HSwitch(a.enabled, onToggle)
    }
}

@Composable
private fun HeroCard(alarms: List<Alarm>, is24h: Boolean) {
    val c = Hikari.c
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L - nowMs % 1000L)
        }
    }
    val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault())
    val jpFmt = remember { DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.JAPAN) }
    val idFmt = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID")) }
    val next = alarms.filter { it.enabled }.minOfOrNull { it.nextTrigger(nowMs) }
    val (hello, helloId) = greetingJp(dt.hour)
    val shape = RoundedCornerShape(30.dp)

    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.heroA, c.heroB)))
    ) {
        Seigaiha(Modifier.matchParentSize())
        SunBadge(Modifier.align(Alignment.TopEnd).padding(18.dp), 48.dp)
        Column(Modifier.padding(horizontal = 22.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(hello, color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(helloId, color = c.heroMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(formatClock(dt.hour, dt.minute, is24h), color = c.heroFg, style = tnumStyle(72.sp))
                Column(Modifier.padding(start = 6.dp, bottom = 10.dp)) {
                    Text(
                        String.format(Locale.US, ":%02d", dt.second),
                        color = c.heroMuted, style = tnumStyle(24.sp, FontWeight.Medium),
                    )
                    if (!is24h) {
                        Text(ampm(dt.hour), color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
            Text(dt.format(jpFmt), color = c.heroFg, fontFamily = Mincho, fontSize = 17.sp)
            Text(dt.format(idFmt), color = c.heroMuted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (next != null) "次のアラーム · dalam ${fmtDuration(next - nowMs)}"
                    else "アラームなし · Belum ada alarm aktif",
                    color = c.heroFg, fontSize = 14.sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    initial: Alarm,
    is24h: Boolean,
    onSave: (Alarm) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = Hikari.c
    val tps = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = is24h)
    var label by remember { mutableStateOf(initial.label) }
    var days by remember { mutableStateOf(initial.days) }
    var soundUri by remember { mutableStateOf(initial.soundUri) }
    var soundName by remember { mutableStateOf(initial.soundName) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    var fadeIn by remember { mutableStateOf(initial.fadeIn) }
    var challenge by remember { mutableStateOf(initial.challenge) }
    var randomSound by remember { mutableStateOf(initial.randomSound) }

    val preview = remember { SoundPreview(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { preview.stop() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            preview.stop()
            soundUri = uri.toString()
            soundName = displayName(ctx, uri) ?: "File suara"
        }
    }

    Column(
        Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(
                if (onDelete == null) "新規アラーム" else "アラームを編集",
                color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 2.sp,
            )
            Text(
                if (onDelete == null) "Alarm baru" else "Ubah alarm",
                color = c.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            )
        }

        Panel {
            SectionTitle("時刻", "Jam")
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimeInput(state = tps)
            }
            Cap("ラベル · Nama alarm (opsional)")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("学校" to "Kuliah", "仕事" to "Kerja", "散歩" to "Jalan", "朝活" to "Bangun pagi").forEach { (jp, id) ->
                    HButton(id, { label = "$jp · $id" }, Modifier.weight(1f), compact = true, jp = jp)
                }
            }
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Bangun pagi, kuliah, praktikum", color = c.muted) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.line,
                    focusedTextColor = c.fg,
                    unfocusedTextColor = c.fg,
                    cursorColor = c.accent,
                    focusedContainerColor = c.bg,
                    unfocusedContainerColor = c.bg,
                ),
            )
            Cap("繰り返し · Ulangi")
            DayRow(days) { days = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton("Sekali", { days = emptySet() }, Modifier.weight(1f), compact = true, jp = "一回", height = 38.dp)
                HButton("Kerja", { days = (1..5).toSet() }, Modifier.weight(1f), compact = true, jp = "平日", height = 38.dp)
                HButton("Harian", { days = (1..7).toSet() }, Modifier.weight(1f), compact = true, jp = "毎日", height = 38.dp)
            }
            Muted("Tanpa hari yang dipilih, alarm berbunyi sekali saja lalu mati.")
        }

        Panel {
            SectionTitle("サウンド", "Nada alarm")
            Text(
                soundName ?: "Nada alarm bawaan HP",
                color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton("Pilih file", { picker.launch(arrayOf("audio/*")) }, Modifier.weight(1f), compact = true, jp = "選ぶ")
                HButton(
                    if (preview.playing) "Hentikan" else "Coba",
                    { preview.toggle(soundUri) },
                    Modifier.weight(1f),
                    compact = true,
                    jp = if (preview.playing) "停止" else "試聴",
                )
            }
            if (soundUri != null) {
                HButton("Pakai nada bawaan", {
                    preview.stop()
                    soundUri = null
                    soundName = null
                }, Modifier.fillMaxWidth(), compact = true, height = 40.dp)
            }
            if (AlarmStore.pool(ctx).isNotEmpty()) {
                SwitchRow("ランダム", "Acak dari daftar", "Pilih salah satu nada dari daftar setiap kali bunyi", randomSound) { randomSound = it }
            }
            Muted("Pakai mp3, wav, ogg, atau m4a yang sudah kamu punya. Volume mengikuti volume alarm di HP. Aplikasi ini tidak menyertakan suara anime.")
        }

        Panel {
            SectionTitle("チャレンジ", "Tantangan bangun")
            val modes = listOf("none", "tap", "math")
            SegRow(
                listOf("なし" to "Tanpa", "タップ" to "Ketuk 10x", "計算" to "Hitung 3"),
                modes.indexOf(challenge).coerceAtLeast(0),
            ) { challenge = modes[it] }
            Muted("Alarm baru berhenti setelah tantangan ini selesai, bukan dengan tombol biasa.")
        }

        Panel {
            SwitchRow("バイブ", "Getar", "Getar bersamaan dengan suara", vibrate) { vibrate = it }
            HorizontalDivider(color = c.line)
            SwitchRow("フェードイン", "Volume naik perlahan", "Mulai pelan, penuh dalam 30 detik", fadeIn) { fadeIn = it }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HButton("Batal", onCancel, Modifier.weight(1f), jp = "戻る")
            HButton("Simpan", {
                preview.stop()
                onSave(
                    initial.copy(
                        hour = tps.hour,
                        minute = tps.minute,
                        label = label.trim(),
                        days = days,
                        soundUri = soundUri,
                        soundName = soundName,
                        vibrate = vibrate,
                        fadeIn = fadeIn,
                        challenge = challenge,
                        randomSound = randomSound,
                    )
                )
            }, Modifier.weight(1f), primary = true, jp = "保存")
        }
        if (onDelete != null) {
            HButton("Hapus alarm", onDelete, Modifier.fillMaxWidth(), danger = true, jp = "削除")
        }
    }
}

@Composable
private fun SwitchRow(jp: String, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Hikari.c
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(jp, color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(title, color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Muted(sub)
        }
        HSwitch(checked, onChange)
    }
}

@Composable
private fun DayRow(days: Set<Int>, onChange: (Set<Int>) -> Unit) {
    val c = Hikari.c
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DAY_SHORT.forEachIndexed { i, name ->
            val d = i + 1
            val on = d in days
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (on) c.accent else c.bg)
                    .border(1.dp, if (on) c.accent else c.line, shape)
                    .clickable { onChange(if (on) days - d else days + d) }
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    DAY_JP[i],
                    color = if (on) c.accentFg else c.fg,
                    fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                )
                Text(
                    name,
                    color = if (on) c.accentFg.copy(alpha = 0.9f) else c.muted,
                    fontSize = 9.sp, maxLines = 1,
                )
            }
        }
    }
}
