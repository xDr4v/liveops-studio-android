package com.alots.liveops.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------
// Live config (fila "default" de live_config). Se guarda el JSON original para no perder claves
// que la app no conoce cuando se vuelve a publicar con POST /api/live-config.
// ---------------------------------------------------------------------------------------------

data class BookOverride(
    val id: String,
    val title: String = "",
    val author: String = "",
    val marketPrice: Int = 0,
    val wholesalePrice: Int = 0,
) {
    val isEmpty get() = title.isBlank() && author.isBlank() && marketPrice <= 0 && wholesalePrice <= 0
}

data class LiveConfig(
    val liveopsEnabled: Boolean = true,
    val motdEnabled: Boolean = true,
    val motdTitle: String = "Storybook Chronicle · Autumn Bookshop Edition",
    val motdMessage: String = "Warm tea by the hearth, fresh book deliveries & seasonal reading festivals arrive live as you play.",
    val motdStyle: String = "gold",
    val customEventName: String = "",
    val eventRainyReaders: Boolean = false,
    val eventGoldenBookmark: Boolean = false,
    val eventCozyTeaNight: Boolean = false,
    val eventGildedFair: Boolean = false,
    val globalPriceMultiplier: Double = 1.0,
    val globalXpMultiplier: Double = 1.0,
    val globalFootfallMultiplier: Double = 1.0,
    val globalTipChanceBonus: Double = 0.0,
    val genrePrices: Map<String, Int> = emptyMap(),
    val bookOverrides: Map<String, BookOverride> = emptyMap(),
    val devNames: String = "Vlad",
    val staffNames: String = "Puddin, Puddin <3",
    val helperNames: String = "",
    val streamerNames: String = "",
    val raw: String = "{}",
) {
    fun toJson(): JSONObject {
        val o = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
        o.put("liveopsEnabled", liveopsEnabled)
        o.put("motdEnabled", motdEnabled)
        o.put("motdTitle", motdTitle)
        o.put("motdMessage", motdMessage)
        o.put("motdStyle", motdStyle)
        o.put("customEventName", customEventName)
        o.put("eventRainyReaders", eventRainyReaders)
        o.put("eventGoldenBookmark", eventGoldenBookmark)
        o.put("eventCozyTeaNight", eventCozyTeaNight)
        o.put("eventGildedFair", eventGildedFair)
        o.put("globalPriceMultiplier", globalPriceMultiplier)
        o.put("globalXpMultiplier", globalXpMultiplier)
        o.put("globalFootfallMultiplier", globalFootfallMultiplier)
        o.put("globalTipChanceBonus", globalTipChanceBonus)
        o.put("genrePrices", JSONArray().apply {
            genrePrices.filterValues { it > 0 }.forEach { (g, v) -> put(JSONObject().put("genre", g).put("baseMarket", v)) }
        })
        o.put("bookOverrides", JSONArray().apply {
            bookOverrides.values.filterNot { it.isEmpty }.forEach {
                put(
                    JSONObject().put("id", it.id).put("title", it.title).put("author", it.author)
                        .put("marketPrice", it.marketPrice).put("wholesalePrice", it.wholesalePrice)
                )
            }
        })
        o.put("devNames", devNames)
        o.put("staffNames", staffNames)
        o.put("helperNames", helperNames)
        o.put("streamerNames", streamerNames)
        return o
    }

    /** Firma para detectar cambios sin publicar (igual que savedConfigSignature en la web). */
    fun signature(): String = toJson().toString()

    companion object {
        fun from(o: JSONObject?): LiveConfig {
            if (o == null) return LiveConfig()
            val d = LiveConfig()
            val genres = mutableMapOf<String, Int>()
            o.optJSONArray("genrePrices")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val g = arr.optJSONObject(i) ?: continue
                    val v = g.optDouble("baseMarket", 0.0).roundToInt()
                    if (v > 0) genres[g.s("genre")] = v
                }
            }
            val books = mutableMapOf<String, BookOverride>()
            o.optJSONArray("bookOverrides")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val b = arr.optJSONObject(i) ?: continue
                    val id = b.s("id")
                    if (id.isBlank()) continue
                    books[id] = BookOverride(
                        id,
                        b.s("title"),
                        b.s("author"),
                        b.optDouble("marketPrice", 0.0).roundToInt(),
                        b.optDouble("wholesalePrice", 0.0).roundToInt(),
                    )
                }
            }
            return LiveConfig(
                liveopsEnabled = o.optBoolean("liveopsEnabled", true),
                motdEnabled = o.optBoolean("motdEnabled", true),
                motdTitle = o.s("motdTitle", d.motdTitle),
                motdMessage = o.s("motdMessage", d.motdMessage),
                motdStyle = o.s("motdStyle", "gold"),
                customEventName = o.s("customEventName", ""),
                eventRainyReaders = o.optBoolean("eventRainyReaders"),
                eventGoldenBookmark = o.optBoolean("eventGoldenBookmark"),
                eventCozyTeaNight = o.optBoolean("eventCozyTeaNight"),
                eventGildedFair = o.optBoolean("eventGildedFair"),
                globalPriceMultiplier = o.optDouble("globalPriceMultiplier", 1.0),
                globalXpMultiplier = o.optDouble("globalXpMultiplier", 1.0),
                globalFootfallMultiplier = o.optDouble("globalFootfallMultiplier", 1.0),
                globalTipChanceBonus = o.optDouble("globalTipChanceBonus", 0.0),
                genrePrices = genres,
                bookOverrides = books,
                devNames = o.s("devNames", d.devNames),
                staffNames = o.s("staffNames", d.staffNames),
                helperNames = o.s("helperNames", ""),
                streamerNames = o.s("streamerNames", ""),
                raw = o.toString(),
            )
        }
    }
}

