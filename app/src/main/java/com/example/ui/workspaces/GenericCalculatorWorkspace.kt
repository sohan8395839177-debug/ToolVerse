package com.example.ui.workspaces

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.engine.FinancialEngine
import com.example.engine.GenericCalcResult
import com.example.engine.HealthAndUnitEngine
import com.example.engine.TextDevSecurityEngine
import com.example.registry.ToolDefinition
import com.example.ui.components.AnalyticsCard
import com.example.ui.components.AreaLineChart
import com.example.ui.components.BarMetricItem
import com.example.ui.components.ChartSlice
import com.example.ui.components.DonutBreakdownChart
import com.example.ui.components.HorizontalProgressBars
import com.example.ui.components.StackedBarPoint
import com.example.ui.components.StackedBarTrendChart
import com.example.ui.components.compactFormatNumber
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import java.util.Locale
import kotlin.math.pow

private enum class CalcKind {
    COMPOUND, RETIREMENT_401K, SIMPLE_INTEREST, ROI, CREDIT_PAYOFF, BUDGET_503020,
    PERCENTAGE, DISCOUNT, SALES_TAX, SE_TAX, CAPITAL_GAINS, STATS, PRIME,
    RATIO, FRACTION, PROBABILITY, MARGIN_PROFIT, BREAK_EVEN, INFLATION,
    EMERGENCY_FUND, HOURLY_TO_SALARY, SALARY_TO_HOURLY, FREELANCE_RATE,
    SAAS_MRR, STARTUP_RUNWAY, CUSTOMER_LTV, AFFILIATE, VALUATION,
    TIP_SPLIT, MARKETPLACE_FEE, YOUTUBE_RPM, CAP_RATE, HEALTH_MACROS
}

private data class CalcFieldSpec(
    val l1: String, val d1: String,
    val l2: String? = null, val d2: String = "0",
    val l3: String? = null, val d3: String = "0",
    val l4: String? = null, val d4: String = "0"
)

private fun detectCalcKind(tool: ToolDefinition): CalcKind {
    val s = (tool.name + " " + tool.slug).lowercase()
    return when {
        tool.categoryId == "health" -> CalcKind.HEALTH_MACROS
        "401" in s || "retire" in s || "ira" in s -> CalcKind.RETIREMENT_401K
        "credit" in s || "debt" in s || "payoff" in s -> CalcKind.CREDIT_PAYOFF
        "budget" in s || "50/30" in s -> CalcKind.BUDGET_503020
        "discount" in s -> CalcKind.DISCOUNT
        "sales tax" in s -> CalcKind.SALES_TAX
        "self-employment" in s || "1099" in s -> CalcKind.SE_TAX
        "capital gain" in s -> CalcKind.CAPITAL_GAINS
        "salary to hourly" in s -> CalcKind.SALARY_TO_HOURLY
        "hourly to salary" in s || "hourly" in s -> CalcKind.HOURLY_TO_SALARY
        "freelance" in s || "agency retainer" in s -> CalcKind.FREELANCE_RATE
        "break-even" in s || "break even" in s -> CalcKind.BREAK_EVEN
        "inflation" in s -> CalcKind.INFLATION
        "emergency" in s -> CalcKind.EMERGENCY_FUND
        "mrr" in s || "saas" in s -> CalcKind.SAAS_MRR
        "runway" in s -> CalcKind.STARTUP_RUNWAY
        "ltv" in s -> CalcKind.CUSTOMER_LTV
        "affiliate" in s -> CalcKind.AFFILIATE
        "valuation" in s -> CalcKind.VALUATION
        "simple interest" in s -> CalcKind.SIMPLE_INTEREST
        "roi" in s || "cagr" in s -> CalcKind.ROI
        "stat" in s || "mean" in s || "average" in s || "median" in s || "deviation" in s || "range" in s -> CalcKind.STATS
        "prime" in s -> CalcKind.PRIME
        "ratio" in s -> CalcKind.RATIO
        "fraction" in s -> CalcKind.FRACTION
        "probab" in s -> CalcKind.PROBABILITY
        "percent" in s -> CalcKind.PERCENTAGE
        "tip" in s || "split" in s -> CalcKind.TIP_SPLIT
        "etsy" in s || "ebay" in s || "amazon" in s || "shopify" in s || "stripe" in s || "fee" in s -> CalcKind.MARKETPLACE_FEE
        "youtube" in s || "newsletter" in s || "rpm" in s -> CalcKind.YOUTUBE_RPM
        "cap rate" in s || "rental" in s || "airbnb" in s || "noi" in s -> CalcKind.CAP_RATE
        "margin" in s || "markup" in s || "profit" in s || "wholesale" in s || "invoice" in s -> CalcKind.MARGIN_PROFIT
        else -> CalcKind.COMPOUND
    }
}

