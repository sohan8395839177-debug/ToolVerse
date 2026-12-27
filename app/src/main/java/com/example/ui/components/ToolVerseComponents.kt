package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.registry.ToolAvailability
import com.example.registry.ToolCategory
import com.example.registry.ToolDefinition
import com.example.registry.ToolRegistry
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvLavender
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvPrimaryDark
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning

fun toolIconVector(iconKey: String): ImageVector = when (iconKey) {
    "picture_as_pdf" -> Icons.Outlined.PictureAsPdf
    "image" -> Icons.Outlined.Image
    "videocam" -> Icons.Outlined.Videocam
    "calculate" -> Icons.Outlined.Calculate
    "account_balance" -> Icons.Outlined.AccountBalance
    "receipt_long" -> Icons.AutoMirrored.Outlined.ReceiptLong
    "store" -> Icons.Outlined.Store
    "favorite" -> Icons.Outlined.FavoriteBorder
    "schedule" -> Icons.Outlined.Schedule
    "swap_horiz" -> Icons.Outlined.SwapHoriz
    "text_fields" -> Icons.Outlined.TextFields
    "code" -> Icons.Outlined.Code
    "security" -> Icons.Outlined.Security
    "qr_code" -> Icons.Outlined.QrCode2
    "check_box" -> Icons.Outlined.CheckBox
    "auto_awesome" -> Icons.Outlined.AutoAwesome
    "public" -> Icons.Outlined.Public
    else -> Icons.Outlined.Build
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun shareTextContent(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

/**
 * Glossy 3D rounded icon pill with soft colored shadow, vertical gradient,
 * and subtle top-edge glass bevel highlight.
 */
@Composable
fun Icon3DBadge(
    icon: ImageVector,
    contentDescription: String?,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 21.dp,
    cornerRadius: Dp = 13.dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    val lighter = remember(accentColor) { lerp(accentColor, Color.White, 0.28f) }
    val deeper = remember(accentColor) { lerp(accentColor, Color(0xFF17152B), 0.14f) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(lighter, accentColor, deeper),
                    start = Offset.Zero,
                    end = Offset(120f, 120f)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        // Subtle top glass sheen reflection
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.26f),
                        0.48f to Color.White.copy(alpha = 0.04f),
                        1f to Color.Transparent
                    )
                )
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Premium SaaS gradient primary button with soft shadow, press scale micro-interaction,
 * subtle top bevel sheen, and loading state support.
 */
@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    cornerRadius: Dp = 14.dp,
    brush: Brush = TvGradients.Primary
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "btn_scale"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val activeBrush = if (enabled) brush else Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.outlineVariant
        )
    )
    val contentTint = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 50.dp)
            .shadow(
                elevation = if (enabled) 3.dp else 0.dp,
                shape = shape
            )
            .clip(shape)
            .background(activeBrush)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.24f) else Color.Transparent,
                shape = shape
            )
            .clickable(
                enabled = enabled && !isLoading,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.2.dp,
                color = Color.White
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = contentTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = contentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean geometric 3D ToolVerse brand mark: offset tilted Electric Blue square,
 * glossy Indigo-Purple front rounded square, subtle geometric white T, and bright 4-point spark.
 */
@Composable
fun ToolVerseLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val backSize = w * 0.72f
        val frontSize = w * 0.68f
        val backCorner = CornerRadius(w * 0.19f, w * 0.19f)
        val frontCorner = CornerRadius(w * 0.19f, w * 0.19f)

        // Offset tilted Electric Blue-to-Lavender back square
        drawContext.canvas.save()
        drawContext.canvas.translate(w * 0.49f, h * 0.50f)
        drawContext.canvas.rotate(-12f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(TvSecondary, TvLavender),
                start = Offset(-backSize / 2f, -backSize / 2f),
                end = Offset(backSize / 2f, backSize / 2f)
            ),
            topLeft = Offset(-backSize / 2f, -backSize / 2f),
            size = Size(backSize, backSize),
            cornerRadius = backCorner
        )
        drawContext.canvas.restore()

        // Glossy Indigo front rounded square
        val fLeft = (w - frontSize) / 2f
        val fTop = (h - frontSize) / 2f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF8872FF), TvPrimary, TvPrimaryDark),
                start = Offset(fLeft, fTop),
                end = Offset(fLeft + frontSize, fTop + frontSize)
            ),
            topLeft = Offset(fLeft, fTop),
            size = Size(frontSize, frontSize),
            cornerRadius = frontCorner
        )

        // Subtle top glass sheen inside front square
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                startY = fTop,
                endY = fTop + frontSize * 0.5f
            ),
            topLeft = Offset(fLeft, fTop),
            size = Size(frontSize, frontSize * 0.5f),
            cornerRadius = frontCorner
        )

        // Geometric white letter T
        val tTop = fTop + frontSize * 0.25f
        val barH = frontSize * 0.15f
        val barW = frontSize * 0.54f
        val barX = fLeft + (frontSize - barW) / 2f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(barX, tTop),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barH * 0.38f, barH * 0.38f)
        )
        val stemW = frontSize * 0.17f
        val stemH = frontSize * 0.43f
        val stemX = fLeft + (frontSize - stemW) / 2f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(stemX, tTop + barH * 0.5f),
            size = Size(stemW, stemH),
            cornerRadius = CornerRadius(stemW * 0.35f, stemW * 0.35f)
        )

        // Crisp 4-point spark symbol at top-right corner
        val cx = w * 0.85f
        val cy = h * 0.15f
        val rOuter = w * 0.15f
        val rInner = w * 0.040f
        val sparkPath = Path().apply {
            moveTo(cx, cy - rOuter)
            quadraticTo(cx + rInner * 0.4f, cy - rInner * 0.4f, cx + rOuter, cy)
            quadraticTo(cx + rInner * 0.4f, cy + rInner * 0.4f, cx, cy + rOuter)
            quadraticTo(cx - rInner * 0.4f, cy + rInner * 0.4f, cx - rOuter, cy)
            quadraticTo(cx - rInner * 0.4f, cy - rInner * 0.4f, cx, cy - rOuter)
            close()
        }
        drawPath(path = sparkPath, color = TvSecondary)
        drawCircle(color = Color.White, radius = rInner * 0.8f, center = Offset(cx, cy))
    }
}

