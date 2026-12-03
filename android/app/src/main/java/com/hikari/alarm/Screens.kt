package com.hikari.alarm

import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/* ---------------- navigasi bawah ---------------- */

/** Bar navigasi melayang berbentuk kapsul dengan latar kaca transparan. */
@Composable
fun BottomBar(
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val c = Hikari.c
    val items = listOf("目" to "Alarm", "統" to "Dashboard", "設" to "Setelan")
    val capsule = RoundedCornerShape(50)
    Row(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .clip(capsule)
            .background(c.surface.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), capsule)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, item ->
            val on = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(capsule)
                    .background(if (on) c.accent.copy(alpha = 0.18f) else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    item.first,
                    color = if (on) c.accent else c.muted,
                    fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                )
                Text(
                    item.second,
                    color = if (on) c.fg else c.muted,
                    fontSize = 11.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

/* ---------------- dashboard ---------------- */

@Composable
fun DashboardScreen(alarms: List<Alarm>, history: List<RingEvent>, is24h: Boolean) {
    val c = Hikari.c
    val nowMs = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val week = Stats.lastDays(history, today, 7)
    val weekTotal = week.sumOf { it.second }
    val maxN = maxOf(1, week.maxOf { it.second })
    val streak = Stats.streak(history, today)
    val rate = Stats.onTimeRate(history, nowMs)
    val avg = Stats.avgResponse(history, nowMs)
    val active = alarms.count { it.enabled }
    val upcoming = alarms.filter { it.enabled }.sortedBy { it.nextTrigger(nowMs) }.take(3)
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale("id", "ID")) }

    LazyColumn(
        Modifier.widthIn(max = 560.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("統計", color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 3.sp)
                Text("Dashboard", color = c.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            val shape = RoundedCornerShape(30.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Brush.linearGradient(listOf(c.heroA, c.heroB)))
            ) {
                Seigaiha(Modifier.matchParentSize())
                SunBadge(Modifier.align(Alignment.TopEnd).padding(18.dp), 48.dp)
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        Text("連続", color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Text("Hari beruntun", color = c.heroMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$streak", color = c.heroFg, style = tnumStyle(72.sp))
                        Text(
                            "日", color = c.heroFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 28.sp,
                            modifier = Modifier.padding(start = 6.dp, bottom = 12.dp),
                        )
                    }
                    Text(
                        if (streak > 0) "Alarm dimatikan $streak hari berturut-turut." else "Matikan alarm hari ini untuk memulai rangkaian.",
                        color = c.heroMuted, fontSize = 13.sp,
                    )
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
                        Text("アクティブ · $active alarm aktif", color = c.heroFg, fontSize = 14.sp)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("今週", "Bunyi 7 hari", "$weekTotal", "kali", Modifier.weight(1f))
                    StatTile("達成率", "Tanpa tunda", rate?.let { "$it" } ?: "-", if (rate != null) "%" else "", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile("反応", "Rata-rata respons", avg?.let { "$it" } ?: "-", if (avg != null) "detik" else "", Modifier.weight(1f))
                    StatTile("有効", "Alarm aktif", "$active", "/ ${alarms.size}", Modifier.weight(1f))
                }
            }
        }
        item {
            Panel {
                SectionTitle("週間", "7 hari terakhir")
                Row(
                    Modifier.fillMaxWidth().height(126.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    week.forEach { (d, n) ->
                        val isToday = d == today
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(if (n > 0) "$n" else "", color = c.muted, fontSize = 11.sp)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth(0.62f)
                                    .height(if (n == 0) 4.dp else maxOf(8.dp, (72f * n / maxN).dp))
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            n == 0 -> c.line
                                            isToday -> c.accent
                                            else -> c.accent.copy(alpha = 0.45f)
                                        }
                                    )
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                DAY_JP[d.dayOfWeek.value - 1],
                                color = if (isToday) c.accent else c.muted,
                                fontFamily = Mincho,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp,
                            )
                        }
                    }
                }
                if (weekTotal == 0) Muted("まだ記録がありません。Grafik terisi setelah alarm berbunyi.")
            }
        }
        item {
            Panel {
                SectionTitle("これから", "Akan datang")
                if (upcoming.isEmpty()) {
                    Muted("アラームなし · Belum ada alarm aktif.", 15.sp)
                } else {
                    upcoming.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = c.line)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(formatClock(a.hour, a.minute, is24h), color = c.fg, style = tnumStyle(26.sp))
                                    if (!is24h) {
                                        Text(
                                            ampm(a.hour), color = c.muted, fontFamily = Mincho, fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp, modifier = Modifier.padding(start = 5.dp, bottom = 4.dp),
                                        )
                                    }
                                }
                                Muted(a.label.ifBlank { "Tanpa nama" })
                            }
                            Text(
                                "dalam " + fmtDuration(a.nextTrigger(nowMs) - nowMs),
                                color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        item {
            Panel {
                SectionTitle("履歴", "Riwayat")
                if (history.isEmpty()) {
                    Muted("まだ記録がありません。Riwayat muncul setelah alarm berbunyi.", 15.sp)
                } else {
                    history.take(8).forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = c.line)
                        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(e.ts), zone)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        formatClock(dt.hour, dt.minute, is24h) + if (is24h) "" else " " + ampm(dt.hour),
                                        color = c.fg, style = tnumStyle(18.sp),
                                    )
                                    Muted(DAY_JP[dt.dayOfWeek.value - 1] + "曜日 · " + dt.format(dateFmt))
                                }
                                Muted(e.label.ifBlank { "Tanpa nama" })
                            }
                            ResultChip(e.result)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(jp: String, label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    val c = Hikari.c
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(jp, color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = c.fg, style = tnumStyle(32.sp))
            if (unit.isNotEmpty()) {
                Text(unit, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, bottom = 5.dp))
            }
        }
        Muted(label, 12.sp)
    }
}

