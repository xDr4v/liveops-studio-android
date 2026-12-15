@file:OptIn(ExperimentalLayoutApi::class)

package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.BetaCode
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.EmptyNote
import com.alots.liveops.ui.components.Pill
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.components.SwitchRow
import com.alots.liveops.ui.theme.Palette

@Composable
fun BetaScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    LaunchedEffect(Unit) { vm.loadBeta() }
    var cfg by remember(vm.betaConfig) { mutableStateOf(vm.betaConfig) }
    var full by remember(vm.betaConfig) { mutableStateOf(if (vm.betaConfig.fullSizeMB == 0.0) "" else vm.betaConfig.fullSizeMB.toString()) }
    var patch by remember(vm.betaConfig) { mutableStateOf(if (vm.betaConfig.patchSizeMB == 0.0) "" else vm.betaConfig.patchSizeMB.toString()) }
    var tester by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var lockDevice by remember { mutableStateOf(true) }
    var filter by rememberSaveable { mutableStateOf("current") }

    val codes = vm.betaCodes.filter {
        when (filter) {
            "current" -> it.releaseId == vm.betaConfig.releaseId
            "leaks" -> it.leakSuspected || it.leakAttempts > 0
            else -> true
        }
    }

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            StudioCard(title = "Beta round", subtitle = if (vm.betaConfig.enabled) "LIVE · ${vm.betaConfig.releaseId}" else "Not running", trailing = {
                Pill("🦕 ${vm.dinoGifted}/${vm.dinoLimit}", Palette.Brass300.copy(alpha = 0.4f), Palette.Brass700)
            }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwitchRow("Beta channel enabled", cfg.enabled, { cfg = cfg.copy(enabled = it) }, "Testers with a valid code see the beta build in the launcher.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioField(cfg.releaseId, { cfg = cfg.copy(releaseId = it) }, "Round ID", monospace = true, modifier = Modifier.weight(1f))
                        StudioField(cfg.version, { cfg = cfg.copy(version = it) }, "Version", monospace = true, modifier = Modifier.weight(1f))
                    }
                    StudioField(cfg.downloadUrl, { cfg = cfg.copy(downloadUrl = it) }, "Beta download URL", keyboardType = KeyboardType.Uri, monospace = true)
                    StudioField(cfg.patchUrl, { cfg = cfg.copy(patchUrl = it) }, "Beta patch URL", keyboardType = KeyboardType.Uri, monospace = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioField(full, { full = it }, "Full MB", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                        StudioField(patch, { patch = it }, "Patch MB", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                    }
                    StudioField(cfg.releaseNotes, { cfg = cfg.copy(releaseNotes = it) }, "Beta notes", singleLine = false, minLines = 3)
                    SwitchRow("Co-op in beta", cfg.coopEnabled, { cfg = cfg.copy(coopEnabled = it) })
                    SwitchRow("Launcher mystery teaser", cfg.teaserEnabled, { cfg = cfg.copy(teaserEnabled = it) }, "Shown to everyone without a beta code.")
                    if (cfg.teaserEnabled) {
                        StudioField(cfg.teaserTitle, { cfg = cfg.copy(teaserTitle = it) }, "Teaser title")
                        StudioField(cfg.teaserMessage, { cfg = cfg.copy(teaserMessage = it) }, "Teaser message", singleLine = false, minLines = 2)
                    }
                    StudioButton("Save beta config", {
                        val out = cfg.copy(fullSizeMB = full.toDoubleOrNull() ?: 0.0, patchSizeMB = patch.toDoubleOrNull() ?: 0.0)
                        ask(ActionRequest("Save beta round ${out.releaseId}?", if (out.enabled) "Testers will be offered v${out.version} right away." else "The beta channel stays off.", "Save") { vm.saveBetaConfig(out) })
                    }, kind = BtnKind.Brass, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            StudioCard(title = "Generate tester code", subtitle = "Per-tester codes, optionally locked to one PC") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioField(tester, { tester = it }, "Tester name or handle")
                    StudioField(notes, { notes = it }, "Notes (optional)")
                    SwitchRow("Lock to first device", lockDevice, { lockDevice = it }, "Using it on a second PC flags a leak.")
                    StudioButton("Generate code", {
                        vm.generateBetaCode(tester.trim(), notes.trim(), lockDevice)
                        tester = ""; notes = ""
                    }, enabled = tester.isNotBlank(), modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("current" to "This round", "all" to "All", "leaks" to "⚠ Leaks").forEachIndexed { i, (k, label) ->
                    SegmentedButton(
                        selected = filter == k, onClick = { filter = k }, shape = SegmentedButtonDefaults.itemShape(i, 3),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = Palette.Forest700, activeContentColor = Color.White,
                            inactiveContainerColor = Palette.Elevated, inactiveContentColor = Palette.Ink700,
                            activeBorderColor = Palette.Forest700, inactiveBorderColor = Palette.BorderStrong,
                        ),
                    ) { Text(label) }
                }
            }
        }

        if (codes.isEmpty()) item { EmptyNote("No codes for this filter.") }
        items(codes, key = { it.code }) { c -> BetaCodeCard(vm, ask, c) }
    }
}