private fun fieldSpecFor(kind: CalcKind): CalcFieldSpec = when (kind) {
    CalcKind.COMPOUND -> CalcFieldSpec("Starting Balance ($)", "10000", "Annual Return (%)", "7.5", "Years", "15", "Monthly Contribution ($)", "300")
    CalcKind.RETIREMENT_401K -> CalcFieldSpec("Current Balance ($)", "25000", "Contribution (%)", "10", "Years to Grow", "25", "Annual Salary ($)", "95000")
    CalcKind.SIMPLE_INTEREST -> CalcFieldSpec("Principal ($)", "5000", "Annual Rate (%)", "6", "Years", "4")
    CalcKind.ROI -> CalcFieldSpec("Initial Investment ($)", "10000", "Final Value ($)", "16500", "Years Held", "5")
    CalcKind.CREDIT_PAYOFF -> CalcFieldSpec("Card Balance ($)", "6000", "APR (%)", "21.9", null, "0", "Monthly Payment ($)", "250")
    CalcKind.BUDGET_503020 -> CalcFieldSpec("Monthly Take-Home Pay ($)", "5500")
    CalcKind.PERCENTAGE -> CalcFieldSpec("Percent / Value A", "18", "Base / Value B", "250")
    CalcKind.DISCOUNT -> CalcFieldSpec("Original Price ($)", "120", "Discount (%)", "25", "Sales Tax (%)", "8")
    CalcKind.SALES_TAX -> CalcFieldSpec("Item Price ($)", "99.99", "Sales Tax Rate (%)", "8.25")
    CalcKind.SE_TAX -> CalcFieldSpec("Net Annual Profit ($)", "85000", "Tax Reserve Rate (%)", "25")
    CalcKind.CAPITAL_GAINS -> CalcFieldSpec("Purchase Basis ($)", "10000", "Sale Proceeds ($)", "18500", "Tax Rate (%)", "15")
    CalcKind.STATS -> CalcFieldSpec("Numbers", "0")
    CalcKind.PRIME -> CalcFieldSpec("Integer to Check", "97")
    CalcKind.RATIO -> CalcFieldSpec("Value A", "16", "Value B", "24")
    CalcKind.FRACTION -> CalcFieldSpec("Numerator (A)", "3", "Denominator (B)", "8")
    CalcKind.PROBABILITY -> CalcFieldSpec("Favorable Outcomes", "3", "Total Possible Outcomes", "12")
    CalcKind.MARGIN_PROFIT -> CalcFieldSpec("Unit Cost ($)", "25", "Sale Price ($)", "60", "Units", "100")
    CalcKind.BREAK_EVEN -> CalcFieldSpec("Fixed Costs ($)", "15000", "Price / Unit ($)", "49", "Variable Cost / Unit ($)", "19")
    CalcKind.INFLATION -> CalcFieldSpec("Amount Today ($)", "10000", "Annual Inflation (%)", "3.5", "Years", "20")
    CalcKind.EMERGENCY_FUND -> CalcFieldSpec("Monthly Expenses ($)", "3500", "Target Months", "6", null, "0", "Monthly Savings ($)", "600")
    CalcKind.HOURLY_TO_SALARY -> CalcFieldSpec("Hourly Rate ($)", "42", "Hours / Week", "40")
    CalcKind.SALARY_TO_HOURLY -> CalcFieldSpec("Annual Gross Salary ($)", "88000", "Hours / Week", "40")
    CalcKind.FREELANCE_RATE -> CalcFieldSpec("Target Annual Income ($)", "100000", "Billable Hrs / Week", "28", "Tax & Overhead (%)", "25")
    CalcKind.SAAS_MRR -> CalcFieldSpec("Current MRR ($)", "8000", "Monthly Growth (%)", "12", "Months", "18", "Monthly Churn (%)", "3")
    CalcKind.STARTUP_RUNWAY -> CalcFieldSpec("Cash Balance ($)", "350000", "Monthly Burn ($)", "42000", "Monthly Revenue ($)", "12000")
    CalcKind.CUSTOMER_LTV -> CalcFieldSpec("Monthly ARPU ($)", "49", "Gross Margin (%)", "78", "Monthly Churn (%)", "4")
    CalcKind.AFFILIATE -> CalcFieldSpec("Monthly Clicks", "10000", "Conversion Rate (%)", "2.5", "Avg Commission ($)", "35")
    CalcKind.VALUATION -> CalcFieldSpec("Annual Profit / EBITDA ($)", "250000", "Valuation Multiple (×)", "3.5")
    CalcKind.TIP_SPLIT -> CalcFieldSpec("Bill Amount ($)", "84.50", "Tip (%)", "18", "People", "3")
    CalcKind.MARKETPLACE_FEE -> CalcFieldSpec("Item Cost ($)", "15", "Sale Price ($)", "49.99", "Shipping Cost ($)", "6")
    CalcKind.YOUTUBE_RPM -> CalcFieldSpec("Monthly Views / Reach", "100000", "RPM ($ per 1k)", "4.5")
    CalcKind.CAP_RATE -> CalcFieldSpec("Annual Rent ($)", "36000", "Annual Expenses ($)", "11000", "Property Price ($)", "350000")
    CalcKind.HEALTH_MACROS -> CalcFieldSpec("Weight (lbs)", "165", "Height (in)", "69", "Age (yrs)", "32")
}

