package com.hikari.alarm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.line, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
fun H2(text: String) {
    Text(text, color = Hikari.c.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
    height: Dp = 48.dp,
) {
    val c = Hikari.c
    val shape = RoundedCornerShape(10.dp)
    val pad = if (compact) PaddingValues(horizontal = 8.dp, vertical = 6.dp) else ButtonDefaults.ContentPadding
    val size = if (compact) 13.sp else 15.sp
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = height),
            shape = shape,
            contentPadding = pad,
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentFg),
        ) { Text(text, fontSize = size, fontWeight = FontWeight.SemiBold) }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = height),
            shape = shape,
            contentPadding = pad,
            border = BorderStroke(1.dp, c.line),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = c.bg,
                contentColor = if (danger) c.danger else c.fg,
            ),
        ) { Text(text, fontSize = size, fontWeight = FontWeight.SemiBold) }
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
