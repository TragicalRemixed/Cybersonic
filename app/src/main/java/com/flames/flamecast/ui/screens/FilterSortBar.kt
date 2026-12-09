// FilterSortBar.kt — v0.0.1
// Shared sort/filter strip under the main tabs — crimson edition of the TabRow look.
// For now: sort only. Filters slot in later without touching the screens.
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class SortOption(val label: String) {
    ALPHABETICAL("Alphabetically"),
    TOTAL_PLAYS("Total plays"),
    RELEASE_DATE("Release date"),
}

@Composable
fun FilterSortBar(
    current: SortOption,
    options: List<SortOption>,
    onSelected: (SortOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                TextButton(onClick = { expanded = true }) {
                    Icon(
                        Icons.Filled.Sort,
                        contentDescription = "Sort",
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Sort: ${current.label}",
                        color = MaterialTheme.colorScheme.tertiary,
                        fontSize = 13.sp,
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    options.forEach { opt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    opt.label,
                                    color = if (opt == current) MaterialTheme.colorScheme.tertiary
                                        else MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                onSelected(opt)
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}
