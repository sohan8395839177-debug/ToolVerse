package com.example.engine

import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class ApiResponseResult(
    val statusCode: Int,
    val statusMessage: String,
    val latencyMs: Long,
    val headers: List<Pair<String, String>>,
    val body: String,
    val contentType: String
)

data class DnsRecordItem(val name: String, val type: String, val ttl: Int, val data: String)

data class IpGeoResult(
    val ip: String,
    val country: String,
    val region: String,
    val city: String,
    val isp: String,
    val org: String,
    val asn: String,
    val timezone: String,
    val coords: String
)

data class BreachItem(
    val title: String,
    val domain: String,
    val breachDate: String,
    val pwnCount: Long,
    val dataClasses: List<String>,
    val isVerified: Boolean
)

data class SitemapUrlStatus(val url: String, val statusCode: Int, val label: String)

data class SitemapAuditResult(
    val sitemapUrl: String,
    val totalFound: Int,
    val checked: List<SitemapUrlStatus>
)

data class PageSpeedResult(
    val url: String,
    val strategy: String,
    val performanceScore: Int,
    val accessibilityScore: Int,
    val bestPracticesScore: Int,
    val seoScore: Int,
    val fcp: String,
    val lcp: String,
    val cls: String,
    val tbt: String
)

data class WhoisRdapResult(
    val domain: String,
    val registrar: String,
    val status: List<String>,
    val createdDate: String,
    val expiryDate: String,
    val updatedDate: String,
    val nameservers: List<String>
)

object ExtendedNetworkEngine {

