package com.flames.flamecast.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flames.flamecast.data.CacheSizes
import com.flames.flamecast.data.ServerProfile

@Composable
fun SettingsScreen(
    servers: com.flames.flamecast.data.ServersState,
    testMessage: String?,
    onTest: (ServerProfile) -> Unit,
    onSave: (List<ServerProfile>, Int) -> Unit,
    onClose: () -> Unit,
    cacheSizeGb: Long,
    onCacheSizeChange: (Long) -> Unit,
    vaultStats: com.flames.flamecast.playback.VaultStats,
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
        // ---------- Servers (TOP) ----------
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

        // ---------- Playback cache size (BELOW) ----------
        CacheSizeSetting(cacheSizeGb, onCacheSizeChange)

        // ---------- Vault (permanent downloads) — info only ----------
        VaultStatsRow(vaultStats)

        // ---------- Save / Close ----------
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onSave(editable, active) }, enabled = editable.isNotEmpty()) {
                Text("Save")
            }
            OutlinedButton(onClick = onClose) { Text("Close") }
        }
    }
}

/** Vault totals row: informational twin of the cache size row.
 *  Icon + label on the left, "N albums / X GB" value on the right — tappable-looking
 *  text but NOT interactive (it's a readout, not a setting).
 *  NOTE: the byte figure measures the whole offline cache folder (vaulted
 *  downloads + stream cache share it) — labeled "Offline storage" to stay honest. */
@Composable
private fun VaultStatsRow(stats: com.flames.flamecast.playback.VaultStats) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Filled.Storage,
            contentDescription = "Offline storage",
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Column(Modifier.weight(1f)) {
            Text("Offline storage", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Vaulted albums and cached songs on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "${stats.albums} album" + (if (stats.albums == 1) "" else "s") + " / " + stats.sizeLabel(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Playback cache size row: icon, label, dropdown (1/2/5/10 GB). */
@Composable
private fun CacheSizeSetting(currentGb: Long, onChange: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Filled.Storage,
            contentDescription = "Storage",
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Column(Modifier.weight(1f)) {
            Text("Offline playback cache", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Songs you play are stored here for offline replay. Applies on next app launch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            TextButton(onClick = { expanded = true }) {
                Text("$currentGb GB", color = MaterialTheme.colorScheme.primary)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                CacheSizes.OPTIONS.forEach { gb ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                "$gb GB",
                                color = if (gb == currentGb) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            onChange(gb)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
