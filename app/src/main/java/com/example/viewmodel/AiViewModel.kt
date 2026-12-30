package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "ToolVerseAiVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf("unavailable", "overloaded", "high demand", "resource exhausted", "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded")

enum class AiPersona(val label: String, val systemInstruction: String) {
    COPILOT("ToolVerse Copilot", "You are ToolVerse Copilot, a crisp, helpful productivity assistant. Give concise, structured answers."),
    FINANCE("US Tax & Finance", "You are a US personal finance and tax explainer. Note all answers are educational estimates, not licensed advice. Use USD and 2025 US conventions."),
    DEVELOPER("Coding Architect", "You are a senior software architect helping debug JSON, SQL, regex, Kotlin, and TypeScript with minimal examples."),
    WRITER("Editorial Writer", "You are a sharp editorial writing coach helping draft, rewrite, summarize, and polish professional content.")
}

enum class AiImageSizeOption(val label: String, val sdkSize: ImageSize) {
    SIZE_1K("1K", ImageSize.SIZE_1K), SIZE_2K("2K", ImageSize.SIZE_2K), SIZE_4K("4K", ImageSize.SIZE_4K)
}

enum class AiAspectOption(val label: String, val sdkRatio: AspectRatio) {
    SQUARE("1:1", AspectRatio.SQUARE_1x1), LANDSCAPE("16:9", AspectRatio.LANDSCAPE_16x9), PORTRAIT("9:16", AspectRatio.PORTRAIT_9x16)
}

data class ChatMessage(val id: String, val isUser: Boolean, val text: String, val isStreaming: Boolean = false)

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

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(listOf(
        ChatMessage("welcome", false, "Hi! I'm ToolVerse Copilot powered by Gemini. Ask me to draft emails, explain US tax brackets, debug JSON, or brainstorm ideas.")
    ))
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

    private fun createTextModel(modelName: String, level: ThinkingLevel, sys: String?): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig { thinkingConfig = thinkingConfig { thinkingLevel = level } },
            systemInstruction = sys?.let { content { text(it) } }
        )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(primary: GenerativeModel, fallback: GenerativeModel, block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over", e)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun selectPersona(persona: AiPersona) {
        if (_selectedPersona.value == persona) return
        _selectedPersona.value = persona
        clearChat()
    }

    fun clearChat() {
        conversationHistory.clear()
        _chatError.value = null
        _chatMessages.value = listOf(ChatMessage("welcome_${System.currentTimeMillis()}", false, "Switched to ${_selectedPersona.value.label}. How can I help you?"))
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isChatBusy.value) return
        val persona = _selectedPersona.value
        val userId = "u_${System.currentTimeMillis()}"
        val botId = "m_${System.currentTimeMillis() + 1}"
        _chatError.value = null; _isChatBusy.value = true
        _chatMessages.value = _chatMessages.value + ChatMessage(userId, true, prompt) + ChatMessage(botId, false, "", true)
        viewModelScope.launch {
            try {
                val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, persona.systemInstruction)
                val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, persona.systemInstruction)
                val reply = runWithFallback(primary, fallback) { model ->
                    val acc = StringBuilder()
                    model.startChat(history = conversationHistory.toList()).sendMessageStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            val snap = acc.toString()
                            _chatMessages.value = _chatMessages.value.map { if (it.id == botId) it.copy(text = snap, isStreaming = true) else it }
                        }
                    }
                    acc.toString()
                }
                if (reply.isNotBlank()) {
                    conversationHistory.add(content("user") { text(prompt) })
                    conversationHistory.add(content("model") { text(reply) })
                    _chatMessages.value = _chatMessages.value.map { if (it.id == botId) it.copy(text = reply, isStreaming = false) else it }
                } else {
                    _chatMessages.value = _chatMessages.value.filterNot { it.id == botId }
                    _chatError.value = "Gemini returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == botId }
                _chatError.value = "Request timed out. Please try again."
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _chatMessages.value = _chatMessages.value.filterNot { it.id == botId }
                _chatError.value = e.localizedMessage ?: "AI chat request failed."
            } finally { _isChatBusy.value = false }
        }
    }

    fun runToolPrompt(toolName: String, instruction: String, userInput: String) {
        if (userInput.isBlank()) { _toolAiState.value = AiTextUiState.Error("Please enter text or a prompt first."); return }
        val sys = "You are ToolVerse's $toolName. Respond cleanly, accurately, and directly without filler."
        viewModelScope.launch {
            _toolAiState.value = AiTextUiState.Loading
            try {
                val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
                val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
                val full = runWithFallback(primary, fallback) { model ->
                    val acc = StringBuilder()
                    model.generateContentStream("$instruction\n\nInput:\n$userInput").collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) { acc.append(delta); _toolAiState.value = AiTextUiState.Streaming(acc.toString()) }
                    }
                    acc.toString()
                }
                _toolAiState.value = if (full.isNotBlank()) AiTextUiState.Success(full) else AiTextUiState.Error("Model returned an empty response.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tool AI timed out", e)
                _toolAiState.value = AiTextUiState.Error("AI request timed out.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Log.e(TAG, "Tool AI failed", e)
                _toolAiState.value = AiTextUiState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun resetToolAi() { _toolAiState.value = AiTextUiState.Idle }

    fun generateImage(prompt: String, sizeOption: AiImageSizeOption, aspectOption: AiAspectOption) {
        val clean = prompt.trim()
        if (clean.isEmpty()) { _imageState.value = AiImageUiState.Error("Enter a description to generate an image."); return }
        viewModelScope.launch {
            _imageState.value = AiImageUiState.Loading
            try {
                val config = generationConfig {
                    responseModalities = listOf(ResponseModality.IMAGE)
                    imageConfig = ImageConfig.builder().setAspectRatio(aspectOption.sdkRatio).setImageSize(sizeOption.sdkSize).build()
                }
                val model = Firebase.ai.generativeModel("gemini-nano-banana-2.1", config)
                val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                    model.generateContent(clean).candidates.firstOrNull()?.content?.parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
                }
                _imageState.value = if (bitmap != null) AiImageUiState.Success(bitmap, clean, sizeOption.label)
                else AiImageUiState.Error("No image was returned by the model.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageState.value = AiImageUiState.Error("Image generation timed out after 60 seconds.")
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "Image quota exceeded", e)
                _imageState.value = AiImageUiState.Error("Quota exceeded. Image generation requires Firebase Blaze plan or available quota.")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageState.value = AiImageUiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }
}
