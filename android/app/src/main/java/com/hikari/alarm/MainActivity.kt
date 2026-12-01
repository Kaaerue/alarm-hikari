package com.hikari.alarm

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.platform.LocalContext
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
        setContent { HikariTheme { AlarmApp() } }
    }
}

private fun canUseFullScreen(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 34 ||
        ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

private fun displayName(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
} catch (e: Exception) {
    null
}

@Composable
fun AlarmApp() {
    val ctx = LocalContext.current
    val c = Hikari.c
    var alarms by remember { mutableStateOf(AlarmStore.all(ctx)) }
    var editing by remember { mutableStateOf<Alarm?>(null) }
    var snoozeMin by remember { mutableIntStateOf(AlarmStore.snoozeMinutes(ctx)) }
    var fsiOk by remember { mutableStateOf(canUseFullScreen(ctx)) }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                alarms = AlarmStore.all(ctx)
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
        contentAlignment = Alignment.TopCenter,
    ) {
        val current = editing
        if (current == null) {
            ListScreen(
                alarms = alarms,
                snoozeMin = snoozeMin,
                fsiOk = fsiOk,
                onNew = {
                    editing = Alarm(id = -1, hour = 6, minute = 0, days = emptySet())
                },
                onEdit = { editing = it },
                onToggle = { a, on ->
                    val u = a.copy(enabled = on, snoozeUntil = 0L)
                    AlarmStore.upsert(ctx, u)
                    Scheduler.schedule(ctx, u)
                    alarms = AlarmStore.all(ctx)
                    if (on) toast(u)
                },
                onSnooze = {
                    snoozeMin = it
                    AlarmStore.setSnoozeMinutes(ctx, it)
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
        } else {
            EditorScreen(
                initial = current,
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
        }
    }
}

@Composable
fun ListScreen(
    alarms: List<Alarm>,
    snoozeMin: Int,
    fsiOk: Boolean,
    onNew: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onSnooze: (Int) -> Unit,
    onOpenFsiSettings: () -> Unit,
) {
    val c = Hikari.c
    LazyColumn(
        Modifier.widthIn(max = 560.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("目覚まし", color = c.accent, fontSize = 12.sp, letterSpacing = 2.sp)
                Text("Alarm Hikari", color = c.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Muted("Atur jam sendiri, lalu pakai file suara anime milikmu sebagai nada alarm.", 15.sp)
            }
        }
        item { ClockBlock(alarms) }
        item { HButton("Alarm baru", onNew, Modifier.fillMaxWidth(), primary = true) }
        if (!fsiOk) {
            item {
                Panel {
                    H2("Izinkan layar alarm di lock screen")
                    Muted("Tanpa izin ini, alarm tetap bunyi tapi layar Matikan/Tunda tidak muncul otomatis saat HP terkunci.")
                    HButton("Buka pengaturan", onOpenFsiSettings, Modifier.fillMaxWidth())
                }
            }
        }
        item {
            Panel {
                H2("Alarm kamu")
                if (alarms.isEmpty()) {
                    Muted("Belum ada alarm. Tekan Alarm baru untuk membuat yang pertama.", 15.sp)
                } else {
                    alarms.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = c.line)
                        AlarmRow(a, onClick = { onEdit(a) }, onToggle = { onToggle(a, it) })
                    }
                }
            }
        }
        item {
            Panel {
                H2("Lama tunda")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { m ->
                        val on = m == snoozeMin
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (on) c.accent else c.bg)
                                .border(1.dp, if (on) c.accent else c.line, RoundedCornerShape(10.dp))
                                .clickable { onSnooze(m) }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$m menit",
                                color = if (on) c.accentFg else c.fg,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
            }
        }
        item {
            Muted(
                "Alarm tetap bunyi walau aplikasi ditutup dan setelah HP restart. Beberapa HP punya penghemat baterai " +
                    "yang mematikan aplikasi di latar belakang. Kalau alarm tidak bunyi, izinkan Alarm Hikari " +
                    "berjalan tanpa pembatasan baterai.",
            )
        }
    }
}

@Composable
private fun AlarmRow(a: Alarm, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val c = Hikari.c
    val meta = buildString {
        append(a.repeatText())
        append(" · ")
        append(
            when {
                !a.enabled -> "Mati"
                a.snoozeUntil > System.currentTimeMillis() -> {
                    val t = Instant.ofEpochMilli(a.snoozeUntil).atZone(ZoneId.systemDefault())
                    "Ditunda sampai " + String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
                }
                else -> dayWord(a.nextTrigger())
            }
        )
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(a.timeText, color = if (a.enabled) c.fg else c.muted, style = tnumStyle(32.sp))
            Text(
                a.label.ifBlank { "Tanpa nama" },
                color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Muted(meta)
        }
        HSwitch(a.enabled, onToggle)
    }
}

@Composable
private fun ClockBlock(alarms: List<Alarm>) {
    val c = Hikari.c
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L - nowMs % 1000L)
        }
    }
    val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault())
    val fmt = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID")) }
    val next = alarms.filter { it.enabled }.minOfOrNull { it.nextTrigger(nowMs) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(String.format(Locale.US, "%02d:%02d", dt.hour, dt.minute), color = c.fg, style = tnumStyle(76.sp))
            Text(
                String.format(Locale.US, ":%02d", dt.second),
                color = c.muted,
                style = tnumStyle(28.sp, FontWeight.Medium),
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
            )
        }
        Muted(dt.format(fmt), 15.sp)
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(c.accentSoft)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
            Spacer(Modifier.width(8.dp))
            Text(
                if (next != null) "Alarm berikutnya dalam ${fmtDuration(next - nowMs)}" else "Belum ada alarm aktif",
                color = c.fg, fontSize = 14.sp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    initial: Alarm,
    onSave: (Alarm) -> Unit,
    onDelete: (() -> Unit)?,
    onCancel: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = Hikari.c
    val tps = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    var label by remember { mutableStateOf(initial.label) }
    var days by remember { mutableStateOf(initial.days) }
    var soundUri by remember { mutableStateOf(initial.soundUri) }
    var soundName by remember { mutableStateOf(initial.soundName) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    var fadeIn by remember { mutableStateOf(initial.fadeIn) }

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
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            if (onDelete == null) "Alarm baru" else "Ubah alarm",
            color = c.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold,
        )

        Panel {
            Cap("Jam")
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimeInput(state = tps)
            }
            Cap("Nama alarm (opsional)")
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(40) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Bangun pagi, kuliah, praktikum", color = c.muted) },
                shape = RoundedCornerShape(10.dp),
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
            Cap("Ulangi")
            DayRow(days) { days = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton("Sekali", { days = emptySet() }, Modifier.weight(1f), compact = true, height = 36.dp)
                HButton("Hari kerja", { days = (1..5).toSet() }, Modifier.weight(1f), compact = true, height = 36.dp)
                HButton("Setiap hari", { days = (1..7).toSet() }, Modifier.weight(1f), compact = true, height = 36.dp)
            }
            Muted("Tanpa hari yang dipilih, alarm berbunyi sekali saja lalu mati.")
        }

        Panel {
            H2("Nada alarm")
            Text(
                soundName ?: "Nada alarm bawaan HP",
                color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HButton("Pilih file suara", { picker.launch(arrayOf("audio/*")) }, Modifier.weight(1f), compact = true)
                HButton(
                    if (preview.playing) "Hentikan" else "Coba bunyikan",
                    { preview.toggle(soundUri) },
                    Modifier.weight(1f),
                    compact = true,
                )
            }
            if (soundUri != null) {
                HButton("Pakai nada bawaan", {
                    preview.stop()
                    soundUri = null
                    soundName = null
                }, Modifier.fillMaxWidth(), compact = true, height = 40.dp)
            }
            Muted("Pakai mp3, wav, ogg, atau m4a yang sudah kamu punya. Volume mengikuti volume alarm di HP. Aplikasi ini tidak menyertakan suara anime.")
        }

        Panel {
            SwitchRow("Getar", "Getar bersamaan dengan suara", vibrate) { vibrate = it }
            HorizontalDivider(color = c.line)
            SwitchRow("Volume naik perlahan", "Mulai pelan, penuh dalam 30 detik", fadeIn) { fadeIn = it }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HButton("Batal", onCancel, Modifier.weight(1f))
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
                    )
                )
            }, Modifier.weight(1f), primary = true)
        }
        if (onDelete != null) {
            HButton("Hapus alarm", onDelete, Modifier.fillMaxWidth(), danger = true)
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Hikari.c
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Muted(sub)
        }
        HSwitch(checked, onChange)
    }
}

@Composable
private fun DayRow(days: Set<Int>, onChange: (Set<Int>) -> Unit) {
    val c = Hikari.c
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DAY_SHORT.forEachIndexed { i, name ->
            val d = i + 1
            val on = d in days
            Box(
                Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(if (on) c.accent else c.bg)
                    .border(1.dp, if (on) c.accent else c.line, CircleShape)
                    .clickable { onChange(if (on) days - d else days + d) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    color = if (on) c.accentFg else c.fg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
