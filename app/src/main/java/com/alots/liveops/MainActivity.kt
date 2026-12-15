package com.alots.liveops

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.fragment.app.FragmentActivity
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.AuthState
import com.alots.liveops.ui.screens.LockScreen
import com.alots.liveops.ui.screens.LoginScreen
import com.alots.liveops.ui.screens.StudioShell
import com.alots.liveops.ui.theme.LiveOpsTheme

/** FragmentActivity (no ComponentActivity) porque BiometricPrompt lo necesita. */
class MainActivity : FragmentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sin capturas de pantalla ni vista previa en "recientes": el panel muestra IDs, códigos beta, etc.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            LiveOpsTheme {
                AnimatedContent(
                    targetState = vm.authState,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "auth",
                ) { state ->
                    when (state) {
                        AuthState.NeedsLogin -> LoginScreen(vm, this@MainActivity)
                        AuthState.Locked -> LockScreen(vm, this@MainActivity)
                        AuthState.Unlocked -> StudioShell(vm)
                    }
                }
            }
        }
    }
}
