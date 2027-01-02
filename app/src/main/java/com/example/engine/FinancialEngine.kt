package com.example.engine

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sqrt

data class AmortizationYear(
    val year: Int,
    val principalPaid: Double,
    val interestPaid: Double,
    val endingBalance: Double
)

data class GrowthPoint(
    val year: Int,
    val contributed: Double,
    val interest: Double,
    val balance: Double
)

data class StatsResult(
    val calcResult: GenericCalcResult,
    val sortedValues: List<Double>,
    val mean: Double,
    val median: Double,
    val min: Double,
    val max: Double,
    val stdDev: Double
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
    private fun formatClean(value: Double): String =
        String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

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
        val r = (annualRatePercent.coerceAtLeast(0.0) / 100.0) / 12.0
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
        val r = (annualRatePercent.coerceAtLeast(0.0) / 100.0) / 12.0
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

    fun compoundInterestSchedule(
        principal: Double,
        monthlyContribution: Double,
        annualRatePercent: Double,
        years: Int,
        compoundsPerYear: Int = 12
    ): List<GrowthPoint> {
        val r = annualRatePercent / 100.0
        val n = compoundsPerYear.coerceAtLeast(1)
        val t = years.coerceIn(1, 60)
        val safeP = principal.coerceAtLeast(0.0)
        val safeMonthly = monthlyContribution.coerceAtLeast(0.0)
        val effMonthlyRate = (1.0 + r / n).pow(n / 12.0) - 1.0
        var balance = safeP
        var contributed = safeP
        val points = mutableListOf(GrowthPoint(0, contributed, 0.0, balance))
        for (yr in 1..t) {
            repeat(12) {
                balance = balance * (1.0 + effMonthlyRate) + safeMonthly
                contributed += safeMonthly
            }
            val interest = (balance - contributed).coerceAtLeast(0.0)
            points.add(GrowthPoint(yr, contributed, interest, balance))
        }
        return points
    }

    fun compoundInterest(
        principal: Double,
        monthlyContribution: Double,
        annualRatePercent: Double,
        years: Int,
        compoundsPerYear: Int = 12
    ): GenericCalcResult {
        val points = compoundInterestSchedule(principal, monthlyContribution, annualRatePercent, years, compoundsPerYear)
        val end = points.last()
        return GenericCalcResult(
            "Projected Future Value", formatUsd(end.balance),
            listOf(
                "Total Contributions" to formatUsd(end.contributed),
                "Total Interest Earned" to formatUsd(end.interest),
                "Growth Multiplier" to if (end.contributed > 0) String.format(Locale.US, "%.2fx", end.balance / end.contributed) else "—",
                "Est. 4% Annual Income" to formatUsd(end.balance * 0.04)
            ),
            "Effective monthly compounding estimate; not a guaranteed return."
        )
    }

    fun simpleInterest(principal: Double, ratePercent: Double, years: Double): GenericCalcResult {
        val safeP = principal.coerceAtLeast(0.0)
        val safeT = years.coerceAtLeast(0.0)
        val interest = safeP * (ratePercent / 100.0) * safeT
        return GenericCalcResult(
            "Total Value", formatUsd(safeP + interest),
            listOf(
                "Principal" to formatUsd(safeP),
                "Simple Interest" to formatUsd(interest),
                "Interest / Year" to formatUsd(if (safeT > 0) interest / safeT else 0.0)
            ),
            "I = P × r × t"
        )
    }

    fun roi(initialInvestment: Double, finalValue: Double, years: Double): GenericCalcResult {
        val profit = finalValue - initialInvestment
        val roiPct = if (abs(initialInvestment) > 0.0) (profit / abs(initialInvestment)) * 100.0 else 0.0
        val cagr = if (initialInvestment > 0 && finalValue > 0 && years > 0) {
            ((finalValue / initialInvestment).pow(1.0 / years) - 1.0) * 100.0
        } else 0.0
        return GenericCalcResult(
            "Total ROI", formatPercent(roiPct),
            listOf(
                "Net Profit / Loss" to formatUsd(profit),
                "Annualized (CAGR)" to formatPercent(cagr),
                "Multiple" to if (initialInvestment > 0) String.format(Locale.US, "%.2fx", finalValue / initialInvestment) else "—"
            ),
            "ROI = (Final − Initial) / Initial; CAGR annualized over ${formatClean(years.coerceAtLeast(0.0))} yr."
        )
    }

    fun retirement401kSchedule(
        currentBalance: Double,
        annualSalary: Double,
        employeeContribPct: Double,
        employerMatchPct: Double,
        annualReturnPct: Double,
        yearsToGrow: Int
    ): List<GrowthPoint> {
        val employeeAnnual = (annualSalary.coerceAtLeast(0.0) * (employeeContribPct.coerceAtLeast(0.0) / 100.0)).coerceAtMost(23500.0)
        val employerAnnual = annualSalary.coerceAtLeast(0.0) * (employerMatchPct.coerceAtLeast(0.0) / 100.0)
        return compoundInterestSchedule(currentBalance, (employeeAnnual + employerAnnual) / 12.0, annualReturnPct, yearsToGrow)
    }

    fun retirement401k(
        currentBalance: Double,
        annualSalary: Double,
        employeeContribPct: Double,
        employerMatchPct: Double,
        annualReturnPct: Double,
        yearsToGrow: Int
    ): GenericCalcResult {
        val employeeAnnual = (annualSalary.coerceAtLeast(0.0) * (employeeContribPct.coerceAtLeast(0.0) / 100.0)).coerceAtMost(23500.0)
        val employerAnnual = annualSalary.coerceAtLeast(0.0) * (employerMatchPct.coerceAtLeast(0.0) / 100.0)
        val comp = compoundInterest(currentBalance, (employeeAnnual + employerAnnual) / 12.0, annualReturnPct, yearsToGrow)
        return GenericCalcResult(
            "Estimated 401(k) Balance", comp.headlineValue,
            listOf(
                "Employee / yr (capped \$23,500)" to formatUsd(employeeAnnual),
                "Employer Match / yr" to formatUsd(employerAnnual)
            ) + comp.breakdown,
            "2025 IRS elective deferral limit: \$23,500."
        )
    }

    fun creditCardPayoffSchedule(balance: Double, aprPercent: Double, monthlyPayment: Double): Pair<List<AmortizationYear>, Double> {
        if (balance <= 0.0 || monthlyPayment <= 0.0) return emptyList<AmortizationYear>() to 0.0
        val r = (aprPercent.coerceAtLeast(0.0) / 100.0) / 12.0
        if (r > 0.0 && monthlyPayment <= balance * r) return emptyList<AmortizationYear>() to 0.0
        var remaining = balance
        var month = 0
        var totalInterest = 0.0
        var totalPaid = 0.0
        var yrP = 0.0; var yrI = 0.0
        val years = mutableListOf<AmortizationYear>()
        while (remaining > 0.01 && month < 600) {
            month++
            val interest = remaining * r
            val pay = minOf(monthlyPayment, remaining + interest)
            val principalPay = (pay - interest).coerceAtLeast(0.0)
            remaining = (remaining - principalPay).coerceAtLeast(0.0)
            totalInterest += interest
            totalPaid += pay
            yrP += principalPay; yrI += interest
            if (month % 12 == 0 || remaining <= 0.01) {
                years.add(AmortizationYear(ceil(month / 12.0).toInt(), yrP, yrI, remaining))
                yrP = 0.0; yrI = 0.0
            }
        }
        return years to totalPaid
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
            return GenericCalcResult("Payment Too Low", "Increase payment", listOf("Monthly Interest" to formatUsd(minInterest), "Minimum Needed" to formatUsd(minInterest + 10.0)), "Payment must exceed monthly interest of ${formatUsd(minInterest)}.")
        }
        var remaining = balance; var months = 0; var totalInterest = 0.0; var totalPaid = 0.0
        while (remaining > 0.01 && months < 600) {
            months++
            val interest = remaining * r
            val pay = minOf(monthlyPayment, remaining + interest)
            remaining = (remaining - (pay - interest)).coerceAtLeast(0.0)
            totalInterest += interest; totalPaid += pay
        }
        return GenericCalcResult(
            "Payoff Timeline", "$months months",
            listOf(
                "Total Interest" to formatUsd(totalInterest),
                "Total Repaid" to formatUsd(totalPaid),
                "Years to Freedom" to String.format(Locale.US, "%.1f yrs", months / 12.0)
            ),
            "Exact month-by-month amortization with partial final payment."
        )
    }

    fun budget503020(monthlyTakeHome: Double): GenericCalcResult {
        val safe = monthlyTakeHome.coerceAtLeast(0.0)
        return GenericCalcResult(
            "Monthly Take-Home", formatUsd(safe),
            listOf(
                "Needs (50%)" to formatUsd(safe * 0.5),
                "Wants (30%)" to formatUsd(safe * 0.3),
                "Savings & Debt (20%)" to formatUsd(safe * 0.2),
                "Annual Savings (20%)" to formatUsd(safe * 0.2 * 12.0)
            ),
            "Standard 50/30/20 allocation."
        )
    }

    fun percentage(a: Double, b: Double): GenericCalcResult {
        val pctOf = b * (a / 100.0)
        val pctChange = if (a != 0.0) ((b - a) / a) * 100.0 else 0.0
        return GenericCalcResult(
            "${formatClean(a)}% of ${formatClean(b)}",
            formatClean(pctOf),
            listOf(
                "Change (A → B)" to formatPercent(pctChange),
                "B + A%" to String.format(Locale.US, "%.2f", b + pctOf),
                "B − A%" to String.format(Locale.US, "%.2f", b - pctOf),
                "A as % of B" to if (b != 0.0) formatPercent((a / b) * 100.0) else "—"
            ),
            "Exact percentage & delta calculator."
        )
    }

    fun discountCalculator(originalPrice: Double, discountPct: Double, salesTaxPct: Double = 0.0): GenericCalcResult {
        val safePrice = originalPrice.coerceAtLeast(0.0)
        val safeDisc = discountPct.coerceIn(0.0, 100.0)
        val savings = safePrice * (safeDisc / 100.0)
        val discounted = safePrice - savings
        val tax = discounted * (salesTaxPct.coerceAtLeast(0.0) / 100.0)
        return GenericCalcResult(
            "Final Sale Price", formatUsd(discounted + tax),
            listOf(
                "Original Price" to formatUsd(safePrice),
                "You Save (${formatClean(safeDisc)}%)" to formatUsd(savings),
                "Subtotal After Discount" to formatUsd(discounted),
                "Sales Tax (${formatClean(salesTaxPct)}%)" to formatUsd(tax)
            ),
            "Discount applied before sales tax."
        )
    }

    fun salesTax(price: Double, taxRatePct: Double): GenericCalcResult {
        val safeP = price.coerceAtLeast(0.0)
        val rate = taxRatePct.coerceAtLeast(0.0)
        val tax = safeP * (rate / 100.0)
        return GenericCalcResult(
            "Total With Sales Tax", formatUsd(safeP + tax),
            listOf(
                "Base Price" to formatUsd(safeP),
                "Sales Tax (${formatClean(rate)}%)" to formatUsd(tax),
                "If Tax-Inclusive Pre-Tax" to formatUsd(safeP / (1.0 + rate / 100.0))
            ),
            "Total = Price × (1 + rate%)."
        )
    }

    fun selfEmploymentTax(netProfit: Double, reserveRatePct: Double = 25.0): GenericCalcResult {
        val safeProfit = netProfit.coerceAtLeast(0.0)
        val taxableSe = safeProfit * 0.9235
        val seTax = taxableSe * 0.153
        val deductibleHalf = seTax / 2.0
        val quarterlyBuffer = (safeProfit * (reserveRatePct.coerceIn(0.0, 60.0) / 100.0)) / 4.0
        return GenericCalcResult(
            "Est. 1099 / SE Tax (15.3%)", formatUsd(seTax),
            listOf(
                "Net SE Earnings (92.35%)" to formatUsd(taxableSe),
                "Deductible Half (50%)" to formatUsd(deductibleHalf),
                "Quarterly Tax Reserve" to formatUsd(quarterlyBuffer),
                "Est. After-Reserve Income" to formatUsd((safeProfit - quarterlyBuffer * 4.0).coerceAtLeast(0.0))
            ),
            "US SE Tax: 12.4% SS + 2.9% Medicare on 92.35% of net profit. Consult a CPA."
        )
    }

    fun capitalGains(buyPrice: Double, sellPrice: Double, taxRatePct: Double = 15.0): GenericCalcResult {
        val gain = sellPrice - buyPrice
        val estTax = if (gain > 0) gain * (taxRatePct.coerceIn(0.0, 50.0) / 100.0) else 0.0
        val netProceeds = sellPrice - estTax
        return GenericCalcResult(
            if (gain >= 0) "Net Capital Gain" else "Capital Loss",
            formatUsd(gain - estTax),
            listOf(
                "Gross Gain / Loss" to formatUsd(gain),
                "Est. Tax (${formatClean(taxRatePct)}%)" to formatUsd(estTax),
                "Net Proceeds" to formatUsd(netProceeds),
                "Return %" to if (buyPrice > 0) formatPercent((gain / buyPrice) * 100.0) else "—"
            ),
            "Default 15% US long-term capital gains estimate."
        )
    }

    fun statsDetailed(raw: String): StatsResult {
        val nums = raw.split(',', ' ', '\n', ';').mapNotNull { it.trim().toDoubleOrNull() }.sorted()
        if (nums.isEmpty()) {
            return StatsResult(
                GenericCalcResult("No Data", "Enter numbers", emptyList(), "Separate values by commas."),
                emptyList(), 0.0, 0.0, 0.0, 0.0, 0.0
            )
        }
        val sum = nums.sum()
        val mean = sum / nums.size
        val median = if (nums.size % 2 == 1) nums[nums.size / 2] else (nums[nums.size / 2 - 1] + nums[nums.size / 2]) / 2.0
        val variance = nums.sumOf { (it - mean).pow(2) } / nums.size
        val stdDev = sqrt(variance)
        val min = nums.first()
        val max = nums.last()
        val calc = GenericCalcResult(
            "Mean (Average)", String.format(Locale.US, "%.4f", mean),
            listOf(
                "Count" to nums.size.toString(),
                "Sum" to String.format(Locale.US, "%.4f", sum),
                "Median" to String.format(Locale.US, "%.4f", median),
                "Min / Max" to "${formatClean(min)} / ${formatClean(max)}",
                "Range" to formatClean(max - min),
                "Variance (σ²)" to String.format(Locale.US, "%.4f", variance),
                "Std Dev (σ)" to String.format(Locale.US, "%.4f", stdDev)
            ),
            "Population mean, variance, and standard deviation."
        )
        return StatsResult(calc, nums, mean, median, min, max, stdDev)
    }

    fun statsFromList(raw: String): GenericCalcResult = statsDetailed(raw).calcResult

    fun primeCheck(nLong: Long): GenericCalcResult {
        val n = abs(nLong)
        if (n < 2) return GenericCalcResult("Number $nLong", "NOT PRIME", listOf("Input" to nLong.toString(), "Factorization" to "None (primes > 1)"), "Primes are integers greater than 1.")
        val factors = mutableListOf<Long>()
        var rem = n
        var d = 2L
        while (d * d <= rem) {
            while (rem % d == 0L) {
                factors.add(d)
                rem /= d
            }
            d += if (d == 2L) 1L else 2L
        }
        if (rem > 1L) factors.add(rem)
        val isPrime = factors.size == 1
        val factorStr = factors.groupingBy { it }.eachCount().entries
            .joinToString(" × ") { (p, exp) -> if (exp > 1) "$p^$exp" else "$p" }
        return GenericCalcResult(
            "Number $nLong", if (isPrime) "PRIME" else "COMPOSITE",
            listOf(
                "Prime Factorization" to factorStr,
                "Smallest Factor" to factors.first().toString(),
                "Distinct Prime Factors" to factors.distinct().size.toString()
            ),
            "Trial division prime factorization up to √n."
        )
    }

    fun ratioSimplifier(a: Double, b: Double): GenericCalcResult {
        if (a == 0.0 && b == 0.0) return GenericCalcResult("Ratio", "0 : 0", emptyList(), "Enter two non-zero numbers.")
        val scale = 100
        val ia = (abs(a) * scale).roundToLong()
        val ib = (abs(b) * scale).roundToLong()
        fun gcd(x: Long, y: Long): Long = if (y == 0L) x else gcd(y, x % y)
        val g = gcd(ia, ib).coerceAtLeast(1L)
        val sa = ia / g; val sb = ib / g
        val pctA = if (abs(a) + abs(b) > 0) (abs(a) / (abs(a) + abs(b))) * 100.0 else 0.0
        return GenericCalcResult(
            "Simplified Ratio", "$sa : $sb",
            listOf(
                "Decimal (A / B)" to if (b != 0.0) formatClean(a / b) else "Undefined",
                "A Share" to formatPercent(pctA),
                "B Share" to formatPercent(100.0 - pctA)
            ),
            "Reduced via Euclidean GCD."
        )
    }

    fun fractionCalc(num: Double, den: Double): GenericCalcResult {
        if (den == 0.0) return GenericCalcResult("Fraction Error", "Divide by 0", emptyList(), "Denominator cannot be zero.")
        val dec = num / den
        return GenericCalcResult(
            "Decimal Value", formatClean(dec),
            listOf(
                "Percentage" to formatPercent(dec * 100.0),
                "Reciprocal (B/A)" to if (num != 0.0) formatClean(den / num) else "Undefined",
                "Simplified" to ratioSimplifier(num, den).headlineValue.replace(" : ", "/")
            ),
            "A ÷ B conversion and simplified form."
        )
    }

    fun probability(favorable: Double, totalOutcomes: Double): GenericCalcResult {
        if (totalOutcomes <= 0.0) return GenericCalcResult("Probability", "Invalid total", emptyList(), "Total outcomes must be > 0.")
        val p = (favorable / totalOutcomes).coerceIn(0.0, 1.0)
        val comp = 1.0 - p
        return GenericCalcResult(
            "Event Probability", formatPercent(p * 100.0),
            listOf(
                "Decimal P(A)" to formatClean(p),
                "Complement P(¬A)" to formatPercent(comp * 100.0),
                "Odds For : Against" to if (comp > 0) "${String.format(Locale.US, "%.2f", p / comp)} : 1" else "Certain"
            ),
            "P(A) = favorable / total."
        )
    }

    fun profitAndMargin(cost: Double, revenue: Double, units: Double = 1.0): GenericCalcResult {
        val safeUnits = units.coerceAtLeast(1.0)
        val rev = revenue * safeUnits; val c = cost * safeUnits; val p = rev - c
        return GenericCalcResult(
            "Gross Profit Margin", formatPercent(if (rev != 0.0) p / rev * 100 else 0.0),
            listOf(
                "Total Revenue" to formatUsd(rev),
                "Total Cost" to formatUsd(c),
                "Net Profit" to formatUsd(p),
                "Markup %" to formatPercent(if (c != 0.0) p / c * 100 else 0.0)
            ),
            "Margin = (Rev − Cost) / Rev; Markup = (Rev − Cost) / Cost."
        )
    }

    fun breakEven(fixedCosts: Double, pricePerUnit: Double, variableCostPerUnit: Double): GenericCalcResult {
        val contrib = pricePerUnit - variableCostPerUnit
        if (contrib <= 0.0) return GenericCalcResult("Break-Even", "No Profit Margin", listOf("Unit Contribution" to formatUsd(contrib)), "Sale price must exceed variable cost per unit.")
        val units = ceil(fixedCosts.coerceAtLeast(0.0) / contrib)
        return GenericCalcResult(
            "Break-Even Units", "${units.toLong()} units",
            listOf(
                "Contribution / Unit" to formatUsd(contrib),
                "Break-Even Revenue" to formatUsd(units * pricePerUnit),
                "Contribution Margin" to formatPercent(if (pricePerUnit > 0) (contrib / pricePerUnit) * 100.0 else 0.0)
            ),
            "BEP = Fixed Costs / (Price − Variable Cost)."
        )
    }

    fun inflationImpact(currentAmount: Double, annualInflationPct: Double, years: Int): GenericCalcResult {
        val safeY = years.coerceIn(1, 60)
        val factor = (1.0 + annualInflationPct / 100.0).pow(safeY)
        val futureEquivalent = currentAmount * factor
        val purchasingPower = if (factor > 0) currentAmount / factor else 0.0
        return GenericCalcResult(
            "Future Cost Equivalent", formatUsd(futureEquivalent),
            listOf(
                "Today's Value" to formatUsd(currentAmount),
                "Purchasing Power in ${safeY}y" to formatUsd(purchasingPower),
                "Cumulative Erosion" to formatPercent(if (currentAmount > 0) (1.0 - purchasingPower / currentAmount) * 100.0 else 0.0)
            ),
            "Compounded inflation over $safeY years at ${formatClean(annualInflationPct)}%."
        )
    }

    fun emergencyFund(monthlyExpenses: Double, targetMonths: Double, monthlySavings: Double): GenericCalcResult {
        val safeM = targetMonths.coerceAtLeast(1.0)
        val target = monthlyExpenses.coerceAtLeast(0.0) * safeM
        val monthsToGoal = if (monthlySavings > 0) ceil(target / monthlySavings).toInt() else 0
        return GenericCalcResult(
            "Target Emergency Fund", formatUsd(target),
            listOf(
                "Coverage" to "${formatClean(safeM)} months",
                "Monthly Savings" to formatUsd(monthlySavings.coerceAtLeast(0.0)),
                "Time to Goal" to if (monthlySavings > 0) "$monthsToGoal months" else "Enter > \$0"
            ),
            "Recommended cushion: 3–6 months of core expenses."
        )
    }

    fun hourlyToSalary(hourlyRate: Double, hoursPerWeek: Double = 40.0): GenericCalcResult {
        val safeHrs = hoursPerWeek.coerceAtLeast(1.0)
        val annual = hourlyRate.coerceAtLeast(0.0) * safeHrs * 52.0
        return GenericCalcResult(
            "Annual Gross Salary", formatUsd(annual),
            listOf(
                "Monthly" to formatUsd(annual / 12.0),
                "Biweekly" to formatUsd(annual / 26.0),
                "Weekly" to formatUsd(annual / 52.0),
                "OT Rate (1.5×)" to "${formatUsd(hourlyRate * 1.5)}/hr"
            ),
            "52 paid weeks at ${safeHrs.roundToLong()} hrs/wk."
        )
    }

    fun salaryToHourly(annualSalary: Double, hoursPerWeek: Double = 40.0): GenericCalcResult {
        val safeHrs = hoursPerWeek.coerceAtLeast(1.0)
        val hourly = annualSalary.coerceAtLeast(0.0) / (safeHrs * 52.0)
        return GenericCalcResult(
            "Equivalent Hourly Rate", "${formatUsd(hourly)}/hr",
            listOf(
                "Daily (8h est.)" to formatUsd(hourly * 8.0),
                "Weekly" to formatUsd(annualSalary / 52.0),
                "Biweekly" to formatUsd(annualSalary / 26.0),
                "Monthly" to formatUsd(annualSalary / 12.0)
            ),
            "Based on 52 weeks × ${safeHrs.roundToLong()} hrs/wk."
        )
    }

    fun freelanceRate(targetAnnual: Double, billableHrsPerWeek: Double, expenseBufferPct: Double = 25.0): GenericCalcResult {
        val hrsYear = billableHrsPerWeek.coerceAtLeast(1.0) * 48.0 // 4 weeks off
        val requiredGross = targetAnnual.coerceAtLeast(0.0) * (1.0 + expenseBufferPct.coerceAtLeast(0.0) / 100.0)
        val hourly = requiredGross / hrsYear
        return GenericCalcResult(
            "Target Hourly Rate", "${formatUsd(hourly)}/hr",
            listOf(
                "Gross Revenue Needed" to formatUsd(requiredGross),
                "Billable Hours / yr (48 wks)" to "${hrsYear.roundToLong()} hrs",
                "Day Rate (8h)" to formatUsd(hourly * 8.0)
            ),
            "Includes ${formatClean(expenseBufferPct)}% tax/overhead buffer & 4 weeks PTO."
        )
    }

    fun saasMrr(currentMrr: Double, monthlyGrowthPct: Double, monthlyChurnPct: Double, months: Int): GenericCalcResult {
        var mrr = currentMrr.coerceAtLeast(0.0)
        val netRate = (monthlyGrowthPct - monthlyChurnPct) / 100.0
        val m = months.coerceIn(1, 60)
        repeat(m) { mrr = (mrr * (1.0 + netRate)).coerceAtLeast(0.0) }
        return GenericCalcResult(
            "Projected MRR (${m}m)", formatUsd(mrr),
            listOf(
                "Projected ARR" to formatUsd(mrr * 12.0),
                "Net Monthly Rate" to formatPercent(netRate * 100.0),
                "Growth vs Start" to formatUsd(mrr - currentMrr)
            ),
            "Compounded net monthly growth minus churn."
        )
    }

    fun startupRunway(cashBalance: Double, monthlyBurn: Double, monthlyRevenue: Double): GenericCalcResult {
        val netBurn = monthlyBurn - monthlyRevenue
        if (netBurn <= 0.0) {
            return GenericCalcResult("Startup Runway", "Profitable ∞", listOf("Net Monthly Cash Flow" to "+${formatUsd(abs(netBurn))}"), "Revenue covers or exceeds burn.")
        }
        val months = cashBalance.coerceAtLeast(0.0) / netBurn
        return GenericCalcResult(
            "Cash Runway", String.format(Locale.US, "%.1f months", months),
            listOf(
                "Net Monthly Burn" to formatUsd(netBurn),
                "Runway in Years" to String.format(Locale.US, "%.2f yrs", months / 12.0),
                "Cash Balance" to formatUsd(cashBalance)
            ),
            "Runway = Cash / (Burn − Revenue)."
        )
    }

    fun customerLtv(arpuMonthly: Double, grossMarginPct: Double, monthlyChurnPct: Double): GenericCalcResult {
        val churn = (monthlyChurnPct.coerceAtLeast(0.1)) / 100.0
        val margin = grossMarginPct.coerceIn(0.0, 100.0) / 100.0
        val ltv = (arpuMonthly * margin) / churn
        val avgLifeMonths = 1.0 / churn
        return GenericCalcResult(
            "Customer LTV", formatUsd(ltv),
            listOf(
                "Avg Lifetime" to String.format(Locale.US, "%.1f months", avgLifeMonths),
                "Monthly Gross Profit" to formatUsd(arpuMonthly * margin),
                "Healthy Max CAC (1:3)" to formatUsd(ltv / 3.0)
            ),
            "LTV = (ARPU × Gross Margin) / Monthly Churn."
        )
    }

    fun affiliateEarnings(monthlyClicks: Double, conversionRatePct: Double, avgCommissionUsd: Double): GenericCalcResult {
        val conversions = monthlyClicks.coerceAtLeast(0.0) * (conversionRatePct.coerceAtLeast(0.0) / 100.0)
        val monthly = conversions * avgCommissionUsd.coerceAtLeast(0.0)
        return GenericCalcResult(
            "Est. Monthly Earnings", formatUsd(monthly),
            listOf(
                "Est. Conversions" to String.format(Locale.US, "%.1f sales", conversions),
                "Earnings Per Click (EPC)" to if (monthlyClicks > 0) formatUsd(monthly / monthlyClicks) else "—",
                "Annual Projection" to formatUsd(monthly * 12.0)
            ),
            "Clicks × Conversion % × Avg Commission."
        )
    }

    fun businessValuation(annualProfitEbitda: Double, multiple: Double): GenericCalcResult {
        val safeM = multiple.coerceAtLeast(0.5)
        val est = annualProfitEbitda.coerceAtLeast(0.0) * safeM
        return GenericCalcResult(
            "Estimated Valuation", formatUsd(est),
            listOf(
                "Conservative (${formatClean((safeM - 1).coerceAtLeast(0.5))}×)" to formatUsd(annualProfitEbitda * (safeM - 1).coerceAtLeast(0.5)),
                "Upside (${formatClean(safeM + 1.5)}×)" to formatUsd(annualProfitEbitda * (safeM + 1.5)),
                "Monthly Earnings" to formatUsd(annualProfitEbitda / 12.0)
            ),
            "Simple EBITDA / seller-discretionary earnings multiple."
        )
    }

    fun tipSplit(bill: Double, tipPct: Double, people: Int): GenericCalcResult {
        val safeBill = bill.coerceAtLeast(0.0)
        val tip = safeBill * (tipPct.coerceAtLeast(0.0) / 100.0)
        val total = safeBill + tip
        val cnt = people.coerceAtLeast(1)
        return GenericCalcResult(
            "Total Per Person", formatUsd(total / cnt),
            listOf(
                "Bill Subtotal" to formatUsd(safeBill),
                "Tip Amount (${formatClean(tipPct)}%)" to formatUsd(tip),
                "Tip Per Person" to formatUsd(tip / cnt),
                "Grand Total" to formatUsd(total)
            ),
            "Split evenly across $cnt people."
        )
    }

    fun buildMortgageCsv(result: MortgageResult): String = buildString {
        append("Year,Principal Paid,Interest Paid,Ending Balance\n")
        result.yearlySchedule.forEach { y ->
            append("${y.year},${String.format(Locale.US, "%.2f", y.principalPaid)},${String.format(Locale.US, "%.2f", y.interestPaid)},${String.format(Locale.US, "%.2f", y.endingBalance)}\n")
        }
    }
}
