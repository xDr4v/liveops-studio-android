package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.LiveConfig
import com.alots.liveops.model.MOTD_STYLES
import com.alots.liveops.model.effectiveEconomy
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.DropdownField
import com.alots.liveops.ui.components.Pill
import com.alots.liveops.ui.components.SliderRow
import com.alots.liveops.ui.components.StatLine
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.components.SwitchRow
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette
import kotlin.math.roundToInt

private data class Festival(val emoji: String, val name: String, val effect: String, val get: (LiveConfig) -> Boolean, val set: (LiveConfig, Boolean) -> LiveConfig)

private val FESTIVALS = listOf(
    Festival("🌧️", "Rainy Readers Festival", "+33% visitor footfall & +25% queue patience", { it.eventRainyReaders }, { c, v -> c.copy(eventRainyReaders = v) }),
    Festival("🔖", "Golden Bookmark Week", "2.0x sale XP & +15% generous tip chance", { it.eventGoldenBookmark }, { c, v -> c.copy(eventGoldenBookmark = v) }),
    Festival("🍵", "Cozy Tea & Story Night", "+15% price tolerance & +25% reputation gain", { it.eventCozyTeaNight }, { c, v -> c.copy(eventCozyTeaNight = v) }),
    Festival("✨", "Gilded Collector's Fair", "+35% rare edition value & +25% reader budgets", { it.eventGildedFair }, { c, v -> c.copy(eventGildedFair = v) }),
)

private fun snap(v: Float, step: Float): Double = ((v / step).roundToInt() * step).toDouble()

@Composable
fun EventsScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    val c = vm.liveConfig
    val econ = c.effectiveEconomy()

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (vm.isDirty) item { DirtyBanner(vm) }

        item {
            StudioCard(title = "Master Live-Ops switch") {
                SwitchRow(
                    if (c.liveopsEnabled) "Live-Ops active" else "Live-Ops paused",
                    c.liveopsEnabled,
                    { v -> vm.updateDraft { it.copy(liveopsEnabled = v) } },
                    "When paused, festivals, multipliers and MOTD stop applying in-game.",
                )
            }
        }

        item { MotdPreview(vm) }

        item {
            StudioCard(title = "Message of the Day", subtitle = "Title screen, HUD and website banner") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwitchRow("Show MOTD", c.motdEnabled, { v -> vm.updateDraft { it.copy(motdEnabled = v) } })
                    StudioField(c.motdTitle, { v -> vm.updateDraft { it.copy(motdTitle = v) } }, "Headline")
                    StudioField(c.motdMessage, { v -> vm.updateDraft { it.copy(motdMessage = v) } }, "Message", singleLine = false, minLines = 3)
                    DropdownField("Banner style", MOTD_STYLES, c.motdStyle, { v -> vm.updateDraft { it.copy(motdStyle = v) } })
                }
            }
        }

        item {
            StudioCard(title = "Seasonal Woodland Festivals", subtitle = "Stackable — they compound with the global multipliers") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioField(c.customEventName, { v -> vm.updateDraft { it.copy(customEventName = v) } }, "Custom festival title (HUD pill, optional)")
                    FESTIVALS.forEach { f ->
                        val on = f.get(c)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (on) Palette.Brass300.copy(alpha = 0.35f) else Palette.Elevated)
                                .border(1.dp, if (on) Palette.Brass500 else Palette.Border, RoundedCornerShape(14.dp))
                                .clickable { vm.updateDraft { f.set(it, !on) } }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(f.emoji, fontSize = 24.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.name, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Palette.Ink900)
                                Text(f.effect, fontSize = 12.sp, color = Palette.Ink500)
                            }
                            if (on) Pill("ON", Palette.Forest700, Palette.Brass300) else Pill("OFF", Palette.Sunken, Palette.Ink500, Palette.Border)
                        }
                    }
                }
            }
        }

        item {
            StudioCard(title = "Global economy multipliers", subtitle = "Fine-tune base scalars", trailing = {
                StudioButton("Reset", {
                    vm.updateDraft { it.copy(globalPriceMultiplier = 1.0, globalXpMultiplier = 1.0, globalFootfallMultiplier = 1.0, globalTipChanceBonus = 0.0) }
                }, kind = BtnKind.Ghost, small = true)
            }) {
                SliderRow("Shelf prices", c.globalPriceMultiplier.toFloat(), 0.5f..3f, 49, "%.2fx".format(c.globalPriceMultiplier)) { v ->
                    vm.updateDraft { it.copy(globalPriceMultiplier = snap(v, 0.05f)) }
                }
                SliderRow("Sale XP", c.globalXpMultiplier.toFloat(), 0.5f..4f, 34, "%.1fx".format(c.globalXpMultiplier)) { v ->
                    vm.updateDraft { it.copy(globalXpMultiplier = snap(v, 0.1f)) }
                }
                SliderRow("Visitor footfall", c.globalFootfallMultiplier.toFloat(), 0.5f..3f, 49, "%.2fx".format(c.globalFootfallMultiplier)) { v ->
                    vm.updateDraft { it.copy(globalFootfallMultiplier = snap(v, 0.05f)) }
                }
                SliderRow("Tip chance bonus", c.globalTipChanceBonus.toFloat(), 0f..0.5f, 9, "+${(c.globalTipChanceBonus * 100).roundToInt()}%") { v ->
                    vm.updateDraft { it.copy(globalTipChanceBonus = snap(v, 0.05f)) }
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Palette.Tint)
                        .padding(12.dp),
                ) {
                    Text("EFFECTIVE (GLOBAL × FESTIVALS)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Palette.Ink500, letterSpacing = 1.sp)
                    StatLine("Shelf prices", "%.2fx".format(econ.price))
                    StatLine("Rare editions", "%.2fx".format(econ.rare))
                    StatLine("Sale XP", "%.1fx".format(econ.xp))
                    StatLine("Tip chance", "+${econ.tipBonusPct}%")
                }
            }
        }

        item {
            StudioButton(
                "Publish events & economy live",
                {
                    ask(ActionRequest("Publish to all players?", "MOTD, festivals and multipliers apply live to every client within seconds.", "Publish live") {
                        vm.pushLiveConfig("Events & economy")
                    })
                },
                kind = BtnKind.Brass,
                enabled = vm.isDirty,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
        }
    }
}
