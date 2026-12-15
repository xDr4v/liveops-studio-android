package com.alots.liveops.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.alots.liveops.data.BackendConfig
import com.alots.liveops.data.LocalBackend
import com.alots.liveops.data.ApiException
import com.alots.liveops.model.BetaCode
import com.alots.liveops.model.BetaConfig
import com.alots.liveops.model.Broadcast
import com.alots.liveops.model.CloudSave
import com.alots.liveops.model.LiveConfig
import com.alots.liveops.model.NameLock
import com.alots.liveops.model.Player
import com.alots.liveops.model.ReleaseManifest
import com.alots.liveops.model.csvToList
import com.alots.liveops.model.objects
import com.alots.liveops.model.s
import com.alots.liveops.security.BiometricException
import com.alots.liveops.security.Biometrics
import com.alots.liveops.security.SessionVault
import com.alots.liveops.security.Totp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface AuthState {
    data object Setup : AuthState
    data object Locked : AuthState
    data object Unlocked : AuthState
}

enum class SetupStep { Connect, TwoFactor, Fingerprint }
enum class UnlockStep { Fingerprint, Code }

data class Toast(val text: String, val error: Boolean, val id: Long = SystemClock.elapsedRealtimeNanos())

class AppViewModel(app: Application) : AndroidViewModel(app), DefaultLifecycleObserver {

    private val vault = SessionVault(app)

    /** Backend en memoria (con las credenciales descifradas) solo mientras la app está desbloqueada. */
    private var backend: LocalBackend? = null
    private val api: LocalBackend get() = backend ?: throw ApiException(401, "Studio is locked.")

    // ---------------- Auth ----------------
    var authState by mutableStateOf<AuthState>(if (vault.isConfigured()) AuthState.Locked else AuthState.Setup)
        private set
    var setupStep by mutableStateOf(SetupStep.Connect)
        private set
    var unlockStep by mutableStateOf(UnlockStep.Fingerprint)
        private set
    var busy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
    var supabaseHost by mutableStateOf("")
        private set

    // Datos de la configuración inicial (solo en memoria hasta cifrarlos con la huella)
    var draftUrl by mutableStateOf("")
    var draftKey by mutableStateOf("")
    var draftRepo by mutableStateOf("xDr4v/CozyBookstore-Updates")
    var draftSecret by mutableStateOf("")
        private set
    private var setupVerifiedStep: Long = -1

    // Secretos descifrados con la huella, esperando el código 2FA
    private var pendingSecrets: JSONObject? = null

    // ---------------- UI feedback ----------------
    var toast by mutableStateOf<Toast?>(null)
        private set
    val activityLog = mutableStateListOf<String>()

    // ---------------- Panel data ----------------
    var liveConfig by mutableStateOf(LiveConfig())
        private set
    var savedSignature by mutableStateOf("")
        private set
    var liveConfigUpdatedAt by mutableStateOf<String?>(null)
        private set
    var release by mutableStateOf(ReleaseManifest())
        private set
    var releaseUpdatedAt by mutableStateOf<String?>(null)
        private set
    var broadcast by mutableStateOf<Broadcast?>(null)
        private set
    var onlinePlayers by mutableStateOf<List<Player>>(emptyList())
        private set
    var recentPlayers by mutableStateOf<List<Player>>(emptyList())
        private set
    var betaConfig by mutableStateOf(BetaConfig())
        private set
    var betaCodes by mutableStateOf<List<BetaCode>>(emptyList())
        private set
    var dinoGifted by mutableStateOf(0)
        private set
    var dinoLimit by mutableStateOf(2)
        private set
    var cloudSaves by mutableStateOf<List<CloudSave>>(emptyList())
        private set
    var cloudSavesNotice by mutableStateOf<String?>(null)
        private set
    var inspectedSave by mutableStateOf<CloudSave?>(null)
    var nameLocks by mutableStateOf<List<NameLock>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var lastSync by mutableStateOf<Long?>(null)
        private set

    val isDirty get() = savedSignature.isNotEmpty() && liveConfig.signature() != savedSignature