    private fun readBody(conn: HttpURLConnection): String {
        val stream = try {
            if (conn.responseCode in 200..399) conn.inputStream else conn.errorStream
        } catch (_: Exception) {
            conn.errorStream
        } ?: return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            val raw = reader.readText()
            if (raw.length > 30_000) raw.take(30_000) + "\n… (truncated at 30 KB)" else raw
        }
    }

    fun cleanDomain(raw: String): String = raw.trim()
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore("/")
        .substringBefore("?")
        .substringBefore(":")
        .lowercase(Locale.US)
        .trim()

    fun normalizeHttpsUrl(raw: String): String {
        val t = raw.trim()
        return if (t.startsWith("http://") || t.startsWith("https://")) t else "https://$t"
    }

    fun executeHttpRequest(
        method: String,
        rawUrl: String,
        headersText: String,
        bodyText: String
    ): Result<ApiResponseResult> = runCatching {
        val urlStr = normalizeHttpsUrl(rawUrl)
        require(urlStr.startsWith("https://") || urlStr.startsWith("http://")) {
            "Enter a valid http:// or https:// URL."
        }
        val upperMethod = method.uppercase(Locale.US)
        val usePatchOverride = upperMethod == "PATCH"
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = if (usePatchOverride) "POST" else upperMethod
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ToolVerse-Android/1.0")
            if (usePatchOverride) {
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            }
            var hasContentType = false
            headersText.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val k = line.substring(0, idx).trim()
                    val v = line.substring(idx + 1).trim()
                    if (k.isNotEmpty()) {
                        if (k.equals("Content-Type", ignoreCase = true)) hasContentType = true
                        setRequestProperty(k, v)
                    }
                }
            }
            if (upperMethod in listOf("POST", "PUT", "PATCH") && bodyText.isNotBlank()) {
                doOutput = true
                if (!hasContentType) {
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
        }
        val start = System.currentTimeMillis()
        try {
            if (conn.doOutput && bodyText.isNotBlank()) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(bodyText) }
            }
            val code = conn.responseCode
            val msg = conn.responseMessage.orEmpty()
            val body = if (upperMethod == "HEAD") "" else readBody(conn)
            val latency = System.currentTimeMillis() - start
            val hdrs = conn.headerFields
                .filterKeys { !it.isNullOrBlank() }
                .map { (k, v) -> k!! to v.joinToString(", ") }
                .sortedBy { it.first }
            ApiResponseResult(
                statusCode = code,
                statusMessage = msg,
                latencyMs = latency,
                headers = hdrs,
                body = body,
                contentType = conn.contentType.orEmpty()
            )
        } finally {
            conn.disconnect()
        }
    }

    fun lookupDns(rawDomain: String, recordType: String): Result<List<DnsRecordItem>> = runCatching {
        val domain = cleanDomain(rawDomain)
        require("." in domain && " " !in domain) { "Enter a valid domain (e.g., google.com)." }
        val encoded = URLEncoder.encode(domain, "UTF-8")
        val type = recordType.uppercase(Locale.US)
        val conn = (URL("https://cloudflare-dns.com/dns-query?name=$encoded&type=$type").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/dns-json")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("DNS resolver returned HTTP ${conn.responseCode}.")
            }
            val json = JSONObject(readBody(conn))
            val arr = json.optJSONArray("Answer") ?: JSONArray()
            val typeNames = mapOf(1 to "A", 2 to "NS", 5 to "CNAME", 6 to "SOA", 15 to "MX", 16 to "TXT", 28 to "AAAA")
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val t = obj.optInt("type", 0)
                    add(
                        DnsRecordItem(
                            name = obj.optString("name", domain),
                            type = typeNames[t] ?: t.toString(),
                            ttl = obj.optInt("TTL", 0),
                            data = obj.optString("data", "")
                        )
                    )
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    fun lookupIpGeo(rawIp: String): Result<IpGeoResult> = runCatching {
        val cleaned = rawIp.trim()
        val endpoint = if (cleaned.isEmpty()) "https://ipwho.is/" else "https://ipwho.is/${URLEncoder.encode(cleaned, "UTF-8")}"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("IP geolocation API returned HTTP ${conn.responseCode}.")
            }
            val json = JSONObject(readBody(conn))
            if (!json.optBoolean("success", true)) {
                throw IllegalArgumentException(json.optString("message", "Invalid IP address."))
            }
            val connObj = json.optJSONObject("connection")
            val tzObj = json.optJSONObject("timezone")
            val lat = json.optDouble("latitude", Double.NaN)
            val lon = json.optDouble("longitude", Double.NaN)
            IpGeoResult(
                ip = json.optString("ip", cleaned),
                country = listOf(json.optString("country"), json.optString("country_code")).filter { it.isNotBlank() }.joinToString(" "),
                region = json.optString("region", "—"),
                city = json.optString("city", "—"),
                isp = connObj?.optString("isp", "—").orEmpty().ifBlank { "—" },
                org = connObj?.optString("org", "—").orEmpty().ifBlank { "—" },
                asn = connObj?.optInt("asn", 0)?.let { if (it > 0) "AS$it" else "—" } ?: "—",
                timezone = tzObj?.optString("id", "—").orEmpty().ifBlank { "—" },
                coords = if (!lat.isNaN() && !lon.isNaN()) String.format(Locale.US, "%.4f, %.4f", lat, lon) else "—"
            )
        } finally {
            conn.disconnect()
        }
    }

    fun lookupBreachesByDomain(rawDomain: String): Result<List<BreachItem>> = runCatching {
        val domain = cleanDomain(rawDomain)
        require("." in domain && " " !in domain) { "Enter a valid domain (e.g., adobe.com)." }
        val conn = (URL("https://haveibeenpwned.com/api/v3/breaches").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ToolVerse-Android/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Breach catalog returned HTTP ${conn.responseCode}.")
            }
            val arr = JSONArray(readBody(conn))
            val matches = mutableListOf<BreachItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val bDomain = obj.optString("Domain", "").lowercase(Locale.US)
                val bName = obj.optString("Name", "").lowercase(Locale.US)
                if (bDomain == domain || bDomain.endsWith(".$domain") || (bDomain.isNotBlank() && domain in bDomain) || bName == domain.substringBefore(".")) {
                    val classes = obj.optJSONArray("DataClasses") ?: JSONArray()
                    val classList = (0 until classes.length()).map { classes.getString(it) }
                    matches.add(
                        BreachItem(
                            title = obj.optString("Title", obj.optString("Name", "Unknown")),
                            domain = bDomain.ifBlank { "—" },
                            breachDate = obj.optString("BreachDate", "—"),
                            pwnCount = obj.optLong("PwnCount", 0L),
                            dataClasses = classList,
                            isVerified = obj.optBoolean("IsVerified", false)
                        )
                    )
                }
            }
            matches.sortedByDescending { it.breachDate }
        } finally {
            conn.disconnect()
        }
    }

    fun auditSitemap(rawInput: String, maxChecks: Int = 15): Result<SitemapAuditResult> = runCatching {
        val base = normalizeHttpsUrl(rawInput).trimEnd('/')
        val sitemapUrl = if (base.endsWith(".xml", ignoreCase = true)) base else "$base/sitemap.xml"
        val conn = (URL(sitemapUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ToolVerse-SitemapAuditor/1.0")
        }
        val xml = try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Could not fetch $sitemapUrl (HTTP ${conn.responseCode}).")
            }
            readBody(conn)
        } finally {
            conn.disconnect()
        }

        val urls = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        var insideLoc = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> if (parser.name.equals("loc", ignoreCase = true)) insideLoc = true
                XmlPullParser.TEXT -> if (insideLoc) {
                    val u = parser.text.trim()
                    if (u.startsWith("http")) urls.add(u)
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("loc", ignoreCase = true)) insideLoc = false
            }
            event = parser.next()
        }
        val unique = urls.distinct()
        val checked = unique.take(maxChecks).map { target ->
            fun probe(reqMethod: String): Int = try {
                val c = (URL(target).openConnection() as HttpURLConnection).apply {
                    requestMethod = reqMethod
                    connectTimeout = 5000
                    readTimeout = 5000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "ToolVerse-SitemapAuditor/1.0")
                }
                try { c.responseCode } finally { c.disconnect() }
            } catch (_: Exception) {
                -1
            }
            var code = probe("HEAD")
            if (code == -1 || code == 400 || code == 403 || code == 405) {
                val getCode = probe("GET")
                if (getCode != -1) code = getCode
            }
            val label = when {
                code in 200..299 -> "OK"
                code in 300..399 -> "Redirect"
                code == 404 -> "Broken (404)"
                code >= 400 -> "Error ($code)"
                else -> "Unreachable"
            }
            SitemapUrlStatus(target, code, label)
        }
        SitemapAuditResult(sitemapUrl, unique.size, checked)
    }

    fun runPageSpeed(rawUrl: String, strategy: String): Result<PageSpeedResult> = runCatching {
        val target = normalizeHttpsUrl(rawUrl)
        val strat = if (strategy.equals("desktop", ignoreCase = true)) "desktop" else "mobile"
        val enc = URLEncoder.encode(target, "UTF-8")
        val endpoint = "https://www.googleapis.com/pagespeedonline/v5/runPagespeed?url=$enc&strategy=$strat&category=performance&category=accessibility&category=best-practices&category=seo"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 45_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            val body = readBody(conn)
            if (code !in 200..299) {
                val msg = try {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) { "" }
                throw IllegalStateException(
                    if (msg.isNotBlank()) "PageSpeed HTTP $code: $msg"
                    else "PageSpeed API returned HTTP $code (quota may be temporarily limited)."
                )
            }
            val lh = JSONObject(body).getJSONObject("lighthouseResult")
            val cats = lh.getJSONObject("categories")
            fun score(key: String): Int = ((cats.optJSONObject(key)?.optDouble("score", 0.0) ?: 0.0) * 100.0).toInt()
            val audits = lh.optJSONObject("audits")
            fun metric(key: String): String = audits?.optJSONObject(key)?.optString("displayValue", "—").orEmpty().ifBlank { "—" }
            PageSpeedResult(
                url = target,
                strategy = strat,
                performanceScore = score("performance"),
                accessibilityScore = score("accessibility"),
                bestPracticesScore = score("best-practices"),
                seoScore = score("seo"),
                fcp = metric("first-contentful-paint"),
                lcp = metric("largest-contentful-paint"),
                cls = metric("cumulative-layout-shift"),
                tbt = metric("total-blocking-time")
            )
        } finally {
            conn.disconnect()
        }
    }

    fun lookupWhoisRdap(rawDomain: String): Result<WhoisRdapResult> = runCatching {
        val domain = cleanDomain(rawDomain)
        require("." in domain && " " !in domain) { "Enter a valid domain (e.g., example.com)." }
        val conn = (URL("https://rdap.org/domain/${URLEncoder.encode(domain, "UTF-8")}").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/rdap+json, application/json")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("RDAP lookup returned HTTP ${conn.responseCode} for $domain.")
            }
            val json = JSONObject(readBody(conn))
            val events = json.optJSONArray("events") ?: JSONArray()
            var created = "—"
            var expiry = "—"
            var updated = "—"
            for (i in 0 until events.length()) {
                val ev = events.getJSONObject(i)
                val action = ev.optString("eventAction").lowercase(Locale.US)
                val date = ev.optString("eventDate").take(10)
                when {
                    "registration" in action -> created = date
                    "expiration" in action -> expiry = date
                    "last changed" in action || "last update" in action -> updated = date
                }
            }
            val statusArr = json.optJSONArray("status") ?: JSONArray()
            val statuses = (0 until statusArr.length()).map { statusArr.getString(it) }
            val nsArr = json.optJSONArray("nameservers") ?: JSONArray()
            val nsList = (0 until nsArr.length()).mapNotNull {
                nsArr.getJSONObject(it).optString("ldhName").ifBlank { null }
            }
            var registrar = "—"
            val entities = json.optJSONArray("entities") ?: JSONArray()
            for (i in 0 until entities.length()) {
                val ent = entities.getJSONObject(i)
                val roles = ent.optJSONArray("roles") ?: JSONArray()
                val isReg = (0 until roles.length()).any { roles.getString(it).equals("registrar", true) }
                if (isReg) {
                    val vcard = ent.optJSONArray("vcardArray")?.optJSONArray(1)
                    if (vcard != null) {
                        for (j in 0 until vcard.length()) {
                            val prop = vcard.optJSONArray(j)
                            if (prop?.optString(0) == "fn") {
                                registrar = prop.optString(3, registrar)
                                break
                            }
                        }
                    }
                    if (registrar == "—") registrar = ent.optString("handle", "—")
                }
            }
            WhoisRdapResult(
                domain = json.optString("ldhName", domain),
                registrar = registrar,
                status = statuses,
                createdDate = created,
                expiryDate = expiry,
                updatedDate = updated,
                nameservers = nsList
            )
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Fetches the live public list of Ahrefs crawler IP addresses (no API key required).
     */
    fun fetchAhrefsCrawlerIps(): Result<List<String>> = runCatching {
        val conn = (URL("https://api.ahrefs.com/v3/public/crawler-ips").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ToolVerse-Android/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Ahrefs public API returned HTTP ${conn.responseCode}.")
            }
            val json = JSONObject(readBody(conn))
            val arr = json.optJSONArray("ips") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.optString("ip_address")?.trim()?.ifBlank { null }
            }.distinct()
        } finally {
            conn.disconnect()
        }
    }
}
