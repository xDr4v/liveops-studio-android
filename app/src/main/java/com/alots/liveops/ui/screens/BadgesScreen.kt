@file:OptIn(ExperimentalLayoutApi::class)

package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.csvToList
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.EmptyNote
import com.alots.liveops.ui.components.RoleBadge
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

private data class Tier(val field: String, val role: String, val label: String)

private val TIERS = listOf(
    Tier("devNames", "Dev", "Gold ✦ DEV ✦"),
    Tier("staffNames", "Staff", "Emerald ✦ STAFF"),
    Tier("helperNames", "Helper", "Sky ✦ HELPER"),
    Tier("streamerNames", "Streamer", "Violet ✦ STREAMER"),
)

@Composable
fun BadgesScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    val c = vm.liveConfig
    // Copia editable local; se publica con /api/badges sin tocar el resto del live_config.
    var lists by remember(c.devNames, c.staffNames, c.helperNames, c.streamerNames) {
        mutableStateOf(
            mapOf(
                "devNames" to csvToList(c.devNames),
                "staffNames" to csvToList(c.staffNames),
                "helperNames" to csvToList(c.helperNames),
                "streamerNames" to csvToList(c.streamerNames),
            ),
        )
    }
    var preview by remember { mutableStateOf("Vlad") }
    LaunchedEffect(Unit) { vm.loadNameLocks() }

    val changed = lists["devNames"] != csvToList(c.devNames) || lists["staffNames"] != csvToList(c.staffNames) ||
        lists["helperNames"] != csvToList(c.helperNames) || lists["streamerNames"] != csvToList(c.streamerNames)

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { NameplatePreview(preview, lists) { preview = it } }

        TIERS.forEach { tier ->
            item(key = tier.field) {
                var input by remember { mutableStateOf("") }
                val members = lists[tier.field].orEmpty()
                StudioCard(title = tier.label, subtitle = "${members.size} member${if (members.size == 1) "" else "s"}") {
                    if (members.isEmpty()) EmptyNote("Nobody yet.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        members.forEach { name ->
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Palette.Tint)
                                    .clickable { lists = lists + (tier.field to members - name) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink900)
                                Spacer(Modifier.width(6.dp))
                                Text("✕", fontSize = 12.sp, color = Palette.Crimson600)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudioField(input, { input = it }, "Add display name", modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        StudioButton("Add", {
                            val n = input.trim()
                            if (n.isNotEmpty() && members.none { it.equals(n, true) }) lists = lists + (tier.field to members + n)
                            input = ""
                        }, kind = BtnKind.Ghost, small = true, enabled = input.isNotBlank())
                    }
                }
            }
        }

        item {
            StudioButton(
                "Publish badges live",
                {
                    ask(ActionRequest("Publish team badges?", "Nameplates and join announcements update for every player.", "Publish") {
                        vm.saveBadges(
                            lists["devNames"].orEmpty().joinToString(", "),
                            lists["staffNames"].orEmpty().joinToString(", "),
                            lists["helperNames"].orEmpty().joinToString(", "),
                            lists["streamerNames"].orEmpty().joinToString(", "),
                        )
                    })
                },
                kind = BtnKind.Brass, enabled = changed, modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            StudioCard(title = "Locked player names", subtitle = "Anti-impersonation registry", trailing = {
                StudioButton("Reload", { vm.loadNameLocks() }, kind = BtnKind.Ghost, small = true)
            }) {
                if (vm.nameLocks.isEmpty()) EmptyNote("No locked names.")
                vm.nameLocks.forEach { l ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(l.displayName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.Ink900)
                                Spacer(Modifier.width(6.dp))
                                RoleBadge(l.role)
                            }
                            Text("owner ${l.ownerId.take(14)} · ${l.lockedAt.take(10)}", fontSize = 11.sp, color = Palette.Ink400, fontFamily = FontFamily.Monospace)
                        }
                        StudioButton("Release", {
                            ask(ActionRequest("Release \"${l.displayName}\"?", "Another player will be able to claim this name.", "Release", danger = true) { vm.releaseNameLock(l) })
                        }, kind = BtnKind.Ghost, small = true)
                    }
                }
            }
        }
    }
}

/** Simulador de nameplate 3D / anuncio de ingreso (PlayerBadges.cs). */
@Composable
private fun NameplatePreview(name: String, lists: Map<String, List<String>>, onName: (String) -> Unit) {
    fun inList(f: String) = lists[f].orEmpty().any { val e = it.lowercase(); val n = name.trim().lowercase(); n == e || n.startsWith("$e ") }
    val role = when {
        inList("devNames") || name.trim().equals("vlad", true) -> "Dev"
        inList("staffNames") -> "Staff"
        inList("streamerNames") -> "Streamer"
        inList("helperNames") -> "Helper"
        else -> "None"
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(Palette.Forest800, Palette.Forest950)))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("IN-GAME NAMEPLATE PREVIEW", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Palette.Brass400.copy(alpha = 0.8f), letterSpacing = 1.sp)
        Spacer(Modifier.height(10.dp))
        RoleBadge(role)
        Spacer(Modifier.height(4.dp))
        Text(name.ifBlank { "Librarian" }, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(
            when (role) {
                "Dev" -> "✦ Developer ${name} has entered the bookshop! ✦"
                "Staff" -> "◆ Staff member ${name} joined ◆"
                "Streamer" -> "✦ Streamer ${name} is live in town ✦"
                "Helper" -> "✦ Helper ${name} is here to help ✦"
                else -> "$name joined the shop"
            },
            fontFamily = Fredoka, fontSize = 13.sp, color = Palette.Brass300,
        )
        Spacer(Modifier.height(10.dp))
        StudioField(name, onName, "Try a display name")
    }
}
