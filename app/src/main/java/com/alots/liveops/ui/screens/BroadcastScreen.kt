@file:OptIn(ExperimentalLayoutApi::class)

package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.Broadcast
import com.alots.liveops.model.CAT_THEMES
import com.alots.liveops.model.PRESETS
import com.alots.liveops.model.SOUNDS
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.DropdownField
import com.alots.liveops.ui.components.Pill
import com.alots.liveops.ui.components.SliderRow
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.components.SwitchRow
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

@Composable
fun BroadcastScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    var category by rememberSaveable { mutableStateOf("announcement") }
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var sender by rememberSaveable { mutableStateOf("Forest Bookshop Dispatch") }
    var duration by rememberSaveable { mutableStateOf(18f) }
    var sound by rememberSaveable { mutableStateOf("chime") }
    var remindSave by rememberSaveable { mutableStateOf(false) }
    var butterflies by rememberSaveable { mutableStateOf(true) }
    var pinned by rememberSaveable { mutableStateOf(false) }

    fun loadInto(b: Broadcast) {
        category = b.category; title = b.title; message = b.message; sender = b.sender
        duration = b.durationSeconds.toFloat(); sound = b.sound; remindSave = b.remindSave
        butterflies = b.butterflies; pinned = b.pinned
    }

    val draft = Broadcast(category, title, message, sender, duration.toInt(), remindSave, butterflies, sound, pinned)
    val active = vm.broadcast

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            StudioCard(title = "Live status") {
                if (active?.active == true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill("ON AIR", Palette.Amber500, Palette.Ink900)
                        Spacer(Modifier.width(8.dp))
                        Text(active.title.ifBlank { active.message }, fontWeight = FontWeight.Bold, color = Palette.Ink900, modifier = Modifier.weight(1f))
                    }
                    Text("Sent ${active.sentAt.take(16).replace('T', ' ')} UTC · ${active.sender}", fontSize = 12.sp, color = Palette.Ink500)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioButton("Reuse", { loadInto(active) }, kind = BtnKind.Ghost, small = true)
                        StudioButton("Dismiss for everyone", {
                            ask(ActionRequest("Dismiss live broadcast?", "Removes it from every player's screen.", "Dismiss", danger = true) { vm.clearBroadcast() })
                        }, kind = BtnKind.Danger, small = true)
                    }
                } else {
                    Text("No active broadcast.", color = Palette.Ink500, fontSize = 13.sp)
                }
            }
        }

        item {
            StudioCard(title = "Templates", subtitle = "Tap to load, then tweak before sending") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESETS.forEach { p -> StudioButton(p.label, { loadInto(p.broadcast) }, kind = BtnKind.Ghost, small = true) }
                }
            }
        }

        item { BroadcastPreview(draft) }

        item {
            StudioCard(title = "Compose dispatch") {
                Text("MOOD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Palette.Ink500, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CAT_THEMES.forEach { (key, t) ->
                        val sel = key == category
                        Text(
                            t.label,
                            fontSize = 11.5.sp, fontWeight = FontWeight.Bold,
                            color = if (sel) Color(t.bg).copy(alpha = 1f) else Palette.Ink700,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (sel) Color(t.accent) else Palette.Elevated)
                                .border(1.dp, if (sel) Color(t.border) else Palette.BorderStrong, RoundedCornerShape(50))
                                .clickable { category = key }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioField(title, { title = it }, "Headline")
                    StudioField(message, { message = it }, "Message", singleLine = false, minLines = 3)
                    StudioField(sender, { sender = it }, "Signed by")
                    DropdownField("Audio chime", SOUNDS, sound, { sound = it })
                    SliderRow(
                        "On-screen duration", duration, 0f..60f, steps = 19,
                        display = if (duration.toInt() == 0) "until dismissed" else "${duration.toInt()} s",
                    ) { duration = (Math.round(it / 3f) * 3).toFloat() }
                    SwitchRow("Remind players to save", remindSave, { remindSave = it })
                    SwitchRow("Butterflies", butterflies, { butterflies = it })
                    SwitchRow("Pin until dismissed", pinned, { pinned = it })
                }
                Spacer(Modifier.height(12.dp))
                StudioButton(
                    "Send to all online players",
                    {
                        ask(ActionRequest("Send this broadcast?", "\"${title.ifBlank { message.take(60) }}\" goes live for every online librarian.", "Send broadcast") { vm.sendBroadcast(draft) })
                    },
                    kind = BtnKind.Brass,
                    enabled = title.isNotBlank() || message.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Vista previa con los colores de CAT_THEMES (Forest-Glass HUD card). */
@Composable
private fun BroadcastPreview(b: Broadcast) {
    val t = CAT_THEMES[b.category] ?: CAT_THEMES.getValue("announcement")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(t.bg))
            .border(1.5.dp, Color(t.border), RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(t.label, Color(t.accent), Color(t.bg).copy(alpha = 1f))
            Spacer(Modifier.weight(1f))
            Text(
                listOfNotNull(
                    if (b.butterflies) "🦋" else null,
                    if (b.pinned) "📌" else null,
                    if (b.remindSave) "💾" else null,
                    if (b.sound == "silent") "🔇" else "🔔",
                ).joinToString(" "),
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(b.title.ifBlank { "Your headline" }, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, color = Color(t.accent))
        Spacer(Modifier.height(4.dp))
        Text(b.message.ifBlank { "Your message appears here, styled like the in-game HUD card." }, fontFamily = Fredoka, fontSize = 15.sp, color = Color.White.copy(alpha = 0.92f))
        if (b.remindSave) {
            Spacer(Modifier.height(8.dp))
            Text("💾 Remember to save your bookshop!", fontFamily = Fredoka, fontSize = 13.sp, color = Color(t.accent))
        }
        Spacer(Modifier.height(8.dp))
        Text("— ${b.sender.ifBlank { "Forest Bookshop Dispatch" }}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
    }
}
