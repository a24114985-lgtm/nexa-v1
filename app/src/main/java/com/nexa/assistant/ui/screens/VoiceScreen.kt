package com.nexa.assistant.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexa.assistant.MainViewModel
import com.nexa.assistant.agent.Access
import com.nexa.assistant.ui.components.NexaLogo
import com.nexa.assistant.ui.components.appBackground
import com.nexa.assistant.ui.theme.NexaCyan
import com.nexa.assistant.ui.theme.NexaViolet
import com.nexa.assistant.voice.VoiceController

/** Hands-free "talk mode": listen, think, act, speak, listen again - like a live conversation. */
@Composable
fun VoiceScreen(vm: MainViewModel, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val state by vm.voice.state.collectAsStateWithLifecycle()
    val partial by vm.voice.partial.collectAsStateWithLifecycle()
    val level by vm.voice.level.collectAsStateWithLifecycle()
    val error by vm.voice.error.collectAsStateWithLifecycle()
    val talk by vm.talkMode.collectAsStateWithLifecycle()
    val sending by vm.sending.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.startTalk()
    }

    LaunchedEffect(Unit) {
        if (Access.hasMic(ctx)) vm.startTalk() else micLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    DisposableEffect(Unit) { onDispose { vm.stopTalk() } }

    val lastReply = messages.lastOrNull { !it.isUser && !it.isAction && !it.isError }?.text.orEmpty()
    val lastAction = messages.lastOrNull { it.isAction }?.text.orEmpty()
    val listening = state == VoiceController.State.LISTENING
    val speaking = state == VoiceController.State.SPEAKING

    val label = when {
        sending -> "Working on it…"
        listening -> "Listening…"
        speaking -> "Speaking…"
        talk -> "Ready"
        else -> "Tap the orb to talk"
    }

    val boost = if (listening) level else if (speaking) 0.5f else 0f
    val scale by animateFloatAsState(1f + boost * 0.22f, tween(140), label = "orb")
    val glow by animateFloatAsState(if (listening || speaking || sending) 1f else 0.45f, tween(400), label = "glow")

    Column(
        Modifier
            .fillMaxSize()
            .background(appBackground())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            settings.assistantName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(28.dp))

        Box(
            Modifier
                .size(260.dp)
                .clickable {
                    if (!talk) {
                        if (Access.hasMic(ctx)) vm.startTalk() else micLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                    } else if (speaking) {
                        vm.voice.stopSpeaking()
                        vm.startTalk()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(NexaCyan.copy(alpha = 0.35f * glow), NexaViolet.copy(alpha = 0.18f * glow), Color.Transparent),
                        center = c,
                        radius = size.minDimension / 2f
                    ),
                    radius = size.minDimension / 2f
                )
            }
            NexaLogo(
                logoSize = 150.dp,
                animated = listening || speaking || sending,
                modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale)
            )
        }

        Spacer(Modifier.height(20.dp))
        if (partial.isNotBlank()) {
            Text(
                partial,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (lastAction.isNotBlank() && sending) {
            Text(
                lastAction,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (error != null) {
            Text(
                error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.Top
        ) {
            if (lastReply.isNotBlank() && partial.isBlank()) {
                Text(
                    lastReply,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = {
                vm.stopAgent()
                vm.stopTalk()
                onClose()
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White),
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) { Text("End conversation", fontWeight = FontWeight.Bold) }
    }
}
