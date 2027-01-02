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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.FilingStatus
import com.example.engine.FinancialEngine
import com.example.engine.HealthAndUnitEngine
import com.example.engine.ScientificParser
import com.example.engine.UsTaxEngine
import com.example.ui.components.AnalyticsCard
import com.example.ui.components.AreaLineChart
import com.example.ui.components.BarMetricItem
import com.example.ui.components.ChartSlice
import com.example.ui.components.DonutBreakdownChart
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HorizontalProgressBars
import com.example.ui.components.KpiMetricTile
import com.example.ui.components.SpectrumMeterBar
import com.example.ui.components.StackedBarPoint
import com.example.ui.components.StackedBarTrendChart
import com.example.ui.components.compactFormatNumber
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TvError
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ResultCard(
    headlineLabel: String,
    headlineValue: String,
    rows: List<Pair<String, String>>,
    copyPayload: String,
    onSaveReport: (title: String, summary: String, payload: String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null
) {
    val context = LocalContext.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvGradients.Hero)
                    .padding(18.dp)
            ) {
                Column {
                    Text(headlineLabel, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.88f))
                    Spacer(Modifier.height(4.dp))
                    Text(headlineValue, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            if (rows.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEachIndexed { i, (k, v) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text(v, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (i < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            if (!note.isNullOrBlank()) {
                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { copyToClipboard(context, headlineLabel, copyPayload); onToast("Copied to clipboard") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy")
                }
                OutlinedButton(
                    onClick = { shareTextContent(context, headlineLabel, copyPayload) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                Button(
                    onClick = { onSaveReport(headlineLabel, "$headlineLabel: $headlineValue", copyPayload) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_report_btn")
                ) {
                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
        }
    }
}

@Composable
fun ScientificCalculatorWorkspace(
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    var expr by remember { mutableStateOf("sin(30) + sqrt(144)") }
    var useDegrees by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }
    var output by remember { mutableStateOf("12.5") }
    var isError by remember { mutableStateOf(false) }

    fun evaluateNow() {
        ScientificParser.evaluate(expr, useDegrees)
            .onSuccess { v ->
                val formatted = ScientificParser.formatResult(v)
                output = formatted; isError = false
                history = (listOf("$expr = $formatted") + history).take(8)
            }
            .onFailure { e -> output = e.message ?: "Error"; isError = true }
    }

    val keypad = listOf(
        listOf("sin(", "cos(", "tan(", "sqrt("),
        listOf("log(", "ln(", "^", "π"),
        listOf("(", ")", "!", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "C", "⌫")
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = useDegrees, onClick = { useDegrees = true }, label = { Text("DEG") })
            FilterChip(selected = !useDegrees, onClick = { useDegrees = false }, label = { Text("RAD") })
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = { onSaveReport("Scientific Calc", "$expr = $output", history.joinToString("\n").ifBlank { "$expr = $output" }) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) { Text("Save") }
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
                OutlinedTextField(
                    value = expr,
                    onValueChange = { expr = it },
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sci_expr_input")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = output,
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (isError) MaterialTheme.colorScheme.error else TvPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        keypad.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    Surface(
                        onClick = {
                            when (key) {
                                "C" -> { expr = ""; output = "0"; isError = false }
                                "⌫" -> if (expr.isNotEmpty()) expr = expr.dropLast(1)
                                else -> expr += key
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (key in listOf("÷", "×", "−", "+")) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                key,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (key in listOf("÷", "×", "−", "+")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        GradientPrimaryButton(
            text = "= Evaluate",
            onClick = { evaluateNow() },
            cornerRadius = 14.dp,
            modifier = Modifier.fillMaxWidth().testTag("sci_equals_btn")
        )
        if (history.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("History", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    history.forEach { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)) }
                }
            }
        }
    }
}

@Composable
fun MortgageCalculatorWorkspace(
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    var price by remember { mutableStateOf("450000") }
    var down by remember { mutableStateOf("90000") }
    var rate by remember { mutableStateOf("6.5") }
    var termYears by remember { mutableIntStateOf(30) }
    var tax by remember { mutableStateOf("4800") }
    var ins by remember { mutableStateOf("1800") }
    var hoa by remember { mutableStateOf("0") }

    val res = remember(price, down, rate, termYears, tax, ins, hoa) {
        FinancialEngine.calculateMortgage(
            homePrice = price.toDoubleOrNull() ?: 0.0,
            downPayment = down.toDoubleOrNull() ?: 0.0,
            annualRatePercent = rate.toDoubleOrNull() ?: 0.0,
            termYears = termYears,
            annualPropertyTax = tax.toDoubleOrNull() ?: 0.0,
            annualInsurance = ins.toDoubleOrNull() ?: 0.0,
            monthlyHoa = hoa.toDoubleOrNull() ?: 0.0
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumField("Home Price ($)", price) { price = it }
        NumField("Down Payment ($)", down) { down = it }
        NumField("Interest Rate (APR %)", rate) { rate = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 20, 30).forEach { y ->
                FilterChip(selected = termYears == y, onClick = { termYears = y }, label = { Text("$y yr") })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Annual Tax ($)", tax, Modifier.weight(1f)) { tax = it }
            NumField("Insurance / yr ($)", ins, Modifier.weight(1f)) { ins = it }
        }
        NumField("Monthly HOA ($)", hoa) { hoa = it }

        val payload = "Monthly Total: ${FinancialEngine.formatUsd(res.totalMonthlyPayment)}\nLoan: ${FinancialEngine.formatUsd(res.loanAmount)}\nP&I: ${FinancialEngine.formatUsd(res.monthlyPrincipalAndInterest)}\nTotal Interest: ${FinancialEngine.formatUsd(res.totalInterestPaid)}\n\n" + FinancialEngine.buildMortgageCsv(res)
        ResultCard(
            headlineLabel = "Est. Monthly Payment ($termYears-yr)",
            headlineValue = FinancialEngine.formatUsd(res.totalMonthlyPayment),
            rows = listOf(
                "Loan Amount (${String.format(Locale.US, "%.1f", res.downPaymentPercent)}% down)" to FinancialEngine.formatUsd(res.loanAmount),
                "Principal & Interest" to FinancialEngine.formatUsd(res.monthlyPrincipalAndInterest),
                "Property Tax / mo" to FinancialEngine.formatUsd(res.monthlyPropertyTax),
                "Insurance / mo" to FinancialEngine.formatUsd(res.monthlyInsurance),
                "PMI / mo (<20% down)" to FinancialEngine.formatUsd(res.monthlyPmi),
                "HOA / mo" to FinancialEngine.formatUsd(res.monthlyHoa),
                "Total Interest ($termYears yrs)" to FinancialEngine.formatUsd(res.totalInterestPaid),
                "Compare ${res.altTermYears}-yr P&I" to "${FinancialEngine.formatUsd(res.altMonthlyPI)}/mo"
            ),
            note = "Includes full ${res.yearlySchedule.size}-year amortization CSV when copied or saved.",
            copyPayload = payload,
            onSaveReport = onSaveReport,
            onToast = onToast
        )

        if (res.totalMonthlyPayment > 0.0) {
            AnalyticsCard(
                title = "Monthly Payment Breakdown",
                subtitle = "Principal & interest vs taxes, insurance, PMI & HOA"
            ) {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("P&I", res.monthlyPrincipalAndInterest, TvPrimary, compactFormatNumber(res.monthlyPrincipalAndInterest)),
                        ChartSlice("Property Tax", res.monthlyPropertyTax, TvSecondary, compactFormatNumber(res.monthlyPropertyTax)),
                        ChartSlice("Insurance", res.monthlyInsurance, TvSuccess, compactFormatNumber(res.monthlyInsurance)),
                        ChartSlice("PMI", res.monthlyPmi, TvWarning, compactFormatNumber(res.monthlyPmi)),
                        ChartSlice("HOA", res.monthlyHoa, TvError, compactFormatNumber(res.monthlyHoa))
                    ),
                    centerValue = compactFormatNumber(res.totalMonthlyPayment),
                    centerLabel = "per month"
                )
            }
        }

        if (res.yearlySchedule.size >= 2) {
            AnalyticsCard(
                title = "Amortization: Principal vs Interest",
                subtitle = "Yearly payment split across $termYears years"
            ) {
                StackedBarTrendChart(
                    points = res.yearlySchedule.map {
                        StackedBarPoint("Y${it.year}", it.principalPaid, it.interestPaid)
                    },
                    primaryLabel = "Principal",
                    primaryColor = TvPrimary,
                    secondaryLabel = "Interest",
                    secondaryColor = TvWarning
                )
            }

            AnalyticsCard(
                title = "Remaining Loan Balance",
                subtitle = "Projected payoff curve to $0"
            ) {
                val balances = listOf(res.loanAmount) + res.yearlySchedule.map { it.endingBalance }
                val labels = listOf("Start") + res.yearlySchedule.map { "Y${it.year}" }
                AreaLineChart(
                    values = balances,
                    labels = labels,
                    lineColor = TvSecondary,
                    primaryLegend = "Balance"
                )
            }

            val maxInterest = maxOf(res.totalInterestPaid, res.altTotalInterest, 1.0)
            AnalyticsCard(
                title = "Term Interest Comparison",
                subtitle = "$termYears-year vs ${res.altTermYears}-year total interest cost"
            ) {
                HorizontalProgressBars(
                    items = listOf(
                        BarMetricItem(
                            label = "$termYears-yr (${FinancialEngine.formatUsd(res.monthlyPrincipalAndInterest)}/mo)",
                            value = res.totalInterestPaid,
                            displayValue = compactFormatNumber(res.totalInterestPaid),
                            color = TvPrimary,
                            maxOverride = maxInterest
                        ),
                        BarMetricItem(
                            label = "${res.altTermYears}-yr (${FinancialEngine.formatUsd(res.altMonthlyPI)}/mo)",
                            value = res.altTotalInterest,
                            displayValue = compactFormatNumber(res.altTotalInterest),
                            color = TvSuccess,
                            maxOverride = maxInterest
                        )
                    )
                )
            }
        }
    }
}

@Composable
fun LoanCalculatorWorkspace(
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    var principal by remember { mutableStateOf("25000") }
    var rate by remember { mutableStateOf("7.25") }
    var months by remember { mutableStateOf("60") }
    var extra by remember { mutableStateOf("100") }

    val safePrincipal = principal.toDoubleOrNull() ?: 0.0
    val safeRate = rate.toDoubleOrNull() ?: 0.0
    val safeMonths = months.toIntOrNull() ?: 12
    val safeExtra = extra.toDoubleOrNull() ?: 0.0

    val res = remember(safePrincipal, safeRate, safeMonths, safeExtra) {
        FinancialEngine.calculateLoan(safePrincipal, safeRate, safeMonths, safeExtra)
    }
    val baseRes = remember(safePrincipal, safeRate, safeMonths) {
        FinancialEngine.calculateLoan(safePrincipal, safeRate, safeMonths, 0.0)
    }
    val rows = listOf(
        "Total Interest Paid" to FinancialEngine.formatUsd(res.totalInterest),
        "Total Cost" to FinancialEngine.formatUsd(res.totalPayment),
        "Actual Payoff Time" to "${res.payoffMonths} months",
        "Interest Saved (extra)" to FinancialEngine.formatUsd(res.interestSavedWithExtra),
        "Months Saved" to "${res.monthsSavedWithExtra} mo"
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumField("Loan Principal ($)", principal) { principal = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("APR (%)", rate, Modifier.weight(1f)) { rate = it }
            NumField("Term (months)", months, Modifier.weight(1f)) { months = it }
        }
        NumField("Extra Monthly Payment ($)", extra) { extra = it }
        ResultCard(
            headlineLabel = "Base Monthly Payment",
            headlineValue = FinancialEngine.formatUsd(res.monthlyPayment),
            rows = rows,
            copyPayload = "Monthly: ${FinancialEngine.formatUsd(res.monthlyPayment)}\n" + rows.joinToString("\n") { "${it.first}: ${it.second}" },
            onSaveReport = onSaveReport,
            onToast = onToast
        )

        if (safePrincipal > 0.0) {
            AnalyticsCard(
                title = "Total Cost Split",
                subtitle = "Principal borrowed vs interest paid"
            ) {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Principal", safePrincipal, TvPrimary, compactFormatNumber(safePrincipal)),
                        ChartSlice("Interest", res.totalInterest, TvWarning, compactFormatNumber(res.totalInterest))
                    ),
                    centerValue = compactFormatNumber(res.totalPayment),
                    centerLabel = "total cost"
                )
            }
        }

        if (res.yearlySchedule.isNotEmpty()) {
            AnalyticsCard(
                title = "Payoff Balance Curve",
                subtitle = "With vs without extra monthly payment"
            ) {
                val withExtra = listOf(safePrincipal) + res.yearlySchedule.map { it.endingBalance }
                val baseline = listOf(safePrincipal) + baseRes.yearlySchedule.map { it.endingBalance }
                val maxLen = maxOf(withExtra.size, baseline.size)
                val labels = (0 until maxLen).map { if (it == 0) "Start" else "Y$it" }
                AreaLineChart(
                    values = withExtra,
                    labels = labels,
                    lineColor = TvSuccess,
                    secondaryValues = if (safeExtra > 0.0 && baseline.size >= 2) baseline else null,
                    secondaryColor = TvWarning,
                    primaryLegend = if (safeExtra > 0.0) "With Extra" else "Balance",
                    secondaryLegend = if (safeExtra > 0.0) "Standard" else null
                )
            }
        }

        if (safeExtra > 0.0 && baseRes.totalInterest > 0.0) {
            AnalyticsCard(
                title = "Extra Payment Interest Impact",
                subtitle = "Saves ${FinancialEngine.formatUsd(res.interestSavedWithExtra)} & ${res.monthsSavedWithExtra} months"
            ) {
                val maxI = maxOf(baseRes.totalInterest, res.totalInterest, 1.0)
                HorizontalProgressBars(
                    items = listOf(
                        BarMetricItem("Standard Payoff", baseRes.totalInterest, compactFormatNumber(baseRes.totalInterest), TvWarning, maxI),
                        BarMetricItem("With +$${safeExtra.roundToInt()}/mo", res.totalInterest, compactFormatNumber(res.totalInterest), TvSuccess, maxI)
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsTaxCalculatorWorkspace(
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    var gross by remember { mutableStateOf("115000") }
    var preTax by remember { mutableStateOf("12000") }
    var status by remember { mutableStateOf(FilingStatus.SINGLE) }
    var stateCode by remember { mutableStateOf("CA") }
    var stateExpanded by remember { mutableStateOf(false) }

    val res = remember(gross, preTax, status, stateCode) {
        UsTaxEngine.calculate(gross.toDoubleOrNull() ?: 0.0, status, stateCode, preTax.toDoubleOrNull() ?: 0.0)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumField("Annual Gross Income ($)", gross) { gross = it }
        NumField("Pre-Tax 401(k) / HSA Deductions ($)", preTax) { preTax = it }
        Text("Filing Status (2025 IRS)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(FilingStatus.entries) { fs ->
                FilterChip(selected = status == fs, onClick = { status = fs }, label = { Text(fs.label) })
            }
        }
        ExposedDropdownMenuBox(expanded = stateExpanded, onExpandedChange = { stateExpanded = !stateExpanded }) {
            OutlinedTextField(
                value = "${res.state.code} — ${res.state.name} (${res.state.kind})",
                onValueChange = {},
                readOnly = true,
                label = { Text("US State / DC") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(stateExpanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
            )
            ExposedDropdownMenu(expanded = stateExpanded, onDismissRequest = { stateExpanded = false }) {
                UsTaxEngine.allStates.forEach { st ->
                    DropdownMenuItem(
                        text = { Text("${st.code} — ${st.name} (${String.format(Locale.US, "%.1f%%", st.estRate * 100)})") },
                        onClick = { stateCode = st.code; stateExpanded = false }
                    )
                }
            }
        }
        val rows = listOf(
            "Standard Deduction (2025)" to FinancialEngine.formatUsd(res.standardDeduction),
            "Federal Taxable Income" to FinancialEngine.formatUsd(res.taxableIncome),
            "Federal Income Tax" to FinancialEngine.formatUsd(res.federalIncomeTax),
            "Social Security (6.2%, cap \$176.1k)" to FinancialEngine.formatUsd(res.socialSecurityTax),
            "Medicare (1.45% + add'l)" to FinancialEngine.formatUsd(res.medicareTax + res.additionalMedicareTax),
            "Est. ${res.state.code} State Tax" to FinancialEngine.formatUsd(res.stateIncomeTax),
            "Total Taxes" to FinancialEngine.formatUsd(res.totalTax),
            "Effective Tax Rate" to FinancialEngine.formatPercent(res.effectiveTaxRate),
            "Marginal Federal Bracket" to FinancialEngine.formatPercent(res.marginalFederalRate),
            "Monthly Take-Home" to FinancialEngine.formatUsd(res.netMonthlyIncome),
            "Biweekly Take-Home" to FinancialEngine.formatUsd(res.netBiweeklyIncome)
        )
        ResultCard(
            headlineLabel = "Est. Annual Take-Home (2025)",
            headlineValue = FinancialEngine.formatUsd(res.netAnnualIncome),
            rows = rows,
            note = UsTaxEngine.SOURCE_REFERENCE + ". Informational estimate only — consult a CPA.",
            copyPayload = "2025 US Tax Estimate (${res.state.name}, ${status.label})\nNet Annual: ${FinancialEngine.formatUsd(res.netAnnualIncome)}\n" + rows.joinToString("\n") { "${it.first}: ${it.second}" },
            onSaveReport = onSaveReport,
            onToast = onToast
        )

        if (res.grossIncome > 0.0) {
            val ficaTotal = res.socialSecurityTax + res.medicareTax + res.additionalMedicareTax
            AnalyticsCard(
                title = "Where Your Income Goes",
                subtitle = "Effective tax rate: ${FinancialEngine.formatPercent(res.effectiveTaxRate)}"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiMetricTile("Take-Home", compactFormatNumber(res.netAnnualIncome), TvSuccess, Modifier.weight(1f), "${compactFormatNumber(res.netMonthlyIncome)}/mo")
                    KpiMetricTile("Total Tax", compactFormatNumber(res.totalTax), TvError, Modifier.weight(1f), "Marginal ${res.marginalFederalRate.toInt()}%")
                }
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Take-Home", res.netAnnualIncome, TvSuccess, compactFormatNumber(res.netAnnualIncome)),
                        ChartSlice("Federal Tax", res.federalIncomeTax, TvPrimary, compactFormatNumber(res.federalIncomeTax)),
                        ChartSlice("FICA", ficaTotal, TvWarning, compactFormatNumber(ficaTotal)),
                        ChartSlice("${res.state.code} State", res.stateIncomeTax, TvSecondary, compactFormatNumber(res.stateIncomeTax)),
                        ChartSlice("Pre-Tax 401k", res.preTaxDeductions, Color(0xFF8B5CF6), compactFormatNumber(res.preTaxDeductions))
                    ),
                    centerValue = "${String.format(Locale.US, "%.1f", res.effectiveTaxRate)}%",
                    centerLabel = "eff. tax"
                )
            }
        }

        if (res.federalBreakdown.isNotEmpty()) {
            val maxSlice = res.federalBreakdown.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
            AnalyticsCard(
                title = "2025 Federal Bracket Slices",
                subtitle = "Progressive tax owed inside each bracket"
            ) {
                HorizontalProgressBars(
                    items = res.federalBreakdown.mapIndexed { idx, (label, amount) ->
                        val palette = listOf(TvSuccess, TvSecondary, TvPrimary, TvWarning, TvError)
                        BarMetricItem(
                            label = label,
                            value = amount,
                            displayValue = FinancialEngine.formatUsd(amount),
                            color = palette[idx % palette.size],
                            maxOverride = maxSlice
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun BmiCalculatorWorkspace(
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    var imperial by remember { mutableStateOf(true) }
    var weight by remember { mutableStateOf("165") }
    var feet by remember { mutableStateOf("5") }
    var inches by remember { mutableStateOf("10") }
    var heightCm by remember { mutableStateOf("178") }

    val res = remember(imperial, weight, feet, inches, heightCm) {
        if (imperial) HealthAndUnitEngine.calculateBmiImperial(
            weight.toDoubleOrNull() ?: 165.0,
            feet.toDoubleOrNull() ?: 5.0,
            inches.toDoubleOrNull() ?: 10.0
        )
        else HealthAndUnitEngine.calculateBmiMetric(
            weight.toDoubleOrNull() ?: 75.0,
            heightCm.toDoubleOrNull() ?: 178.0
        )
    }

    val statusColor = when {
        res.bmi < 18.5 -> TvSecondary
        res.bmi < 25.0 -> TvSuccess
        res.bmi < 30.0 -> TvWarning
        else -> TvError
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = imperial,
                onClick = {
                    if (!imperial) {
                        val kg = weight.toDoubleOrNull() ?: 75.0
                        val cm = heightCm.toDoubleOrNull() ?: 178.0
                        val totalIn = cm / 2.54
                        weight = String.format(Locale.US, "%.0f", kg * 2.20462)
                        feet = (totalIn.toInt() / 12).toString()
                        inches = String.format(Locale.US, "%.0f", totalIn % 12)
                        imperial = true
                    }
                },
                label = { Text("US (lb / ft)") }
            )
            FilterChip(
                selected = !imperial,
                onClick = {
                    if (imperial) {
                        val lb = weight.toDoubleOrNull() ?: 165.0
                        val totalIn = (feet.toDoubleOrNull() ?: 5.0) * 12.0 + (inches.toDoubleOrNull() ?: 10.0)
                        weight = String.format(Locale.US, "%.1f", lb * 0.45359237)
                        heightCm = String.format(Locale.US, "%.0f", totalIn * 2.54)
                        imperial = false
                    }
                },
                label = { Text("Metric (kg / cm)") }
            )
        }
        if (imperial) {
            NumField("Weight (lbs)", weight) { weight = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Feet", feet, Modifier.weight(1f)) { feet = it }
                NumField("Inches", inches, Modifier.weight(1f)) { inches = it }
            }
        } else {
            NumField("Weight (kg)", weight) { weight = it }
            NumField("Height (cm)", heightCm) { heightCm = it }
        }

        AnalyticsCard(
            title = "BMI Health Spectrum",
            subtitle = "Healthy range: ${res.healthyRangeDisplay}"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    String.format(Locale.US, "%.1f", res.bmi),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        res.category,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            SpectrumMeterBar(
                fraction = ((res.bmi - 12.0) / 30.0).toFloat().coerceIn(0f, 1f),
                segments = listOf(
                    "<18.5 Low" to TvSecondary,
                    "18.5–25 OK" to TvSuccess,
                    "25–30 Over" to TvWarning,
                    "30+ Obese" to TvError
                )
            )
        }

        val rows = listOf("Category" to res.category, "Healthy Weight Range" to res.healthyRangeDisplay)
        ResultCard(
            headlineLabel = "Body Mass Index (BMI)",
            headlineValue = String.format(Locale.US, "%.1f", res.bmi),
            rows = rows,
            note = "Informational screening metric only — not medical advice.",
            copyPayload = "BMI: ${String.format(Locale.US, "%.1f", res.bmi)} (${res.category})\nHealthy Range: ${res.healthyRangeDisplay}",
            onSaveReport = onSaveReport,
            onToast = onToast
        )
    }
}

@Composable
fun NumField(label: String, value: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}
