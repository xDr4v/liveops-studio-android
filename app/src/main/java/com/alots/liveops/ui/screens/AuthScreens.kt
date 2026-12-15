package com.alots.liveops.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.alots.liveops.R
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.SetupStep
import com.alots.liveops.ui.UnlockStep
import com.alots.liveops.ui.components.BtnKind
import com.alots.liveops.ui.components.StudioButton
import com.alots.liveops.ui.components.StudioField
import com.alots.liveops.ui.components.studioFieldColors
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

private val forestBackdrop = Brush.verticalGradient(listOf(Palette.Forest800, Palette.Forest950, Palette.Forest950))

@Composable
private fun AuthFrame(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(forestBackdrop)
            .systemBarsPadding()
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.crest), contentDescription = "Bookshop crest", modifier = Modifier.size(112.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                "SUNDUSK GAME STUDIOS · INTERNAL CONSOLE",
                color = Palette.Brass400.copy(alpha = 0.8f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text("A Little Off the Shelf", fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, color = Palette.Brass300, textAlign = TextAlign.Center)
            Text("Live-Ops Studio · standalone", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            Spacer(Modifier.height(22.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Palette.Card)
                    .border(1.dp, Palette.Brass500.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) { content() }
        }
    }
}

@Composable
private fun ErrorText(msg: String?) {
    if (msg != null) {
        Text(
            msg,
            color = Palette.Crimson700, fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.Crimson600.copy(alpha = 0.10f))
                .padding(10.dp),
        )
    }
}

@Composable
private fun StepDots(step: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf("Supabase", "2FA", "Fingerprint").forEachIndexed { i, label ->
            val active = i <= step
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (active) Palette.Brass500 else Palette.Sunken))
            Text(label, fontSize = 11.sp, fontWeight = if (i == step) FontWeight.Bold else FontWeight.Normal, color = if (active) Palette.Ink700 else Palette.Ink400)
            if (i < 2) Spacer(Modifier.width(4.dp))
        }
    }
}

/** Primera vez: credenciales de Supabase -> secreto 2FA verificado -> huella. */
@Composable
fun SetupScreen(vm: AppViewModel, activity: FragmentActivity) {
    AuthFrame {
        when (vm.setupStep) {
            SetupStep.Connect -> ConnectStep(vm)
            SetupStep.TwoFactor -> TwoFactorStep(vm)
            SetupStep.Fingerprint -> EnrollStep(vm, activity)
        }
    }
}

@Composable
private fun ConnectStep(vm: AppViewModel) {
    var showKey by remember { mutableStateOf(false) }
    StepDots(0)
    Text("Standalone studio", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900)
    Text(
        "This app works on its own, without your PC. It talks straight to the same Supabase project as the game and the desktop panel. " +
            "Copy the two values from the panel's .env file.",
        fontSize = 13.sp, color = Palette.Ink700,
    )
    StudioField(vm.draftUrl, { vm.draftUrl = it }, "SUPABASE_URL", keyboardType = KeyboardType.Uri, monospace = true, placeholder = "https://xxxx.supabase.co")
    OutlinedTextField(
        value = vm.draftKey,
        onValueChange = { vm.draftKey = it },
        label = { Text("SUPABASE_KEY") },
        singleLine = true,
        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
                Icon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Show key", tint = Palette.Ink500)
            }
        },
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
        colors = studioFieldColors(),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    StudioField(vm.draftRepo, { vm.draftRepo = it }, "GitHub releases repo", monospace = true)
    ErrorText(vm.authError)
    StudioButton("Test connection & continue", { vm.testConnection() }, loading = vm.busy, modifier = Modifier.fillMaxWidth())
    Text("Keys are encrypted with a fingerprint-bound key from this phone's secure hardware. They never leave the phone.", fontSize = 12.sp, color = Palette.Ink500)
}

