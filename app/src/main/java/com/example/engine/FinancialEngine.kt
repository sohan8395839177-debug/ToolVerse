package com.example.engine

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sqrt

data class AmortizationYear(
    val year: Int,
    val principalPaid: Double,
    val interestPaid: Double,
    val endingBalance: Double
)

data class MortgageResult(
    val loanAmount: Double,
    val downPayment: Double,
    val downPaymentPercent: Double,
    val monthlyPrincipalAndInterest: Double,
    val monthlyPropertyTax: Double,
    val monthlyInsurance: Double,
    val monthlyPmi: Double,
    val monthlyHoa: Double,
    val totalMonthlyPayment: Double,
    val totalInterestPaid: Double,
    val totalCostOfLoan: Double,
    val altTermYears: Int,
    val altMonthlyPI: Double,
    val altTotalInterest: Double,
    val yearlySchedule: List<AmortizationYear>
)

data class LoanResult(
    val monthlyPayment: Double,
    val totalPayment: Double,
    val totalInterest: Double,
    val payoffMonths: Int,
    val interestSavedWithExtra: Double,
    val monthsSavedWithExtra: Int,
    val yearlySchedule: List<AmortizationYear>
)

data class GenericCalcResult(
    val headlineLabel: String,
    val headlineValue: String,
    val breakdown: List<Pair<String, String>>,
    val formulaNote: String
)

object FinancialEngine {