@Composable
fun AvailabilityBadge(
    availability: ToolAvailability,
    modifier: Modifier = Modifier
) {
    val (bg, fg, label) = when (availability) {
        ToolAvailability.FUNCTIONAL -> Triple(TvSuccess.copy(alpha = 0.13f), Color(0xFF15803D), "Ready")
        ToolAvailability.AI_POWERED -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, "AI")
        ToolAvailability.REQUIRES_BACKEND -> Triple(TvWarning.copy(alpha = 0.15f), Color(0xFFB45309), "Server")
    }
    // Keep high contrast on dark surfaces for green/amber labels
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val resolvedFg = when {
        availability == ToolAvailability.FUNCTIONAL && isDark -> Color(0xFF4ADE80)
        availability == ToolAvailability.REQUIRES_BACKEND && isDark -> Color(0xFFFBBF24)
        else -> fg
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            color = resolvedFg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onActionClick),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ToolCard(
    tool: ToolDefinition,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = ToolRegistry.getCategoryById(tool.categoryId)
    val accent = category?.accentColor ?: MaterialTheme.colorScheme.primary
    val favTint by animateColorAsState(
        targetValue = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "fav_tint"
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "card_scale"
    )
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .testTag("tool_card_${tool.id}")
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = accent.copy(alpha = 0.16f)),
                onClick = onClick
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Icon3DBadge(
                    icon = toolIconVector(tool.iconKey),
                    contentDescription = tool.name,
                    accentColor = accent,
                    size = 42.dp,
                    iconSize = 21.dp,
                    cornerRadius = 13.dp
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("fav_btn_${tool.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                        tint = favTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = tool.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tool.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = category?.shortName ?: "Tool",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                AvailabilityBadge(tool.availability)
            }
        }
    }
}

@Composable
fun ToolListRow(
    tool: ToolDefinition,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = ToolRegistry.getCategoryById(tool.categoryId)
    val accent = category?.accentColor ?: MaterialTheme.colorScheme.primary
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "row_scale"
    )
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .testTag("tool_row_${tool.id}")
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = accent.copy(alpha = 0.16f)),
                onClick = onClick
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon3DBadge(
                icon = toolIconVector(tool.iconKey),
                contentDescription = tool.name,
                accentColor = accent,
                size = 44.dp,
                iconSize = 22.dp,
                cornerRadius = 13.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tool.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    AvailabilityBadge(tool.availability)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${category?.shortName ?: "Tool"} • ${tool.processingType.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                    tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun CategoryPillCard(
    category: ToolCategory,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = category.accentColor
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cat_scale"
    )
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .width(148.dp)
            .scale(scale)
            .testTag("category_card_${category.id}")
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = accent.copy(alpha = 0.16f)),
                onClick = onClick
            ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon3DBadge(
                    icon = toolIconVector(category.iconKey),
                    contentDescription = category.name,
                    accentColor = accent,
                    size = 38.dp,
                    iconSize = 19.dp,
                    cornerRadius = 12.dp
                )
                Surface(
                    color = accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = category.shortName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Workspace ${category.code}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Build,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon3DBadge(
                icon = icon,
                contentDescription = null,
                accentColor = TvPrimary,
                size = 52.dp,
                iconSize = 26.dp,
                cornerRadius = 16.dp
            )
            Spacer(Modifier.height(14.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                GradientPrimaryButton(
                    text = actionLabel,
                    onClick = onAction,
                    cornerRadius = 12.dp
                )
            }
        }
    }
}