@Composable
private fun TwoFactorStep(vm: AppViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var code by rememberSaveable { mutableStateOf("") }
    var usingExisting by rememberSaveable { mutableStateOf(false) }
    var existing by rememberSaveable { mutableStateOf("") }

    StepDots(1)
    Text("Two-factor code", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900)
    if (!usingExisting) {
        Text("Add this secret to Google Authenticator, Aegis or 1Password, then type the 6-digit code it shows.", fontSize = 13.sp, color = Palette.Ink700)
        Text(
            vm.draftSecret.chunked(4).joinToString(" "),
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Palette.Forest700, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Palette.Tint)
                .padding(12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioButton("Open authenticator", {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vm.otpauthUri))) }
                    .onFailure { vm.notify("No authenticator app found. Copy the secret instead.", true) }
            }, kind = BtnKind.Brass, small = true, modifier = Modifier.weight(1f))
            StudioButton("Copy secret", {
                clipboard.setText(AnnotatedString(vm.draftSecret))
            }, kind = BtnKind.Ghost, small = true, modifier = Modifier.weight(1f))
        }
        TextButton(onClick = { usingExisting = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Use the same secret as my PC panel (ADMIN_TOTP_SECRET)", color = Palette.Brass700, fontSize = 12.5.sp)
        }
    } else {
        Text("Paste ADMIN_TOTP_SECRET from the panel's .env so one authenticator entry works for both.", fontSize = 13.sp, color = Palette.Ink700)
        StudioField(existing, { existing = it; vm.useExistingSecret(it) }, "ADMIN_TOTP_SECRET", monospace = true)
        TextButton(onClick = { usingExisting = false; vm.useNewSecret() }, modifier = Modifier.fillMaxWidth()) {
            Text("Generate a new secret instead", color = Palette.Brass700, fontSize = 12.5.sp)
        }
    }
    CodeField(code, { code = it; if (it.length == 6) vm.verifySetupCode(it) }) { vm.verifySetupCode(code) }
    ErrorText(vm.authError)
    StudioButton("Verify code", { vm.verifySetupCode(code) }, enabled = code.length == 6, modifier = Modifier.fillMaxWidth())
    TextButton(onClick = { vm.backToConnect() }, modifier = Modifier.fillMaxWidth()) { Text("Back", color = Palette.Ink500) }
}

@Composable
private fun CodeField(code: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    OutlinedTextField(
        value = code,
        onValueChange = { v -> onChange(v.filter { it.isDigit() }.take(6)) },
        singleLine = true,
        placeholder = { Text("••••••", fontSize = 28.sp, color = Palette.Ink400, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 30.sp, letterSpacing = 10.sp, textAlign = TextAlign.Center, color = Palette.Ink900, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = studioFieldColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EnrollStep(vm: AppViewModel, activity: FragmentActivity) {
    StepDots(2)
    Text("Lock it to your fingerprint", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900)
    Text(
        "Supabase keys and the 2FA secret are encrypted with a key created inside this phone's secure hardware that only opens with your fingerprint. " +
            "If fingerprints on the phone change, the vault is wiped automatically.",
        fontSize = 13.5.sp, color = Palette.Ink700,
    )
    FingerprintBadge(onClick = { vm.finishSetup(activity) }, busy = vm.busy)
    ErrorText(vm.authError)
    StudioButton("Activate fingerprint", { vm.finishSetup(activity) }, kind = BtnKind.Brass, loading = vm.busy, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun FingerprintBadge(onClick: () -> Unit, busy: Boolean) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Palette.Forest600, Palette.Forest800)))
                .border(2.dp, Palette.Brass400, CircleShape)
                .clickable(enabled = !busy, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Fingerprint, contentDescription = "Fingerprint", tint = Palette.Brass300, modifier = Modifier.size(56.dp))
        }
    }
}

@Composable
fun LockScreen(vm: AppViewModel, activity: FragmentActivity) {
    // Abre el diálogo de huella apenas aparece la pantalla.
    LaunchedEffect(Unit) { vm.unlockWithFingerprint(activity) }
    AuthFrame {
        when (vm.unlockStep) {
            UnlockStep.Fingerprint -> {
                Text("Studio locked", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text("Step 1 of 2 · touch the sensor.", fontSize = 13.5.sp, color = Palette.Ink700, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                FingerprintBadge(onClick = { vm.unlockWithFingerprint(activity) }, busy = vm.busy)
                ErrorText(vm.authError)
                StudioButton("Unlock with fingerprint", { vm.unlockWithFingerprint(activity) }, kind = BtnKind.Brass, loading = vm.busy, modifier = Modifier.fillMaxWidth())
            }
            UnlockStep.Code -> {
                var code by remember { mutableStateOf("") }
                Text("Two-factor code", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text("Step 2 of 2 · enter the 6-digit code from your authenticator.", fontSize = 13.5.sp, color = Palette.Ink700, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                CodeField(code, { code = it; if (it.length == 6) { vm.submitUnlockCode(it); code = "" } }) { vm.submitUnlockCode(code); code = "" }
                ErrorText(vm.authError)
                StudioButton("Unlock", { vm.submitUnlockCode(code); code = "" }, enabled = code.length == 6, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { vm.cancelUnlock() }, modifier = Modifier.fillMaxWidth()) { Text("Cancel", color = Palette.Ink500) }
            }
        }
    }
}