@Composable
fun GenericCalculatorWorkspace(
    tool: ToolDefinition,
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val kind = remember(tool.id) { detectCalcKind(tool) }
    val spec = remember(kind) { fieldSpecFor(kind) }
    var v1 by remember(tool.id) { mutableStateOf(spec.d1) }
    var v2 by remember(tool.id) { mutableStateOf(spec.d2) }
    var v3 by remember(tool.id) { mutableStateOf(spec.d3) }
    var v4 by remember(tool.id) { mutableStateOf(spec.d4) }
    var listRaw by remember(tool.id) { mutableStateOf("12, 18, 22, 24, 30, 34, 41") }
    var platform by remember(tool.id) {
        val s = tool.name.lowercase()
        mutableStateOf(
            when {
                "ebay" in s -> "eBay"
                "amazon" in s -> "Amazon"
                "shopify" in s || "stripe" in s -> "Stripe"
                else -> "Etsy"
            }
        )
    }
    var isMale by remember(tool.id) { mutableStateOf(true) }

    val n1 = v1.toDoubleOrNull() ?: 0.0
    val n2 = v2.toDoubleOrNull() ?: 0.0
    val n3 = v3.toDoubleOrNull() ?: 0.0
    val n4 = v4.toDoubleOrNull() ?: 0.0

    val statsDetail = remember(kind, listRaw) {
        if (kind == CalcKind.STATS) FinancialEngine.statsDetailed(listRaw) else null
    }
    val macroSummary = remember(kind, n1, n2, n3, isMale) {
        if (kind == CalcKind.HEALTH_MACROS) HealthAndUnitEngine.calculateHealthMacros(n1, n2, n3.toInt(), isMale, 1.55) else null
    }

    val result: GenericCalcResult = when (kind) {
        CalcKind.COMPOUND -> FinancialEngine.compoundInterest(n1, n4, n2, n3.toInt().coerceAtLeast(1))
        CalcKind.RETIREMENT_401K -> FinancialEngine.retirement401k(n1, n4, n2, 4.0, 7.0, n3.toInt().coerceAtLeast(1))
        CalcKind.SIMPLE_INTEREST -> FinancialEngine.simpleInterest(n1, n2, n3)
        CalcKind.ROI -> FinancialEngine.roi(n1, n2, n3)
        CalcKind.CREDIT_PAYOFF -> FinancialEngine.creditCardPayoff(n1, n2, n4)
        CalcKind.BUDGET_503020 -> FinancialEngine.budget503020(n1)
        CalcKind.PERCENTAGE -> FinancialEngine.percentage(n1, n2)
        CalcKind.DISCOUNT -> FinancialEngine.discountCalculator(n1, n2, n3)
        CalcKind.SALES_TAX -> FinancialEngine.salesTax(n1, n2)
        CalcKind.SE_TAX -> FinancialEngine.selfEmploymentTax(n1, n2)
        CalcKind.CAPITAL_GAINS -> FinancialEngine.capitalGains(n1, n2, n3)
        CalcKind.STATS -> statsDetail!!.calcResult
        CalcKind.PRIME -> FinancialEngine.primeCheck(v1.toLongOrNull() ?: 0L)
        CalcKind.RATIO -> FinancialEngine.ratioSimplifier(n1, n2)
        CalcKind.FRACTION -> FinancialEngine.fractionCalc(n1, n2)
        CalcKind.PROBABILITY -> FinancialEngine.probability(n1, n2)
        CalcKind.MARGIN_PROFIT -> FinancialEngine.profitAndMargin(n1, n2, n3)
        CalcKind.BREAK_EVEN -> FinancialEngine.breakEven(n1, n2, n3)
        CalcKind.INFLATION -> FinancialEngine.inflationImpact(n1, n2, n3.toInt().coerceAtLeast(1))
        CalcKind.EMERGENCY_FUND -> FinancialEngine.emergencyFund(n1, n2, n4)
        CalcKind.HOURLY_TO_SALARY -> FinancialEngine.hourlyToSalary(n1, n2)
        CalcKind.SALARY_TO_HOURLY -> FinancialEngine.salaryToHourly(n1, n2)
        CalcKind.FREELANCE_RATE -> FinancialEngine.freelanceRate(n1, n2, n3)
        CalcKind.SAAS_MRR -> FinancialEngine.saasMrr(n1, n2, n4, n3.toInt().coerceAtLeast(1))
        CalcKind.STARTUP_RUNWAY -> FinancialEngine.startupRunway(n1, n2, n3)
        CalcKind.CUSTOMER_LTV -> FinancialEngine.customerLtv(n1, n2, n3)
        CalcKind.AFFILIATE -> FinancialEngine.affiliateEarnings(n1, n2, n3)
        CalcKind.VALUATION -> FinancialEngine.businessValuation(n1, n2)
        CalcKind.TIP_SPLIT -> FinancialEngine.tipSplit(n1, n2, n3.toInt().coerceAtLeast(1))
        CalcKind.MARKETPLACE_FEE -> TextDevSecurityEngine.calculateMarketplaceFees(platform, n2, n1, n3)
        CalcKind.YOUTUBE_RPM -> TextDevSecurityEngine.calculateYoutubeRevenue(n1, n2)
        CalcKind.CAP_RATE -> TextDevSecurityEngine.calculateCapRate(n1, n2, n3)
        CalcKind.HEALTH_MACROS -> HealthAndUnitEngine.calculateHealthSuite(n1, n2, n3.toInt(), isMale, 1.55)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (kind) {
            CalcKind.STATS -> OutlinedTextField(
                value = listRaw,
                onValueChange = { listRaw = it },
                label = { Text("Numbers (comma, space, or newline separated)") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            CalcKind.MARKETPLACE_FEE -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Etsy", "eBay", "Amazon", "Stripe").forEach { p ->
                        FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p) })
                    }
                }
                NumField(spec.l1, v1) { v1 = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField(spec.l2!!, v2, Modifier.weight(1f)) { v2 = it }
                    NumField(spec.l3!!, v3, Modifier.weight(1f)) { v3 = it }
                }
            }
            CalcKind.HEALTH_MACROS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isMale, onClick = { isMale = true }, label = { Text("Male") })
                    FilterChip(selected = !isMale, onClick = { isMale = false }, label = { Text("Female") })
                }
                NumField(spec.l1, v1) { v1 = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField(spec.l2!!, v2, Modifier.weight(1f)) { v2 = it }
                    NumField(spec.l3!!, v3, Modifier.weight(1f)) { v3 = it }
                }
            }
            else -> {
                NumField(spec.l1, v1) { v1 = it }
                if (spec.l2 != null && spec.l3 != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(spec.l2, v2, Modifier.weight(1f)) { v2 = it }
                        NumField(spec.l3, v3, Modifier.weight(1f)) { v3 = it }
                    }
                } else if (spec.l2 != null) {
                    NumField(spec.l2, v2) { v2 = it }
                }
                if (spec.l4 != null) {
                    NumField(spec.l4, v4) { v4 = it }
                }
            }
        }

        ResultCard(
            headlineLabel = result.headlineLabel,
            headlineValue = result.headlineValue,
            rows = result.breakdown,
            note = result.formulaNote,
            copyPayload = "${result.headlineLabel}: ${result.headlineValue}\n" + result.breakdown.joinToString("\n") { "${it.first}: ${it.second}" },
            onSaveReport = onSaveReport,
            onToast = onToast
        )

        // Contextual live analytics charts
        GenericCalcAnalyticsSection(kind, n1, n2, n3, n4, platform, statsDetail, macroSummary)
    }
}

