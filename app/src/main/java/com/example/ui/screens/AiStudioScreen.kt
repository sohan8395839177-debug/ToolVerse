package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.MediaProcessingEngine
import com.example.registry.ToolAvailability
import com.example.registry.ToolDefinition
import com.example.registry.ToolRegistry
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.ToolListRow
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.viewmodel.AiAspectOption
import com.example.viewmodel.AiImageSizeOption
import com.example.viewmodel.AiImageUiState
import com.example.viewmodel.AiPersona
import com.example.viewmodel.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun AiStudioScreen(
    selectedPersona: AiPersona,
    chatMessages: List<ChatMessage>,
    isChatBusy: Boolean,
    chatError: String?,
    imageState: AiImageUiState,
    favoriteIds: Set<String>,
    onSelectPersona: (AiPersona) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onRetryChat: () -> Unit,
    onGenerateImage: (String, AiImageSizeOption, AiAspectOption) -> Unit,
    onOpenTool: (ToolDefinition) -> Unit,
    onToggleFavorite: (ToolDefinition) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Assistant", "Image Studio", "AI Tools")

    Column(modifier = modifier.fillMaxSize()) {
        // Banner Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(98.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(TvGradients.Hero)
        ) {
            AsyncImage(
                model = R.drawable.img_ai_studio_banner,
                contentDescription = "ToolVerse AI Studio",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                TvPrimary.copy(alpha = 0.86f),
                                Color(0xFF805CFF).copy(alpha = 0.62f),
                                TvSecondary.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "AI Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Powered by Gemini via Firebase AI Logic",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
                if (activeTab == 0) {
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("ai_clear_chat_btn")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Clear conversation",
                            tint = Color.White
                        )
                    }
                }
            }
        }

        TabRow(selectedTabIndex = activeTab, modifier = Modifier.padding(horizontal = 16.dp)) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("ai_tab_$idx")
                )
            }
        }

        when (activeTab) {
            0 -> AiAssistantTab(
                selectedPersona = selectedPersona,
                chatMessages = chatMessages,
                isChatBusy = isChatBusy,
                chatError = chatError,
                onSelectPersona = onSelectPersona,
                onSendMessage = onSendMessage,
                onRetryChat = onRetryChat,
                onToast = onToast
            )
            1 -> AiImageStudioTab(imageState, onGenerateImage, onToast)
            else -> AiToolsDirectoryTab(favoriteIds, onOpenTool, onToggleFavorite)
        }
    }
}