// ---- Economía efectiva (updateEffectiveEconomy en app.js) ----

data class EffectiveEconomy(
    val price: Double,
    val rare: Double,
    val xp: Double,
    val tipBonusPct: Int,
    val activeFestivals: List<String>,
    val anyModifier: Boolean,
    val label: String,
    val sub: String,
)

fun LiveConfig.effectiveEconomy(): EffectiveEconomy {
    val on = liveopsEnabled
    val basePrice = if (on) globalPriceMultiplier else 1.0
    val rarePrice = if (on) basePrice * (if (eventGildedFair) 1.35 else 1.0) else 1.0
    val totalXp = if (on) globalXpMultiplier * (if (eventGoldenBookmark) 2.0 else 1.0) else 1.0
    val tip = if (on) ((globalTipChanceBonus + if (eventGoldenBookmark) 0.15 else 0.0) * 100).roundToInt() else 0
    val fests = buildList {
        if (customEventName.isNotBlank()) add(customEventName)
        if (eventRainyReaders) add("Rainy Readers")
        if (eventGoldenBookmark) add("Golden Bookmark")
        if (eventCozyTeaNight) add("Cozy Tea Night")
        if (eventGildedFair) add("Gilded Fair")
    }
    val anyMod = on && (fests.isNotEmpty() || abs(basePrice - 1) > 0.01 || abs(totalXp - 1) > 0.01)
    val label = when {
        !on -> "Paused"
        fests.isNotEmpty() -> fests.first()
        anyMod -> "Custom Multipliers"
        else -> "Standard"
    }
    val sub = if (fests.size > 1) "${fests.size} festivals active · XP ${"%.1f".format(totalXp)}x"
    else "Prices ${"%.2f".format(basePrice)}x · XP ${"%.1f".format(totalXp)}x · Footfall ${"%.2f".format(globalFootfallMultiplier)}x"
    return EffectiveEconomy(basePrice, rarePrice, totalXp, tip, fests, anyMod, label, sub)
}

data class EffectiveBook(val title: String, val author: String, val market: Int, val wholesale: Int, val modified: Boolean)

/** computeEffectiveBookDisplay en app.js. */
fun LiveConfig.effectiveBook(book: Book): EffectiveBook {
    var mkt = book.defaultMarket
    var whl = book.defaultWholesale
    val gOv = genrePrices[book.genre] ?: 0
    if (gOv > 0) {
        if (book.rare) {
            mkt = gOv * 8
            whl = max(2, (gOv * 4.5).roundToInt())
        } else {
            val offset = ((book.volume - 1) % 3) - 1
            mkt = max(2, gOv + offset)
            whl = max(2, (mkt * 0.52).roundToInt())
        }
    }
    val mult = if (liveopsEnabled) globalPriceMultiplier * (if (book.rare && eventGildedFair) 1.35 else 1.0) else 1.0
    if (abs(mult - 1) > 0.005) {
        mkt = max(2, (mkt * mult).roundToInt())
        whl = max(1, (whl * mult).roundToInt())
    }
    var title = book.defaultTitle
    var author = book.defaultAuthor
    var modified = false
    bookOverrides[book.id]?.let { ov ->
        if (ov.title.isNotBlank()) { title = ov.title.trim(); modified = true }
        if (ov.author.isNotBlank()) { author = ov.author.trim(); modified = true }
        if (ov.marketPrice > 0) {
            mkt = ov.marketPrice
            whl = if (ov.wholesalePrice > 0) ov.wholesalePrice else max(1, (ov.marketPrice * (if (book.rare) 0.56 else 0.52)).roundToInt())
            modified = true
        } else if (ov.wholesalePrice > 0) {
            whl = ov.wholesalePrice
            modified = true
        }
    }
    return EffectiveBook(title, author, mkt, whl, modified)
}

