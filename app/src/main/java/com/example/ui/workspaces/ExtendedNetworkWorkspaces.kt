package com.example.ui.workspaces

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ApiResponseResult
import com.example.engine.BreachItem
import com.example.engine.DnsRecordItem
import com.example.engine.ExtendedNetworkEngine
import com.example.engine.IpGeoResult
import com.example.engine.PageSpeedResult
import com.example.engine.SitemapAuditResult
import com.example.engine.WhoisRdapResult
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TvError
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

@Composable
private fun NetErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String, mono: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (mono) MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
            else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun ApiInspectorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val methods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD")
    var method by remember { mutableStateOf("GET") }
    var url by remember { mutableStateOf("https://jsonplaceholder.typicode.com/todos/1") }
    var headers by remember { mutableStateOf("Accept: application/json") }
    var body by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var response by remember { mutableStateOf<ApiResponseResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(methods) { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
        }
        OutlinedTextField(
            value = url, onValueChange = { url = it }, label = { Text("Endpoint URL") }, singleLine = true,
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("api_url_input")
        )
        OutlinedTextField(
            value = headers, onValueChange = { headers = it }, label = { Text("Headers (Key: Value per line)") },
            minLines = 2, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
        )
        if (method in listOf("POST", "PUT", "PATCH")) {
            OutlinedTextField(
                value = body, onValueChange = { body = it }, label = { Text("Request JSON Body") },
                minLines = 3, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
            )
        }
        GradientPrimaryButton(
            text = if (isLoading) "Sending..." else "Send $method Request",
            leadingIcon = Icons.Outlined.Terminal,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; response = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        ExtendedNetworkEngine.executeHttpRequest(method, url, headers, body)
                    }
                    isLoading = false
                    res.onSuccess { response = it }.onFailure { errorMsg = it.message ?: "Request failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("api_send_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        response?.let { r ->
            val statusColor = when (r.statusCode) {
                in 200..299 -> TvSuccess
                in 300..399 -> TvWarning
                else -> TvError
            }
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shadowElevation = 2.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = statusColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                            Text("HTTP ${r.statusCode} ${r.statusMessage}", color = statusColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                        Text("${r.latencyMs} ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (r.body.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Response Body", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(r.body.take(4000), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    }
                    if (r.headers.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Headers (${r.headers.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(r.headers.take(12).joinToString("\n") { "${it.first}: ${it.second}" }, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "API Response", r.body.ifBlank { r.headers.joinToString("\n") { "${it.first}: ${it.second}" } }); onToast("Response copied") },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy Response")
                    }
                }
            }
        }
    }
}

@Composable
fun DnsLookupWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val types = listOf("A", "AAAA", "MX", "TXT", "CNAME", "NS")
    var domain by remember { mutableStateOf("google.com") }
    var selectedType by remember { mutableStateOf("A") }
    var isLoading by remember { mutableStateOf(false) }
    var records by remember { mutableStateOf<List<DnsRecordItem>?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = domain, onValueChange = { domain = it }, label = { Text("Domain (e.g., google.com)") },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("dns_domain_input")
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(types) { t -> FilterChip(selected = selectedType == t, onClick = { selectedType = t }, label = { Text(t) }) }
        }
        GradientPrimaryButton(
            text = if (isLoading) "Querying Cloudflare DoH..." else "Lookup $selectedType Records",
            leadingIcon = Icons.Outlined.Public,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; records = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.lookupDns(domain, selectedType) }
                    isLoading = false
                    res.onSuccess { records = it }.onFailure { errorMsg = it.message ?: "DNS lookup failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("dns_lookup_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        records?.let { list ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (list.isEmpty()) {
                        Text("No $selectedType records returned for $domain.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        list.forEachIndexed { i, rec ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${rec.type}  •  ${rec.name}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    Text("TTL ${rec.ttl}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(rec.data, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                            }
                            if (i < list.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "DNS Records", list.joinToString("\n") { "${it.type} ${it.name} (${it.ttl}s) -> ${it.data}" }); onToast("DNS records copied") },
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy Records")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IpGeolocationWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ip by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<IpGeoResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = ip, onValueChange = { ip = it }, label = { Text("IP Address (leave blank for your public IP)") },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("ip_geo_input")
        )
        GradientPrimaryButton(
            text = if (isLoading) "Resolving..." else "Lookup IP Location",
            leadingIcon = Icons.Outlined.Public,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; result = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.lookupIpGeo(ip) }
                    isLoading = false
                    res.onSuccess { result = it }.onFailure { errorMsg = it.message ?: "Lookup failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("ip_geo_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        result?.let { g ->
            val rows = listOf(
                "IP Address" to g.ip, "Country" to g.country, "Region / City" to "${g.region} • ${g.city}",
                "ISP" to g.isp, "Organization" to g.org, "ASN" to g.asn,
                "Timezone" to g.timezone, "Coordinates" to g.coords
            )
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEachIndexed { idx, (k, v) ->
                        InfoRow(k, v, mono = k == "IP Address" || k == "Coordinates" || k == "ASN")
                        if (idx < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "IP Info", rows.joinToString("\n") { "${it.first}: ${it.second}" }); onToast("IP info copied") },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy Report")
                    }
                }
            }
        }
    }
}

