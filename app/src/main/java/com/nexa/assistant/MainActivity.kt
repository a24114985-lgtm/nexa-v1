package com.nexa.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexa.assistant.ui.screens.ActivityScreen
import com.nexa.assistant.ui.screens.ChatScreen
import com.nexa.assistant.ui.screens.KeysScreen
import com.nexa.assistant.ui.screens.OnboardingScreen
import com.nexa.assistant.ui.screens.PermissionsScreen
import com.nexa.assistant.ui.screens.SettingsScreen
import com.nexa.assistant.ui.screens.VoiceScreen
import com.nexa.assistant.ui.theme.NexaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { NexaRoot() }
    }
}

private fun parentOf(screen: String): String = when (screen) {
    "keys", "permissions", "activity" -> "settings"
    else -> "chat"
}

@Composable
fun NexaRoot() {
    val vm: MainViewModel = viewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val confirm by vm.confirm.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf("chat") }
    var skipped by rememberSaveable { mutableStateOf(false) }

    NexaTheme(settings.theme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val showOnboarding = settings.keys.isEmpty() && !skipped

            BackHandler(enabled = !showOnboarding && screen != "chat") {
                screen = parentOf(screen)
            }

            AnimatedContent(
                targetState = if (showOnboarding) "onboarding" else screen,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "nav"
            ) { target ->
                when (target) {
                    "onboarding" -> OnboardingScreen(vm, onSkip = { skipped = true })
                    "settings" -> SettingsScreen(
                        vm,
                        onBack = { screen = "chat" },
                        onOpenKeys = { screen = "keys" },
                        onOpenPermissions = { screen = "permissions" },
                        onOpenActivity = { screen = "activity" }
                    )
                    "keys" -> KeysScreen(vm, onBack = { screen = "settings" })
                    "permissions" -> PermissionsScreen(vm, onBack = { screen = "settings" })
                    "activity" -> ActivityScreen(vm, onBack = { screen = "settings" })
                    "voice" -> VoiceScreen(vm, onClose = { screen = "chat" })
                    else -> ChatScreen(
                        vm,
                        onOpenSettings = { screen = "settings" },
                        onOpenKeys = { screen = "keys" },
                        onOpenPermissions = { screen = "permissions" },
                        onOpenTalk = { screen = "voice" }
                    )
                }
            }
        }

        confirm?.let { c ->
            AlertDialog(
                onDismissRequest = { vm.answerConfirm(false) },
                title = { Text(c.title) },
                text = { Text(c.detail) },
                confirmButton = { TextButton(onClick = { vm.answerConfirm(true) }) { Text("Allow") } },
                dismissButton = { TextButton(onClick = { vm.answerConfirm(false) }) { Text("Deny") } }
            )
        }
    }
}
