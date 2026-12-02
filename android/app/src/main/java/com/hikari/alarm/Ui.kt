package com.hikari.alarm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Huruf berserif (Mincho) untuk aksen Jepang. Jatuh ke font sans bila perangkat tidak punya. */
val Mincho: FontFamily = FontFamily.Serif

/** Angka dengan lebar sama, supaya jam tidak bergeser saat berganti detik. */
fun tnumStyle(size: TextUnit, weight: FontWeight = FontWeight.Bold) = TextStyle(
    fontSize = size,
    fontWeight = weight,
    fontFeatureSettings = "tnum",
    letterSpacing = (-0.5).sp,
)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Hikari.c
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/** Judul bagian: kanji di depan, arti Indonesia di sebelahnya. */
@Composable
fun SectionTitle(jp: String, id: String) {
    val c = Hikari.c
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(jp, color = c.accent, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(id, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp))
    }
}

@Composable
fun Cap(text: String) {
    Text(text.uppercase(), color = Hikari.c.muted, fontSize = 11.sp, letterSpacing = 1.sp)
}

@Composable
fun Muted(text: String, size: TextUnit = 13.sp, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Hikari.c.muted,
        fontSize = size,
        lineHeight = (size.value * 1.45f).sp,
        modifier = modifier,
    )
}

@Composable
fun HButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    compact: Boolean = false,
    onDark: Boolean = false,
    jp: String? = null,
    height: Dp = 50.dp,
) {
    val c = Hikari.c
    val shape = RoundedCornerShape(14.dp)
    val pad = if (compact) PaddingValues(horizontal = 8.dp, vertical = 6.dp) else ButtonDefaults.ContentPadding
    val size = if (compact) 13.sp else 15.sp
    val label: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, fontSize = size, fontWeight = FontWeight.SemiBold)
            if (jp != null) {
                Spacer(Modifier.width(8.dp))
                Text(jp, fontSize = size, fontFamily = Mincho, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = height),
            shape = shape,
            contentPadding = pad,
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentFg),
        ) { label() }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = height),
            shape = shape,
            contentPadding = pad,
            border = BorderStroke(1.dp, if (onDark) Color.White.copy(alpha = 0.28f) else c.line),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (onDark) Color.White.copy(alpha = 0.10f) else c.bg,
                contentColor = when {
                    danger -> c.danger
                    onDark -> c.heroFg
                    else -> c.fg
                },
            ),
        ) { label() }
    }
}

@Composable
fun HSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Hikari.c
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = c.accent,
            checkedBorderColor = c.accent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = c.line,
            uncheckedBorderColor = c.line,
        ),
    )
}

/** Pilihan tunggal berbentuk deretan kotak. Tiap item: teks atas (kanji) dan teks bawah (Indonesia). */
@Composable
fun SegRow(items: List<Pair<String, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val c = Hikari.c
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, item ->
            val on = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(if (on) c.accent else c.bg)
                    .border(1.dp, if (on) c.accent else c.line, shape)
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    item.first,
                    color = if (on) c.accentFg else c.fg,
                    fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                )
                Text(
                    item.second,
                    color = if (on) c.accentFg.copy(alpha = 0.85f) else c.muted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

/** Pola gelombang seigaiha (青海波) dari busur setengah lingkaran bertumpuk. */
@Composable
fun Seigaiha(modifier: Modifier = Modifier, alpha: Float = 0.07f) {
    val color = Hikari.c.heroFg.copy(alpha = alpha)
    Canvas(modifier) {
        val r = 34.dp.toPx()
        val stroke = Stroke(width = 1.dp.toPx())
        var y = size.height + r
        var row = 0
        while (y > -r) {
            var x = -r + if (row % 2 == 0) 0f else r
            while (x < size.width + r) {
                for (k in 1..3) {
                    val rr = r * k / 3f
                    drawArc(
                        color = color,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(x - rr, y - rr),
                        size = Size(rr * 2, rr * 2),
                        style = stroke,
                    )
                }
                x += r * 2
            }
            y -= r * 0.5f
            row++
        }
    }
}

/** Lingkaran merah dengan kanji 光 (cahaya), seperti matahari di bendera Jepang. */
@Composable
fun SunBadge(modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val c = Hikari.c
    Box(modifier.size(size).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
        Text("光", color = c.accentFg, fontFamily = Mincho, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.5f).sp)
    }
}