    private val usdFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale.US)

    fun formatUsd(value: Double): String = usdFormat.format(value)
    fun formatPercent(value: Double): String = String.format(Locale.US, "%.2f%%", value)

    fun monthlyPaymentPI(principal: Double, annualRatePercent: Double, termYears: Int): Double {
        if (principal <= 0.0 || termYears <= 0) return 0.0
        val months = termYears * 12
        val r = (annualRatePercent / 100.0) / 12.0
        if (r == 0.0) return principal / months
        val factor = (1.0 + r).pow(months)
        return principal * (r * factor) / (factor - 1.0)
    }

    fun calculateMortgage(
        homePrice: Double,
        downPayment: Double,
        annualRatePercent: Double,
        termYears: Int,
        annualPropertyTax: Double,
        annualInsurance: Double,
        monthlyHoa: Double,
        annualPmiRatePercent: Double = 0.58
    ): MortgageResult {
        val safePrice = homePrice.coerceAtLeast(0.0)
        val safeDown = downPayment.coerceIn(0.0, safePrice)
        val loanAmount = (safePrice - safeDown).coerceAtLeast(0.0)
        val downPct = if (safePrice > 0) (safeDown / safePrice) * 100.0 else 0.0
        val monthlyPI = monthlyPaymentPI(loanAmount, annualRatePercent, termYears)
        val monthlyTax = annualPropertyTax.coerceAtLeast(0.0) / 12.0
        val monthlyIns = annualInsurance.coerceAtLeast(0.0) / 12.0
        val monthlyPmi = if (safePrice > 0 && downPct < 20.0) (loanAmount * (annualPmiRatePercent / 100.0)) / 12.0 else 0.0
        val totalMonthly = monthlyPI + monthlyTax + monthlyIns + monthlyPmi + monthlyHoa.coerceAtLeast(0.0)
        val schedule = buildAmortizationSchedule(loanAmount, annualRatePercent, termYears)
        val totalInterest = schedule.sumOf { it.interestPaid }
        val altYears = if (termYears == 15) 30 else 15
        val altPI = monthlyPaymentPI(loanAmount, annualRatePercent, altYears)
        val altTotalInterest = ((altPI * altYears * 12) - loanAmount).coerceAtLeast(0.0)
        return MortgageResult(
            loanAmount, safeDown, downPct, monthlyPI, monthlyTax, monthlyIns, monthlyPmi,
            monthlyHoa.coerceAtLeast(0.0), totalMonthly, totalInterest, loanAmount + totalInterest,
            altYears, altPI, altTotalInterest, schedule
        )
    }

    fun calculateLoan(
        principal: Double,
        annualRatePercent: Double,
        termMonths: Int,
        extraMonthlyPayment: Double = 0.0
    ): LoanResult {
        val safeP = principal.coerceAtLeast(0.0)
        val safeMonths = termMonths.coerceAtLeast(1)
        val r = (annualRatePercent / 100.0) / 12.0
        val baseMonthly = if (r == 0.0) safeP / safeMonths else {
            val f = (1.0 + r).pow(safeMonths)
            safeP * (r * f) / (f - 1.0)
        }
        val baseTotalInterest = (baseMonthly * safeMonths - safeP).coerceAtLeast(0.0)
        var balance = safeP; var month = 0; var totalInterest = 0.0; var yearP = 0.0; var yearI = 0.0
        val years = mutableListOf<AmortizationYear>()
        while (balance > 0.01 && month < 1200) {
            month++
            val interest = balance * r
            var principalPay = (baseMonthly + extraMonthlyPayment.coerceAtLeast(0.0)) - interest
            if (principalPay > balance) principalPay = balance
            if (principalPay <= 0.0) break
            balance -= principalPay; totalInterest += interest; yearP += principalPay; yearI += interest
            if (month % 12 == 0 || balance <= 0.01) {
                years.add(AmortizationYear(ceil(month / 12.0).toInt(), yearP, yearI, balance.coerceAtLeast(0.0)))
                yearP = 0.0; yearI = 0.0
            }
        }
        return LoanResult(
            baseMonthly, safeP + totalInterest, totalInterest, month,
            (baseTotalInterest - totalInterest).coerceAtLeast(0.0), (safeMonths - month).coerceAtLeast(0), years
        )
    }

    private fun buildAmortizationSchedule(principal: Double, annualRatePercent: Double, termYears: Int): List<AmortizationYear> {
        val r = (annualRatePercent / 100.0) / 12.0
        val basePayment = monthlyPaymentPI(principal, annualRatePercent, termYears)
        var balance = principal
        val result = mutableListOf<AmortizationYear>()
        for (yr in 1..termYears) {
            var yP = 0.0; var yI = 0.0
            for (m in 1..12) {
                if (balance <= 0.01) break
                val interest = balance * r
                val principalPaid = ((basePayment - interest).coerceAtLeast(0.0)).coerceAtMost(balance)
                balance -= principalPaid; yP += principalPaid; yI += interest
            }
            result.add(AmortizationYear(yr, yP, yI, balance.coerceAtLeast(0.0)))
            if (balance <= 0.01) break
        }
        return result
    }

    fun compoundInterest(principal: Double, monthlyContribution: Double, annualRatePercent: Double, years: Int, compoundsPerYear: Int = 12): GenericCalcResult {
        val r = annualRatePercent / 100.0; val n = compoundsPerYear.coerceAtLeast(1); val t = years.coerceAtLeast(1)
        var balance = principal.coerceAtLeast(0.0)
        val totalMonths = t * 12
        val effRate = (1.0 + r / n).pow(n / 12.0) - 1.0
        for (m in 1..totalMonths) balance = balance * (1.0 + effRate) + monthlyContribution.coerceAtLeast(0.0)
        val contrib = principal.coerceAtLeast(0.0) + (monthlyContribution.coerceAtLeast(0.0) * totalMonths)
        val interest = (balance - contrib).coerceAtLeast(0.0)
        return GenericCalcResult(
            "Projected Future Value", formatUsd(balance),
            listOf(
                "Total Contributions" to formatUsd(contrib),
                "Total Interest Earned" to formatUsd(interest),
                "Growth Multiplier" to if (contrib > 0) String.format(Locale.US, "%.2fx", balance / contrib) else "—",
                "Est. 4% Annual Income" to formatUsd(balance * 0.04)
            ),
            "Effective monthly compounding estimate; not a guaranteed return."
        )
    }

    fun simpleInterest(principal: Double, ratePercent: Double, years: Double): GenericCalcResult {
        val interest = principal * (ratePercent / 100.0) * years
        return GenericCalcResult("Total Value", formatUsd(principal + interest), listOf("Principal" to formatUsd(principal), "Simple Interest" to formatUsd(interest)), "I = P × r × t")
    }

    fun roi(initialInvestment: Double, finalValue: Double, years: Double): GenericCalcResult {
        val profit = finalValue - initialInvestment
        val roiPct = if (initialInvestment != 0.0) (profit / initialInvestment) * 100.0 else 0.0
        val cagr = if (initialInvestment > 0 && finalValue > 0 && years > 0) ((finalValue / initialInvestment).pow(1.0 / years) - 1.0) * 100.0 else 0.0
        return GenericCalcResult("Total ROI", formatPercent(roiPct), listOf("Net Profit" to formatUsd(profit), "Annualized (CAGR)" to formatPercent(cagr)), "ROI & CAGR formula")
    }

    fun retirement401k(currentBalance: Double, annualSalary: Double, employeeContribPct: Double, employerMatchPct: Double, annualReturnPct: Double, yearsToGrow: Int): GenericCalcResult {
        val employeeAnnual = (annualSalary * (employeeContribPct / 100.0)).coerceAtMost(23500.0)
        val employerAnnual = annualSalary * (employerMatchPct / 100.0)
        val comp = compoundInterest(currentBalance, (employeeAnnual + employerAnnual) / 12.0, annualReturnPct, yearsToGrow)
        return GenericCalcResult(
            "Estimated 401(k) Balance", comp.headlineValue,
            listOf("Employee / yr (capped \$23,500)" to formatUsd(employeeAnnual), "Employer Match / yr" to formatUsd(employerAnnual)) + comp.breakdown,
            "2025 IRS elective deferral limit: \$23,500."
        )
    }

    fun creditCardPayoff(balance: Double, aprPercent: Double, monthlyPayment: Double): GenericCalcResult {
        if (balance <= 0.0) {
            return GenericCalcResult("Balance Paid", "0 months", listOf("Total Interest" to formatUsd(0.0), "Total Repaid" to formatUsd(0.0)), "Enter a positive balance.")
        }
        if (monthlyPayment <= 0.0) {
            return GenericCalcResult("Payment Required", "Enter > \$0", listOf("Balance" to formatUsd(balance)), "Monthly payment must be greater than zero.")
        }
        val r = (aprPercent.coerceAtLeast(0.0) / 100.0) / 12.0
        val minInterest = balance * r
        if (monthlyPayment <= minInterest && r > 0.0) {
            return GenericCalcResult("Payment Too Low", "Increase payment", listOf("Monthly Interest" to formatUsd(minInterest)), "Payment must exceed monthly interest.")
        }
        val months = if (r == 0.0) ceil(balance / monthlyPayment).toInt() else ceil(-ln(1.0 - (r * balance / monthlyPayment)) / ln(1.0 + r)).toInt()
        val totalPaid = monthlyPayment * months
        return GenericCalcResult("Payoff Timeline", "$months months", listOf("Total Interest" to formatUsd((totalPaid - balance).coerceAtLeast(0.0)), "Total Repaid" to formatUsd(totalPaid)), "n = −ln(1 − rB/P) / ln(1 + r)")
    }

    fun budget503020(monthlyTakeHome: Double) = GenericCalcResult(
        "Monthly Take-Home", formatUsd(monthlyTakeHome),
        listOf("Needs (50%)" to formatUsd(monthlyTakeHome * 0.5), "Wants (30%)" to formatUsd(monthlyTakeHome * 0.3), "Savings & Debt (20%)" to formatUsd(monthlyTakeHome * 0.2)),
        "Standard 50/30/20 allocation."
    )

    fun percentage(a: Double, b: Double): GenericCalcResult {
        val pctOf = b * (a / 100.0)
        val pctChange = if (a != 0.0) ((b - a) / a) * 100.0 else 0.0
        return GenericCalcResult("${a.toInt()}% of ${String.format(Locale.US, "%.2f", b)}", String.format(Locale.US, "%.4f", pctOf), listOf("Change (A → B)" to formatPercent(pctChange), "B + A%" to String.format(Locale.US, "%.2f", b + pctOf), "B − A%" to String.format(Locale.US, "%.2f", b - pctOf)), "Percent & delta.")
    }

    fun statsFromList(raw: String): GenericCalcResult {
        val nums = raw.split(',', ' ', '\n', ';').mapNotNull { it.trim().toDoubleOrNull() }.sorted()
        if (nums.isEmpty()) return GenericCalcResult("No Data", "Enter numbers", emptyList(), "Separate values by commas.")
        val sum = nums.sum(); val mean = sum / nums.size
        val median = if (nums.size % 2 == 1) nums[nums.size / 2] else (nums[nums.size / 2 - 1] + nums[nums.size / 2]) / 2.0
        val stdDev = sqrt(nums.sumOf { (it - mean).pow(2) } / nums.size)
        return GenericCalcResult("Mean (Average)", String.format(Locale.US, "%.4f", mean), listOf("Count" to nums.size.toString(), "Sum" to String.format(Locale.US, "%.4f", sum), "Median" to String.format(Locale.US, "%.4f", median), "Std Dev" to String.format(Locale.US, "%.4f", stdDev)), "Population σ.")
    }

    fun primeCheck(nLong: Long): GenericCalcResult {
        val n = abs(nLong)
        if (n < 2) return GenericCalcResult("Primality", "Not Prime", listOf("Input" to nLong.toString()), "Primes > 1.")
        var div: Long? = null; var i = 2L
        while (i * i <= n) { if (n % i == 0L) { div = i; break }; i++ }
        val isPrime = div == null
        return GenericCalcResult("Number $nLong", if (isPrime) "PRIME" else "COMPOSITE", listOf("Smallest Factor" to (div?.toString() ?: "None")), "Trial division up to √n.")
    }

    fun profitAndMargin(cost: Double, revenue: Double, units: Double = 1.0): GenericCalcResult {
        val rev = revenue * units; val c = cost * units; val p = rev - c
        return GenericCalcResult("Gross Profit Margin", formatPercent(if (rev != 0.0) p / rev * 100 else 0.0), listOf("Net Profit" to formatUsd(p), "Markup %" to formatPercent(if (c != 0.0) p / c * 100 else 0.0)), "Margin vs Markup.")
    }

    fun hourlyToSalary(hourlyRate: Double, hoursPerWeek: Double = 40.0): GenericCalcResult {
        val annual = hourlyRate * hoursPerWeek * 52.0
        return GenericCalcResult("Annual Gross Salary", formatUsd(annual), listOf("Monthly" to formatUsd(annual / 12.0), "Biweekly" to formatUsd(annual / 26.0), "OT Rate (1.5×)" to "${formatUsd(hourlyRate * 1.5)}/hr"), "52 paid weeks at ${hoursPerWeek.roundToLong()} hrs/wk.")
    }

    fun tipSplit(bill: Double, tipPct: Double, people: Int): GenericCalcResult {
        val tip = bill * (tipPct / 100.0); val total = bill + tip; val cnt = people.coerceAtLeast(1)
        return GenericCalcResult("Total Per Person", formatUsd(total / cnt), listOf("Tip Amount" to formatUsd(tip), "Grand Total" to formatUsd(total)), "Split across $cnt.")
    }

    fun buildMortgageCsv(result: MortgageResult): String = buildString {
        append("Year,Principal Paid,Interest Paid,Ending Balance\n")
        result.yearlySchedule.forEach { y ->
            append("${y.year},${String.format(Locale.US, "%.2f", y.principalPaid)},${String.format(Locale.US, "%.2f", y.interestPaid)},${String.format(Locale.US, "%.2f", y.endingBalance)}\n")
        }
    }
}