@Composable
fun BreachLookupWorkspace(onToast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var domain by remember { mutableStateOf("adobe.com") }
    var isLoading by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<BreachItem>?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = domain, onValueChange = { domain = it }, label = { Text("Domain (e.g., adobe.com, dropbox.com)") },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("breach_domain_input")
        )
        GradientPrimaryButton(
            text = if (isLoading) "Checking HIBP Catalog..." else "Check Public Breaches",
            leadingIcon = Icons.Outlined.Security,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; results = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.lookupBreachesByDomain(domain) }
                    isLoading = false
                    res.onSuccess { results = it; onToast("${it.size} breach record(s) found") }
                        .onFailure { errorMsg = it.message ?: "Breach lookup failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("breach_check_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        results?.let { list ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (list.isEmpty()) {
                        Text("No public breaches listed for $domain in the HaveIBeenPwned catalog.", style = MaterialTheme.typography.bodyMedium, color = TvSuccess, fontWeight = FontWeight.Medium)
                    } else {
                        Text("${list.size} known breach(es) found", style = MaterialTheme.typography.titleSmall, color = TvError, fontWeight = FontWeight.Bold)
                        list.forEachIndexed { i, b ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${b.title} (${b.domain})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text("Date: ${b.breachDate}  •  Accounts: ${nf.format(b.pwnCount)}${if (b.isVerified) "  •  Verified" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Exposed: ${b.dataClasses.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (i < list.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SitemapAuditWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var site by remember { mutableStateOf("https://example.com") }
    var isLoading by remember { mutableStateOf(false) }
    var audit by remember { mutableStateOf<SitemapAuditResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = site, onValueChange = { site = it }, label = { Text("Website or sitemap.xml URL") },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("sitemap_url_input")
        )
        GradientPrimaryButton(
            text = if (isLoading) "Auditing Sitemap..." else "Run Live Sitemap Audit",
            leadingIcon = Icons.Outlined.AccountTree,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; audit = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.auditSitemap(site) }
                    isLoading = false
                    res.onSuccess { audit = it; onToast("Audited ${it.checked.size} URL(s)") }
                        .onFailure { errorMsg = it.message ?: "Sitemap audit failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("sitemap_audit_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        audit?.let { res ->
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${res.totalFound} URL(s) in sitemap • checked ${res.checked.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    res.checked.forEachIndexed { idx, item ->
                        val color = when {
                            item.statusCode in 200..299 -> TvSuccess
                            item.statusCode in 300..399 -> TvWarning
                            else -> TvError
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(item.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(item.label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
                        }
                        if (idx < res.checked.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (res.checked.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "Sitemap Audit", res.checked.joinToString("\n") { "${it.statusCode} ${it.url}" }); onToast("Audit copied") },
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy Report")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PageSpeedWorkspace(onToast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("https://example.com") }
    var strategy by remember { mutableStateOf("mobile") }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PageSpeedResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = url, onValueChange = { url = it }, label = { Text("Website URL") },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("pagespeed_url_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = strategy == "mobile", onClick = { strategy = "mobile" }, label = { Text("Mobile") })
            FilterChip(selected = strategy == "desktop", onClick = { strategy = "desktop" }, label = { Text("Desktop") })
        }
        GradientPrimaryButton(
            text = if (isLoading) "Running Lighthouse (15–35s)..." else "Run PageSpeed Insights",
            leadingIcon = Icons.Outlined.Speed,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; result = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.runPageSpeed(url, strategy) }
                    isLoading = false
                    res.onSuccess { result = it; onToast("PageSpeed complete") }
                        .onFailure { errorMsg = it.message ?: "PageSpeed request failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("pagespeed_run_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        result?.let { p ->
            val scores = listOf("Perf" to p.performanceScore, "Access" to p.accessibilityScore, "Best" to p.bestPracticesScore, "SEO" to p.seoScore)
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        scores.forEach { (label, s) ->
                            val c = when { s >= 90 -> TvSuccess; s >= 50 -> TvWarning; else -> TvError }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$s", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = c)
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow("First Contentful Paint (FCP)", p.fcp, mono = true)
                    InfoRow("Largest Contentful Paint (LCP)", p.lcp, mono = true)
                    InfoRow("Cumulative Layout Shift (CLS)", p.cls, mono = true)
                    InfoRow("Total Blocking Time (TBT)", p.tbt, mono = true)
                }
            }
        }
    }
}

@Composable
fun WhoisLookupWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var domain by remember { mutableStateOf("example.com") }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<WhoisRdapResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = domain, onValueChange = { domain = it }, label = { Text("Domain (e.g., example.com)") },
            singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("whois_domain_input")
        )
        GradientPrimaryButton(
            text = if (isLoading) "Querying ICANN RDAP..." else "Lookup Domain WHOIS",
            leadingIcon = Icons.Outlined.Public,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; result = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.lookupWhoisRdap(domain) }
                    isLoading = false
                    res.onSuccess { result = it }.onFailure { errorMsg = it.message ?: "RDAP lookup failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("whois_lookup_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        result?.let { w ->
            val rows = listOf(
                "Domain" to w.domain,
                "Registrar" to w.registrar,
                "Created" to w.createdDate,
                "Expires" to w.expiryDate,
                "Updated" to w.updatedDate,
                "Status" to w.status.joinToString(", ").ifBlank { "—" },
                "Nameservers" to w.nameservers.joinToString("\n").ifBlank { "—" }
            )
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEachIndexed { i, (k, v) ->
                        InfoRow(k, v, mono = k == "Nameservers")
                        if (i < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    OutlinedButton(
                        onClick = { copyToClipboard(context, "WHOIS", rows.joinToString("\n") { "${it.first}: ${it.second}" }); onToast("WHOIS copied") },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy WHOIS")
                    }
                }
            }
        }
    }
}

@Composable
fun AhrefsCrawlerIpsWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var ips by remember { mutableStateOf<List<String>?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Uses Ahrefs' free public endpoint (api.ahrefs.com/v3/public/crawler-ips). Note: referring-domain backlink reports require a paid Ahrefs API token.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(12.dp)
            )
        }
        GradientPrimaryButton(
            text = if (isLoading) "Fetching Crawler IPs..." else "Fetch Live Ahrefs Crawler IPs",
            leadingIcon = Icons.Outlined.Public,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { ExtendedNetworkEngine.fetchAhrefsCrawlerIps() }
                    isLoading = false
                    res.onSuccess {
                        ips = it
                        onToast("Loaded ${it.size} crawler IPs")
                    }.onFailure {
                        errorMsg = it.message ?: "Could not reach Ahrefs public API."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("ahrefs_fetch_btn")
        )
        errorMsg?.let { NetErrorBanner(it) }
        ips?.let { allIps ->
            val q = filterQuery.trim()
            val filtered = remember(allIps, q) {
                if (q.isEmpty()) allIps else allIps.filter { it.contains(q, ignoreCase = true) }
            }
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                label = { Text("Filter / Check IP prefix (e.g., 54.36.)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("ahrefs_filter_input")
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${filtered.size} of ${allIps.size} official Ahrefs crawler IP(s)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (filtered.isEmpty()) {
                        Text("No crawler IP matches \"$q\".", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(
                            filtered.take(120).joinToString("\n") +
                                if (filtered.size > 120) "\n… (+${filtered.size - 120} more — Copy All to export full list)" else "",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                        )
                    }
                    if (filtered.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Ahrefs Crawler IPs", filtered.joinToString("\n"))
                                onToast("Copied ${filtered.size} IP(s)")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy ${filtered.size} IP(s)")
                        }
                    }
                }
            }
        }
    }
}
