package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.firebase.AI_FALLBACK_MODEL
import com.example.firebase.AI_IMAGE_MODEL
import com.example.firebase.AI_IMAGE_TIMEOUT_MS
import com.example.firebase.AI_PRIMARY_MODEL
import com.example.firebase.AiClientHelper
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "ToolVerseAiVM"

enum class AiPersona(val label: String, val systemInstruction: String) {
    COPILOT(
        "ToolVerse Copilot",
        "You are ToolVerse Copilot, a crisp, helpful productivity assistant. Give concise, structured answers."
    ),
    FINANCE(
        "US Tax & Finance",
        "You are a US personal finance and tax explainer. Note all answers are educational estimates, not licensed advice. Use USD and 2025 US conventions."
    ),
    DEVELOPER(
        "Coding Architect",
        "You are a senior software architect helping debug JSON, SQL, regex, Kotlin, and TypeScript with minimal examples."
    ),
    WRITER(
        "Editorial Writer",
        "You are a sharp editorial writing coach helping draft, rewrite, summarize, and polish professional content."
    )
}

enum class AiImageSizeOption(val label: String, val sdkSize: ImageSize) {
    SIZE_1K("1K", ImageSize.SIZE_1K),
    SIZE_2K("2K", ImageSize.SIZE_2K),
    SIZE_4K("4K", ImageSize.SIZE_4K)
}

enum class AiAspectOption(val label: String, val sdkRatio: AspectRatio) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT("9:16", AspectRatio.PORTRAIT_9x16)
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface AiTextUiState {
    data object Idle : AiTextUiState
    data object Loading : AiTextUiState
    data class Streaming(val text: String) : AiTextUiState
    data class Success(val text: String) : AiTextUiState
    data class Error(val message: String) : AiTextUiState
}

sealed interface AiImageUiState {
    data object Idle : AiImageUiState
    data object Loading : AiImageUiState
    data class Success(val bitmap: Bitmap, val prompt: String, val sizeLabel: String) : AiImageUiState
    data class Error(val message: String) : AiImageUiState
}

class AiViewModel : ViewModel() {
    private val _selectedPersona = MutableStateFlow(AiPersona.COPILOT)
    val selectedPersona: StateFlow<AiPersona> = _selectedPersona.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                "welcome",
                false,
                "Hi! I'm ToolVerse Copilot powered by Gemini. Ask me to draft emails, explain tax brackets, debug JSON/SQL, summarize notes, or brainstorm ideas."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatBusy = MutableStateFlow(false)
    val isChatBusy: StateFlow<Boolean> = _isChatBusy.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _toolAiState = MutableStateFlow<AiTextUiState>(AiTextUiState.Idle)
    val toolAiState: StateFlow<AiTextUiState> = _toolAiState.asStateFlow()

    private val _imageState = MutableStateFlow<AiImageUiState>(AiImageUiState.Idle)
    val imageState: StateFlow<AiImageUiState> = _imageState.asStateFlow()

    private val conversationHistory = mutableListOf<Content>()
    private var chatJob: Job? = null
    private var toolJob: Job? = null
    private var imageJob: Job? = null
    private var lastPromptText: String? = null

    fun selectPersona(persona: AiPersona) {
        if (_selectedPersona.value == persona) return
        _selectedPersona.value = persona
        clearChat()
    }

    fun clearChat() {
        chatJob?.cancel()
        chatJob = null
        _isChatBusy.value = false
        conversationHistory.clear()
        _chatError.value = null
        lastPromptText = null
        _chatMessages.value = listOf(
            ChatMessage(
                "welcome_${System.currentTimeMillis()}",
                false,
                "Switched to ${_selectedPersona.value.label}. How can I help you?"
            )
        )
    }

    fun retryLastChat() {
        val last = lastPromptText ?: return
        sendChatMessage(last)
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isChatBusy.value) return
        lastPromptText = prompt
        val persona = _selectedPersona.value
        val userId = "u_${System.currentTimeMillis()}"
        val botId = "m_${System.currentTimeMillis() + 1}"
        _chatError.value = null
        _isChatBusy.value = true
        _chatMessages.value = _chatMessages.value + ChatMessage(userId, true, prompt) + ChatMessage(botId, false, "", true)

