@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.PRESETS
import com.alots.liveops.model.effectiveEconomy
import com.alots.liveops.model.resolveRole
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.EmptyNote
import com.alots.liveops.ui.components.KpiCard
import com.alots.liveops.ui.components.Pill
import com.alots.liveops.ui.components.RoleBadge
import com.alots.liveops.ui.components.StatLine
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

@Composable
fun OverviewScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues, go: (Screen) -> Unit) {
    val cfg = vm.liveConfig
    val econ = cfg.effectiveEconomy()
    val rooms = vm.onlinePlayers.filter { it.isCoop && it.joinCode.isNotBlank() }.groupBy { it.joinCode }
    val bc = vm.broadcast

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (vm.isDirty) item { DirtyBanner(vm) }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        "Online now", "${vm.onlinePlayers.size}",
                        "${rooms.size} Co-op room${if (rooms.size == 1) "" else "s"} · ${vm.recentPlayers.size} seen recently",
                        Modifier.weight(1f).clickable { go(Screen.Players) }, live = vm.onlinePlayers.isNotEmpty(),
                    )
                    KpiCard(
                        "Live broadcast",
                        if (bc?.active == true) "LIVE" else "None",
                        if (bc?.active == true) bc.title.ifBlank { bc.message } else "No active dispatch",
                        Modifier.weight(1f).clickable { go(Screen.Broadcast) }, live = bc?.active == true,
                        accent = if (bc?.active == true) Palette.Amber600 else Palette.Forest700,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        "Seasonal modifiers", econ.label, econ.sub,
                        Modifier.weight(1f).clickable { go(Screen.Events) }, live = econ.anyModifier, accent = Palette.Brass700,
                    )
                    KpiCard(
                        "Published release", "v${vm.release.version.ifBlank { "—" }}",
                        listOfNotNull(vm.release.publishedAt.ifBlank { null }, if (vm.release.mandatory) "mandatory" else "optional").joinToString(" · "),
                        Modifier.weight(1f).clickable { go(Screen.Releases) },
                    )
                }
            }
        }

        item { MotdPreview(vm) }

        item {
            StudioCard(title = "Effective economy", subtitle = "Global × festivals, as players see it") {
                StatLine("Shelf prices", "%.2fx".format(econ.price))
                StatLine("Rare editions", "%.2fx".format(econ.rare))
                StatLine("Sale XP", "%.1fx".format(econ.xp))
                StatLine("Tip chance bonus", "+${econ.tipBonusPct}%")
                StatLine("Footfall", "%.2fx".format(cfg.globalFootfallMultiplier))
                StatLine("Catalog overrides", "${cfg.bookOverrides.values.count { !it.isEmpty } + cfg.genrePrices.size}")
            }
        }

        item {
            StudioCard(title = "Quick dispatches", subtitle = "One tap, confirmed before sending") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESETS.filter { it.key in setOf("maint5", "maintNow", "maintDone") }.forEach { p ->
                        StudioButton(p.label, {
                            ask(ActionRequest(p.broadcast.title, p.broadcast.message, "Send now") { vm.sendBroadcast(p.broadcast) })
                        }, kind = BtnKind.Ghost, small = true)
                    }
                    if (bc?.active == true) {
                        StudioButton("Dismiss broadcast", {
                            ask(ActionRequest("Dismiss live broadcast?", "Removes \"${bc.title}\" from every player's screen.", "Dismiss", danger = true) { vm.clearBroadcast() })
                        }, kind = BtnKind.Danger, small = true)
                    }
                    val on = cfg.liveopsEnabled
                    StudioButton(if (on) "Pause all Live-Ops" else "Resume Live-Ops", {
                        ask(
                            ActionRequest(
                                if (on) "Pause the master Live-Ops switch?" else "Resume Live-Ops?",
                                if (on) "Festivals, multipliers and MOTD stop applying for every player until you resume." else "Festivals, multipliers and MOTD apply again for every player.",
                                if (on) "Pause & publish" else "Resume & publish",
                                danger = on,
                            ) {
                                vm.updateDraft { it.copy(liveopsEnabled = !on) }
                                vm.pushLiveConfig("Master switch")
                            },
                        )
                    }, kind = if (on) BtnKind.Ghost else BtnKind.Brass, small = true)
                }
            }
        }

        item {
            StudioCard(title = "Librarians online", trailing = {
                Text("See all", color = Palette.Brass700, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable { go(Screen.Players) })
            }) {
                if (vm.onlinePlayers.isEmpty()) EmptyNote("No librarians currently online. Check Players for recently seen visitors.")
                vm.onlinePlayers.take(4).forEach { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.Ink900)
                        Spacer(Modifier.width(6.dp))
                        RoleBadge(if (p.role != "None") p.role else cfg.resolveRole(p.name))
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${p.coopMode}${if (p.joinCode.isNotBlank()) " · ${p.joinCode}" else ""} · Day ${p.day}",
                            fontSize = 11.5.sp, color = Palette.Ink500, fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }

        item {
            StudioCard(title = "Operator activity", subtitle = "Actions taken from this phone in this session") {
                if (vm.activityLog.isEmpty()) EmptyNote("Nothing yet.")
                vm.activityLog.take(12).forEach { Text(it, fontSize = 12.sp, color = Palette.Ink700, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }
    }
}

@Composable
fun DirtyBanner(vm: AppViewModel) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Amber500.copy(alpha = 0.15f))
            .border(1.dp, Palette.Amber500.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Unpublished changes", fontWeight = FontWeight.Bold, color = Palette.Amber600, fontSize = 14.sp)
            Text("Events, economy or catalog edits are only on this phone.", fontSize = 12.sp, color = Palette.Ink700)
        }
        StudioButton("Discard", { vm.discardDraft() }, kind = BtnKind.Ghost, small = true)
        Spacer(Modifier.width(6.dp))
        StudioButton("Publish", { vm.pushLiveConfig() }, kind = BtnKind.Brass, small = true)
    }
}

