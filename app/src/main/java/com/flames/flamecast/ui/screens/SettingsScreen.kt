package com.flames.flamecast.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flames.flamecast.data.ServerProfile

/**
 * Two profiles suggested by default: the LAN IP and the Tailscale MagicDNS
 * name of the Mac mini M4 Pro. Swap host/port for your real values.
 *
 * NOTE: intentionally skeletal in Part 1 — full editable profile form
 * (name/url/user/password fields, add/delete/test connection via ping.view)
 * lands in Part 2. The compiler will flag the unfinished text-field wiring;
 * that is expected.
 */
@Composable
fun SettingsScreen(
    servers: com.flames.flamecast.data.ServersState,
    onSave: (List<ServerProfile>, Int) -> Unit,
) {
    var editable by remember(servers) {
        mutableStateOf(
            servers.profiles.ifEmpty {
                listOf(
                    ServerProfile("Home LAN", "http://192.168.1.50:4533", "", ""),
                    ServerProfile("Tailscale", "http://mac-mini-m4-pro.tailnet-name.ts.net:4533", "", ""),
                )
            }
        )
    }
    var active by remember(servers) { mutableIntStateOf(servers.activeIndex) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Servers", style = MaterialTheme.typography.headlineSmall)
        editable.forEachIndexed { i, p ->
            ElevatedCard {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RadioButton(selected = active == i, onClick = { active = i })
                    Text(p.name)
                }
            }
        }
    }
}
