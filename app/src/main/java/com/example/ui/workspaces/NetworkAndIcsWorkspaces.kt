package com.example.ui.workspaces

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CurrencyConversionResult
import com.example.engine.LiveNetworkAndIcsEngine
import com.example.engine.SslCertificateInfo
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.SpectrumMeterBar
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TvError
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CurrencyConverterWorkspace(onToast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("100") }
    var from by remember { mutableStateOf("USD") }
    var to by remember { mutableStateOf("INR") }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<CurrencyConversionResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumField("Amount ($from)", amount) { amount = it }
        Text("From Currency", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LiveNetworkAndIcsEngine.supportedCurrencies) { code ->
                FilterChip(selected = from == code, onClick = { from = code }, label = { Text(code) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("To Currency", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(
                onClick = { val tmp = from; from = to; to = tmp },
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Swap")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(LiveNetworkAndIcsEngine.supportedCurrencies) { code ->
                FilterChip(selected = to == code, onClick = { to = code }, label = { Text(code) })
            }
        }
        GradientPrimaryButton(
            text = if (isLoading) "Fetching Live Rate..." else "Convert Live Rate",
            leadingIcon = Icons.Outlined.CurrencyExchange,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                val amt = amount.toDoubleOrNull()
                if (amt == null || amt < 0.0) {
                    errorMsg = "Enter a valid non-negative number."
                    return@GradientPrimaryButton
                }
                isLoading = true; errorMsg = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { LiveNetworkAndIcsEngine.fetchExchangeRate(from, to, amt) }
                    isLoading = false
                    res.onSuccess { result = it }.onFailure { errorMsg = it.message ?: "Unable to reach exchange rate API." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("fx_convert_btn")
        )
        errorMsg?.let {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
            }
        }
        result?.let { r ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TvGradients.Hero).padding(16.dp)) {
                        Column {
                            Text("${String.format(Locale.US, "%.2f", r.amount)} ${r.from} =", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.88f))
                            Text("${String.format(Locale.US, "%.2f", r.convertedAmount)} ${r.to}", style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("1 ${r.from} = ${String.format(Locale.US, "%.4f", r.unitRate)} ${r.to}  •  ECB date: ${r.rateDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun SslCheckerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var domain by remember { mutableStateOf("google.com") }
    var isLoading by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<SslCertificateInfo?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = domain,
            onValueChange = { domain = it },
            label = { Text("Domain (e.g., google.com)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("ssl_domain_input")
        )
        GradientPrimaryButton(
            text = if (isLoading) "Inspecting TLS..." else "Check SSL Certificate",
            leadingIcon = Icons.Outlined.Lock,
            enabled = !isLoading,
            isLoading = isLoading,
            onClick = {
                isLoading = true; errorMsg = null; info = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { LiveNetworkAndIcsEngine.inspectSslCertificate(domain) }
                    isLoading = false
                    res.onSuccess { info = it }.onFailure { errorMsg = it.message ?: "TLS handshake failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("ssl_check_btn")
        )
        errorMsg?.let {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
            }
        }
        info?.let { cert ->
            val badgeColor = when (cert.status) {
                "Valid" -> TvSuccess
                "Expiring Soon" -> TvWarning
                else -> MaterialTheme.colorScheme.error
            }
            val rows = listOf(
                "Host" to cert.host,
                "Valid From" to cert.validFrom,
                "Valid Until" to cert.validUntil,
                "Days Remaining" to "${cert.daysRemaining} days",
                "Cipher Suite" to cert.protocol,
                "Issuer" to cert.issuer,
                "Subject" to cert.subject,
                "Serial (HEX)" to cert.serialHex
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = badgeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Text("${cert.status} • ${cert.daysRemaining} days left", color = badgeColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    SpectrumMeterBar(
                        fraction = (cert.daysRemaining.toFloat() / 365f).coerceIn(0f, 1f),
                        segments = listOf(
                            "Expired" to TvError,
                            "Expiring" to TvWarning,
                            "Valid" to TvSuccess
                        )
                    )
                    rows.forEachIndexed { idx, (k, v) ->
                        Column {
                            Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, style = MaterialTheme.typography.bodySmall.copy(fontFamily = if (k == "Serial (HEX)" || k == "Cipher Suite") JetBrainsMonoFamily else MaterialTheme.typography.bodySmall.fontFamily))
                        }
                        if (idx < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "SSL Info", rows.joinToString("\n") { "${it.first}: ${it.second}" })
                            onToast("Copied certificate info")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Details")
                    }
                }
            }
        }
    }
}

@Composable
fun IcsGeneratorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var title by remember { mutableStateOf("Team Planning Sync") }
    var date by remember { mutableStateOf(today) }
    var time by remember { mutableStateOf("10:00") }
    var duration by remember { mutableStateOf("30") }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var icsOutput by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("ics_title_input"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time (HH:MM)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Duration (min)", duration, Modifier.weight(1f)) { duration = it }
            OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes / Agenda") }, minLines = 2, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        GradientPrimaryButton(
            text = "Generate Calendar .ICS",
            leadingIcon = Icons.Outlined.CalendarMonth,
            onClick = {
                LiveNetworkAndIcsEngine.buildIcsContent(title, date, time, duration.toIntOrNull() ?: 30, location, description)
                    .onSuccess { icsOutput = it; errorMsg = null; onToast("ICS event generated") }
                    .onFailure { errorMsg = it.message }
            },
            modifier = Modifier.fillMaxWidth().testTag("ics_generate_btn")
        )
        errorMsg?.let {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
            }
        }
        icsOutput?.let { ics ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ics, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyToClipboard(context, "ICS Event", ics); onToast("Copied .ics content") }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy")
                        }
                        OutlinedButton(onClick = { shareTextContent(context, "$title.ics", ics) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share")
                        }
                    }
                }
            }
        }
    }
}
