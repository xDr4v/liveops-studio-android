package com.alots.liveops.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToLong

class ApiException(val status: Int, message: String, val restart: Boolean = false) : Exception(message)

/** Lo que la app necesita para trabajar sola: las mismas variables que el .env del panel. */
data class BackendConfig(
    val supabaseUrl: String,
    val supabaseKey: String,
    val githubRepo: String = "xDr4v/CozyBookstore-Updates",
) {
    fun toJson(): JSONObject = JSONObject().put("supabaseUrl", supabaseUrl).put("supabaseKey", supabaseKey).put("githubRepo", githubRepo)

    companion object {
        fun from(o: JSONObject) = BackendConfig(
            o.getString("supabaseUrl"),
            o.getString("supabaseKey"),
            o.optString("githubRepo").ifBlank { "xDr4v/CozyBookstore-Updates" },
        )
    }
}

/**
 * Port a Kotlin de server.js del LiveOpsDashboard: la app ya no necesita el panel del PC. Habla directo con la
 * tabla live_config / cloud_saves de Supabase y con la API pública de GitHub, con la misma lógica y los mismos
 * formatos de payload que el servidor, así el juego, el panel web y la app siguen viendo los mismos datos.
 *
 * Expone get(path)/post(path, body) con las mismas rutas /api/... para que las pantallas no cambien.
 */
class LocalBackend(private val cfg: BackendConfig) {

