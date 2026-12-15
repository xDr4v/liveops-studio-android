@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.alots.liveops.model.Player
import com.alots.liveops.model.formatAgo
import com.alots.liveops.model.matchesBadgeList
import com.alots.liveops.model.resolveRole
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.EmptyNote
import com.alots.liveops.ui.components.Pill
import com.alots.liveops.ui.components.RoleBadge
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

@Composable
fun PlayersScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    var query by rememberSaveable { mutableStateOf("") }
    var showRecent by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Pair<Player, Boolean>?>(null) }

    val q = query.trim().lowercase()
    fun match(p: Player) = q.isEmpty() || p.name.lowercase().contains(q) || p.playerId.lowercase().contains(q) ||
        p.joinCode.lowercase().contains(q) || p.version.lowercase().contains(q)

    val rooms = vm.onlinePlayers.filter { it.isCoop && it.joinCode.isNotBlank() }.groupBy { it.joinCode }
    val list = (if (showRecent) vm.recentPlayers else vm.onlinePlayers).filter(::match)

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            StudioCard(title = "Active Co-op rooms", subtitle = "Grouped by 6-letter join code", trailing = {
                Pill("${rooms.size}", Palette.Wisteria500.copy(alpha = 0.14f), Color(0xFF543A88), Palette.Wisteria500.copy(alpha = 0.38f))
            }) {
                if (rooms.isEmpty()) EmptyNote("No active multiplayer rooms right now.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rooms.forEach { (code, members) ->
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Palette.Wisteria500.copy(alpha = 0.08f))
                                .border(1.dp, Palette.Wisteria500.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF543A88))
                                Spacer(Modifier.width(10.dp))
                                Text("${members.size}/4", fontSize = 12.sp, color = Palette.Ink500, fontWeight = FontWeight.Bold)
                            }
                            members.forEach { m -> Text("${m.name} · ${m.coopMode} · Day ${m.day}", fontSize = 12.sp, color = Palette.Ink700) }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioField(query, { query = it }, "Search name, ID, room code or version")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showRecent, onClick = { showRecent = false }, shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = segColors(),
                    ) { Text("Online (${vm.onlinePlayers.size})") }
                    SegmentedButton(
                        selected = showRecent, onClick = { showRecent = true }, shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = segColors(),
                    ) { Text("Recently seen (${vm.recentPlayers.size})") }
                }
                if (!showRecent && vm.onlinePlayers.isNotEmpty()) {
                    StudioButton("Message every online player", {
                        ask(
                            ActionRequest(
                                "Toast all players", "Sends a chime & banner to everyone online within ~10 s.", "Send to all",
                                inputLabel = "Message", inputPlaceholder = "Thanks for playing today!",
                            ) { msg -> vm.adminCommand(null, "toast", message = msg, done = "Message sent to all online players") },
                        )
                    }, kind = BtnKind.Ghost, small = true)
                }
            }
        }

        if (list.isEmpty()) {
            item {
                EmptyNote(
                    if (showRecent) "No historical player heartbeats matching your filter."
                    else "No librarians currently online (clients send heartbeats every ~18 s).",
                )
            }
        }
        items(list, key = { it.rowId.ifBlank { it.playerId } }) { p ->
            PlayerCard(vm, p, online = !showRecent) { selected = p to !showRecent }
        }
    }

    selected?.let { (p, online) ->
        PlayerActionsSheet(vm, ask, p, online) { selected = null }
    }
}

@Composable
private fun segColors() = SegmentedButtonDefaults.colors(
    activeContainerColor = Palette.Forest700,
    activeContentColor = Color.White,
    inactiveContainerColor = Palette.Elevated,
    inactiveContentColor = Palette.Ink700,
    activeBorderColor = Palette.Forest700,
    inactiveBorderColor = Palette.BorderStrong,
)

