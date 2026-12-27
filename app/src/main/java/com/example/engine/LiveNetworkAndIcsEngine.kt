package com.example.engine

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

data class CurrencyConversionResult(
    val from: String,
    val to: String,
    val amount: Double,
    val convertedAmount: Double,
    val unitRate: Double,
    val rateDate: String
)

data class SslCertificateInfo(
    val host: String,
    val subject: String,
    val issuer: String,
    val validFrom: String,
    val validUntil: String,
    val daysRemaining: Long,
    val status: String,
    val protocol: String,
    val serialHex: String
)

object LiveNetworkAndIcsEngine {

    val supportedCurrencies: List<String> = listOf(
        "USD", "EUR", "GBP", "INR", "JPY", "CAD", "AUD", "CHF", "CNY", "SGD",
        "MXN", "BRL", "KRW", "SEK", "NOK", "NZD", "ZAR", "PLN", "TRY", "HKD"
    )

    /**
     * Fetches live foreign exchange rates from the public ECB-backed Frankfurter API (no API key required).
     */
    fun fetchExchangeRate(from: String, to: String, amount: Double): Result<CurrencyConversionResult> = runCatching {
        val f = from.trim().uppercase(Locale.US)
        val t = to.trim().uppercase(Locale.US)
        require(amount >= 0.0) { "Amount must be non-negative." }
        if (f == t) {
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            return@runCatching CurrencyConversionResult(f, t, amount, amount, 1.0, today)
        }
        val endpoint = "https://api.frankfurter.app/latest?from=$f&to=$t"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Exchange rate service returned HTTP $code.")
            }
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            val json = JSONObject(body)
            val date = json.optString("date", "Unknown")
            val rates = json.getJSONObject("rates")
            val unitRate = rates.getDouble(t)
            CurrencyConversionResult(
                from = f,
                to = t,
                amount = amount,
                convertedAmount = amount * unitRate,
                unitRate = unitRate,
                rateDate = date
            )
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Performs a real TLS handshake against an HTTPS host to inspect its leaf X.509 certificate.
     */
    fun inspectSslCertificate(rawHost: String): Result<SslCertificateInfo> = runCatching {
        val cleaned = rawHost.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
            .trim()
        require(cleaned.isNotBlank() && "." in cleaned && " " !in cleaned) {
            "Enter a valid domain name (e.g., toolverse.app or google.com)."
        }
        val conn = (URL("https://$cleaned/").openConnection() as HttpsURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
        }
        try {
            conn.connect()
            val certs = conn.serverCertificates
            val leaf = certs.firstOrNull() as? X509Certificate
                ?: throw IllegalStateException("No X.509 certificate returned by $cleaned.")
            val fmt = SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val nowMs = System.currentTimeMillis()
            val daysLeft = TimeUnit.MILLISECONDS.toDays(leaf.notAfter.time - nowMs)
            val status = when {
                daysLeft < 0 -> "Expired"
                daysLeft <= 14 -> "Expiring Soon"
                else -> "Valid"
            }
            val protocol = try {
                conn.cipherSuite
            } catch (_: Exception) {
                "TLS"
            }
            SslCertificateInfo(
                host = cleaned,
                subject = leaf.subjectX500Principal.name,
                issuer = leaf.issuerX500Principal.name,
                validFrom = fmt.format(leaf.notBefore),
                validUntil = fmt.format(leaf.notAfter),
                daysRemaining = daysLeft,
                status = status,
                protocol = protocol,
                serialHex = leaf.serialNumber.toString(16).uppercase(Locale.US)
            )
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Generates a valid RFC 5545 .ics calendar event string ready to import into any calendar app.
     */
    fun buildIcsContent(
        title: String,
        dateYyyyMmDd: String,
        startTimeHhMm: String,
        durationMinutes: Int,
        location: String = "",
        description: String = ""
    ): Result<String> = runCatching {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Event title is required." }
        val dateParts = dateYyyyMmDd.trim().split("-")
        val timeParts = startTimeHhMm.trim().split(":")
        require(dateParts.size == 3) { "Use YYYY-MM-DD format for date." }
        require(timeParts.size == 2) { "Use HH:MM (24-hour) format for start time." }

        val year = dateParts[0].toInt()
        val month = dateParts[1].toInt()
        val day = dateParts[2].toInt()
        val hour = timeParts[0].toInt()
        val minute = timeParts[1].toInt()
        require(month in 1..12 && day in 1..31) { "Invalid calendar date." }
        require(hour in 0..23 && minute in 0..59) { "Invalid start time." }
        val dur = durationMinutes.coerceIn(5, 1440)

        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val utcFmt = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dtStamp = utcFmt.format(Date())
        val dtStart = utcFmt.format(cal.time)
        cal.add(Calendar.MINUTE, dur)
        val dtEnd = utcFmt.format(cal.time)
        val uid = "${UUID.randomUUID()}@toolverse.app"

        fun escapeIcs(v: String): String = v
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\n", "\\n")

        buildString {
            appendLine("BEGIN:VCALENDAR")
            appendLine("VERSION:2.0")
            appendLine("PRODID:-//ToolVerse//Calendar Export//EN")
            appendLine("CALSCALE:GREGORIAN")
            appendLine("METHOD:PUBLISH")
            appendLine("BEGIN:VEVENT")
            appendLine("UID:$uid")
            appendLine("DTSTAMP:$dtStamp")
            appendLine("DTSTART:$dtStart")
            appendLine("DTEND:$dtEnd")
            appendLine("SUMMARY:${escapeIcs(cleanTitle)}")
            if (location.isNotBlank()) appendLine("LOCATION:${escapeIcs(location.trim())}")
            if (description.isNotBlank()) appendLine("DESCRIPTION:${escapeIcs(description.trim())}")
            appendLine("END:VEVENT")
            append("END:VCALENDAR")
        }
    }
}