// ---- Roles / insignias ----

fun csvToList(csv: String?): List<String> = (csv ?: "").split(',').map { it.trim() }.filter { it.isNotEmpty() }

fun matchesBadgeList(name: String, csv: String?): Boolean {
    val n = name.trim().lowercase()
    if (n.isEmpty()) return false
    return csvToList(csv).any { val e = it.lowercase(); n == e || n.startsWith("$e ") }
}

fun LiveConfig.resolveRole(name: String): String {
    val n = name.trim()
    if (n.isEmpty()) return "None"
    val devs = devNames.ifBlank { "Vlad" }
    val staff = staffNames.ifBlank { "Puddin, Puddin <3" }
    return when {
        matchesBadgeList(n, devs) || n.equals("vlad", ignoreCase = true) -> "Dev"
        matchesBadgeList(n, staff) -> "Staff"
        matchesBadgeList(n, streamerNames) -> "Streamer"
        matchesBadgeList(n, helperNames) -> "Helper"
        else -> "None"
    }
}

// ---- Jugadores ----

data class Player(
    val rowId: String,
    val playerId: String,
    val name: String,
    val role: String,
    val version: String,
    val state: String,
    val coopMode: String,
    val joinCode: String,
    val day: Int,
    val level: Int,
    val coins: Long,
    val channel: String,
    val betaCode: String,
    val betaReleaseId: String,
    val betaTester: String,
    val secondsAgo: Long,
) {
    val isCoop get() = coopMode != "Solo"

    companion object {
        fun from(o: JSONObject) = Player(
            rowId = o.s("rowId"),
            playerId = o.s("playerId"),
            name = o.s("name", "Librarian"),
            role = o.s("role", "None"),
            version = o.s("version", "?"),
            state = o.s("state", "Playing"),
            coopMode = o.s("coopMode", "Solo"),
            joinCode = o.s("joinCode"),
            day = o.optInt("day", 1),
            level = o.optInt("level", 1),
            coins = o.optLong("coins", 0),
            channel = o.s("channel", "live"),
            betaCode = o.s("betaCode"),
            betaReleaseId = o.s("betaReleaseId"),
            betaTester = o.s("betaTester"),
            secondsAgo = o.optLong("secondsAgo", 0),
        )
    }
}

fun formatAgo(sec: Long): String = when {
    sec < 60 -> "${sec}s ago"
    sec < 3600 -> "${sec / 60}m ago"
    sec < 86400 -> "${sec / 3600}h ago"
    else -> "${sec / 86400}d ago"
}

// ---- Release manifest ----

data class ReleaseManifest(
    val version: String = "",
    val downloadUrl: String = "",
    val patchUrl: String = "",
    val fullSizeMB: Double = 0.0,
    val patchSizeMB: Double = 0.0,
    val releaseNotes: String = "",
    val mandatory: Boolean = false,
    val publishedAt: String = "",
    val raw: String = "{}",
) {
    fun toJson(): JSONObject = runCatching { JSONObject(raw) }.getOrDefault(JSONObject()).apply {
        put("version", version.trim())
        put("downloadUrl", downloadUrl.trim())
        put("patchUrl", patchUrl.trim())
        put("fullSizeMB", fullSizeMB)
        put("patchSizeMB", patchSizeMB)
        put("releaseNotes", releaseNotes)
        put("mandatory", mandatory)
        put("publishedAt", publishedAt.trim())
    }

    companion object {
        fun from(o: JSONObject?): ReleaseManifest = if (o == null) ReleaseManifest() else ReleaseManifest(
            version = o.s("version"),
            downloadUrl = o.s("downloadUrl"),
            patchUrl = o.s("patchUrl"),
            fullSizeMB = o.optDouble("fullSizeMB", 0.0),
            patchSizeMB = o.optDouble("patchSizeMB", 0.0),
            releaseNotes = o.s("releaseNotes"),
            mandatory = o.optBoolean("mandatory"),
            publishedAt = o.s("publishedAt"),
            raw = o.toString(),
        )
    }
}

