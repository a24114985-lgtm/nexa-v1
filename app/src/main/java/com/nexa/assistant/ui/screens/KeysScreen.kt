package com.nexa.assistant.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexa.assistant.MainViewModel
import com.nexa.assistant.data.ApiKey
import com.nexa.assistant.ui.components.ScreenHeader
import com.nexa.assistant.ui.components.SectionCard
import com.nexa.assistant.ui.components.SwitchRow
import com.nexa.assistant.ui.components.appBackground
import java.text.NumberFormat

@Composable
fun KeysScreen(vm: MainViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val repo = vm.repo
    var deleteTarget by remember { mutableStateOf<ApiKey?>(null) }
    var newLabel by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }
    var showNew by remember { mutableStateOf(false) }
    var limitText by remember(s.dailyLimit) { mutableStateOf(s.dailyLimit.toString()) }

    val totalRequests = s.usageToday.values.sumOf { it.requests }
    val totalTokens = s.usageToday.values.sumOf { it.tokens }
    val fraction = if (s.dailyLimit > 0) (totalRequests.toFloat() / s.dailyLimit).coerceIn(0f, 1f) else 0f
    val animated by animateFloatAsState(fraction, tween(500), label = "usage")
    val nf = NumberFormat.getInstance()

    Column(
        Modifier
            .fillMaxSize()
            .background(appBackground())
            .statusBarsPadding()
    ) {
        ScreenHeader("API keys & usage", onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard(
                "Today's usage",
                "Counted inside the app. Google resets daily limits at midnight Pacific Time."
            ) {
                Text(
                    "${nf.format(totalRequests)} requests  •  ${nf.format(totalTokens)} tokens",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                LinearProgressIndicator(
                    progress = { animated },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = if (fraction > 0.85f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Text(
                    "${(fraction * 100).toInt()}% of your daily request budget (${nf.format(s.dailyLimit)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { v ->
                        limitText = v.filter { it.isDigit() }.take(7)
                        limitText.toIntOrNull()?.let { if (it > 0) repo.setDailyLimit(it) }
                    },
                    label = { Text("Daily request budget (set it from AI Studio's limits)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }

            SectionCard("Your keys", "Nexa uses the active key. If it hits its limit, it can switch to the next one.") {
                if (s.keys.isEmpty()) {
                    Text("No keys yet. Add one below.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                s.keys.forEach { k ->
                    val usage = s.usageToday[k.id]
                    val isActive = k.id == s.activeKeyId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        k.label + if (isActive) "  •  ACTIVE" else "",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        k.masked,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { deleteTarget = k }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete key")
                                }
                            }
                            Text(
                                "Today: ${usage?.requests ?: 0} requests, ${nf.format(usage?.tokens ?: 0L)} tokens" +
                                    if ((usage?.errors ?: 0) > 0) ", ${usage?.errors} errors" else "",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (usage?.limited == true) {
                                Text(
                                    "This key hit its limit today.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (!isActive) {
                                TextButton(onClick = { repo.setActive(k.id) }) { Text("Use this key") }
                            }
                        }
                    }
                }

                if (showNew) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = newKey,
                        onValueChange = { newKey = it },
                        label = { Text("Paste new API key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Row {
                        Button(
                            onClick = {
                                repo.addKey(newLabel, newKey)
                                newLabel = ""
                                newKey = ""
                                showNew = false
                            },
                            enabled = newKey.trim().length >= 20,
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Add key") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { showNew = false }) { Text("Cancel") }
                    }
                } else {
                    Button(onClick = { showNew = true }, shape = RoundedCornerShape(14.dp)) { Text("Add a new key") }
                }
                OutlinedButton(
                    onClick = { uri.openUri(AI_STUDIO_KEY_URL) },
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Get a free key from AI Studio") }
            }

            SectionCard("Behaviour") {
                SwitchRow(
                    "Switch keys automatically",
                    "When a key hits its limit, try the next key instead of stopping.",
                    s.autoRotate
                ) { repo.setAutoRotate(it) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    deleteTarget?.let { k ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${k.label}\"?") },
            text = { Text("The key is removed from this phone. Your key on Google's side is not deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    repo.removeKey(k.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}