@Composable
private fun PlayerCard(vm: AppViewModel, p: Player, online: Boolean, onClick: () -> Unit) {
    val role = if (p.role != "None") p.role else vm.liveConfig.resolveRole(p.name)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Card)
            .border(1.dp, Palette.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Palette.Forest600, Palette.Forest800))),
            contentAlignment = Alignment.Center,
        ) {
            Text(p.name.trim().take(2).uppercase(), color = Palette.Brass300, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Palette.Ink900)
                RoleBadge(role)
                if (p.channel == "beta") Pill("🧪 BETA${if (p.betaTester.isNotBlank()) " · ${p.betaTester}" else ""}", Color(0x38DAA53A), Color(0xFF9A6211), Color(0x8CDAA53A))
                if (p.isCoop) Pill("CO-OP ${p.coopMode.uppercase()}${if (p.joinCode.isNotBlank()) " · ${p.joinCode}" else ""}", Palette.Wisteria500.copy(alpha = 0.14f), Color(0xFF543A88), Palette.Wisteria500.copy(alpha = 0.38f))
                else Pill("SOLO", Palette.Sunken, Palette.Ink500, Palette.Border)
            }
            Spacer(Modifier.height(4.dp))
            Text("v${p.version} · Day ${p.day} · Lv.${p.level} · ${"%,d".format(p.coins)}c · ${p.state}", fontSize = 12.sp, color = Palette.Ink700)
            Text(
                "ID ${p.playerId} · ${if (online) "active ${p.secondsAgo}s ago" else "last seen ${formatAgo(p.secondsAgo)}"}",
                fontSize = 11.sp, color = Palette.Ink400, fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun PlayerActionsSheet(vm: AppViewModel, ask: AskAction, p: Player, online: Boolean, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cfg = vm.liveConfig
    fun then(block: () -> Unit) = { onDismiss(); block() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Palette.Canvas) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(p.name, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = Palette.Ink900)
            Text("ID ${p.playerId} · v${p.version}", fontSize = 12.sp, color = Palette.Ink500, fontFamily = FontFamily.Monospace)

            Text("BADGES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Palette.Ink500, letterSpacing = 1.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("staffNames" to "Staff", "helperNames" to "Helper", "streamerNames" to "Streamer").forEach { (field, label) ->
                    val csv = when (field) { "staffNames" -> cfg.staffNames; "helperNames" -> cfg.helperNames; else -> cfg.streamerNames }
                    val has = matchesBadgeList(p.name, csv)
                    StudioButton(if (has) "− $label" else "+ $label", then { vm.toggleBadge(p.name, field) }, kind = BtnKind.Ghost, small = true)
                }
            }

            if (online) {
                HorizontalDivider(color = Palette.Border)
                Text("GIFTS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Palette.Ink500, letterSpacing = 1.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioButton("🪙 Coins", then {
                        ask(ActionRequest("Give coins to ${p.name}", "Adds coins directly to ${p.name}'s bookstore (Beta and Live).", "Grant coins", inputLabel = "Coin amount", inputPlaceholder = "500", numeric = true) { v ->
                            val amt = v.toIntOrNull() ?: 0
                            if (amt == 0) vm.notify("Enter a valid coin amount.", true) else vm.giveCoins(p, amt)
                        })
                    }, kind = BtnKind.Ghost, small = true)
                    StudioButton("⭐ XP", then {
                        ask(ActionRequest("Give XP to ${p.name}", "Adds XP to ${p.name}'s bookstore progression.", "Grant XP", inputLabel = "XP amount", inputPlaceholder = "250", numeric = true) { v ->
                            val amt = v.toIntOrNull() ?: 0
                            if (amt <= 0) vm.notify("Enter a positive XP amount.", true) else vm.giveXp(p, amt)
                        })
                    }, kind = BtnKind.Ghost, small = true)
                    StudioButton("🎁 Goodies Box", then {
                        ask(ActionRequest("Gift Dev Goodies Box to ${p.name}?", "Spawns a Keepsake Box with a Dev letter, 250c, 20 paper bags, 20 mixed books, 3 Gilded Rares & 1 Starlight Moonbloom plant.", "🎁 Spawn Goodies Box") { vm.giftGoodies(p) })
                    }, kind = BtnKind.Brass, small = true)
                    StudioButton("🦕 Dino Pack (${vm.dinoGifted}/${vm.dinoLimit})", then {
                        val cap = if (vm.dinoGifted >= vm.dinoLimit) " ⚠️ ${vm.dinoGifted}/${vm.dinoLimit} packs already gifted — confirm to grant another." else " (Limited Edition: ${vm.dinoGifted}/${vm.dinoLimit} gifted so far.)"
                        ask(ActionRequest("Gift the Dino Plushie Pack to ${p.name}?", "Spawns the Velociraptor & Brontosaurus plushie keepsake vault with its handmade letter.$cap", "🦕 Send Dino Pack") { vm.giftDino(p) })
                    }, small = true)
                }

                HorizontalDivider(color = Palette.Border)
                Text("SESSION", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Palette.Ink500, letterSpacing = 1.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioButton("Message", then {
                        ask(ActionRequest("Direct toast to ${p.name}", "Personal chime & banner on ${p.name}'s screen within ~10 s.", "Send toast", inputLabel = "Message text", inputPlaceholder = "Hello from the developer!") { msg ->
                            vm.adminCommand(p, "toast", message = msg, done = "Direct message sent to ${p.name}")
                        })
                    }, kind = BtnKind.Ghost, small = true)
                    StudioButton("Main menu", then {
                        ask(ActionRequest("Send ${p.name} to the main menu?", "Their client returns to the title screen after saving.", "Send to menu") { vm.adminCommand(p, "main_menu", done = "Sent ${p.name} to the main menu") })
                    }, kind = BtnKind.Ghost, small = true)
                    if (p.isCoop) {
                        StudioButton("Drop Co-op", then {
                            ask(ActionRequest("Drop ${p.name} from Co-op?", "Disconnects them from room ${p.joinCode}; they keep playing solo.", "Drop Co-op") { vm.adminCommand(p, "disconnect_coop", done = "Dropped ${p.name} from Co-op") })
                        }, kind = BtnKind.Ghost, small = true)
                    }
                    StudioButton("Kick & save", then {
                        ask(ActionRequest("Save & close session for ${p.name}?", "${p.name}'s client shows a Staff notice, auto-saves locally and exits cleanly.", "Kick & save session", danger = true) {
                            vm.adminCommand(p, "quit", done = "Sent graceful close command to ${p.name}")
                        })
                    }, kind = BtnKind.Danger, small = true)
                }
            } else {
                HorizontalDivider(color = Palette.Border)
                StudioButton("Prune offline record", then {
                    ask(ActionRequest("Prune ${p.name}?", "Deletes the stale heartbeat row player_${p.playerId}.", "Prune", danger = true) { vm.prunePlayer(p) })
                }, kind = BtnKind.Ghost)
            }
        }
    }
}