        chatJob = viewModelScope.launch {
            try {
                val primary = AiClientHelper.createTextModel(AI_PRIMARY_MODEL, ThinkingLevel.LOW, persona.systemInstruction)
                val fallback = AiClientHelper.createTextModel(AI_FALLBACK_MODEL, ThinkingLevel.MINIMAL, persona.systemInstruction)
                val historySnapshot = conversationHistory.toList()
                val reply = AiClientHelper.runWithFallback(primary, fallback) { model ->
                    val acc = StringBuilder()
                    model.startChat(history = historySnapshot).sendMessageStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            val snap = acc.toString()
                            _chatMessages.value = _chatMessages.value.map {
                                if (it.id == botId) it.copy(text = snap, isStreaming = true) else it
                            }
                        }
                    }
                    acc.toString()
                }
                if (reply.isNotBlank()) {
                    conversationHistory.add(content("user") { text(prompt) })
                    conversationHistory.add(content("model") { text(reply) })
                    _chatMessages.value = _chatMessages.value.map {
                        if (it.id == botId) it.copy(text = reply, isStreaming = false) else it
                    }
                } else {
                    _chatMessages.value = _chatMessages.value.filterNot { it.id == botId }
                    _chatError.value = "Gemini returned an empty response. Please try again."
                }
            } catch (e: CancellationException) {
                _chatMessages.value = _chatMessages.value.filterNot { it.id == botId && it.text.isEmpty() }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == botId }
                _chatError.value = AiClientHelper.formatAiError(e)
            } finally {
                _isChatBusy.value = false
            }
        }
    }

    fun runToolPrompt(toolName: String, instruction: String, userInput: String) {
        val cleanInput = userInput.trim()
        if (cleanInput.isEmpty()) {
            _toolAiState.value = AiTextUiState.Error("Please enter text or tap a sample prompt first.")
            return
        }
        toolJob?.cancel()
        val sys = "You are ToolVerse's $toolName. $instruction Respond cleanly, accurately, and directly without filler preamble."
        toolJob = viewModelScope.launch {
            _toolAiState.value = AiTextUiState.Loading
            try {
                val primary = AiClientHelper.createTextModel(AI_PRIMARY_MODEL, ThinkingLevel.LOW, sys)
                val fallback = AiClientHelper.createTextModel(AI_FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)
                val full = AiClientHelper.runWithFallback(primary, fallback) { model ->
                    val acc = StringBuilder()
                    model.generateContentStream(cleanInput).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            _toolAiState.value = AiTextUiState.Streaming(acc.toString())
                        }
                    }
                    acc.toString()
                }
                _toolAiState.value = if (full.isNotBlank()) {
                    AiTextUiState.Success(full)
                } else {
                    AiTextUiState.Error("Gemini returned an empty response. Please try again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tool AI failed for $toolName", e)
                _toolAiState.value = AiTextUiState.Error(AiClientHelper.formatAiError(e))
            }
        }
    }

    fun resetToolAi() {
        toolJob?.cancel()
        toolJob = null
        _toolAiState.value = AiTextUiState.Idle
    }

    fun generateImage(prompt: String, sizeOption: AiImageSizeOption, aspectOption: AiAspectOption) {
        val clean = prompt.trim()
        if (clean.isEmpty()) {
            _imageState.value = AiImageUiState.Error("Enter a description to generate an image.")
            return
        }
        imageJob?.cancel()
        imageJob = viewModelScope.launch {
            _imageState.value = AiImageUiState.Loading
            try {
                val config = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(aspectOption.sdkRatio)
                        .setImageSize(sizeOption.sdkSize)
                        .build()
                }
                val model = Firebase.ai.generativeModel(AI_IMAGE_MODEL, config)
                val bitmap = withTimeout(AI_IMAGE_TIMEOUT_MS) {
                    model.generateContent(clean).candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
                }
                _imageState.value = if (bitmap != null) {
                    AiImageUiState.Success(bitmap, clean, sizeOption.label)
                } else {
                    AiImageUiState.Error("No image was returned by the model. Try adjusting your prompt.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageState.value = AiImageUiState.Error(AiClientHelper.formatAiError(e, isImage = true))
            }
        }
    }
}