private fun motdColors(style: String): Pair<Brush, Color> = when (style) {
    "pine" -> Brush.linearGradient(listOf(Color(0xFF1E3B2D), Color(0xFF33664E))) to Color(0xFFBFE3C8)
    "rose" -> Brush.linearGradient(listOf(Color(0xFF6B2E3E), Color(0xFFB8566B))) to Color(0xFFFAD4DC)
    "wisteria" -> Brush.linearGradient(listOf(Color(0xFF2E2448), Color(0xFF6B5499))) to Color(0xFFDCCFF5)
    else -> Brush.linearGradient(listOf(Color(0xFF3A2A14), Color(0xFF8F6219))) to Color(0xFFF7D996)
}

@Composable
fun MotdPreview(vm: AppViewModel) {
    val c = vm.liveConfig
    val visible = c.liveopsEnabled && c.motdEnabled
    val (bg, accent) = motdColors(c.motdStyle)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pill(if (visible) "MOTD · ${c.motdStyle.uppercase()}" else "MOTD HIDDEN", accent.copy(alpha = 0.18f), accent, accent.copy(alpha = 0.5f))
            Spacer(Modifier.weight(1f))
            Text(vm.liveConfigUpdatedAt?.take(16)?.replace('T', ' ') ?: "Synced", fontSize = 11.sp, color = Color.White.copy(alpha = 0.6f))
        }
        Spacer(Modifier.height(10.dp))
        Text(c.motdTitle.ifBlank { "(No headline)" }, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = accent)
        Spacer(Modifier.height(4.dp))
        Text(c.motdMessage.ifBlank { "(No message)" }, fontSize = 13.5.sp, color = Color.White.copy(alpha = 0.88f))
    }
}

// ------------------------------------------------------------------------------------------
// "More": accesos al resto de secciones + sesión
// ------------------------------------------------------------------------------------------

@Composable
fun MoreScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues, go: (Screen) -> Unit) {
    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (vm.isDirty) item { DirtyBanner(vm) }
        item { NavCard(Icons.Filled.MilitaryTech, Screen.Badges, "${listOf(vm.liveConfig.devNames, vm.liveConfig.staffNames, vm.liveConfig.helperNames, vm.liveConfig.streamerNames).sumOf { com.alots.liveops.model.csvToList(it).size }} members") { go(Screen.Badges) } }
        item { NavCard(Icons.AutoMirrored.Filled.MenuBook, Screen.Catalog, "${vm.liveConfig.bookOverrides.size} book · ${vm.liveConfig.genrePrices.size} genre overrides") { go(Screen.Catalog) } }
        item { NavCard(Icons.Filled.RocketLaunch, Screen.Releases, "Live v${vm.release.version.ifBlank { "—" }}") { go(Screen.Releases) } }
        item { NavCard(Icons.Filled.Science, Screen.Beta, if (vm.betaConfig.enabled) "Round ${vm.betaConfig.releaseId} is LIVE" else "No active beta round") { go(Screen.Beta) } }
        item {
            StudioCard(title = "Session & security") {
                StatLine("Panel", vm.api.baseUrl.removePrefix("http://").removePrefix("https://"))
                StatLine("Protection", "Passkey + TOTP + fingerprint")
                StatLine("Auto-lock", "30 s in background")
                StatLine("Last sync", vm.lastSync?.let { java.text.DateFormat.getTimeInstance().format(java.util.Date(it)) } ?: "—")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioButton("Lock now", { vm.lock() }, kind = BtnKind.Ghost, modifier = Modifier.weight(1f))
                    StudioButton("Sign out", {
                        ask(ActionRequest("Sign out of this phone?", "The encrypted session is erased. Next time you'll need your passkey, a 2FA code and your fingerprint.", "Sign out", danger = true) { vm.signOut() })
                    }, kind = BtnKind.Danger, modifier = Modifier.weight(1f))
                }
            }
        }
        item {
            Text(
                "Staff Access & Security (owner telemetry, staff codes, Staff UI pushes) stays on the desktop panel for now.",
                fontSize = 12.sp, color = Palette.Ink500, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun NavCard(icon: ImageVector, screen: Screen, detail: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Palette.Card)
            .border(1.dp, Palette.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Palette.Forest700, Palette.Forest850))),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { Icon(icon, contentDescription = null, tint = Palette.Brass300) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(screen.title, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Palette.Ink900)
            Text(screen.subtitle, fontSize = 12.sp, color = Palette.Ink500)
            Text(detail, fontSize = 12.sp, color = Palette.Brass700, fontWeight = FontWeight.Bold)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Palette.Ink400)
    }
}