// ---- Broadcasts ----

data class Broadcast(
    val category: String = "announcement",
    val title: String = "",
    val message: String = "",
    val sender: String = "Forest Bookshop Dispatch",
    val durationSeconds: Int = 18,
    val remindSave: Boolean = false,
    val butterflies: Boolean = true,
    val sound: String = "chime",
    val pinned: Boolean = false,
    val active: Boolean = false,
    val sentAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("category", category).put("title", title.trim()).put("message", message.trim())
        .put("sender", sender.trim()).put("durationSeconds", durationSeconds).put("remindSave", remindSave)
        .put("butterflies", butterflies).put("sound", sound).put("pinned", pinned)

    companion object {
        fun from(o: JSONObject?): Broadcast? = o?.let {
            Broadcast(
                category = it.s("category", "announcement"),
                title = it.s("title"),
                message = it.s("message"),
                sender = it.s("sender"),
                durationSeconds = it.optInt("durationSeconds", 18),
                remindSave = it.optBoolean("remindSave"),
                butterflies = it.optBoolean("butterflies", true),
                sound = it.s("sound", "chime"),
                pinned = it.optBoolean("pinned"),
                active = it.optBoolean("active"),
                sentAt = it.s("sentAt"),
            )
        }
    }
}

data class CategoryTheme(val bg: Long, val border: Long, val accent: Long, val label: String)

val CAT_THEMES: Map<String, CategoryTheme> = linkedMapOf(
    "announcement" to CategoryTheme(0xF51D3B2E, 0xB8F3C363, 0xFFF3C363, "LIVE DISPATCH"),
    "maintenance" to CategoryTheme(0xF72E2219, 0xC7E89E3C, 0xFFE89E3C, "MAINTENANCE"),
    "event" to CategoryTheme(0xF5282138, 0xBFA68CD4, 0xFFB89EE6, "LIVE EVENT"),
    "celebration" to CategoryTheme(0xF5311E28, 0xBFE892A6, 0xFFF0A4B6, "CELEBRATION"),
    "cozy_note" to CategoryTheme(0xF51E3A2E, 0xB88CC297, 0xFF9AD4A5, "COZY NOTE"),
)

val SOUNDS = linkedMapOf(
    "chime" to "Sunlit Harp Chime",
    "maintenance" to "Warm Lantern Bell",
    "celebration" to "Sparkling Harp Fanfare",
    "gentle" to "Soft Kalimba Windchime",
    "silent" to "Silent (visual only)",
)

val MOTD_STYLES = linkedMapOf(
    "gold" to "Honey Gold",
    "pine" to "Forest Pine",
    "rose" to "Blossom Rose",
    "wisteria" to "Twilight Wisteria",
)

data class Preset(val key: String, val label: String, val broadcast: Broadcast)

val PRESETS: List<Preset> = listOf(
    Preset("maint5", "🛠 Maintenance in 5", Broadcast("maintenance", "Scheduled Maintenance in 5 Minutes",
        "Cloud services & live updates will undergo brief maintenance shortly. Please save your bookshop so every shelf and coin stays safe!",
        "Forest Bookshop Maintenance", 30, true, false, "maintenance", true)),
    Preset("maintNow", "⏸ Maintenance now", Broadcast("maintenance", "Brief Maintenance In Progress",
        "Cloud sync is pausing for a few minutes while we tidy behind the scenes. Local play and local saves continue working safely!",
        "Forest Bookshop Maintenance", 0, true, false, "maintenance", true)),
    Preset("maintDone", "✅ Maintenance done", Broadcast("celebration", "Maintenance Complete — Doors Open!",
        "Everything is back up, smooth, and cozy. Thank you for your patience, librarians!",
        "Forest Bookshop Dispatch", 18, false, true, "celebration", false)),
    Preset("event", "🎉 Surprise event", Broadcast("event", "Surprise Woodland Reading Festival!",
        "Extra book lovers are wandering into town right now with bonus tips and double XP — open your doors and enjoy!",
        "Seasonal Festival Herald", 21, false, true, "celebration", true)),
    Preset("patch", "📦 New patch", Broadcast("announcement", "A Fresh Chapter Update Has Arrived!",
        "Save your shop whenever convenient and reopen the Bookshop Launcher to grab the latest cozy improvements in seconds.",
        "Sundusk Game Studios", 24, true, true, "chime", true)),
    Preset("cozy", "🍵 Dev note", Broadcast("cozy_note", "A Little Note from the Dev",
        "Hope your bookshop is thriving today! Pour a warm cup of tea and give Biscuit some chin scratches for us.",
        "From Vlad · Developer", 18, false, true, "gentle", false)),
)

