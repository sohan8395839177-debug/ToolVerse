package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "ToolVerseAiClient"

const val AI_PRIMARY_MODEL = "gemini-4-hydrogen"
const val AI_FALLBACK_MODEL = "gemini-3.5-flash-lite"
const val AI_IMAGE_MODEL = "gemini-nano-banana-2.1"
const val AI_PRIMARY_TIMEOUT_MS = 25_000L
const val AI_FALLBACK_TIMEOUT_MS = 35_000L
const val AI_IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiToolProfile(
    val inputLabel: String,
    val placeholder: String,
    val systemPrompt: String,
    val samples: List<Pair<String, String>>
)

object AiClientHelper {

    fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction?.let { content { text(it) } }
    )

    fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(AI_PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($AI_PRIMARY_MODEL) timed out; falling back to $AI_FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model ($AI_PRIMARY_MODEL) hit transient failure; falling back to $AI_FALLBACK_MODEL", e)
        }
        return withTimeout(AI_FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamMultimodalWithFallback(
        inputContent: Content,
        systemInstruction: String? = null,
        onChunk: ((String) -> Unit)? = null
    ): String {
        val primary = createTextModel(AI_PRIMARY_MODEL, ThinkingLevel.LOW, systemInstruction)
        val fallback = createTextModel(AI_FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemInstruction)
        return runWithFallback(primary, fallback) { model ->
            val acc = StringBuilder()
            model.generateContentStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk?.invoke(acc.toString())
                }
            }
            acc.toString()
        }
    }

    /** Removes accidental triple-backtick fences from raw file exports (CSV/SRT/VTT). */
    fun stripFileCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutOpen.trimEnd().removeSuffix("```").trim()
    }

    fun formatAiError(error: Throwable, isImage: Boolean = false): String {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            error is TimeoutCancellationException ->
                if (isImage) "Image generation timed out after 60 seconds. Please try a simpler prompt."
                else "Gemini timed out while responding. Check your connection and tap Retry."
            "app check" in lower || "403" in lower ->
                "App Check verification failed (HTTP 403). Please update or re-verify this build's App Check configuration."
            error is QuotaExceededException || "429" in lower || "quota" in lower || "resource_exhausted" in lower ->
                if (isImage) "Image quota exceeded. Gemini Image Studio requires an active Firebase Blaze plan or available quota."
                else "AI rate limit reached (429). Please wait a few seconds and retry."
            "unknownhost" in lower || "unable to resolve" in lower || "network" in lower || "connection" in lower ->
                "No internet connection detected. Connect to Wi-Fi or mobile data and try again."
            "safety" in lower || "blocked" in lower ->
                "The request was blocked by safety filters. Please rephrase your input and try again."
            raw.isNotBlank() -> raw
            else -> if (isImage) "Image generation failed." else "AI request failed. Please try again."
        }
    }

    fun profileForTool(toolName: String, description: String): AiToolProfile {
        val key = toolName.lowercase()
        return when {
            "summarizer" in key -> AiToolProfile(
                inputLabel = "Paste article, notes, or document text",
                placeholder = "Paste long text here to get a clean TL;DR, key takeaways, and action points...",
                systemPrompt = "Return: 1) TL;DR (2 sentences), 2) Key Takeaways (bullet points), 3) Action Items if any. Keep it crisp and faithful to the input.",
                samples = listOf(
                    "Meeting notes" to "Q2 roadmap sync: Launch dark mode by May 10, fix login timeout on Android 12, hire 1 backend engineer. Budget approved at \$45k. Sarah owns release notes; Raj owns QA sign-off.",
                    "Tech article" to "Edge caching stores static and semi-dynamic assets on regional servers close to users, cutting latency from 250ms to under 40ms while reducing origin database load by up to 70%."
                )
            )
            "email writer" in key -> AiToolProfile(
                inputLabel = "Describe the email goal & key points",
                placeholder = "e.g., Follow up politely after a product demo, ask for feedback by Friday...",
                systemPrompt = "Write a polished, natural email with: Subject line, Greeting, concise Body (under 150 words), and Sign-off. Avoid robotic buzzwords.",
                samples = listOf(
                    "Client follow-up" to "Follow up with Maya after Tuesday's app demo. Mention we added PDF export and ask if she wants a 15-min review Friday.",
                    "Leave request" to "Request 2 days PTO next Thursday-Friday for family travel. Confirm all sprint tickets are handed off."
                )
            )
            "grammar" in key || "tone" in key -> AiToolProfile(
                inputLabel = "Paste draft text to polish",
                placeholder = "Paste your sentence or paragraph to fix grammar and improve clarity...",
                systemPrompt = "Provide: 1) Corrected Version (natural & crisp), 2) Professional Tone Variant, 3) Quick list of key fixes made.",
                samples = listOf(
                    "Fix email" to "hi team, i am sending the report late becuz the data was not ready yesterday, please check and tell me if anything looks weird.",
                    "Tighten bio" to "I am a very passionate hard working developer who loves making good mobile apps for users using android kotlin."
                )
            )
            "translator" in key -> AiToolProfile(
                inputLabel = "Enter text & target language",
                placeholder = "e.g., Translate to Hindi: Welcome to our new workspace!",
                systemPrompt = "Translate naturally preserving tone and idioms. If no target language is specified, translate between English and Hindi. Provide the translation cleanly plus a brief pronunciation or tone tip if helpful.",
                samples = listOf(
                    "To Hindi" to "Translate to Hindi: Your order has been confirmed and will arrive tomorrow morning.",
                    "To Spanish" to "Translate to Spanish: Thank you for joining today's planning session."
                )
            )
            "sql" in key -> AiToolProfile(
                inputLabel = "Describe the SQL query you need",
                placeholder = "e.g., Find top 5 customers by total spend in 2025 from orders table...",
                systemPrompt = "Output: 1) Clean, parameterized-ready SQL query (standard PostgreSQL unless specified), 2) Brief explanation of joins/filters, 3) One indexing tip.",
                samples = listOf(
                    "Top customers" to "Get top 5 customers by total revenue in the last 90 days from orders(id, customer_id, amount, created_at).",
                    "Monthly count" to "Count active users grouped by month for 2025 from events(user_id, event_type, created_at)."
                )
            )
            "regex" in key -> AiToolProfile(
                inputLabel = "Describe the pattern to match",
                placeholder = "e.g., Match valid 10-digit Indian mobile numbers starting with 6-9...",
                systemPrompt = "Provide: 1) Exact Regex pattern, 2) Step-by-step token breakdown, 3) 2 matching and 2 non-matching test examples.",
                samples = listOf(
                    "Email pattern" to "Match standard email addresses cleanly without allowing spaces.",
                    "Indian phone" to "Match optional +91 followed by a 10-digit mobile number starting with 6-9."
                )
            )
            "code explainer" in key -> AiToolProfile(
                inputLabel = "Paste Kotlin, SQL, JS, or Python code",
                placeholder = "Paste a snippet for plain-English explanation, bugs, and optimization ideas...",
                systemPrompt = "Explain: 1) What it does in plain English, 2) Any edge-case bugs or performance issues, 3) Cleaner improved snippet if warranted.",
                samples = listOf(
                    "Kotlin flow" to "val items = list.filter { it.active }.sortedByDescending { it.score }.take(5)",
                    "SQL snippet" to "SELECT user_id, COUNT(*) FROM sessions WHERE created_at > NOW() - INTERVAL '7 days' GROUP BY user_id HAVING COUNT(*) > 3;"
                )
            )
            "cron" in key -> AiToolProfile(
                inputLabel = "Describe schedule or paste cron expression",
                placeholder = "e.g., Every weekday at 9:30 AM, or paste '0 9 * * 1-5'",
                systemPrompt = "Provide: 1) 5-field Cron expression, 2) Plain-English meaning, 3) Next 3 example run times.",
                samples = listOf(
                    "Weekday 9 AM" to "Run backup every Monday through Friday at 9:00 AM.",
                    "Explain cron" to "Explain this cron expression: */15 8-18 * * 1-5"
                )
            )
            "flashcard" in key -> AiToolProfile(
                inputLabel = "Paste topic or lecture notes",
                placeholder = "Paste study notes or a topic name to turn into Q&A flashcards...",
                systemPrompt = "Create 6–8 concise Q&A flashcards formatted clearly as:\nQ1: ...\nA1: ...\nFocus on high-retention core concepts.",
                samples = listOf(
                    "Photosynthesis" to "Photosynthesis converts sunlight, water, and CO2 into glucose and oxygen inside chloroplasts using chlorophyll.",
                    "Android lifecycle" to "Key Activity callbacks: onCreate, onStart, onResume, onPause, onStop, onDestroy."
                )
            )
            "action item" in key -> AiToolProfile(
                inputLabel = "Paste meeting notes or chat thread",
                placeholder = "Paste raw notes to extract tasks, owners, and due dates...",
                systemPrompt = "Extract all action items cleanly as a checklist with Owner, Task, Priority (HIGH/MEDIUM/LOW), and Due Date if mentioned.",
                samples = listOf(
                    "Sprint standup" to "Amit will update the checkout banner by Wednesday. Priya to review Firestore rules before Friday. Need everyone to test dark mode on tablets."
                )
            )
            "agenda" in key -> AiToolProfile(
                inputLabel = "Enter meeting topic, attendees & duration",
                placeholder = "e.g., 45-min Q3 Product Kickoff with Design & Engineering...",
                systemPrompt = "Create a time-boxed meeting agenda with Goal, Timed Agenda Blocks, Discussion Prompts, and Pre-Read / Outcomes.",
                samples = listOf(
                    "30m design sync" to "30-minute UI review for the new mobile profile screen with 2 engineers and 1 designer."
                )
            )
            "standup" in key -> AiToolProfile(
                inputLabel = "Paste rough daily bullet updates",
                placeholder = "e.g., fixed auth bug, reviewing charts PR today, waiting on icon asset...",
                systemPrompt = "Rewrite into a crisp Daily Standup update with: Yesterday, Today, and Blockers.",
                samples = listOf(
                    "Dev update" to "merged mortgage chart PR, fixed BMI unit switch bug, starting tasks tab redesign today, no blockers"
                )
            )
            "resume" in key -> AiToolProfile(
                inputLabel = "Paste your current resume bullet(s)",
                placeholder = "e.g., Worked on Android app performance and fixed bugs...",
                systemPrompt = "Rewrite each bullet into 2–3 high-impact, metric-oriented resume bullets starting with strong action verbs. Use placeholder metrics like [X%] only where real numbers are missing.",
                samples = listOf(
                    "Android dev" to "Built screens in Jetpack Compose and connected app to Firebase database for users."
                )
            )
            "seo meta" in key -> AiToolProfile(
                inputLabel = "Describe the page topic & target keyword",
                placeholder = "e.g., Free online Mortgage Calculator with amortization chart...",
                systemPrompt = "Provide 3 options of SEO Title Tags (<=60 chars), Meta Descriptions (<=155 chars), and suggested H1 + URL slug.",
                samples = listOf(
                    "Mortgage tool" to "ToolVerse Mortgage Calculator app with P&I breakdown, tax estimates, and amortization graph."
                )
            )
            "bullet" in key -> AiToolProfile(
                inputLabel = "Paste dense text to convert into bullets",
                placeholder = "Paste a paragraph or article section...",
                systemPrompt = "Convert into crisp, scannable bullet points grouped logically if needed. Remove fluff.",
                samples = listOf(
                    "App description" to "ToolVerse combines PDF compression, image editing, 2025 US tax calculators, live currency conversion, habit tracking, and Gemini AI workflows in one mobile workspace."
                )
            )
            "image prompt" in key -> AiToolProfile(
                inputLabel = "Enter your simple image idea",
                placeholder = "e.g., modern purple dashboard phone floating in studio light...",
                systemPrompt = "Upgrade the user's idea into 2 vivid, ready-to-paste Image Studio prompts specifying subject, lighting, lens/style, color palette, and composition. Keep each under 60 words.",
                samples = listOf(
                    "3D icon" to "Minimal glowing blue rocket icon on soft gradient background",
                    "Product shot" to "Matte black coffee mug on warm wooden desk morning sunlight"
                )
            )
            else -> AiToolProfile(
                inputLabel = "Enter text or prompt for $toolName",
                placeholder = description,
                systemPrompt = "You are ToolVerse's $toolName. Task: $description. Respond clearly, accurately, and practically with clean formatting and no filler preamble.",
                samples = emptyList()
            )
        }
    }
}