@Composable
private fun BetaCodeCard(vm: AppViewModel, ask: AskAction, c: BetaCode) {
    val clipboard = LocalClipboardManager.current
    val leak = c.leakSuspected || c.leakAttempts > 0
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (leak) Palette.Crimson600.copy(alpha = 0.06f) else Palette.Card)
            .border(1.dp, if (leak) Palette.Crimson600.copy(alpha = 0.5f) else Palette.Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.code, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Palette.Ink900, modifier = Modifier.weight(1f))
            when {
                c.revoked -> Pill("REVOKED", Palette.Crimson600.copy(alpha = 0.12f), Palette.Crimson700)
                leak -> Pill("⚠ LEAK ×${c.leakAttempts}", Palette.Crimson600, Color.White)
                c.redeemedAt.isNotBlank() -> Pill("REDEEMED", Palette.Emerald500.copy(alpha = 0.15f), Palette.Emerald500)
                else -> Pill("UNUSED", Palette.Sunken, Palette.Ink500)
            }
        }
        Text("${c.testerName} · ${c.releaseId}${if (c.notes.isNotBlank()) " · ${c.notes}" else ""}", fontSize = 12.5.sp, color = Palette.Ink700)
        Text(
            listOfNotNull(
                c.machineName.ifBlank { null }?.let { "PC $it" },
                if (c.redeemCount > 0) "${c.redeemCount} redeems" else null,
                c.lastSeenAt.ifBlank { null }?.let { "seen ${it.take(10)}" },
            ).joinToString(" · ").ifBlank { "created ${c.createdAt.take(10)}" },
            fontSize = 11.sp, color = Palette.Ink400, fontFamily = FontFamily.Monospace,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioButton("Copy", {
                clipboard.setText(AnnotatedString(c.code))
                vm.notify("Copied ${c.code}")
            }, kind = BtnKind.Ghost, small = true)
            if (c.revoked) StudioButton("Restore", { vm.betaCodeAction(c.code, "restore") }, kind = BtnKind.Ghost, small = true)
            else StudioButton("Revoke", {
                ask(ActionRequest("Revoke ${c.code}?", "${c.testerName} loses beta access immediately.", "Revoke", danger = true) { vm.betaCodeAction(c.code, "revoke") })
            }, kind = BtnKind.Ghost, small = true)
            if (c.machineId.isNotBlank() || leak) StudioButton("Unlock device", { vm.betaCodeAction(c.code, "unlock") }, kind = BtnKind.Ghost, small = true)
            StudioButton("Delete", {
                ask(ActionRequest("Delete ${c.code}?", "Removes the code and its history permanently.", "Delete", danger = true) { vm.betaCodeAction(c.code, "delete") })
            }, kind = BtnKind.Danger, small = true)
        }
    }
}
