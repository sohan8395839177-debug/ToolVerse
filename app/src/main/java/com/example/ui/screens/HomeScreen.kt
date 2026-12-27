package com.example.ui.screens

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.firebase.RecentToolRecord
import com.example.registry.ToolDefinition
import com.example.registry.ToolRegistry
import com.example.ui.components.CategoryPillCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.ToolCard
import com.example.ui.components.ToolListRow
import com.example.ui.components.ToolVerseLogoMark
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvLightActiveBorder
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess

@Composable
fun HomeScreen(
    userDisplayName: String,
    userPhotoUrl: String?,
    isDarkMode: Boolean,
    unreadNotifications: Int,
    favoriteIds: Set<String>,
    recentTools: List<RecentToolRecord>,
    onToggleDarkMode: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenExplore: (categoryId: String?, initialQuery: String?) -> Unit,
    onOpenAiStudio: () -> Unit,
    onOpenTool: (ToolDefinition) -> Unit,
    onToggleFavorite: (ToolDefinition) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstName = userDisplayName.substringBefore(" ").ifBlank { "there" }
    val recentDefs = recentTools.mapNotNull { ToolRegistry.getToolById(it.toolId) }.take(4)
    val favoriteDefs = ToolRegistry.allTools.filter { it.id in favoriteIds }.take(4)
    val trendingDefs = ToolRegistry.trendingTools.take(6)

    // Subtle floating 3D micro-animation for hero live pill
    val floatTransition = rememberInfiniteTransition(label = "hero_float")
    val pillBob by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = -3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pill_bob"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (isDarkMode) {
                        listOf(
                            Color(0xFF151930),
                            MaterialTheme.colorScheme.background
                        )
                    } else {
                        listOf(
                            Color(0xFFF0ECFF).copy(alpha = 0.7f),
                            MaterialTheme.colorScheme.background
                        )
                    }
                )
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Branded 3D Welcome Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolVerseLogoMark(size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ToolVerse",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Text(
                        text = "Welcome back, $firstName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 3.dp
                ) {
                    IconButton(
                        onClick = onToggleDarkMode,
                        modifier = Modifier.testTag("theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 3.dp
                ) {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("notifications_btn")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifications > 0) {
                                    Badge(containerColor = TvPrimary) {
                                        Text(
                                            unreadNotifications.coerceAtMost(99).toString(),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenAccount)
                        .testTag("profile_avatar_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(TvGradients.Primary)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!userPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = "Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = firstName.first().uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating 3D Universal Search Bar
        item {
            val searchShape = RoundedCornerShape(18.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("home_search_pill")
                    .clip(searchShape)
                    .clickable { onOpenExplore(null, "") },
                shape = searchShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isDarkMode) MaterialTheme.colorScheme.outlineVariant else TvLightActiveBorder.copy(alpha = 0.65f)
                ),
                tonalElevation = 0.dp,
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Search ${ToolRegistry.allTools.size} tools (PDF, tax, QR, AI...)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Explore",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Stunning 3D Glassmorphic Hero Banner
        item {
            val heroShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(heroShape)
                    .background(TvGradients.Hero)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = heroShape
                    )
                    .clickable(onClick = onOpenAiStudio)
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_banner,
                    contentDescription = "ToolVerse 3D smart workspace",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Gentle left-side scrim so white copy pops while right 3D glass art shines clearly
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to TvPrimary.copy(alpha = 0.80f),
                                0.52f to Color(0xFF6C4DFF).copy(alpha = 0.42f),
                                1.0f to Color.Transparent
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                        .fillMaxWidth(0.70f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.graphicsLayer { translationY = pillBob * density },
                        color = Color.White.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "LIVE AI STUDIO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = "Everything You Need.\nOne Smart Space.",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenAiStudio)
                            .testTag("hero_open_ai_btn"),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = TvPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Launch AI Studio",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = TvPrimary
                            )
                        }
                    }
                }
            }
        }

        // 3D Statistics Cards Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChipCard(
                    label = "Registered",
                    value = "${ToolRegistry.allTools.size}",
                    accent = TvPrimary,
                    icon = Icons.Outlined.GridView,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "Ready Local",
                    value = "${ToolRegistry.functionalCount}",
                    accent = TvSuccess,
                    icon = Icons.Outlined.Verified,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "AI Tools",
                    value = "${ToolRegistry.aiPoweredCount}",
                    accent = TvSecondary,
                    icon = Icons.Outlined.Bolt,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Categories Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Browse Categories",
                    subtitle = "${ToolRegistry.categories.size} organized workspaces",
                    actionLabel = "View All",
                    onActionClick = { onOpenExplore(null, null) }
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(ToolRegistry.categories, key = { it.id }) { cat ->
                        CategoryPillCard(
                            category = cat,
                            count = ToolRegistry.countInCategory(cat.id),
                            onClick = { onOpenExplore(cat.id, null) }
                        )
                    }
                }
            }
        }

        // Recently Used
        if (recentDefs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "Continue Where You Left Off")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        recentDefs.forEach { tool ->
                            ToolListRow(
                                tool = tool,
                                isFavorite = tool.id in favoriteIds,
                                onClick = { onOpenTool(tool) },
                                onToggleFavorite = { onToggleFavorite(tool) }
                            )
                        }
                    }
                }
            }
        }

        // Pinned Favorites
        if (favoriteDefs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Your Favorites",
                        actionLabel = "Manage",
                        onActionClick = { onOpenExplore(null, null) }
                    )
                    ToolGridPairs(
                        tools = favoriteDefs,
                        favoriteIds = favoriteIds,
                        onOpenTool = onOpenTool,
                        onToggleFavorite = onToggleFavorite
                    )
                }
            }
        }

        // Popular Tools
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Most Popular Tools",
                    subtitle = "Top everyday calculators & utilities",
                    actionLabel = "Explore",
                    onActionClick = { onOpenExplore(null, null) }
                )
                ToolGridPairs(
                    tools = ToolRegistry.popularTools.take(6),
                    favoriteIds = favoriteIds,
                    onOpenTool = onOpenTool,
                    onToggleFavorite = onToggleFavorite
                )
            }
        }

        // Trending Tools Horizontal Strip
        if (trendingDefs.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Trending Now",
                        subtitle = "Fast-rising tools this week",
                        actionLabel = "See All",
                        onActionClick = { onOpenExplore(null, null) }
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(trendingDefs, key = { it.id }) { tool ->
                            ToolCard(
                                tool = tool,
                                isFavorite = tool.id in favoriteIds,
                                onClick = { onOpenTool(tool) },
                                onToggleFavorite = { onToggleFavorite(tool) },
                                modifier = Modifier.width(196.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recommended Tools
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Recommended for You",
                    subtitle = "High-impact productivity picks"
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToolRegistry.recommendedTools.forEach { tool ->
                        ToolListRow(
                            tool = tool,
                            isFavorite = tool.id in favoriteIds,
                            onClick = { onOpenTool(tool) },
                            onToggleFavorite = { onToggleFavorite(tool) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChipCard(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Icon3DBadge(
                icon = icon,
                contentDescription = label,
                accentColor = accent,
                size = 30.dp,
                iconSize = 16.dp,
                cornerRadius = 9.dp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ToolGridPairs(
    tools: List<ToolDefinition>,
    favoriteIds: Set<String>,
    onOpenTool: (ToolDefinition) -> Unit,
    onToggleFavorite: (ToolDefinition) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tools.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ToolCard(
                    tool = pair[0],
                    isFavorite = pair[0].id in favoriteIds,
                    onClick = { onOpenTool(pair[0]) },
                    onToggleFavorite = { onToggleFavorite(pair[0]) },
                    modifier = Modifier.weight(1f)
                )
                if (pair.size > 1) {
                    ToolCard(
                        tool = pair[1],
                        isFavorite = pair[1].id in favoriteIds,
                        onClick = { onOpenTool(pair[1]) },
                        onToggleFavorite = { onToggleFavorite(pair[1]) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