// ---- Beta ----

data class BetaConfig(
    val enabled: Boolean = false,
    val releaseId: String = "beta-r1",
    val version: String = "",
    val downloadUrl: String = "",
    val patchUrl: String = "",
    val patchSizeMB: Double = 0.0,
    val fullSizeMB: Double = 0.0,
    val releaseNotes: String = "",
    val teaserEnabled: Boolean = true,
    val teaserTitle: String = "A Secret Chapter Is Brewing…",
    val teaserMessage: String = "Something amazing is arriving shortly, what can it be?",
    val coopEnabled: Boolean = false,
    val publishedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled).put("releaseId", releaseId).put("version", version)
        .put("downloadUrl", downloadUrl).put("patchUrl", patchUrl).put("patchSizeMB", patchSizeMB)
        .put("fullSizeMB", fullSizeMB).put("releaseNotes", releaseNotes).put("teaserEnabled", teaserEnabled)
        .put("teaserTitle", teaserTitle).put("teaserMessage", teaserMessage).put("coopEnabled", coopEnabled)
        .put("publishedAt", publishedAt)

    companion object {
        fun from(o: JSONObject?): BetaConfig {
            val d = BetaConfig()
            if (o == null) return d
            return BetaConfig(
                o.optBoolean("enabled"), o.s("releaseId", d.releaseId), o.s("version"),
                o.s("downloadUrl"), o.s("patchUrl"), o.optDouble("patchSizeMB", 0.0),
                o.optDouble("fullSizeMB", 0.0), o.s("releaseNotes"), o.optBoolean("teaserEnabled", true),
                o.s("teaserTitle", d.teaserTitle), o.s("teaserMessage", d.teaserMessage),
                o.optBoolean("coopEnabled"), o.s("publishedAt"),
            )
        }
    }
}

data class BetaCode(
    val code: String,
    val testerName: String,
    val releaseId: String,
    val notes: String,
    val revoked: Boolean,
    val createdAt: String,
    val redeemedAt: String,
    val lastSeenAt: String,
    val redeemCount: Int,
    val machineName: String,
    val machineId: String,
    val leakSuspected: Boolean,
    val leakAttempts: Int,
) {
    companion object {
        fun from(o: JSONObject) = BetaCode(
            o.s("code"), o.s("testerName"), o.s("releaseId"), o.s("notes"),
            o.optBoolean("revoked"), o.s("createdAt"), o.s("redeemedAt"), o.s("lastSeenAt"),
            o.optInt("redeemCount"), o.s("machineName"), o.s("machineId"),
            o.optBoolean("leakSuspected"), o.optJSONArray("leakAttempts")?.length() ?: 0,
        )
    }
}

data class CloudSave(val syncCode: String, val shopDay: Int, val shopLevel: Int, val coins: Long, val updatedAt: String, val saveJson: String?) {
    companion object {
        fun from(o: JSONObject) = CloudSave(
            o.s("sync_code"), o.optInt("shop_day"), o.optInt("shop_level"), o.optLong("coins"),
            o.s("updated_at"),
            if (o.has("save_json") && !o.isNull("save_json")) o.opt("save_json").let { v ->
                when (v) {
                    is JSONObject -> v.toString(2)
                    is JSONArray -> v.toString(2)
                    is String -> runCatching { JSONObject(v).toString(2) }.getOrDefault(v)
                    else -> v.toString()
                }
            } else null,
        )
    }
}

data class NameLock(val slug: String, val displayName: String, val ownerId: String, val role: String, val lockedAt: String) {
    companion object {
        fun from(o: JSONObject) = NameLock(
            o.s("slug"), o.s("displayName"), o.s("ownerId"), o.s("role", "None"), o.s("lockedAt"),
        )
    }
}

fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optJSONObject(it) }
}

/** optString que trata JSON null como ausente (org.json devolvería "null"). */
fun JSONObject.s(key: String, def: String = ""): String = if (!has(key) || isNull(key)) def else optString(key, def)
