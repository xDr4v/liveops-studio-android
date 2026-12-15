package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.CloudSave
import com.alots.liveops.model.ReleaseManifest
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.EmptyNote
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.components.SwitchRow
import com.alots.liveops.ui.theme.Palette

private fun Double.mb(): String = if (this == 0.0) "" else if (this % 1.0 == 0.0) toInt().toString() else toString()

@Composable
fun ReleasesScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    var m by remember(vm.release) { mutableStateOf(vm.release) }
    var full by remember(vm.release) { mutableStateOf(vm.release.fullSizeMB.mb()) }
    var patch by remember(vm.release) { mutableStateOf(vm.release.patchSizeMB.mb()) }
    var code by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.loadCloudSaves() }

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            StudioCard(
                title = "Auto-Updater manifest",
                subtitle = "Live: v${vm.release.version.ifBlank { "—" }} · updated ${vm.releaseUpdatedAt?.take(10) ?: "—"}",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioButton("⤓ Import latest GitHub release", {
                        vm.importGithubLatest { r ->
                            m = r; full = r.fullSizeMB.mb(); patch = r.patchSizeMB.mb()
                        }
                    }, kind = BtnKind.Ghost, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioField(m.version, { m = m.copy(version = it) }, "Version", monospace = true, modifier = Modifier.weight(1f))
                        StudioField(m.publishedAt, { m = m.copy(publishedAt = it) }, "Published (YYYY-MM-DD)", monospace = true, modifier = Modifier.weight(1f))
                    }
                    StudioField(m.downloadUrl, { m = m.copy(downloadUrl = it) }, "Full download URL (.zip)", keyboardType = KeyboardType.Uri, monospace = true)
                    StudioField(m.patchUrl, { m = m.copy(patchUrl = it) }, "Patch URL (optional)", keyboardType = KeyboardType.Uri, monospace = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioField(full, { full = it }, "Full size MB", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                        StudioField(patch, { patch = it }, "Patch size MB", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                    }
                    StudioField(m.releaseNotes, { m = m.copy(releaseNotes = it) }, "Release notes", singleLine = false, minLines = 4)
                    SwitchRow("Mandatory update", m.mandatory, { m = m.copy(mandatory = it) }, "Players must update before playing online.")
                    StudioButton("Publish release", {
                        val toPublish: ReleaseManifest = m.copy(fullSizeMB = full.toDoubleOrNull() ?: 0.0, patchSizeMB = patch.toDoubleOrNull() ?: 0.0)
                        ask(ActionRequest("Publish v${toPublish.version}?", "Every launcher will offer this build${if (toPublish.mandatory) " as a MANDATORY update" else ""}.", "Publish") { vm.publishRelease(toPublish) })
                    }, kind = BtnKind.Brass, enabled = m.version.isNotBlank(), modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            StudioCard(title = "Cloud Saves Inspector", subtitle = "Supabase cloud_saves · COZY-XXXX-XXXX", trailing = {
                StudioButton("Reload", { vm.loadCloudSaves() }, kind = BtnKind.Ghost, small = true)
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StudioField(code, { code = it.uppercase() }, "Sync code", monospace = true, placeholder = "COZY-XXXX-XXXX", modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    StudioButton("Open", { vm.inspectCloudSave(code) }, small = true, enabled = code.isNotBlank())
                }
                vm.cloudSavesNotice?.let { EmptyNote(it) }
                if (vm.cloudSaves.isEmpty() && vm.cloudSavesNotice == null) EmptyNote("No cloud saves yet.")
                vm.cloudSaves.forEach { s -> CloudSaveRow(s) { vm.inspectCloudSave(s.syncCode) } }
            }
        }
    }

    vm.inspectedSave?.let { s -> CloudSaveDialog(s) { vm.inspectedSave = null } }
}

@Composable
private fun CloudSaveRow(s: CloudSave, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(s.syncCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = Palette.Ink900)
            Text("Day ${s.shopDay} · Lv.${s.shopLevel} · ${"%,d".format(s.coins)}c", fontSize = 12.sp, color = Palette.Ink500)
        }
        Text(s.updatedAt.take(16).replace('T', ' '), fontSize = 11.sp, color = Palette.Ink400, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun CloudSaveDialog(s: CloudSave, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        title = { Text(s.syncCode, style = MaterialTheme.typography.titleLarge, color = Palette.Ink900) },
        text = {
            Column {
                Text("Day ${s.shopDay} · Lv.${s.shopLevel} · ${"%,d".format(s.coins)}c · ${s.updatedAt.take(16).replace('T', ' ')}", fontSize = 12.5.sp, color = Palette.Ink500)
                Spacer(Modifier.width(8.dp))
                SelectionContainer {
                    Text(
                        s.saveJson ?: "(no snapshot)",
                        fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Palette.Ink900,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .heightIn(max = 380.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Palette.Sunken)
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = Palette.Forest700) } },
    )
}