    private val base = cfg.supabaseUrl.trim().trimEnd('/')

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false) // nunca reenviar la clave de Supabase a otro host
        .build()

    private val rng = SecureRandom()

    // =====================================================================================
    // Supabase REST
    // =====================================================================================

    private suspend fun supabase(method: String, endpoint: String, body: Any? = null, prefer: String? = null): Any? =
        withContext(Dispatchers.IO) {
            val url = "$base$endpoint".toHttpUrlOrNull() ?: throw ApiException(0, "Invalid SUPABASE_URL.")
            val b = Request.Builder().url(url)
                .header("apikey", cfg.supabaseKey)
                .header("Authorization", "Bearer ${cfg.supabaseKey}")
                .header("Content-Type", "application/json")
            if (prefer != null) b.header("Prefer", prefer)
            val rb = body?.toString()?.toRequestBody(JSON)
            when (method) {
                "GET" -> b.get()
                "DELETE" -> b.delete(rb)
                else -> b.method(method, rb ?: "{}".toRequestBody(JSON))
            }
            try {
                http.newCall(b.build()).execute().use { r ->
                    val text = r.body?.string().orEmpty()
                    if (!r.isSuccessful) throw ApiException(r.code, "Supabase HTTP ${r.code}: ${text.take(200)}")
                    when {
                        text.isBlank() -> null
                        text.trimStart().startsWith("[") -> JSONArray(text)
                        else -> JSONObject(text)
                    }
                }
            } catch (e: IOException) {
                throw ApiException(0, "Can't reach Supabase: ${e.message ?: "network error"}")
            }
        }

    private suspend fun rows(endpoint: String): List<JSONObject> {
        val a = supabase("GET", endpoint) as? JSONArray ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    private suspend fun upsert(id: String, payload: Any, updatedAt: String = now()) {
        supabase(
            "POST", "/rest/v1/live_config?on_conflict=id",
            JSONObject().put("id", id).put("payload", payload).put("updated_at", updatedAt),
            prefer = "resolution=merge-duplicates,return=minimal",
        )
    }

    private suspend fun payloadOf(id: String): JSONObject? =
        rows("/rest/v1/live_config?id=eq.${enc(id)}&select=payload").firstOrNull()?.optJSONObject("payload")

    /** Prueba las credenciales leyendo la fila de configuración. */
    suspend fun ping() {
        supabase("GET", "/rest/v1/live_config?select=id&limit=1")
    }

    // =====================================================================================
    // Rutas (mismas que server.js)
    // =====================================================================================

    suspend fun get(path: String, query: Map<String, String> = emptyMap()): JSONObject = when (path) {
        "/api/state" -> state()
        "/api/players" -> players()
        "/api/github-latest" -> githubLatest(query["repo"] ?: cfg.githubRepo)
        "/api/beta" -> beta()
        "/api/name-locks" -> nameLocks()
        "/api/cloud-saves" -> cloudSaves(query["code"].orEmpty())
        else -> throw ApiException(404, "Not available in the standalone app: $path")
    }

    suspend fun post(path: String, body: JSONObject = JSONObject()): JSONObject = when (path) {
        "/api/live-config" -> { val t = now(); upsert("default", body, t); ok().put("updatedAt", t) }
        "/api/release" -> { val t = now(); upsert("latest_release", body, t); ok().put("updatedAt", t) }
        "/api/broadcast" -> broadcast(body)
        "/api/broadcast/clear" -> clearBroadcast()
        "/api/players/prune" -> prune(body)
        "/api/admin-cmd" -> adminCmd(body)
        "/api/badges" -> badges(body)
        "/api/name-locks/release" -> releaseNameLock(body)
        "/api/beta/config" -> betaConfig(body)
        "/api/beta/codes/generate" -> generateCode(body)
        "/api/beta/codes/action" -> codeAction(body)
        else -> throw ApiException(404, "Not available in the standalone app: $path")
    }

    private suspend fun state(): JSONObject {
        val map = rows("/rest/v1/live_config?select=id,payload,updated_at").associateBy { it.optString("id") }
        fun p(id: String) = map[id]?.opt("payload")?.takeUnless { it == JSONObject.NULL } ?: JSONObject.NULL
        fun u(id: String) = map[id]?.opt("updated_at") ?: JSONObject.NULL
        return JSONObject()
            .put("liveConfig", p("default")).put("liveConfigUpdatedAt", u("default"))
            .put("latestRelease", p("latest_release")).put("latestReleaseUpdatedAt", u("latest_release"))
            .put("liveBroadcast", p("live_broadcast")).put("liveBroadcastUpdatedAt", u("live_broadcast"))
            .put("serverTime", now())
    }

    private suspend fun broadcast(raw: JSONObject): JSONObject {
        val t = now()
        val payload = JSONObject()
            .put("id", "bc_${System.currentTimeMillis()}_${hex(3)}")
            .put("active", true)
            .put("category", raw.optString("category", "announcement"))
            .put("title", raw.optString("title").trim())
            .put("message", raw.optString("message").trim())
            .put("sender", raw.optString("sender", "Forest Bookshop Dispatch").trim())
            .put("durationSeconds", max(0, raw.optInt("durationSeconds", 18)))
            .put("remindSave", raw.optBoolean("remindSave"))
            .put("butterflies", raw.optBoolean("butterflies", true))
            .put("sound", raw.optString("sound", "chime"))
            .put("pinned", raw.optBoolean("pinned"))
            .put("sentAt", t)
        if (payload.getString("title").isEmpty() && payload.getString("message").isEmpty()) {
            throw ApiException(400, "Enter a headline or message body before sending a broadcast.")
        }
        upsert("live_broadcast", payload, t)
        return ok().put("broadcast", payload).put("updatedAt", t)
    }

    private suspend fun clearBroadcast(): JSONObject {
        val t = now()
        val payload = JSONObject()
            .put("id", "cleared_${System.currentTimeMillis()}").put("active", false).put("category", "announcement")
            .put("title", "").put("message", "").put("sender", "").put("durationSeconds", 0).put("remindSave", false)
            .put("butterflies", false).put("sound", "silent").put("pinned", false).put("sentAt", t)
        upsert("live_broadcast", payload, t)
        return ok().put("updatedAt", t)
    }

    private suspend fun players(): JSONObject {
        val nowMs = System.currentTimeMillis()
        val online = mutableListOf<JSONObject>()
        val recent = mutableListOf<JSONObject>()
        for (r in rows("/rest/v1/live_config?id=like.player_*&select=id,payload,updated_at")) {
            val ts = parseTime(r.optString("updated_at")) ?: continue
            val age = max(0L, nowMs - ts)
            val p = r.optJSONObject("payload") ?: JSONObject()
            val id = r.optString("id")
            val e = JSONObject()
                .put("rowId", id)
                .put("playerId", p.optString("playerId").ifBlank { id.removePrefix("player_") })
                .put("name", p.optString("name").ifBlank { "Librarian" })
                .put("role", p.optString("role").ifBlank { "None" })
                .put("version", p.optString("version").ifBlank { "?" })
                .put("state", p.optString("state").ifBlank { "Playing" })
                .put("coopMode", p.optString("coopMode").ifBlank { "Solo" })
                .put("joinCode", p.optString("joinCode"))
                .put("day", p.optInt("day", 1))
                .put("level", p.optInt("level", 1))
                .put("coins", p.optLong("coins", 0))
                .put("channel", p.optString("channel").ifBlank { "live" })
                .put("betaCode", p.optString("betaCode"))
                .put("betaReleaseId", p.optString("betaReleaseId"))
                .put("betaTester", p.optString("betaTester"))
                .put("secondsAgo", (age / 1000.0).roundToLong())
                .put("updatedAt", r.optString("updated_at"))
            when {
                age <= 65_000 -> online += e
                age <= 30L * 24 * 60 * 60 * 1000 -> recent += e
            }
        }
        online.sortBy { it.optLong("secondsAgo") }
        recent.sortBy { it.optLong("secondsAgo") }
        return JSONObject()
            .put("onlineCount", online.size)
            .put("players", JSONArray(online))
            .put("recentPlayers", JSONArray(recent.take(60)))
    }

    private suspend fun prune(raw: JSONObject): JSONObject {
        val pid = raw.optString("playerId").replace(Regex("[^A-Za-z0-9_-]"), "")
        if (pid.isEmpty()) throw ApiException(400, "Missing playerId.")
        supabase("DELETE", "/rest/v1/live_config?id=eq.player_$pid")
        return ok()
    }

    private suspend fun adminCmd(raw: JSONObject): JSONObject {
        val target = raw.optString("targetPlayerId").trim()
        val action = raw.optString("action").trim().lowercase()
        val allowed = setOf("main_menu", "disconnect_coop", "toast", "quit", "spawn_dev_goodies", "spawn_freya_dino_pack", "give_money", "set_progression")
        if (target.isEmpty() || action !in allowed) throw ApiException(400, "Invalid targetPlayerId or action.")
        val t = now()
        val rowId = if (target == "all") "cmd_all" else "cmd_" + target.replace(Regex("[^A-Za-z0-9_-]"), "")
        val amount = raw.optDouble("amount", 0.0).let { if (it.isFinite()) Math.round(it) else 0L }
        val payload = JSONObject()
            .put("cmdId", "cmd_${System.currentTimeMillis()}_${hex(3)}")
            .put("action", action)
            .put("message", raw.optString("message").trim())
            .put("amount", amount)
            .put("mode", raw.optString("mode").trim())
            .put("staffName", raw.optString("staffName").ifBlank { "Vlad" }.trim())
            .put("sentAt", t)
        upsert(rowId, payload, t)

        var ledger: Any = JSONObject.NULL
        if (action == "spawn_freya_dino_pack") {
            runCatching {
                val cur = payloadOf("freya_dino_ledger") ?: JSONObject().put("limit", 2)
                val gifted = cur.optJSONArray("gifted") ?: JSONArray()
                val entry = JSONObject()
                    .put("targetPlayerId", target)
                    .put("targetName", raw.optString("targetName").ifBlank { target })
                    .put("giftedBy", raw.optString("message").ifBlank { "Vlad" })
                    .put("at", t)
                val updated = JSONArray().put(entry)
                for (i in 0 until gifted.length()) updated.put(gifted.get(i))
                cur.put("gifted", updated)
                upsert("freya_dino_ledger", cur, t)
                ledger = cur
            }
        }
        return ok().put("rowId", rowId).put("payload", payload).put("dinoLedger", ledger)
    }

    private suspend fun badges(raw: JSONObject): JSONObject {
        val current = payloadOf("default") ?: JSONObject()
        fun pick(k: String, def: String) = (if (raw.has(k)) raw.optString(k) else current.optString(k, def)).trim()
        current.put("devNames", pick("devNames", "Vlad"))
        current.put("staffNames", pick("staffNames", "Puddin, Puddin <3"))
        current.put("helperNames", pick("helperNames", ""))
        current.put("streamerNames", pick("streamerNames", ""))
        val t = now()
        upsert("default", current, t)
        return ok().put("liveConfig", current).put("updatedAt", t)
    }

    private suspend fun nameLocks(): JSONObject {
        val list = rows("/rest/v1/live_config?id=like.name_lock_*&select=id,payload,updated_at&order=updated_at.desc&limit=250").map { r ->
            val p = r.optJSONObject("payload") ?: JSONObject()
            val id = r.optString("id")
            JSONObject()
                .put("rowId", id)
                .put("slug", p.optString("slug").ifBlank { id.removePrefix("name_lock_") })
                .put("displayName", p.optString("displayName").ifBlank { id.removePrefix("name_lock_") })
                .put("ownerId", p.optString("ownerId"))
                .put("hwid", p.optString("hwid"))
                .put("role", p.optString("role").ifBlank { "None" })
                .put("lockedAt", p.optString("lockedAt").ifBlank { r.optString("updated_at") })
                .put("updatedAt", p.optString("updatedAt").ifBlank { r.optString("updated_at") })
        }
        return JSONObject().put("locks", JSONArray(list))
    }

    private suspend fun releaseNameLock(raw: JSONObject): JSONObject {
        val slug = raw.optString("slug").trim().lowercase().replace(Regex("[^a-z0-9]"), "")
        if (slug.isEmpty()) throw ApiException(400, "Missing name lock slug.")
        val rowId = "name_lock_$slug"
        supabase("DELETE", "/rest/v1/live_config?id=eq.${enc(rowId)}", prefer = "return=minimal")
        return ok().put("released", rowId)
    }

    private suspend fun cloudSaves(rawCode: String): JSONObject {
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        return try {
            if (code.isNotEmpty()) {
                val r = rows("/rest/v1/cloud_saves?sync_code=eq.${enc(code)}&select=sync_code,shop_day,shop_level,coins,save_json,updated_at&limit=1")
                JSONObject().put("available", true).put("save", r.firstOrNull() ?: JSONObject.NULL)
            } else {
                val r = rows("/rest/v1/cloud_saves?select=sync_code,shop_day,shop_level,coins,updated_at&order=updated_at.desc&limit=50")
                JSONObject().put("available", true).put("saves", JSONArray(r))
            }
        } catch (e: ApiException) {
            JSONObject().put("available", false).put("saves", JSONArray()).put("notice", e.message)
        }
    }

    // ---- Beta ----

    private suspend fun beta(): JSONObject {
        val map = rows("/rest/v1/live_config?id=in.(beta_config,beta_codes,freya_dino_ledger)&select=id,payload,updated_at")
            .associate { it.optString("id") to (it.optJSONObject("payload") ?: JSONObject()) }
        val betaConfig = map["beta_config"] ?: JSONObject()
        val codes = map["beta_codes"]?.optJSONArray("codes") ?: JSONArray()
        val ledger = map["freya_dino_ledger"] ?: JSONObject()
        if (!ledger.has("limit")) ledger.put("limit", 2)
        if (!ledger.has("gifted")) ledger.put("gifted", JSONArray())
        return JSONObject().put("betaConfig", betaConfig).put("betaCodes", codes).put("dinoLedger", ledger)
    }

    private suspend fun betaConfig(raw: JSONObject): JSONObject {
        val t = now()
        val cfg = JSONObject()
            .put("enabled", raw.optBoolean("enabled"))
            .put("releaseId", raw.optString("releaseId").trim().ifBlank { "beta-" + java.lang.Long.toString(System.currentTimeMillis(), 36) })
            .put("version", raw.optString("version").trim())
            .put("downloadUrl", raw.optString("downloadUrl").trim())
            .put("patchUrl", raw.optString("patchUrl").trim())
            .put("patchSizeMB", raw.optDouble("patchSizeMB", 0.0))
            .put("fullSizeMB", raw.optDouble("fullSizeMB", 0.0))
            .put("releaseNotes", raw.optString("releaseNotes").trim())
            .put("teaserEnabled", raw.optBoolean("teaserEnabled", true))
            .put("teaserTitle", raw.optString("teaserTitle").trim().ifBlank { "A Secret Chapter Is Brewing…" })
            .put("teaserMessage", raw.optString("teaserMessage").trim().ifBlank { "Something amazing is arriving shortly, what can it be?" })
            .put("coopEnabled", raw.optBoolean("coopEnabled"))
            .put("publishedAt", raw.optString("publishedAt").trim().ifBlank { t.take(10) })
        upsert("beta_config", cfg, t)
        return ok().put("betaConfig", cfg)
    }

    private suspend fun generateCode(raw: JSONObject): JSONObject {
        val tester = raw.optString("testerName").trim()
        if (tester.isEmpty()) throw ApiException(400, "Please enter the tester name or handle to attach this code to.")
        val map = rows("/rest/v1/live_config?id=in.(beta_config,beta_codes)&select=id,payload")
            .associate { it.optString("id") to (it.optJSONObject("payload") ?: JSONObject()) }
        val releaseId = raw.optString("releaseId").trim().ifBlank { map["beta_config"]?.optString("releaseId").orEmpty().ifBlank { "beta-r1" } }
        val codes = map["beta_codes"]?.optJSONArray("codes") ?: JSONArray()
        val existing = (0 until codes.length()).map { codes.optJSONObject(it)?.optString("code")?.uppercase().orEmpty() }.toSet()

        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun chunk(n: Int) = buildString { repeat(n) { append(alphabet[rng.nextInt(alphabet.length)]) } }
        val prefix = tester.replace(Regex("[^A-Za-z0-9]"), "").uppercase().take(4).ifEmpty { "BETA" }
        var code: String
        do { code = "$prefix-${chunk(4)}-${chunk(4)}" } while (code in existing)

        val t = now()
        val entry = JSONObject()
            .put("code", code).put("testerName", tester).put("releaseId", releaseId)
            .put("notes", raw.optString("notes").trim())
            .put("lockToSingleDevice", raw.optBoolean("lockToSingleDevice", true))
            .put("revoked", false).put("createdAt", t).put("redeemedAt", "").put("lastSeenAt", "")
            .put("redeemCount", 0).put("machineId", "").put("machineName", "")
            .put("leakSuspected", false).put("leakAttempts", JSONArray())
        val updated = JSONArray().put(entry)
        for (i in 0 until codes.length()) updated.put(codes.get(i))
        upsert("beta_codes", JSONObject().put("codes", updated), t)
        return ok().put("entry", entry).put("betaCodes", updated)
    }

    private suspend fun codeAction(raw: JSONObject): JSONObject {
        val code = raw.optString("code").trim().uppercase()
        val act = raw.optString("action").trim().lowercase()
        if (code.isEmpty() || act !in setOf("revoke", "restore", "unlock", "delete")) throw ApiException(400, "Invalid beta code action.")
        val codes = payloadOf("beta_codes")?.optJSONArray("codes") ?: JSONArray()
        val out = JSONArray()
        for (i in 0 until codes.length()) {
            val c = codes.optJSONObject(i) ?: continue
            val match = c.optString("code").uppercase() == code
            if (match && act == "delete") continue
            if (match) when (act) {
                "revoke" -> c.put("revoked", true)
                "restore" -> c.put("revoked", false)
                "unlock" -> c.put("machineId", "").put("machineName", "").put("leakSuspected", false).put("leakAttempts", JSONArray())
            }
            out.put(c)
        }
        upsert("beta_codes", JSONObject().put("codes", out))
        return ok().put("betaCodes", out)
    }

    // ---- GitHub (API pública, sin token) ----

    private suspend fun githubLatest(repo: String): JSONObject = withContext(Dispatchers.IO) {
        if (!Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$").matches(repo)) throw ApiException(400, "Invalid GitHub repository format (expected owner/repo).")
        val req = Request.Builder().url("https://api.github.com/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ALittleOffTheShelf-LiveOpsStudio-Android/1.0")
            .build()
        val gh = try {
            http.newCall(req).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw ApiException(r.code, "GitHub API HTTP ${r.code}: ${text.take(180)}")
                JSONObject(text)
            }
        } catch (e: IOException) {
            throw ApiException(0, "Can't reach GitHub: ${e.message}")
        }
        val assets = gh.optJSONArray("assets") ?: JSONArray()
        val list = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
        fun name(a: JSONObject) = a.optString("name")
        val zip = list.firstOrNull { name(it).endsWith(".zip", true) && !Regex("patch|delta", RegexOption.IGNORE_CASE).containsMatchIn(name(it)) }
            ?: list.firstOrNull { name(it).endsWith(".zip", true) }
        val patch = list.firstOrNull { Regex("patch|delta", RegexOption.IGNORE_CASE).containsMatchIn(name(it)) && name(it).endsWith(".zip", true) }
        fun mb(a: JSONObject?) = a?.optLong("size")?.takeIf { it > 0 }?.let { Math.round(it / (1024.0 * 1024.0) * 10) / 10.0 } ?: 0.0
        JSONObject()
            .put("repo", repo)
            .put("tagName", gh.optString("tag_name"))
            .put("releaseTitle", gh.optString("name"))
            .put("version", gh.optString("tag_name").ifBlank { gh.optString("name") }.replace(Regex("^v", RegexOption.IGNORE_CASE), "").trim())
            .put("publishedAt", gh.optString("published_at").ifBlank { now() }.take(10))
            .put("downloadUrl", zip?.optString("browser_download_url").orEmpty())
            .put("fullSizeMB", mb(zip))
            .put("patchUrl", patch?.optString("browser_download_url").orEmpty())
            .put("patchSizeMB", mb(patch))
            .put("releaseNotes", gh.optString("body").trim())
            .put("htmlUrl", gh.optString("html_url"))
    }

    // ---- util ----

    private fun ok() = JSONObject().put("ok", true)
    private fun now(): String = Instant.now().toString()
    private fun hex(bytes: Int) = ByteArray(bytes).also(rng::nextBytes).joinToString("") { "%02x".format(it) }
    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")
    private fun parseTime(s: String): Long? = runCatching { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
