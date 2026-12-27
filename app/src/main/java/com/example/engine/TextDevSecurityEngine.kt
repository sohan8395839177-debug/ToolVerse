package com.example.engine

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs
import kotlin.math.log2

data class JsonResult(
    val formatted: String,
    val isValid: Boolean,
    val stats: List<Pair<String, String>>,
    val error: String? = null
)

object TextDevSecurityEngine {
    private val secureRandom = SecureRandom()

    fun formatJson(raw: String, indent: Int = 2, minify: Boolean = false, sortKeys: Boolean = false): JsonResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JsonResult("", false, emptyList(), "Paste JSON text to format or validate.")
        return try {
            val parsed: Any = when {
                trimmed.startsWith("{") -> JSONObject(trimmed).let { if (sortKeys) sortJsonObject(it) else it }
                trimmed.startsWith("[") -> JSONArray(trimmed).let { if (sortKeys) sortJsonArray(it) else it }
                else -> throw IllegalArgumentException("JSON root must start with '{' or '['.")
            }
            val output = when {
                minify -> parsed.toString()
                parsed is JSONObject -> parsed.toString(indent)
                parsed is JSONArray -> parsed.toString(indent)
                else -> parsed.toString()
            }
            JsonResult(
                formatted = output,
                isValid = true,
                stats = listOf(
                    "Status" to "Valid JSON",
                    "Keys" to countKeys(parsed).toString(),
                    "Depth" to maxDepth(parsed).toString(),
                    "Bytes" to output.toByteArray(Charsets.UTF_8).size.toString()
                )
            )
        } catch (e: Exception) {
            JsonResult("", false, listOf("Status" to "Invalid JSON"), e.message ?: "Syntax error in JSON.")
        }
    }

    private fun sortJsonObject(obj: JSONObject): JSONObject {
        val sorted = JSONObject()
        val keys = obj.keys().asSequence().toList().sorted()
        for (k in keys) {
            val v = obj.get(k)
            sorted.put(k, when (v) { is JSONObject -> sortJsonObject(v); is JSONArray -> sortJsonArray(v); else -> v })
        }
        return sorted
    }

    private fun sortJsonArray(arr: JSONArray): JSONArray {
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val v = arr.get(i)
            out.put(when (v) { is JSONObject -> sortJsonObject(v); is JSONArray -> sortJsonArray(v); else -> v })
        }
        return out
    }

    private fun countKeys(value: Any?): Int = when (value) {
        is JSONObject -> value.length() + value.keys().asSequence().sumOf { countKeys(value.opt(it)) }
        is JSONArray -> (0 until value.length()).sumOf { countKeys(value.opt(it)) }
        else -> 0
    }

    private fun maxDepth(value: Any?): Int = when (value) {
        is JSONObject -> 1 + (value.keys().asSequence().maxOfOrNull { maxDepth(value.opt(it)) } ?: 0)
        is JSONArray -> 1 + ((0 until value.length()).maxOfOrNull { maxDepth(value.opt(it)) } ?: 0)
        else -> 0
    }

    fun encodeBase64(text: String): String = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    fun decodeBase64(encoded: String): String = runCatching { String(Base64.decode(encoded.trim(), Base64.DEFAULT), Charsets.UTF_8) }.getOrElse { "Invalid Base64: ${it.message}" }
    fun encodeUrl(text: String): String = URLEncoder.encode(text, "UTF-8")
    fun decodeUrl(text: String): String = runCatching { URLDecoder.decode(text, "UTF-8") }.getOrElse { "Invalid URL: ${it.message}" }
    fun generateUuids(count: Int = 5): String = (1..count.coerceIn(1, 50)).joinToString("\n") { UUID.randomUUID().toString() }

    fun hashText(text: String, algorithm: String): String =
        MessageDigest.getInstance(algorithm).digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun decodeJwt(token: String): String {
        val parts = token.trim().split(".")
        if (parts.size < 2) return "Invalid JWT format. Expected header.payload.signature"
        return try {
            fun pad(s: String) = if (s.length % 4 == 0) s else s + "=".repeat(4 - s.length % 4)
            val h = String(Base64.decode(pad(parts[0]), Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            val p = String(Base64.decode(pad(parts[1]), Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            "HEADER:\n${runCatching { JSONObject(h).toString(2) }.getOrDefault(h)}\n\nPAYLOAD:\n${runCatching { JSONObject(p).toString(2) }.getOrDefault(p)}\n\nNOTE: Decoded locally. Signature NOT verified."
        } catch (e: Exception) { "Failed to decode JWT: ${e.message}" }
    }

    fun testRegex(pattern: String, text: String): String = try {
        val matches = Regex(pattern).findAll(text).toList()
        if (matches.isEmpty()) "0 matches found."
        else "${matches.size} match(es):\n" + matches.take(50).mapIndexed { i, m -> "#${i + 1} [${m.range.first}..${m.range.last}]: \"${m.value}\"" }.joinToString("\n")
    } catch (e: Exception) { "Invalid regex: ${e.message}" }

    fun convertTimestamp(input: String): String {
        val clean = input.trim()
        val ms = if (clean.isEmpty()) System.currentTimeMillis()
        else {
            val num = clean.toLongOrNull() ?: return "Enter a numeric Unix timestamp."
            if (clean.length <= 10) num * 1000L else num
        }
        val d = Date(ms)
        val utc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val local = SimpleDateFormat("MM/dd/yyyy hh:mm:ss a z", Locale.US)
        return "Epoch Seconds: ${ms / 1000}\nEpoch Millis:  $ms\nUTC ISO-8601:  ${utc.format(d)}\nUS Local:      ${local.format(d)}"
    }

    fun convertHexColor(hexInput: String): String {
        val clean = hexInput.trim().removePrefix("#")
        if (clean.length != 6 || clean.toLongOrNull(16) == null) return "Enter a 6-digit hex color like #6C4DFF."
        val r = clean.substring(0, 2).toInt(16); val g = clean.substring(2, 4).toInt(16); val b = clean.substring(4, 6).toInt(16)
        val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
        val max = maxOf(rf, gf, bf); val min = minOf(rf, gf, bf); val l = (max + min) / 2.0; val d = max - min
        val s = if (d == 0.0) 0.0 else d / (1.0 - abs(2 * l - 1))
        val h = when {
            d == 0.0 -> 0.0; max == rf -> 60.0 * (((gf - bf) / d) % 6.0); max == gf -> 60.0 * (((bf - rf) / d) + 2.0); else -> 60.0 * (((rf - gf) / d) + 4.0)
        }.let { if (it < 0) it + 360.0 else it }
        return "HEX: #${clean.uppercase()}\nRGB: rgb($r, $g, $b)\nHSL: hsl(${h.toInt()}°, ${(s * 100).toInt()}%, ${(l * 100).toInt()}%)"
    }

    fun formatSql(raw: String): String {
        val kws = listOf("SELECT", "FROM", "WHERE", "AND", "OR", "ORDER BY", "GROUP BY", "HAVING", "LEFT JOIN", "INNER JOIN", "JOIN", "LIMIT", "INSERT INTO", "VALUES", "UPDATE", "SET", "DELETE FROM")
        var out = raw.replace(Regex("\\s+"), " ").trim()
        kws.sortedByDescending { it.length }.forEach { kw -> out = out.replace(Regex("(?i)\\b${Regex.escape(kw)}\\b"), "\n$kw") }
        return out.trim()
    }

    fun buildUtmUrl(base: String, source: String, medium: String, campaign: String): String {
        val clean = base.trim().ifBlank { "https://example.com" }
        val sep = if (clean.contains("?")) "&" else "?"
        val params = buildList {
            if (source.isNotBlank()) add("utm_source=${encodeUrl(source.trim())}")
            if (medium.isNotBlank()) add("utm_medium=${encodeUrl(medium.trim())}")
            if (campaign.isNotBlank()) add("utm_campaign=${encodeUrl(campaign.trim())}")
        }.joinToString("&")
        return if (params.isEmpty()) clean else "$clean$sep$params"
    }

    fun analyzeText(text: String): List<Pair<String, String>> {
        val words = if (text.isBlank()) 0 else text.trim().split(Regex("\\s+")).size
        val sentences = if (text.isBlank()) 0 else text.split(Regex("[.!?]+")).count { it.isNotBlank() }
        val paragraphs = if (text.isBlank()) 0 else text.split(Regex("\\n\\s*\\n")).count { it.isNotBlank() }
        val readSec = (words / 200.0 * 60.0).toInt().coerceAtLeast(if (words > 0) 1 else 0)
        val speakSec = (words / 130.0 * 60.0).toInt().coerceAtLeast(if (words > 0) 1 else 0)
        return listOf(
            "Words" to "$words", "Characters" to "${text.length}", "No Spaces" to "${text.count { !it.isWhitespace() }}",
            "Sentences" to "$sentences", "Paragraphs" to "$paragraphs",
            "Read Time" to "${readSec / 60}m ${readSec % 60}s", "Speak Time" to "${speakSec / 60}m ${speakSec % 60}s"
        )
    }

    fun toTitleCase(text: String): String = text.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    fun toCamelCase(text: String): String = text.trim().split(Regex("[\\s_\\-]+")).filter { it.isNotBlank() }
        .mapIndexed { idx, w -> if (idx == 0) w.lowercase() else w.lowercase().replaceFirstChar { it.uppercase() } }.joinToString("")
    fun toSnakeCase(text: String): String = text.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
    fun removeDuplicateLines(text: String): String = text.lines().map { it.trimEnd() }.distinct().joinToString("\n")
    fun cleanWhitespace(text: String): String = text.lines().map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }.joinToString("\n")
    fun generateLoremIpsum(paragraphs: Int = 2): String {
        val sample = listOf(
            "ToolVerse brings calculators, developer utilities, document helpers, and AI workflows into one calm workspace.",
            "Designed for clarity and speed, every local utility processes your text, numbers, and files directly on your device.",
            "Save important reports to your cloud account, pin favorite tools, and stay organized across every task."
        )
        return (0 until paragraphs.coerceIn(1, 8)).joinToString("\n\n") { sample[it % sample.size] }
    }

    fun generatePassword(length: Int = 16, upper: Boolean = true, lower: Boolean = true, digits: Boolean = true, symbols: Boolean = true): String {
        val pool = buildString {
            if (upper) append("ABCDEFGHJKLMNPQRSTUVWXYZ")
            if (lower) append("abcdefghijkmnopqrstuvwxyz")
            if (digits) append("23456789")
            if (symbols) append("!@#\$%^&*-_=+?")
        }.ifEmpty { "abcdefghijkmnopqrstuvwxyz23456789" }
        val len = length.coerceIn(6, 64)
        return buildString(len) { repeat(len) { append(pool[secureRandom.nextInt(pool.length)]) } }
    }

    fun passwordStrength(pw: String): GenericCalcResult {
        if (pw.isEmpty()) return GenericCalcResult("Strength", "Enter Password", emptyList(), "Calculated locally.")
        var charset = 0
        if (pw.any { it.isLowerCase() }) charset += 26
        if (pw.any { it.isUpperCase() }) charset += 26
        if (pw.any { it.isDigit() }) charset += 10
        if (pw.any { !it.isLetterOrDigit() }) charset += 32
        val entropy = pw.length * log2(charset.coerceAtLeast(1).toDouble())
        val tier = when { entropy < 36 -> "Weak"; entropy < 60 -> "Fair"; entropy < 80 -> "Strong"; else -> "Very Strong" }
        return GenericCalcResult(
            "Password Strength", "$tier (${entropy.toInt()} bits)",
            listOf("Length" to "${pw.length} chars", "Character Pool" to "$charset symbols"),
            "H = L × log₂(N)."
        )
    }

    fun calculateMarketplaceFees(platform: String, salePrice: Double, itemCost: Double, shippingCost: Double): GenericCalcResult {
        val (pct, flat, note) = when (platform) {
            "Etsy" -> Triple(0.095, 0.45, "Etsy est.: 6.5% + 3% + \$0.25 + \$0.20 listing fee.")
            "eBay" -> Triple(0.1325, 0.40, "eBay est.: 13.25% + \$0.40 per-order fee.")
            "Amazon" -> Triple(0.15, 3.22, "Amazon est.: 15% referral + small standard FBA fee.")
            else -> Triple(0.029, 0.30, "Card processing est. (2.9% + \$0.30).")
        }
        val fees = salePrice * pct + flat
        val profit = salePrice - fees - itemCost - shippingCost
        return GenericCalcResult(
            "$platform Net Profit", FinancialEngine.formatUsd(profit),
            listOf("Estimated Fees" to FinancialEngine.formatUsd(fees), "Margin" to FinancialEngine.formatPercent(if (salePrice > 0) profit / salePrice * 100 else 0.0)),
            note
        )
    }

    fun calculateYoutubeRevenue(monthlyViews: Double, rpmUsd: Double): GenericCalcResult {
        val monthly = (monthlyViews / 1000.0) * rpmUsd
        return GenericCalcResult("Est. Monthly Ad Revenue", FinancialEngine.formatUsd(monthly), listOf("Annual" to FinancialEngine.formatUsd(monthly * 12.0)), "Views / 1,000 × RPM.")
    }

    fun calculateCapRate(annualRent: Double, annualExpenses: Double, propertyPrice: Double): GenericCalcResult {
        val noi = annualRent - annualExpenses
        val cap = if (propertyPrice > 0) (noi / propertyPrice) * 100.0 else 0.0
        return GenericCalcResult("Capitalization Rate", FinancialEngine.formatPercent(cap), listOf("NOI" to FinancialEngine.formatUsd(noi), "Monthly NOI" to FinancialEngine.formatUsd(noi / 12.0)), "Cap Rate = NOI / Price.")
    }
}
