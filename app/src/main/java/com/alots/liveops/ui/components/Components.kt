package com.alots.liveops.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

private val CardShape = RoundedCornerShape(16.dp)

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Palette.Card)
            .border(1.dp, Palette.Border, CardShape)
            .padding(16.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Ink900)
                    if (subtitle != null) Text(subtitle, fontSize = 12.5.sp, color = Palette.Ink500)
                }
                trailing?.invoke()
            }
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

@Composable
fun KpiCard(label: String, value: String, sub: String, modifier: Modifier = Modifier, live: Boolean = false, accent: Color = Palette.Forest700) {
    Column(
        modifier
            .clip(CardShape)
            .background(Palette.Card)
            .border(1.dp, Palette.Border, CardShape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (live) Palette.Emerald500 else Palette.Ink400.copy(alpha = 0.5f)),
            )
            Spacer(Modifier.width(6.dp))
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Palette.Ink500, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        Text(value, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, fontSize = 11.5.sp, color = Palette.Ink500, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, border: Color = Color.Transparent, brush: Brush? = null) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .then(if (brush != null) Modifier.background(brush) else Modifier.background(bg))
            .border(1.dp, border, shape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1)
    }
}

@Composable
fun RoleBadge(role: String) {
    when (role) {
        "Dev" -> Pill("★ DEVELOPER ★", Color.Unspecified, Color(0xFF2B1A0E), Color(0xFFA8741A), Brush.linearGradient(listOf(Color(0xFFF6D57A), Color(0xFFDCA33C))))
        "Staff" -> Pill("◆ STAFF TEAM ◆", Color.Unspecified, Color(0xFFF6FFF8), Color(0xFF20492E), Brush.linearGradient(listOf(Color(0xFF488E5E), Color(0xFF2D623F))))
        "Streamer" -> Pill("✦ STREAMER ✦", Color.Unspecified, Color(0xFFFAF5FF), Color(0xFF5B21B6), Brush.linearGradient(listOf(Color(0xFFA855F7), Color(0xFF7C3AED))))
        "Helper" -> Pill("✦ HELPER ✦", Color.Unspecified, Color(0xFFF5FAFF), Color(0xFF2B5078), Brush.linearGradient(listOf(Color(0xFF5D92C9), Color(0xFF3D6B9C))))
    }
}

enum class BtnKind { Primary, Brass, Ghost, Danger }

@Composable
fun StudioButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: BtnKind = BtnKind.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    small: Boolean = false,
) {
    val pad = if (small) PaddingValues(horizontal = 12.dp, vertical = 4.dp) else PaddingValues(horizontal = 18.dp, vertical = 10.dp)
    val fs = if (small) 12.5.sp else 14.5.sp
    val shape = RoundedCornerShape(10.dp)
    val label: @Composable () -> Unit = {
        if (loading) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = LocalContentColorFor(kind))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = fs, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    when (kind) {
        BtnKind.Ghost -> OutlinedButton(
            onClick = onClick, modifier = modifier, enabled = enabled && !loading, shape = shape, contentPadding = pad,
            border = BorderStroke(1.dp, Palette.BorderStrong),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.Ink700, containerColor = Palette.Elevated),
        ) { label() }
        else -> Button(
            onClick = onClick, modifier = modifier, enabled = enabled && !loading, shape = shape, contentPadding = pad,
            colors = ButtonDefaults.buttonColors(
                containerColor = when (kind) {
                    BtnKind.Primary -> Palette.Forest700
                    BtnKind.Brass -> Palette.Brass500
                    else -> Palette.Crimson600
                },
                contentColor = LocalContentColorFor(kind),
                disabledContainerColor = Palette.Sunken,
                disabledContentColor = Palette.Ink400,
            ),
        ) { label() }
    }
}

private fun LocalContentColorFor(kind: BtnKind): Color = when (kind) {
    BtnKind.Brass -> Palette.Ink900
    BtnKind.Ghost -> Palette.Ink700
    else -> Color.White
}

@Composable
fun studioFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Palette.Brass500,
    unfocusedBorderColor = Palette.BorderStrong,
    focusedLabelColor = Palette.Brass700,
    cursorColor = Palette.Forest700,
    focusedContainerColor = Palette.Elevated,
    unfocusedContainerColor = Palette.Elevated,
)

@Composable
fun StudioField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    monospace: Boolean = false,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = Palette.Ink400) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = if (monospace) FontFamily.Monospace else null),
        colors = studioFieldColors(),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, subtitle: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Palette.Ink900)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = Palette.Ink500)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Palette.Forest600,
                checkedThumbColor = Palette.Brass300,
                uncheckedTrackColor = Palette.Sunken,
                uncheckedBorderColor = Palette.BorderStrong,
            ),
        )
    }
}

@Composable
fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, display: String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Palette.Ink700, modifier = Modifier.weight(1f))
            Text(display, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = Palette.Brass700, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Palette.Brass500,
                activeTrackColor = Palette.Forest600,
                inactiveTrackColor = Palette.Sunken,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(label: String, options: Map<String, String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = options[selected] ?: selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = studioFieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (k, v) ->
                DropdownMenuItem(text = { Text(v) }, onClick = { onSelect(k); expanded = false })
            }
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(text, fontSize = 13.sp, color = Palette.Ink500, modifier = Modifier.padding(vertical = 6.dp))
}

/** Confirmación (opcionalmente con un campo de texto), equivalente a openActionModal de la web. */
data class ActionRequest(
    val title: String,
    val desc: String,
    val confirmText: String = "Confirm",
    val inputLabel: String? = null,
    val inputPlaceholder: String = "",
    val numeric: Boolean = false,
    val danger: Boolean = false,
    val onConfirm: (String) -> Unit,
)

@Composable
fun ActionDialog(req: ActionRequest, onDismiss: () -> Unit) {
    var value by remember(req) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        title = { Text(req.title, style = MaterialTheme.typography.titleLarge, color = Palette.Ink900) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(req.desc, fontSize = 14.sp, color = Palette.Ink700)
                if (req.inputLabel != null) {
                    StudioField(
                        value, { value = it }, req.inputLabel,
                        placeholder = req.inputPlaceholder,
                        keyboardType = if (req.numeric) KeyboardType.Number else KeyboardType.Text,
                    )
                }
            }
        },
        confirmButton = {
            StudioButton(
                req.confirmText,
                onClick = { req.onConfirm(value.trim()); onDismiss() },
                kind = if (req.danger) BtnKind.Danger else BtnKind.Primary,
                enabled = req.inputLabel == null || value.isNotBlank(),
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Palette.Ink500) } },
    )
}

@Composable
fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontSize = 13.sp, color = Palette.Ink500, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Palette.Ink900, fontFamily = FontFamily.Monospace)
    }
}
