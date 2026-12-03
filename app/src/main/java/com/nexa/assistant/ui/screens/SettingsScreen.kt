package com.nexa.assistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexa.assistant.MainViewModel
import com.nexa.assistant.data.LANGUAGES
import com.nexa.assistant.data.MODELS
import com.nexa.assistant.ui.components.ScreenHeader
import com.nexa.assistant.ui.components.SectionCard
import com.nexa.assistant.ui.components.SwitchRow
import com.nexa.assistant.ui.components.appBackground

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenKeys: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenActivity: () -> Unit
) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val repo = vm.repo
    var askClear by remember { mutableStateOf(false) }

    val totalRequests = s.usageToday.values.sumOf { it.requests }
    val totalTokens = s.usageToday.values.sumOf { it.tokens }

    Column(
        Modifier
            .fillMaxSize()
            .background(appBackground())
            .statusBarsPadding()
    ) {
        ScreenHeader("Settings", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard("Profile", "Choose what you call the assistant and what it calls you.") {
                SettingTextField("Assistant name", s.assistantName) { repo.setAssistantName(it) }
                SettingTextField("Your name", s.userName) { repo.setUserName(it) }
            }

            SectionCard("API key & usage") {
                Text(
                    if (s.keys.isEmpty()) "No API key added yet."
                    else "${s.keys.size} key(s)  •  today: $totalRequests requests, $totalTokens tokens",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onOpenKeys, shape = RoundedCornerShape(14.dp)) { Text("Manage keys & usage") }
            }

            SectionCard("AI model", "All of these have a free tier. Pick the one that feels best.") {
                MODELS.forEach { m ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { repo.setModel(m.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = s.model == m.id, onClick = { repo.setModel(m.id) })
                        Column {
                            Text(m.title, fontWeight = FontWeight.Medium)
                            Text(
                                m.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                SettingTextField(
                    label = "Custom model ID (advanced)",
                    initial = if (MODELS.any { it.id == s.model }) "" else s.model
                ) { if (it.isNotBlank()) repo.setModel(it) }
            }

            SectionCard("Voice & language", "Used for listening, speaking and the language Nexa replies in. The app's buttons stay in English.") {
                LANGUAGES.forEach { l ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { repo.setVoiceLang(l.tag) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = s.voiceLang == l.tag, onClick = { repo.setVoiceLang(l.tag) })
                        Text(l.label)
                    }
                }
                SwitchRow(
                    "Speak replies aloud",
                    "Nexa reads its answers out loud after you use voice, and always in talk mode.",
                    s.speakReplies
                ) { repo.setSpeakReplies(it) }
            }

            SectionCard("Control & safety", "You decide how much freedom the assistant has.") {
                SwitchRow(
                    "Ask before every action",
                    "ON: Nexa shows Allow / Deny before it calls, texts, taps or changes anything. OFF: it acts straight away (fully automatic).",
                    s.askConfirm
                ) { repo.setAskConfirm(it) }
                Button(onClick = onOpenPermissions, shape = RoundedCornerShape(14.dp)) {
                    Text("Permissions & control (${s.caps.size} on)")
                }
                OutlinedButton(onClick = onOpenActivity, shape = RoundedCornerShape(14.dp)) {
                    Text("Activity log")
                }
            }

            SectionCard("Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "dark" to "Dark", "light" to "Light").forEach { (id, label) ->
                        FilterChip(
                            selected = s.theme == id,
                            onClick = { repo.setTheme(id) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            SectionCard("Data") {
                TextButton(onClick = { askClear = true }) { Text("Clear chat history") }
            }

            Text(
                "Nexa 1.0.0",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }

    if (askClear) {
        AlertDialog(
            onDismissRequest = { askClear = false },
            title = { Text("Clear chat?") },
            text = { Text("This removes the conversation from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearChat()
                    askClear = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { askClear = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingTextField(label: String, initial: String, onChange: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    OutlinedTextField(
        value = value,
        onValueChange = {
            value = it
            onChange(it)
        },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    )
}