@Composable
private fun GenericCalcAnalyticsSection(
    kind: CalcKind,
    n1: Double,
    n2: Double,
    n3: Double,
    n4: Double,
    platform: String,
    statsDetail: com.example.engine.StatsResult?,
    macroSummary: HealthAndUnitEngine.HealthMacroSummary?
) {
    when (kind) {
        CalcKind.COMPOUND -> {
            val pts = remember(n1, n4, n2, n3) { FinancialEngine.compoundInterestSchedule(n1, n4, n2, n3.toInt().coerceAtLeast(1)) }
            if (pts.size >= 2) {
                AnalyticsCard("Growth Trajectory", "Compounded balance vs total contributions") {
                    AreaLineChart(
                        values = pts.map { it.balance },
                        labels = pts.map { "Y${it.year}" },
                        lineColor = TvSuccess,
                        secondaryValues = pts.map { it.contributed },
                        secondaryColor = TvPrimary,
                        primaryLegend = "Balance",
                        secondaryLegend = "Contributed"
                    )
                    StackedBarTrendChart(
                        points = pts.drop(1).map { StackedBarPoint("Y${it.year}", it.contributed, it.interest) },
                        primaryLabel = "Contributions",
                        primaryColor = TvPrimary,
                        secondaryLabel = "Interest",
                        secondaryColor = TvSuccess
                    )
                }
            }
        }
        CalcKind.RETIREMENT_401K -> {
            val pts = remember(n1, n4, n2, n3) { FinancialEngine.retirement401kSchedule(n1, n4, n2, 4.0, 7.0, n3.toInt().coerceAtLeast(1)) }
            if (pts.size >= 2) {
                AnalyticsCard("401(k) Retirement Projection", "Includes 4% employer match & 7% est. annual return") {
                    AreaLineChart(
                        values = pts.map { it.balance },
                        labels = pts.map { "Y${it.year}" },
                        lineColor = TvPrimary,
                        secondaryValues = pts.map { it.contributed },
                        secondaryColor = TvSecondary,
                        primaryLegend = "Projected",
                        secondaryLegend = "Contributed"
                    )
                }
            }
        }
        CalcKind.CREDIT_PAYOFF -> {
            val (schedule, _) = remember(n1, n2, n4) { FinancialEngine.creditCardPayoffSchedule(n1, n2, n4) }
            if (schedule.isNotEmpty()) {
                AnalyticsCard("Debt Payoff Curve", "Remaining balance over time") {
                    AreaLineChart(
                        values = listOf(n1) + schedule.map { it.endingBalance },
                        labels = listOf("Now") + schedule.map { "Y${it.year}" },
                        lineColor = TvError,
                        primaryLegend = "Balance"
                    )
                }
            }
        }
        CalcKind.BUDGET_503020 -> if (n1 > 0.0) {
            AnalyticsCard("50/30/20 Allocation Chart", "Balanced monthly spending plan") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Needs (50%)", n1 * 0.5, TvPrimary, compactFormatNumber(n1 * 0.5)),
                        ChartSlice("Wants (30%)", n1 * 0.3, TvWarning, compactFormatNumber(n1 * 0.3)),
                        ChartSlice("Savings (20%)", n1 * 0.2, TvSuccess, compactFormatNumber(n1 * 0.2))
                    ),
                    centerValue = compactFormatNumber(n1),
                    centerLabel = "monthly"
                )
            }
        }
        CalcKind.HEALTH_MACROS -> if (macroSummary != null) {
            AnalyticsCard("Daily Macro Split", "Estimated protein, carbs & healthy fats") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Protein", macroSummary.proteinGrams * 4.0, TvPrimary, "${macroSummary.proteinGrams.toInt()}g"),
                        ChartSlice("Carbs", macroSummary.carbsGrams * 4.0, TvSecondary, "${macroSummary.carbsGrams.toInt()}g"),
                        ChartSlice("Fat", macroSummary.fatGrams * 9.0, TvWarning, "${macroSummary.fatGrams.toInt()}g")
                    ),
                    centerValue = "${macroSummary.tdee.toInt()}",
                    centerLabel = "kcal/day"
                )
                val maxCal = macroSummary.gainCalories.coerceAtLeast(1.0)
                HorizontalProgressBars(
                    items = listOf(
                        BarMetricItem("Fat Loss (-500)", macroSummary.lossCalories, "${macroSummary.lossCalories.toInt()} kcal", TvSecondary, maxCal),
                        BarMetricItem("Maintenance", macroSummary.tdee, "${macroSummary.tdee.toInt()} kcal", TvSuccess, maxCal),
                        BarMetricItem("Lean Gain (+300)", macroSummary.gainCalories, "${macroSummary.gainCalories.toInt()} kcal", TvPrimary, maxCal)
                    )
                )
            }
        }
        CalcKind.DISCOUNT -> if (n1 > 0.0) {
            val saved = n1 * (n2.coerceIn(0.0, 100.0) / 100.0)
            val subtotal = (n1 - saved).coerceAtLeast(0.0)
            val tax = subtotal * (n3.coerceAtLeast(0.0) / 100.0)
            AnalyticsCard("Price & Savings Split", "How your final price breaks down") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Sale Price", subtotal, TvPrimary, compactFormatNumber(subtotal)),
                        ChartSlice("You Save", saved, TvSuccess, compactFormatNumber(saved)),
                        ChartSlice("Sales Tax", tax, TvWarning, compactFormatNumber(tax))
                    ),
                    centerValue = compactFormatNumber(subtotal + tax),
                    centerLabel = "total"
                )
            }
        }
        CalcKind.TIP_SPLIT -> if (n1 > 0.0) {
            val tip = n1 * (n2.coerceAtLeast(0.0) / 100.0)
            AnalyticsCard("Bill vs Tip Share") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Bill", n1, TvPrimary, FinancialEngine.formatUsd(n1)),
                        ChartSlice("Tip (${n2.toInt()}%)", tip, TvSuccess, FinancialEngine.formatUsd(tip))
                    ),
                    centerValue = FinancialEngine.formatUsd(n1 + tip),
                    centerLabel = "grand total"
                )
            }
        }
        CalcKind.MARGIN_PROFIT -> if (n2 > 0.0) {
            val profit = (n2 - n1).coerceAtLeast(0.0)
            val loss = (n1 - n2).coerceAtLeast(0.0)
            AnalyticsCard("Unit Economics", "Cost vs profit per unit sold") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Cost", n1, TvWarning, FinancialEngine.formatUsd(n1)),
                        if (profit > 0) ChartSlice("Profit", profit, TvSuccess, FinancialEngine.formatUsd(profit))
                        else ChartSlice("Loss", loss, TvError, FinancialEngine.formatUsd(loss))
                    ),
                    centerValue = FinancialEngine.formatUsd(n2),
                    centerLabel = "price"
                )
            }
        }
        CalcKind.MARKETPLACE_FEE -> if (n2 > 0.0) {
            val pct = when (platform) {
                "Etsy" -> 0.095; "eBay" -> 0.1325; "Amazon" -> 0.15; else -> 0.029
            }
            val flat = when (platform) {
                "Etsy" -> 0.45; "eBay" -> 0.40; "Amazon" -> 3.22; else -> 0.30
            }
            val fees = n2 * pct + flat
            val profit = (n2 - fees - n1 - n3).coerceAtLeast(0.0)
            AnalyticsCard("$platform Order Breakdown", "Where each sale dollar goes") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Net Profit", profit, TvSuccess, FinancialEngine.formatUsd(profit)),
                        ChartSlice("Fees", fees, TvError, FinancialEngine.formatUsd(fees)),
                        ChartSlice("Item Cost", n1, TvWarning, FinancialEngine.formatUsd(n1)),
                        ChartSlice("Shipping", n3, TvSecondary, FinancialEngine.formatUsd(n3))
                    ),
                    centerValue = FinancialEngine.formatUsd(n2),
                    centerLabel = "sale price"
                )
            }
        }
        CalcKind.STATS -> if (statsDetail != null && statsDetail.sortedValues.isNotEmpty()) {
            val maxV = statsDetail.sortedValues.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1.0) ?: 1.0
            AnalyticsCard("Data Distribution", "Sorted dataset values vs mean (${String.format(Locale.US, "%.2f", statsDetail.mean)})") {
                HorizontalProgressBars(
                    items = statsDetail.sortedValues.take(10).mapIndexed { i, v ->
                        BarMetricItem(
                            label = "#${i + 1}",
                            value = kotlin.math.abs(v),
                            displayValue = String.format(Locale.US, "%.2f", v),
                            color = if (v >= statsDetail.mean) TvPrimary else TvSecondary,
                            maxOverride = maxV
                        )
                    },
                    barHeight = 8.dp
                )
            }
        }
        CalcKind.INFLATION -> if (n1 > 0.0) {
            val yrs = n3.toInt().coerceIn(2, 40)
            val points = (0..yrs).map { y ->
                val f = (1.0 + n2 / 100.0).pow(y)
                n1 / f
            }
            AnalyticsCard("Purchasing Power Erosion", "Value of ${FinancialEngine.formatUsd(n1)} in today's dollars") {
                AreaLineChart(
                    values = points,
                    labels = (0..yrs).map { "Y$it" },
                    lineColor = TvError,
                    primaryLegend = "Real Value"
                )
            }
        }
        CalcKind.SAAS_MRR -> if (n1 > 0.0) {
            val m = n3.toInt().coerceIn(2, 36)
            val netRate = (n2 - n4) / 100.0
            var cur = n1
            val series = buildList {
                add(cur)
                repeat(m) { cur = (cur * (1.0 + netRate)).coerceAtLeast(0.0); add(cur) }
            }
            AnalyticsCard("MRR Growth Curve", "Net monthly growth ${String.format(Locale.US, "%.1f%%", netRate * 100)}") {
                AreaLineChart(
                    values = series,
                    labels = (0..m).map { "M$it" },
                    lineColor = if (netRate >= 0) TvSuccess else TvError,
                    primaryLegend = "MRR"
                )
            }
        }
        CalcKind.STARTUP_RUNWAY -> if (n2 > n3 && n1 > 0.0) {
            val netBurn = n2 - n3
            val totalMonths = (n1 / netBurn).toInt().coerceIn(2, 36)
            val series = (0..totalMonths).map { m -> (n1 - netBurn * m).coerceAtLeast(0.0) }
            AnalyticsCard("Cash Burn Projection", "Monthly net burn: ${FinancialEngine.formatUsd(netBurn)}") {
                AreaLineChart(
                    values = series,
                    labels = (0..totalMonths).map { "M$it" },
                    lineColor = if (totalMonths >= 12) TvSuccess else TvWarning,
                    primaryLegend = "Cash Left"
                )
            }
        }
        CalcKind.BREAK_EVEN -> if (n2 > n3 && n1 > 0.0) {
            val contrib = n2 - n3
            val bep = (n1 / contrib).coerceAtLeast(1.0)
            val maxUnits = (bep * 1.6).coerceAtLeast(10.0)
            val pts = (0..6).map { i -> (maxUnits * i / 6.0) }
            AnalyticsCard("Break-Even Crossover", "Revenue vs total cost (Fixed + Variable)") {
                AreaLineChart(
                    values = pts.map { it * n2 },
                    labels = pts.map { "${it.toInt()}u" },
                    lineColor = TvSuccess,
                    secondaryValues = pts.map { n1 + it * n3 },
                    secondaryColor = TvError,
                    primaryLegend = "Revenue",
                    secondaryLegend = "Total Cost"
                )
            }
        }
        CalcKind.RATIO -> if (n1 > 0.0 || n2 > 0.0) {
            AnalyticsCard("Proportional Share") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Part A", kotlin.math.abs(n1), TvPrimary),
                        ChartSlice("Part B", kotlin.math.abs(n2), TvSecondary)
                    ),
                    centerValue = "${n1.toInt()}:${n2.toInt()}",
                    centerLabel = "ratio"
                )
            }
        }
        CalcKind.PROBABILITY -> if (n2 > 0.0) {
            val fav = n1.coerceIn(0.0, n2)
            AnalyticsCard("Outcome Likelihood") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Favorable", fav, TvSuccess),
                        ChartSlice("Other", (n2 - fav).coerceAtLeast(0.0), Color(0xFF94A3B8))
                    ),
                    centerValue = "${String.format(Locale.US, "%.1f", fav / n2 * 100)}%",
                    centerLabel = "chance"
                )
            }
        }
        CalcKind.SE_TAX -> if (n1 > 0.0) {
            val reserve = n1 * (n2.coerceIn(0.0, 60.0) / 100.0)
            AnalyticsCard("Annual Reserve Split", "Estimated tax reserve vs take-home") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Take-Home", (n1 - reserve).coerceAtLeast(0.0), TvSuccess, compactFormatNumber((n1 - reserve).coerceAtLeast(0.0))),
                        ChartSlice("Tax Reserve", reserve, TvWarning, compactFormatNumber(reserve))
                    ),
                    centerValue = compactFormatNumber(reserve / 4.0),
                    centerLabel = "per quarter"
                )
            }
        }
        CalcKind.SALES_TAX -> if (n1 > 0.0) {
            val tax = n1 * (n2.coerceAtLeast(0.0) / 100.0)
            AnalyticsCard("Tax Breakdown") {
                DonutBreakdownChart(
                    slices = listOf(
                        ChartSlice("Base Price", n1, TvPrimary, FinancialEngine.formatUsd(n1)),
                        ChartSlice("Tax", tax, TvWarning, FinancialEngine.formatUsd(tax))
                    ),
                    centerValue = FinancialEngine.formatUsd(n1 + tax),
                    centerLabel = "total"
                )
            }
        }
        else -> Unit
    }
}