    private var pollJob: Job? = null
    private var backgroundAt: Long = 0L

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onCleared() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
    }

    // Bloqueo automático: si la app pasa más de 30 s en segundo plano, se olvida el token y se pide huella.
    override fun onStop(owner: LifecycleOwner) {
        backgroundAt = SystemClock.elapsedRealtime()
        pollJob?.cancel()
    }

    override fun onStart(owner: LifecycleOwner) {
        if (authState != AuthState.Unlocked) return
        if (backgroundAt > 0 && SystemClock.elapsedRealtime() - backgroundAt > AUTO_LOCK_MS) lock()
        else startPolling()
    }

    fun notify(text: String, error: Boolean = false) {
        toast = Toast(text, error)
    }

    fun consumeToast() {
        toast = null
    }

    private fun log(text: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        activityLog.add(0, "$ts  $text")
        while (activityLog.size > 40) activityLog.removeAt(activityLog.lastIndex)
    }

    // ======================================================================================
    // Configuración inicial: Supabase -> secreto 2FA (verificado) -> huella
    // ======================================================================================

    fun testConnection() {
        val url = draftUrl.trim().trimEnd('/')
        val key = draftKey.trim()
        if (!url.startsWith("https://") || key.isBlank()) {
            authError = "Enter SUPABASE_URL (https://…supabase.co) and SUPABASE_KEY from the panel's .env."
            return
        }
        viewModelScope.launch {
            busy = true; authError = null
            try {
                LocalBackend(BackendConfig(url, key, draftRepo.trim())).ping()
                draftUrl = url
                if (draftSecret.isBlank()) draftSecret = Totp.newSecret()
                setupStep = SetupStep.TwoFactor
            } catch (e: ApiException) {
                authError = e.message
            } finally {
                busy = false
            }
        }
    }

    fun useNewSecret() { draftSecret = Totp.newSecret(); setupVerifiedStep = -1 }

    fun useExistingSecret(secret: String) { draftSecret = Totp.clean(secret); setupVerifiedStep = -1 }

    val otpauthUri get() = Totp.otpauthUri(draftSecret)

    fun verifySetupCode(code: String) {
        if (!Totp.isValidSecret(draftSecret)) { authError = "That 2FA secret looks too short."; return }
        val step = Totp.verify(draftSecret, code, -1)
        if (step == null) { authError = "Code doesn't match. Check the phone's clock and the secret in your authenticator."; return }
        setupVerifiedStep = step
        authError = null
        setupStep = SetupStep.Fingerprint
    }

    fun backToConnect() { setupStep = SetupStep.Connect; authError = null }

    /** Cifra Supabase + secreto 2FA con una clave nueva del Keystore ligada a la huella. */
    fun finishSetup(activity: FragmentActivity) {
        Biometrics.unavailableReason(activity)?.let { authError = it; return }
        viewModelScope.launch {
            busy = true; authError = null
            try {
                val cipher = Biometrics.authenticate(activity, "Protect Live-Ops Studio", "Your fingerprint will be required every time", vault.newEncryptCipher())
                val cfg = BackendConfig(draftUrl, draftKey.trim(), draftRepo.trim().ifBlank { "xDr4v/CozyBookstore-Updates" })
                vault.store(cipher, cfg.toJson().put("totpSecret", draftSecret))
                vault.recordSuccess(setupVerifiedStep) // el código usado en la configuración no vuelve a servir
                draftKey = ""; draftSecret = ""
                openStudio(cfg)
                notify("Welcome to A Little Off the Shelf · Live-Ops Studio!")
            } catch (e: BiometricException) {
                if (!e.userCancelled) authError = e.message
            } catch (e: Exception) {
                authError = "Couldn't secure the vault: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    // ======================================================================================
    // Desbloqueo: huella (descifra la bóveda) -> código 2FA
    // ======================================================================================

    fun unlockWithFingerprint(activity: FragmentActivity) {
        if (busy) return
        val locked = vault.lockedForMs()
        if (locked > 0) { authError = "Too many wrong 2FA codes. Try again in ${(locked / 60000) + 1} min."; return }
        Biometrics.unavailableReason(activity)?.let { authError = it; return }
        val cipher = vault.decryptCipherOrNull()
        if (cipher == null) {
            authError = "Fingerprints on this phone changed, so the vault was wiped. Set the studio up again."
            resetToSetup()
            return
        }
        viewModelScope.launch {
            busy = true; authError = null
            try {
                val ok = Biometrics.authenticate(activity, "Unlock Live-Ops Studio", "Use your fingerprint", cipher)
                pendingSecrets = vault.read(ok)
                unlockStep = UnlockStep.Code
            } catch (e: BiometricException) {
                if (!e.userCancelled) authError = e.message
            } catch (e: Exception) {
                authError = "Vault couldn't be opened: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    fun submitUnlockCode(code: String) {
        val secrets = pendingSecrets ?: run { unlockStep = UnlockStep.Fingerprint; return }
        val locked = vault.lockedForMs()
        if (locked > 0) {
            pendingSecrets = null; unlockStep = UnlockStep.Fingerprint
            authError = "Too many wrong 2FA codes. Try again in ${(locked / 60000) + 1} min."
            return
        }
        val step = Totp.verify(secrets.optString("totpSecret"), code, vault.lastUsedStep)
        if (step == null) {
            val wiped = vault.recordFailure()
            when {
                wiped -> {
                    authError = "Too many wrong 2FA codes: the vault was erased for safety. Set the studio up again."
                    resetToSetup()
                }
                vault.lockedForMs() > 0 -> {
                    pendingSecrets = null; unlockStep = UnlockStep.Fingerprint
                    authError = "Too many wrong 2FA codes. Locked for 15 minutes."
                }
                else -> authError = "Invalid or already used code (${SessionVault.MAX_TOTAL_FAILS - vault.totalFailures} tries left before the vault is erased)."
            }
            return
        }
        vault.recordSuccess(step)
        pendingSecrets = null
        authError = null
        openStudio(BackendConfig.from(secrets))
    }

    fun cancelUnlock() {
        pendingSecrets = null
        unlockStep = UnlockStep.Fingerprint
        authError = null
    }

    private fun openStudio(cfg: BackendConfig) {
        backend = LocalBackend(cfg)
        supabaseHost = cfg.supabaseUrl.removePrefix("https://")
        unlockStep = UnlockStep.Fingerprint
        authState = AuthState.Unlocked
        backgroundAt = 0L
        refreshAll(showToast = false)
        startPolling()
    }

    fun lock() {
        pollJob?.cancel()
        backend = null
        pendingSecrets = null
        unlockStep = UnlockStep.Fingerprint
        authState = if (vault.isConfigured()) AuthState.Locked else AuthState.Setup
    }

    /** Borra la bóveda del teléfono (credenciales de Supabase y secreto 2FA). */
    fun signOut() {
        lock()
        resetToSetup()
    }

    private fun resetToSetup() {
        vault.wipe()
        backend = null
        pendingSecrets = null
        setupStep = SetupStep.Connect
        unlockStep = UnlockStep.Fingerprint
        authState = AuthState.Setup
    }

    /** Ejecuta una llamada a la API con manejo uniforme de errores. */
    private fun call(label: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: ApiException) {
                if (authState == AuthState.Unlocked) notify(if (label != null) "$label: ${e.message}" else e.message ?: "Error", true)
            }
        }
    }

    // ======================================================================================
    // Datos
    // ======================================================================================

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_MS)
                if (authState != AuthState.Unlocked) break
                runCatching { loadPlayersInternal() }
            }
        }
    }

    fun refreshAll(showToast: Boolean = true) = call("Sync") {
        loading = true
        try {
            loadStateInternal()
            loadPlayersInternal()
            runCatching { loadBetaInternal() }
            lastSync = System.currentTimeMillis()
            if (showToast) notify("Synced with Supabase live_config")
        } finally {
            loading = false
        }
    }

    private suspend fun loadStateInternal() {
        val d = api.get("/api/state")
        val cfg = LiveConfig.from(d.optJSONObject("liveConfig"))
        liveConfig = cfg
        savedSignature = cfg.signature()
        liveConfigUpdatedAt = d.s("liveConfigUpdatedAt").ifBlank { null }
        release = ReleaseManifest.from(d.optJSONObject("latestRelease"))
        releaseUpdatedAt = d.s("latestReleaseUpdatedAt").ifBlank { null }
        broadcast = Broadcast.from(d.optJSONObject("liveBroadcast"))
    }

    private suspend fun loadPlayersInternal() {
        val d = api.get("/api/players")
        onlinePlayers = d.optJSONArray("players").objects().map(Player::from)
        recentPlayers = d.optJSONArray("recentPlayers").objects().map(Player::from)
    }

    fun loadPlayers() = call("Players") { loadPlayersInternal() }

    // ---- Live config (eventos, MOTD, economía, catálogo) ----

    fun updateDraft(transform: (LiveConfig) -> LiveConfig) {
        liveConfig = transform(liveConfig)
    }

    fun discardDraft() = call("Reload") { loadStateInternal(); notify("Draft discarded") }

    fun pushLiveConfig(label: String = "Live Config") = call(label) {
        val res = api.post("/api/live-config", liveConfig.toJson())
        savedSignature = liveConfig.signature()
        liveConfigUpdatedAt = res.s("updatedAt")
        notify("$label published live to all players!")
        log("Published $label")
    }

    // ---- Broadcasts ----

    fun sendBroadcast(b: Broadcast) = call("Broadcast") {
        if (b.title.isBlank() && b.message.isBlank()) { notify("Enter a headline or message first.", true); return@call }
        val res = api.post("/api/broadcast", b.toJson())
        broadcast = Broadcast.from(res.optJSONObject("broadcast"))
        notify("Broadcast dispatched to every online librarian!")
        log("Broadcast sent: \"${b.title}\"")
    }

    fun clearBroadcast() = call("Clear broadcast") {
        api.post("/api/broadcast/clear")
        broadcast = broadcast?.copy(active = false)
        notify("Active broadcast dismissed.")
        log("Cleared active broadcast")
    }

    // ---- Jugadores ----

    private val devName get() = csvToList(liveConfig.devNames).firstOrNull() ?: "Vlad"

    fun adminCommand(player: Player?, action: String, message: String = "", amount: Int = 0, mode: String = "", done: String) =
        call("Command") {
            val body = JSONObject()
                .put("targetPlayerId", player?.playerId ?: "all")
                .put("targetName", player?.name ?: "all")
                .put("action", action)
                .put("message", message)
                .put("amount", amount)
                .put("mode", mode)
                .put("staffName", devName)
            val res = api.post("/api/admin-cmd", body)
            res.optJSONObject("dinoLedger")?.let { l ->
                dinoGifted = l.optJSONArray("gifted")?.length() ?: dinoGifted
                dinoLimit = l.optInt("limit", dinoLimit)
            }
            notify(done)
            log(done)
        }

    fun giftGoodies(p: Player) = adminCommand(p, "spawn_dev_goodies", message = devName, done = "🎁 Spawned a Dev Goodies Box in ${p.name}'s bookstore!")
    fun giftDino(p: Player) = adminCommand(p, "spawn_freya_dino_pack", message = devName, done = "🦕 Dispatched the Dino Plushie Pack to ${p.name}!")
    fun giveCoins(p: Player, amount: Int) = adminCommand(p, "give_money", amount = amount, mode = "add", done = "🪙 Granted ${if (amount > 0) "+" else ""}$amount coins to ${p.name}")
    fun giveXp(p: Player, amount: Int) = adminCommand(p, "set_progression", amount = amount, mode = "add_xp", done = "⭐ Granted +$amount XP to ${p.name}")

    fun prunePlayer(p: Player) = call("Prune") {
        api.post("/api/players/prune", JSONObject().put("playerId", p.playerId))
        notify("Removed stale record for ${p.name}.")
        loadPlayersInternal()
    }

    // ---- Insignias ----

    fun toggleBadge(name: String, field: String) {
        val current = when (field) {
            "staffNames" -> liveConfig.staffNames
            "helperNames" -> liveConfig.helperNames
            else -> liveConfig.streamerNames
        }
        val list = csvToList(current).toMutableList()
        val idx = list.indexOfFirst { it.equals(name, ignoreCase = true) }
        if (idx >= 0) list.removeAt(idx) else list.add(name)
        val joined = list.joinToString(", ")
        saveBadges(
            dev = liveConfig.devNames,
            staff = if (field == "staffNames") joined else liveConfig.staffNames,
            helper = if (field == "helperNames") joined else liveConfig.helperNames,
            streamer = if (field == "streamerNames") joined else liveConfig.streamerNames,
            message = "Updated ${field.removeSuffix("Names").uppercase()} badge for $name",
        )
    }

    fun saveBadges(dev: String, staff: String, helper: String, streamer: String, message: String = "Team badges published live") =
        call("Badges") {
            val res = api.post(
                "/api/badges",
                JSONObject().put("devNames", dev).put("staffNames", staff).put("helperNames", helper).put("streamerNames", streamer),
            )
            // Mezcla las insignias publicadas sin perder un borrador de eventos/catálogo.
            val published = LiveConfig.from(res.optJSONObject("liveConfig"))
            val wasDirty = isDirty
            liveConfig = liveConfig.copy(devNames = published.devNames, staffNames = published.staffNames, helperNames = published.helperNames, streamerNames = published.streamerNames)
            if (!wasDirty) savedSignature = liveConfig.signature()
            notify(message)
            log(message)
        }

    fun loadNameLocks() = call("Name locks") {
        nameLocks = api.get("/api/name-locks").optJSONArray("locks").objects().map(NameLock::from)
    }

    fun releaseNameLock(lock: NameLock) = call("Release name") {
        api.post("/api/name-locks/release", JSONObject().put("slug", lock.slug))
        nameLocks = nameLocks.filterNot { it.slug == lock.slug }
        notify("Released \"${lock.displayName}\" — anyone can claim it now.")
        log("Released name lock ${lock.displayName}")
    }

    // ---- Releases & Cloud saves ----

    fun publishRelease(m: ReleaseManifest) = call("Release") {
        if (m.version.isBlank()) { notify("Version is required.", true); return@call }
        val res = api.post("/api/release", m.toJson())
        release = ReleaseManifest.from(m.toJson())
        releaseUpdatedAt = res.s("updatedAt")
        notify("Release v${m.version} published to the Auto-Updater!")
        log("Published release v${m.version}")
    }

    fun importGithubLatest(onResult: (ReleaseManifest) -> Unit) = call("GitHub import") {
        val gh = api.get("/api/github-latest")
        val m = release.copy(
            version = gh.s("version"),
            downloadUrl = gh.s("downloadUrl"),
            patchUrl = gh.s("patchUrl"),
            fullSizeMB = gh.optDouble("fullSizeMB", 0.0),
            patchSizeMB = gh.optDouble("patchSizeMB", 0.0),
            releaseNotes = gh.s("releaseNotes"),
            publishedAt = gh.s("publishedAt"),
        )
        onResult(m)
        notify("Imported ${gh.s("tagName").ifBlank { m.version }} from ${gh.s("repo")} — review and publish.")
    }

    fun loadCloudSaves() = call("Cloud saves") {
        val d = api.get("/api/cloud-saves")
        cloudSavesNotice = if (d.optBoolean("available", true)) null else d.s("notice", "Cloud saves unavailable")
        cloudSaves = d.optJSONArray("saves").objects().map(CloudSave::from)
    }

    fun inspectCloudSave(code: String) = call("Cloud save") {
        val clean = code.trim().uppercase()
        if (clean.isEmpty()) return@call
        val d = api.get("/api/cloud-saves", mapOf("code" to clean))
        val save = d.optJSONObject("save")
        if (save == null) notify("No cloud save found for $clean", true) else inspectedSave = CloudSave.from(save)
    }

    // ---- Beta ----

    private suspend fun loadBetaInternal() {
        val d = api.get("/api/beta")
        betaConfig = BetaConfig.from(d.optJSONObject("betaConfig"))
        betaCodes = d.optJSONArray("betaCodes").objects().map(BetaCode::from)
        d.optJSONObject("dinoLedger")?.let {
            dinoGifted = it.optJSONArray("gifted")?.length() ?: 0
            dinoLimit = it.optInt("limit", 2)
        }
    }

    fun loadBeta() = call("Beta") { loadBetaInternal() }

    fun saveBetaConfig(cfg: BetaConfig) = call("Beta config") {
        val res = api.post("/api/beta/config", cfg.toJson())
        betaConfig = BetaConfig.from(res.optJSONObject("betaConfig"))
        notify(if (cfg.enabled) "Beta round ${betaConfig.releaseId} is live for testers." else "Beta config saved.")
        log("Saved beta config ${betaConfig.releaseId}")
    }

    fun generateBetaCode(tester: String, notes: String, lock: Boolean) = call("Beta code") {
        val res = api.post(
            "/api/beta/codes/generate",
            JSONObject().put("testerName", tester).put("notes", notes).put("lockToSingleDevice", lock).put("releaseId", betaConfig.releaseId),
        )
        betaCodes = res.optJSONArray("betaCodes").objects().map(BetaCode::from)
        val code = res.optJSONObject("entry")?.s("code").orEmpty()
        notify("Generated $code for $tester")
        log("Generated beta code for $tester")
    }

    fun betaCodeAction(code: String, action: String) = call("Beta code") {
        val res = api.post("/api/beta/codes/action", JSONObject().put("code", code).put("action", action))
        betaCodes = res.optJSONArray("betaCodes").objects().map(BetaCode::from)
        notify("${action.replaceFirstChar { it.uppercase() }} → $code")
        log("Beta code $code: $action")
    }

    companion object {
        private const val AUTO_LOCK_MS = 30_000L
        private const val POLL_MS = 10_000L
    }
}
