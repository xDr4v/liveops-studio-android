package com.alots.liveops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.model.BOOK_CATALOG
import com.alots.liveops.model.Book
import com.alots.liveops.model.BookOverride
import com.alots.liveops.model.GENRES
import com.alots.liveops.model.effectiveBook
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.Pill
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioCard
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

@Composable
fun CatalogScreen(vm: AppViewModel, ask: AskAction, pad: PaddingValues) {
    var genre by rememberSaveable { mutableStateOf("ALL") }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Book?>(null) }
    val c = vm.liveConfig

    val q = query.trim().lowercase()
    val books = BOOK_CATALOG.filter { (genre == "ALL" || it.genre == genre) }
        .filter { b -> q.isEmpty() || c.effectiveBook(b).let { e -> e.title.lowercase().contains(q) || e.author.lowercase().contains(q) || b.id.lowercase().contains(q) } }
        .sortedWith(compareBy({ it.genreCode }, { it.volume }))

    LazyColumn(contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (vm.isDirty) item { DirtyBanner(vm) }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { GenreChip("All · ${BOOK_CATALOG.size}", genre == "ALL") { genre = "ALL" } }
                items(GENRES.sortedBy { it.code }) { g ->
                    val ov = c.genrePrices[g.key] != null
                    GenreChip("${g.code} ${g.key}${if (ov) " •" else ""}", genre == g.key) { genre = g.key }
                }
            }
        }

        if (genre != "ALL") {
            val g = GENRES.first { it.key == genre }
            item {
                var price by remember(genre, c.genrePrices[genre]) { mutableStateOf(c.genrePrices[genre]?.toString() ?: "") }
                StudioCard(title = "${g.code} · ${g.label}", subtitle = "Default base market price ${g.base}c") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StudioField(price, { price = it.filter(Char::isDigit) }, "Genre base price override (0 = default)", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        StudioButton("Stage", {
                            val v = price.toIntOrNull() ?: 0
                            vm.updateDraft { cfg -> cfg.copy(genrePrices = if (v > 0) cfg.genrePrices + (genre to v) else cfg.genrePrices - genre) }
                        }, kind = BtnKind.Ghost, small = true)
                    }
                }
            }
        }

        item { StudioField(query, { query = it }, "Search title, author or id") }

        items(books, key = { it.id }) { b -> BookRow(vm, b) { editing = b } }

        item {
            Spacer(Modifier.height(4.dp))
            StudioButton(
                "Push catalog changes live",
                {
                    ask(ActionRequest("Publish catalog?", "Book titles, authors and prices update in every player's shop.", "Publish catalog") { vm.pushLiveConfig("Catalog") })
                },
                kind = BtnKind.Brass, enabled = vm.isDirty, modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    editing?.let { b -> BookEditDialog(vm, b) { editing = null } }
}

@Composable
private fun GenreChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
        color = if (selected) Palette.Ink900 else Palette.Ink700,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Palette.Brass400 else Palette.Elevated)
            .border(1.dp, if (selected) Palette.Brass700 else Palette.BorderStrong, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun BookRow(vm: AppViewModel, b: Book, onClick: () -> Unit) {
    val e = vm.liveConfig.effectiveBook(b)
    val cover = Color(b.coverHex)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.Card)
            .border(1.dp, if (e.modified) Palette.Brass500 else Palette.Border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Lomo del libro con el color de portada
        Box(
            Modifier
                .size(width = 30.dp, height = 46.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Brush.horizontalGradient(listOf(cover, cover.copy(alpha = 0.75f))))
                .border(if (b.rare) 2.dp else 0.dp, if (b.rare) Palette.Brass400 else Color.Transparent, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(b.genreCode, color = Color.White.copy(alpha = 0.85f), fontSize = 9.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(e.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Palette.Ink900, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (b.rare) { Spacer(Modifier.width(6.dp)); Pill("RARE", Palette.Brass300, Palette.Brass700) }
                if (e.modified) { Spacer(Modifier.width(6.dp)); Pill("EDITED", Palette.Amber500.copy(alpha = 0.18f), Palette.Amber600) }
            }
            Text(e.author, fontSize = 12.sp, color = Palette.Ink500, maxLines = 1)
            Text("${b.id} · vol ${b.volume}", fontSize = 10.5.sp, color = Palette.Ink400, fontFamily = FontFamily.Monospace)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${e.market}c", fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Palette.Forest700)
            Text("cost ${e.wholesale}c", fontSize = 11.sp, color = Palette.Ink500)
        }
    }
}

@Composable
private fun BookEditDialog(vm: AppViewModel, b: Book, onDismiss: () -> Unit) {
    val ov = vm.liveConfig.bookOverrides[b.id]
    var title by remember { mutableStateOf(ov?.title.orEmpty()) }
    var author by remember { mutableStateOf(ov?.author.orEmpty()) }
    var market by remember { mutableStateOf(ov?.marketPrice?.takeIf { it > 0 }?.toString().orEmpty()) }
    var wholesale by remember { mutableStateOf(ov?.wholesalePrice?.takeIf { it > 0 }?.toString().orEmpty()) }

    fun stage(o: BookOverride?) {
        vm.updateDraft { cfg ->
            cfg.copy(bookOverrides = if (o == null || o.isEmpty) cfg.bookOverrides - b.id else cfg.bookOverrides + (b.id to o))
        }
        vm.notify("Staged override for ${b.id} — publish to push it live.")
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.Card,
        title = { Text(b.defaultTitle, style = MaterialTheme.typography.titleLarge, color = Palette.Ink900) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Default: ${b.defaultAuthor} · ${b.defaultMarket}c / cost ${b.defaultWholesale}c. Leave blank to keep defaults.", fontSize = 12.5.sp, color = Palette.Ink500)
                StudioField(title, { title = it }, "Title override", placeholder = b.defaultTitle)
                StudioField(author, { author = it }, "Author override", placeholder = b.defaultAuthor)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioField(market, { market = it.filter(Char::isDigit) }, "Shelf price", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    StudioField(wholesale, { wholesale = it.filter(Char::isDigit) }, "Wholesale", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            StudioButton("Stage override", {
                stage(BookOverride(b.id, title.trim(), author.trim(), market.toIntOrNull() ?: 0, wholesale.toIntOrNull() ?: 0))
            })
        },
        dismissButton = {
            Row {
                if (ov != null) TextButton(onClick = { stage(null) }) { Text("Reset", color = Palette.Crimson600) }
                TextButton(onClick = onDismiss) { Text("Cancel", color = Palette.Ink500) }
            }
        },
    )
}
