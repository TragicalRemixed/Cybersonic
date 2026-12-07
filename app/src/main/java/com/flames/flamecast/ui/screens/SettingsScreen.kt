// SettingsScreen.kt — v0.1.2
// v0.1.1: fix corrupted Name field
// v0.1.2: fix — accept modifier param so caller can apply insets padding (content was hidden under status bar)
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flames.flamecast.data.ServerProfile

/**
 * The real deal now: edit every profile field, add/remove servers,
 * tap a radio to make one active, "Test" pings it, Save persists via DataStore.
 */
@Composable
fun SettingsScreen(
    servers: com.flames.flamecast.data.ServersState,
    testMessage: String?,
    onTest: (ServerProfile) -> Unit,
    onSave: (List<ServerProfile>, Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editable by remember(servers) { mutableStateOf(servers.profiles.toList()) }
    var active by remember(servers) { mutableIntStateOf(servers.activeIndex) }

    fun update(index: Int, transform: (ServerProfile) -> ServerProfile) {
        editable = editable.toMutableList().also { it[index] = transform(it[index]) }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Servers", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = {
                editable = editable + ServerProfile("New server", "http://", "", "")
                active = editable.lastIndex
            }) {
                Icon(Icons.Filled.Add, contentDescription = "Add server")
            }
        }

        if (testMessage != null) {
            Text(testMessage, style = MaterialTheme.typography.bodySmall,
                 color = MaterialTheme.colorScheme.primary)
        }

        editable.forEachIndexed { i, p ->
            ElevatedCard {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = active == i, onClick = { active = i })
                        OutlinedTextField(
                            value = p.name,
                            onValueChange = { v -> update(i) { it.copy(name = v) } },
                            label = { Text("Name") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        IconButton(onClick = {
                            editable = editable.filterIndexed { idx, _ -> idx != i }
                            if (active >= editable.size) active = (editable.size - 1).coerceAtLeast(0)
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete server")
                        }
                    }
                    OutlinedTextField(
                        value = p.baseUrl,
                        onValueChange = { v -> update(i) { it.copy(baseUrl = v.trim()) } },
                        label = { Text("Server URL (e.g. http://192.168.1.50:4533)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = p.username,
                        onValueChange = { v -> update(i) { it.copy(username = v) } },
                        label = { Text("Username") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = p.password,
                        onValueChange = { v -> update(i) { it.copy(password = v) } },
                        label = { Text("Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    OutlinedButton(onClick = { onTest(p) }) {
                        Text("Test connection")
                    }
                }
            }
        }

        if (editable.isEmpty()) {
            Text("No servers configured. Tap + to add one.",
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onSave(editable, active) }, enabled = editable.isNotEmpty()) {
                Text("Save")
            }
            OutlinedButton(onClick = onClose) { Text("Close") }
        }
    }
}
