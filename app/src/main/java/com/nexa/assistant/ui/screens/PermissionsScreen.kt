package com.nexa.assistant.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexa.assistant.MainViewModel
import com.nexa.assistant.agent.Access
import com.nexa.assistant.agent.Capability
import com.nexa.assistant.ui.components.ScreenHeader
import com.nexa.assistant.ui.components.SectionCard
import com.nexa.assistant.ui.components.appBackground

@Composable
fun PermissionsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by vm.settings.collectAsStateWithLifecycle()
    var tick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    @Suppress("UNUSED_VARIABLE")
    val refresh = tick

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    fun openSettings(action: String) {
        ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun grant(cap: Capability) {
        when (cap) {
            Capability.SCREEN -> openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Capability.NOTIFICATIONS -> openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            else -> {
                val missing = Access.missing(ctx, cap)
                if (missing.isNotEmpty()) launcher.launch(missing.toTypedArray())
            }
        }
    }

    fun enableAll() {
        val missing = mutableListOf<String>()
        Capability.values().forEach {
            vm.repo.setCap(it.key, true)
            missing.addAll(Access.missing(ctx, it))
        }
        if (missing.isNotEmpty()) launcher.launch(missing.distinct().toTypedArray())
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(appBackground())
            .statusBarsPadding()
    ) {
        ScreenHeader("Permissions & control", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard(
                "You are in control",
                "Each switch below lets Nexa use that ability. When a switch is OFF, Nexa cannot do it, and the AI is not even told the tool exists. Android also asks you separately, so there are always two locks."
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { enableAll() }, shape = RoundedCornerShape(14.dp)) { Text("Allow everything") }
                    OutlinedButton(
                        onClick = { Capability.values().forEach { vm.repo.setCap(it.key, false) } },
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Turn all off") }
                }
            }

            Capability.values().forEach { cap ->
                val on = cap.key in s.caps
                val granted = Access.androidGranted(ctx, cap)
                SectionCard(cap.title, cap.description) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(if (granted) Color(0xFF34D399) else Color(0xFFF59E0B), CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (granted) "Android access: granted" else "Android access: needed",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                if (on) "Nexa switch: ON" else "Nexa switch: OFF",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = on, onCheckedChange = {
                            vm.repo.setCap(cap.key, it)
                            if (it && !granted) grant(cap)
                        })
                    }
                    if (!granted) {
                        TextButton(onClick = { grant(cap) }) {
                            Text(
                                when (cap) {
                                    Capability.SCREEN -> "Open Accessibility settings"
                                    Capability.NOTIFICATIONS -> "Open Notification access"
                                    else -> "Grant Android permission"
                                }
                            )
                        }
                    }
                }
            }

            SectionCard("Microphone", "Used only when you tap the mic or talk mode.") {
                val micOk = Access.hasMic(ctx)
                Text(
                    if (micOk) "Android access: granted" else "Android access: not granted yet",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!micOk) {
                    TextButton(onClick = { launcher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO)) }) {
                        Text("Grant microphone")
                    }
                }
            }

            SectionCard(
                "Can't switch on Accessibility?",
                "Because Nexa is installed from an APK (not the Play Store), Android 13 and newer may grey out the Accessibility or Notification switch."
            ) {
                Text(
                    "Fix: open App info for Nexa, tap the ⋮ menu (top right) and choose \"Allow restricted settings\". Then go back and switch Nexa on.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Open Nexa's App info") }
            }
            Spacer(Modifier.size(16.dp))
        }
    }
}