@Composable
private fun AiAssistantTab(
    selectedPersona: AiPersona,
    chatMessages: List<ChatMessage>,
    isChatBusy: Boolean,
    chatError: String?,
    onSelectPersona: (AiPersona) -> Unit,
    onSendMessage: (String) -> Unit,
    onRetryChat: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(chatMessages.size, chatMessages.lastOrNull()?.text?.length) {
        if (chatMessages.isNotEmpty()) listState.animateScrollToItem(chatMessages.lastIndex)
    }

    val starterPrompts = remember(selectedPersona) {
        when (selectedPersona) {
            AiPersona.COPILOT -> listOf(
                "Plan my week in 5 priorities",
                "Summarize pros & cons of remote work",
                "Draft a polite project update email"
            )
            AiPersona.FINANCE -> listOf(
                "Explain 2025 US federal tax brackets",
                "Compare 15-yr vs 30-yr mortgage",
                "How does a 50/30/20 budget work?"
            )
            AiPersona.DEVELOPER -> listOf(
                "Write SQL for top 5 customers",
                "Regex for 10-digit phone number",
                "Explain Kotlin StateFlow vs SharedFlow"
            )
            AiPersona.WRITER -> listOf(
                "Rewrite bio to sound crisp",
                "Write 5 catchy blog headlines",
                "Draft a short LinkedIn launch post"
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AiPersona.entries) { persona ->
                FilterChip(
                    selected = persona == selectedPersona,
                    onClick = { onSelectPersona(persona) },
                    label = { Text(persona.label) },
                    modifier = Modifier.testTag("persona_${persona.name.lowercase()}")
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chatMessages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    val bubbleShape = RoundedCornerShape(
                        topStart = 18.dp, topEnd = 18.dp,
                        bottomStart = if (msg.isUser) 18.dp else 4.dp,
                        bottomEnd = if (msg.isUser) 4.dp else 18.dp
                    )
                    Box(
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .clip(bubbleShape)
                            .then(
                                if (msg.isUser) Modifier.background(TvGradients.Primary)
                                else Modifier.background(MaterialTheme.colorScheme.surface)
                            )
                    ) {
                        Surface(
                            shape = bubbleShape,
                            color = Color.Transparent,
                            border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                if (msg.isStreaming && msg.text.isEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Thinking...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank() && !msg.id.startsWith("welcome")) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    copyToClipboard(context, "AI Reply", msg.text)
                                                    onToast("Copied reply")
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Outlined.ContentCopy,
                                                    contentDescription = "Copy reply",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (chatMessages.size <= 1) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        items(starterPrompts) { suggestion ->
                            OutlinedButton(
                                onClick = { onSendMessage(suggestion) },
                                enabled = !isChatBusy,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(suggestion, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
            if (chatError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                chatError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            TextButton(onClick = onRetryChat, enabled = !isChatBusy) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry Last Message")
                            }
                        }
                    }
                }
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask ${selectedPersona.label}...") },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input")
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val toSend = input.trim()
                        if (toSend.isNotEmpty()) {
                            onSendMessage(toSend)
                            input = ""
                        }
                    },
                    enabled = !isChatBusy && input.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("ai_send_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiImageStudioTab(
    imageState: AiImageUiState,
    onGenerateImage: (String, AiImageSizeOption, AiAspectOption) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(AiImageSizeOption.SIZE_1K) }
    var selectedAspect by remember { mutableStateOf(AiAspectOption.SQUARE) }

    val sampleIdeas = remember {
        listOf(
            "3D Glass Cube" to "Minimalist purple glass cube floating over soft morning clouds, studio lighting",
            "App Hero" to "Clean futuristic workspace desk with glowing blue hologram cards, isometric 3D render",
            "Nature" to "Serene mountain lake at sunrise with pastel reflections, ultra crisp photography"
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe the image to create") },
                placeholder = { Text("Minimalist purple glass cube floating over soft morning clouds...") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_image_prompt")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sampleIdeas) { (label, idea) ->
                    FilterChip(
                        selected = false,
                        onClick = { prompt = idea },
                        label = { Text(label) }
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Resolution & Aspect Ratio",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiImageSizeOption.entries.forEach { size ->
                        FilterChip(
                            selected = selectedSize == size,
                            onClick = { selectedSize = size },
                            label = { Text(size.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiAspectOption.entries.forEach { ratio ->
                        FilterChip(
                            selected = selectedAspect == ratio,
                            onClick = { selectedAspect = ratio },
                            label = { Text(ratio.label) }
                        )
                    }
                }
            }
        }
        item {
            GradientPrimaryButton(
                text = "Generate Image",
                leadingIcon = Icons.Outlined.AutoAwesome,
                enabled = imageState !is AiImageUiState.Loading,
                isLoading = imageState is AiImageUiState.Loading,
                onClick = { onGenerateImage(prompt, selectedSize, selectedAspect) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_generate_image_btn")
            )
        }
        item {
            when (imageState) {
                AiImageUiState.Idle -> Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Outlined.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Your generated image will appear here",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AiImageUiState.Loading -> Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Creating with Gemini Image Studio...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "This usually takes 30–60 seconds.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is AiImageUiState.Error -> Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            imageState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedButton(
                            onClick = { onGenerateImage(prompt, selectedSize, selectedAspect) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }
                is AiImageUiState.Success -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            bitmap = imageState.bitmap.asImageBitmap(),
                            contentDescription = imageState.prompt,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        val bos = ByteArrayOutputStream()
                                        imageState.bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
                                        MediaProcessingEngine.saveImageToGallery(
                                            context,
                                            bos.toByteArray(),
                                            "ToolVerse_AI_${System.currentTimeMillis()}.png",
                                            "image/png"
                                        )
                                    }
                                    result.onSuccess { onToast(it) }
                                        .onFailure { onToast(it.message ?: "Failed to save image.") }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save PNG to Gallery (${imageState.sizeLabel})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiToolsDirectoryTab(
    favoriteIds: Set<String>,
    onOpenTool: (ToolDefinition) -> Unit,
    onToggleFavorite: (ToolDefinition) -> Unit
) {
    val aiTools = remember { ToolRegistry.allTools.filter { it.availability == ToolAvailability.AI_POWERED } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                "${aiTools.size} specialized Gemini workflows ready to run.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(aiTools, key = { it.id }) { tool ->
            ToolListRow(
                tool = tool,
                isFavorite = tool.id in favoriteIds,
                onClick = { onOpenTool(tool) },
                onToggleFavorite = { onToggleFavorite(tool) }
            )
        }
    }
}