@Composable
private fun ResultChip(result: String) {
    val c = Hikari.c
    val (jp, color) = when (result) {
        "stopped" -> "止めた" to c.accent
        "snoozed" -> "スヌーズ" to c.muted
        else -> "逃した" to c.danger
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(jp, color = color, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

/* ---------------- setelan ---------------- */

@Composable
fun SettingsScreen(
    is24h: Boolean,
    onSet24h: (Boolean) -> Unit,
    themeMode: Int,
    onThemeMode: (Int) -> Unit,
    onClearHistory: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = Hikari.c
    var snooze by remember { mutableIntStateOf(AlarmStore.snoozeMinutes(ctx)) }
    var timeout by remember { mutableIntStateOf(AlarmStore.int(ctx, Pref.TIMEOUT, 10)) }
    var fade by remember { mutableIntStateOf(AlarmStore.int(ctx, Pref.FADE, 30)) }
    var defVib by remember { mutableStateOf(AlarmStore.bool(ctx, Pref.DEF_VIBRATE, true)) }
    var defFade by remember { mutableStateOf(AlarmStore.bool(ctx, Pref.DEF_FADE, true)) }
    var defChallenge by remember { mutableStateOf(AlarmStore.str(ctx, Pref.DEF_CHALLENGE) ?: "none") }
    var snoozeLimit by remember { mutableIntStateOf(AlarmStore.snoozeLimit(ctx)) }
    var defSound by remember { mutableStateOf(AlarmStore.str(ctx, Pref.DEF_SOUND_NAME)) }
    var confirm by remember { mutableStateOf(false) }
    var sleepOn by remember { mutableStateOf(AlarmStore.bool(ctx, Pref.SLEEP_ON, false)) }
    var sleepTime by remember { mutableStateOf(AlarmStore.str(ctx, Pref.SLEEP_TIME) ?: "22:30") }
    var pool by remember { mutableStateOf(AlarmStore.pool(ctx)) }
    var morning by remember { mutableStateOf(AlarmStore.bool(ctx, Pref.MORNING_MOTIVE, true)) }
    val poolPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val list = pool.toMutableList()
            uris.forEach { uri ->
                try {
                    ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {
                }
                list.add(uri.toString() to (displayName(ctx, uri) ?: "Nada"))
            }
            AlarmStore.savePool(ctx, list)
            pool = list
        }
    }
    var refresh by remember { mutableIntStateOf(0) }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val notifOk = remember(refresh) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val fsiOk = remember(refresh) { canUseFullScreen(ctx) }
    val exactOk = remember(refresh) {
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }
    val battOk = remember(refresh) {
        ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    }
    val version = remember {
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0" } catch (e: Exception) { "1.0" }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            val name = displayName(ctx, uri) ?: "File suara"
            AlarmStore.putStr(ctx, Pref.DEF_SOUND_URI, uri.toString())
            AlarmStore.putStr(ctx, Pref.DEF_SOUND_NAME, name)
            defSound = name
        }
    }

    val minuteOptions = listOf(5, 10, 15)
    val fadeOptions = listOf(15, 30, 60)

    LazyColumn(
        Modifier.widthIn(max = 560.dp).fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text("設定", color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 3.sp)
                Text("Setelan", color = c.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Panel {
                SectionTitle("表示", "Tampilan")
                Cap("テーマ · Tema")
                SegRow(
                    listOf("自動" to "Ikuti sistem", "明" to "Terang", "暗" to "Gelap"),
                    themeMode.coerceIn(0, 2),
                ) { onThemeMode(it) }
                Cap("表示形式 · Format jam")
                SegRow(
                    listOf("24時間" to "24 jam", "12時間" to "12 jam (午前/午後)"),
                    if (is24h) 0 else 1,
                ) { onSet24h(it == 0) }
            }
        }
        item {
            Panel {
                SectionTitle("目覚まし", "Alarm")
                Cap("スヌーズ · Lama tunda")
                SegRow(
                    minuteOptions.map { "${it}分" to "$it menit" },
                    minuteOptions.indexOf(snooze).coerceAtLeast(0),
                ) {
                    snooze = minuteOptions[it]
                    AlarmStore.setSnoozeMinutes(ctx, snooze)
                }
                Cap("回数 · Batas tunda")
                SegRow(
                    listOf("∞" to "Tanpa batas", "3回" to "3 kali", "5回" to "5 kali"),
                    listOf(0, 3, 5).indexOf(snoozeLimit).coerceAtLeast(0),
                ) {
                    snoozeLimit = listOf(0, 3, 5)[it]
                    AlarmStore.putInt(ctx, Pref.SNOOZE_LIMIT, snoozeLimit)
                }
                Cap("チャレンジ · Tantangan untuk alarm baru")
                SegRow(
                    listOf("なし" to "Tanpa", "タップ" to "Ketuk 10x", "計算" to "Hitung 3"),
                    listOf("none", "tap", "math").indexOf(defChallenge).coerceAtLeast(0),
                ) {
                    defChallenge = listOf("none", "tap", "math")[it]
                    AlarmStore.putStr(ctx, Pref.DEF_CHALLENGE, defChallenge)
                }
                Cap("自動停止 · Berhenti otomatis")
                SegRow(
                    minuteOptions.map { "${it}分" to "$it menit" },
                    minuteOptions.indexOf(timeout).coerceAtLeast(0),
                ) {
                    timeout = minuteOptions[it]
                    AlarmStore.putInt(ctx, Pref.TIMEOUT, timeout)
                }
                Cap("フェードイン · Volume naik penuh dalam")
                SegRow(
                    fadeOptions.map { "${it}秒" to "$it detik" },
                    fadeOptions.indexOf(fade).coerceAtLeast(0),
                ) {
                    fade = fadeOptions[it]
                    AlarmStore.putInt(ctx, Pref.FADE, fade)
                }
            }
        }
        item {
            Panel {
                SectionTitle("初期値", "Bawaan alarm baru")
                SettingSwitch("バイブ", "Getar", defVib) {
                    defVib = it
                    AlarmStore.putBool(ctx, Pref.DEF_VIBRATE, it)
                }
                HorizontalDivider(color = c.line)
                SettingSwitch("フェードイン", "Volume naik perlahan", defFade) {
                    defFade = it
                    AlarmStore.putBool(ctx, Pref.DEF_FADE, it)
                }
                HorizontalDivider(color = c.line)
                Cap("サウンド · Nada")
                Text(defSound ?: "Nada alarm bawaan HP", color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HButton("Pilih file", { picker.launch(arrayOf("audio/*")) }, Modifier.weight(1f), compact = true, jp = "選ぶ")
                    if (defSound != null) {
                        HButton("Bawaan HP", {
                            AlarmStore.putStr(ctx, Pref.DEF_SOUND_URI, null)
                            AlarmStore.putStr(ctx, Pref.DEF_SOUND_NAME, null)
                            defSound = null
                        }, Modifier.weight(1f), compact = true)
                    }
                }
                Muted("Nada ini dipakai untuk alarm baru. Alarm yang sudah ada tidak berubah.")
            }
        }
        item {
            Panel {
                SectionTitle("おやすみ・朝", "Tidur & pagi")
                SettingSwitch("朝", "Motivasi pagi di layar alarm", morning) {
                    morning = it
                    AlarmStore.putBool(ctx, Pref.MORNING_MOTIVE, it)
                }
                SettingSwitch("おやすみ", "Ingatkan waktu tidur", sleepOn) {
                    sleepOn = it
                    AlarmStore.putBool(ctx, Pref.SLEEP_ON, it)
                    SleepReminder.schedule(ctx)
                }
                val presets = listOf("21:30", "22:00", "22:30", "23:00")
                Cap("Jam tidur")
                SegRow(
                    presets.map { it to it.replace(":", ".") },
                    presets.indexOf(sleepTime),
                ) {
                    sleepTime = presets[it]
                    AlarmStore.putStr(ctx, Pref.SLEEP_TIME, sleepTime)
                    SleepReminder.schedule(ctx)
                }
                Muted(SleepReminder.summary(ctx, is24h))
            }
        }
        item {
            Panel {
                SectionTitle("ランダム", "Daftar nada acak")
                Muted("Tambahkan beberapa file suara. Alarm yang memilih Acak dari daftar akan memutar salah satunya.")
                if (pool.isEmpty()) {
                    Muted("Belum ada nada di daftar.")
                } else {
                    pool.forEachIndexed { i, p ->
                        if (i > 0) HorizontalDivider(color = c.line)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                p.second, color = c.fg, fontSize = 15.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            HButton(
                                "Hapus", {
                                    val l = pool.toMutableList().also { it.removeAt(i) }
                                    AlarmStore.savePool(ctx, l)
                                    pool = l
                                },
                                compact = true, danger = true, height = 36.dp,
                            )
                        }
                    }
                }
                HButton("Tambah file", { poolPicker.launch(arrayOf("audio/*")) }, Modifier.fillMaxWidth(), compact = true, jp = "追加")
            }
        }
        item {
            Panel {
                SectionTitle("許可", "Izin dan baterai")
                PermRow("通知", "Notifikasi", notifOk, "Atur") {
                    openSetting(ctx, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                }
                HorizontalDivider(color = c.line)
                if (Build.VERSION.SDK_INT >= 31) {
                    PermRow("アラーム", "Alarm dan pengingat", exactOk, "Atur") {
                        openSetting(ctx, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${ctx.packageName}")))
                    }
                    HorizontalDivider(color = c.line)
                }
                PermRow("全画面", "Layar alarm di lock screen", fsiOk, "Atur") {
                    if (Build.VERSION.SDK_INT >= 34) {
                        openSetting(ctx, Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.parse("package:${ctx.packageName}")))
                    }
                }
                HorizontalDivider(color = c.line)
                PermRow("電池", "Tanpa batas baterai", battOk, "Atur") {
                    openSetting(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${ctx.packageName}")))
                }
                Muted("Kalau alarm tidak bunyi di HP tertentu, izinkan Alarm Hikari berjalan tanpa pembatasan baterai.")
            }
        }
        item {
            Panel {
                SectionTitle("データ", "Data")
                HButton(
                    if (confirm) "Tekan lagi untuk menghapus" else "Hapus riwayat",
                    {
                        if (confirm) {
                            onClearHistory()
                            confirm = false
                        } else {
                            confirm = true
                        }
                    },
                    Modifier.fillMaxWidth(),
                    danger = true,
                    jp = "削除",
                )
                Muted("Hanya menghapus riwayat dan statistik di Dashboard. Alarm tidak ikut terhapus.")
            }
        }
        item {
            Panel {
                SectionTitle("用語集", "Kamus mini")
                GLOSSARY.forEachIndexed { i, t ->
                    if (i > 0) HorizontalDivider(color = c.line)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.jp, color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold,
                            fontSize = 20.sp, modifier = Modifier.width(92.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(t.id, color = c.fg, fontSize = 15.sp)
                            Muted(t.romaji, 12.sp)
                        }
                    }
                }
            }
        }
        item {
            Panel {
                SectionTitle("情報", "Tentang")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SunBadge(size = 44.dp)
                    Column {
                        Text("Alarm Hikari", color = c.fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Muted("Versi $version")
                    }
                }
                Muted("Alarm dengan jam yang kamu atur sendiri dan nada dari file suara milikmu. Aplikasi ini tidak menyertakan suara anime.")
            }
        }
    }
}

@Composable
private fun SettingSwitch(jp: String, title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Hikari.c
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            Text(jp, color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(title, color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
        HSwitch(checked, onChange)
    }
}

/** Buka layar pengaturan sistem. Kalau layarnya tidak ada di perangkat ini, buka info aplikasi. */
private fun openSetting(ctx: Context, intent: Intent) {
    try {
        ctx.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

@Composable
private fun PermRow(jp: String, title: String, ok: Boolean, action: String, onAction: () -> Unit) {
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
            Muted(if (ok) "オン · Diizinkan" else "オフ · Belum diizinkan")
        }
        HButton(action, onAction, compact = true, height = 38.dp)
    }
}
