package com.alots.liveops.ui.screens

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
import com.alots.liveops.ui.LoginStep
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
            Text("Live-Ops Studio · Android", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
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
        listOf("Passkey", "2FA code", "Fingerprint").forEachIndexed { i, label ->
            val active = i <= step
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (active) Palette.Brass500 else Palette.Sunken))
            Text(label, fontSize = 11.sp, fontWeight = if (i == step) FontWeight.Bold else FontWeight.Normal, color = if (active) Palette.Ink700 else Palette.Ink400)
            if (i < 2) Spacer(Modifier.width(4.dp))
        }
    }
}

@Composable
fun LoginScreen(vm: AppViewModel, activity: FragmentActivity) {
    AuthFrame {
        when (vm.loginStep) {
            LoginStep.Password -> PasswordStep(vm)
            LoginStep.Code -> CodeStep(vm)
            LoginStep.Enroll -> EnrollStep(vm, activity)
        }
    }
}

@Composable
private fun PasswordStep(vm: AppViewModel) {
    var password by rememberSaveable { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var editServer by rememberSaveable { mutableStateOf(vm.serverUrl.isBlank()) }

    StepDots(0)

    // Franja de estado del servidor (como #loginHealthStrip en la web)
    val h = vm.health
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Tint)
            .clickable { editServer = !editServer }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (h == null) {
            CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = Palette.Brass500)
        } else {
            Box(
                Modifier.size(10.dp).clip(CircleShape).background(
                    when {
                        !h.reachable -> Palette.Crimson600
                        !h.twoFactor -> Palette.Amber500
                        else -> Palette.Emerald500
                    },
                ),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(h?.message ?: "Checking server configuration…", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink700)
            Text(vm.serverUrl.ifBlank { "No panel address yet" }, fontSize = 11.sp, color = Palette.Ink400, fontFamily = FontFamily.Monospace, maxLines = 1)
        }
        Text(if (editServer) "Done" else "Edit", color = Palette.Brass700, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }

    if (editServer) {
        StudioButton("Find panel on Wi-Fi", { vm.findServerOnWifi() }, kind = BtnKind.Brass, loading = vm.searching, modifier = Modifier.fillMaxWidth())
        StudioField(vm.serverUrl, { vm.serverUrl = it }, "PC address", keyboardType = KeyboardType.Uri, monospace = true, placeholder = "192.168.1.20  (port 3080 by default)")
        StudioButton("Check connection", { vm.checkHealth() }, kind = BtnKind.Ghost, small = true)
        Text(
            "The panel runs on your PC (Dev_Panel_ALittleOffTheShelf.bat / npm start). Phone and PC must be on the same Wi-Fi.",
            fontSize = 11.5.sp, color = Palette.Ink500,
        )
    }

    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Administrator Passkey") },
        singleLine = true,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { vm.submitPassword(password) }),
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Show passkey", tint = Palette.Ink500)
            }
        },
        colors = studioFieldColors(),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    ErrorText(vm.authError)
    StudioButton(
        "Continue",
        onClick = { vm.submitPassword(password) },
        loading = vm.busy,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "Access needs three keys: your passkey, a 2FA code from your authenticator app, and your fingerprint on this phone.",
        fontSize = 12.sp, color = Palette.Ink500,
    )
}

@Composable
private fun CodeStep(vm: AppViewModel) {
    var code by rememberSaveable { mutableStateOf("") }
    StepDots(1)
    Text("Two-factor verification", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900)
    Text("Open Google Authenticator, Aegis or 1Password and enter the 6-digit code for A Little Off the Shelf.", fontSize = 13.5.sp, color = Palette.Ink700)
    OutlinedTextField(
        value = code,
        onValueChange = { v ->
            code = v.filter { it.isDigit() }.take(6)
            if (code.length == 6 && !vm.busy) vm.submitCode(code)
        },
        singleLine = true,
        placeholder = { Text("••••••", fontSize = 28.sp, color = Palette.Ink400, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 30.sp, letterSpacing = 10.sp, textAlign = TextAlign.Center, color = Palette.Ink900, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { vm.submitCode(code) }),
        colors = studioFieldColors(),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    ErrorText(vm.authError)
    StudioButton("Verify code", { vm.submitCode(code) }, loading = vm.busy, enabled = code.length == 6, modifier = Modifier.fillMaxWidth())
    TextButton(onClick = { vm.restartLogin() }, modifier = Modifier.fillMaxWidth()) {
        Text("Back to passkey", color = Palette.Ink500)
    }
}

@Composable
private fun EnrollStep(vm: AppViewModel, activity: FragmentActivity) {
    StepDots(2)
    Text("Lock it to your fingerprint", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900)
    Text(
        "Your session key is created inside this phone's secure hardware and only opens with your fingerprint. " +
            "If fingerprints on the phone change, the session is wiped automatically.",
        fontSize = 13.5.sp, color = Palette.Ink700,
    )
    FingerprintBadge(onClick = { vm.enrollFingerprint(activity) }, busy = vm.busy)
    ErrorText(vm.authError)
    StudioButton("Activate fingerprint", { vm.enrollFingerprint(activity) }, kind = BtnKind.Brass, loading = vm.busy, modifier = Modifier.fillMaxWidth())
    TextButton(onClick = { vm.restartLogin() }, modifier = Modifier.fillMaxWidth()) {
        Text("Cancel", color = Palette.Ink500)
    }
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
    LaunchedEffect(Unit) { vm.unlock(activity) }
    AuthFrame {
        Text("Studio locked", style = MaterialTheme.typography.titleLarge, color = Palette.Ink900, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text("Touch the sensor to unlock your Live-Ops session.", fontSize = 13.5.sp, color = Palette.Ink700, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        FingerprintBadge(onClick = { vm.unlock(activity) }, busy = vm.busy)
        ErrorText(vm.authError)
        StudioButton("Unlock with fingerprint", { vm.unlock(activity) }, kind = BtnKind.Brass, loading = vm.busy, modifier = Modifier.fillMaxWidth())
        TextButton(onClick = { vm.signOut() }, modifier = Modifier.fillMaxWidth()) {
            Text("Sign out and use passkey + 2FA", color = Palette.Ink500)
        }
    }
}
