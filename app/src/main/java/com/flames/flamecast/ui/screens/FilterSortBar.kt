// FilterSortBar.kt — v0.1.0
// v0.0.1: initial — sort-only strip (crimson edition of the TabRow look)
// v0.1.0: FILTERS — optional second dropdown (filter slot) beside the sort one.
//         Screens that don't pass a filter simply get the old sort-only bar.
package com.flames.flamecast.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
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

/** Album wall filter: all albums, or only the ones in the vault. */
enum class AlbumFilter(val label: String) {
    ALL("All albums"),
    DOWNLOADED("Downloaded only"),
}

@Composable
fun FilterSortBar(
    current: SortOption,
    options: List<SortOption>,
    onSelected: (SortOption) -> Unit,
    // Optional filter slot — omit entirely and the bar is sort-only (old behavior).
    filter: AlbumFilter? = null,
    filterOptions: List<AlbumFilter> = emptyList(),
    onFilterSelected: ((AlbumFilter) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var filterExpanded by remember { mutableStateOf(false) }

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

            // Filter slot: only drawn when the screen provides a filter.
            if (filter != null && onFilterSelected != null) {
                Box {
                    TextButton(onClick = { filterExpanded = true }) {
                        Icon(
                            Icons.Filled.FilterList,
                            contentDescription = "Filter",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            filter.label,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 13.sp,
                        )
                    }
                    DropdownMenu(expanded = filterExpanded, onDismissRequest = { filterExpanded = false }) {
                        filterOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        opt.label,
                                        color = if (opt == filter) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = {
                                    onFilterSelected(opt)
                                    filterExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
