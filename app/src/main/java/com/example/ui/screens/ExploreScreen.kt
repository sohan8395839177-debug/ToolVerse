package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.registry.ToolDefinition
import com.example.registry.ToolFilterMode
import com.example.registry.ToolRegistry
import com.example.registry.ToolSortMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ToolListRow
import com.example.ads.CollapsibleBannerAdSlot
import com.example.ui.theme.TvLightActiveBorder
import com.example.ui.theme.TvPrimary

@Composable
fun ExploreScreen(
    initialCategoryId: String?,
    favoriteIds: Set<String>,
    disabledToolIds: Set<String>,
    onOpenTool: (ToolDefinition) -> Unit,
    onToggleFavorite: (ToolDefinition) -> Unit,
    canRequestAds: Boolean = false,
    isAdFree: Boolean = false,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var selectedCategoryId by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var filterMode by remember { mutableStateOf(ToolFilterMode.ALL) }
    var sortMode by remember { mutableStateOf(ToolSortMode.POPULARITY) }
    var isGridView by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var visibleLimit by remember { mutableIntStateOf(24) }

    val results by remember(query, selectedCategoryId, filterMode, sortMode, favoriteIds, disabledToolIds) {
        derivedStateOf {
            ToolRegistry.search(query, selectedCategoryId, filterMode, sortMode, favoriteIds, disabledToolIds)
        }
    }
    val visibleTools = results.take(visibleLimit)

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.primary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
        containerColor = MaterialTheme.colorScheme.surface
    )
    val chipBorder = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = false,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        selectedBorderColor = TvLightActiveBorder
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Elevated header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Explore Tools",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "${results.size} of ${ToolRegistry.allTools.size} registered tools",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 3.dp
                    ) {
                        IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("explore_sort_btn")) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = "Sort tools",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        ToolSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text("Sort: ${mode.label}") },
                                onClick = { sortMode = mode; showSortMenu = false }
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 3.dp
                ) {
                    IconButton(
                        onClick = { isGridView = !isGridView },
                        modifier = Modifier.testTag("explore_view_toggle")
                    ) {
                        Icon(
                            imageVector = if (isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                            contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Elevated Search Field Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; visibleLimit = 24 },
                    placeholder = { Text("Search by tool name, task, or category") },
                    leadingIcon = {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = TvPrimary,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp)
                        .testTag("explore_search_input")
                )
            }
        }

        // Availability / Mode Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ToolFilterMode.entries) { mode ->
                    FilterChip(
                        selected = filterMode == mode,
                        onClick = { filterMode = mode; visibleLimit = 24 },
                        label = { Text(mode.label, fontWeight = if (filterMode == mode) FontWeight.SemiBold else FontWeight.Medium) },
                        colors = chipColors,
                        border = chipBorder,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("filter_chip_${mode.name.lowercase()}")
                    )
                }
            }
        }

        // Category Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null; visibleLimit = 24 },
                        label = { Text("All Categories") },
                        colors = chipColors,
                        border = chipBorder,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                items(ToolRegistry.categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                            visibleLimit = 24
                        },
                        label = { Text("${cat.code} · ${cat.shortName}") },
                        colors = chipColors,
                        border = chipBorder,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        if (results.isEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                EmptyStateCard(
                    title = "No matching tools",
                    message = "Try clearing your filters or searching a broader keyword like 'PDF', 'Tax', or 'JSON'.",
                    icon = Icons.Outlined.SearchOff,
                    actionLabel = "Reset Filters",
                    onAction = {
                        query = ""
                        selectedCategoryId = null
                        filterMode = ToolFilterMode.ALL
                    }
                )
            }
        } else if (isGridView) {
            item {
                ToolGridPairs(
                    tools = visibleTools,
                    favoriteIds = favoriteIds,
                    onOpenTool = onOpenTool,
                    onToggleFavorite = onToggleFavorite
                )
            }
        } else {
            items(visibleTools, key = { it.id }) { tool ->
                ToolListRow(
                    tool = tool,
                    isFavorite = tool.id in favoriteIds,
                    onClick = { onOpenTool(tool) },
                    onToggleFavorite = { onToggleFavorite(tool) }
                )
            }
        }

        if (results.size > visibleLimit) {
            item {
                OutlinedButton(
                    onClick = { visibleLimit += 30 },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, TvLightActiveBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("load_more_tools_btn")
                ) {
                    Text(
                        "Load More (${results.size - visibleLimit} remaining)",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (!isAdFree && canRequestAds) {
            item(key = "explore_banner_ad") {
                Spacer(Modifier.height(6.dp))
                CollapsibleBannerAdSlot(
                    canRequestAds = canRequestAds,
                    isAdFree = isAdFree
                )
            }
        }
    }
}
