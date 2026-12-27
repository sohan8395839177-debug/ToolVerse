package com.example.engine

enum class FilingStatus(val label: String) {
    SINGLE("Single"),
    MARRIED_JOINT("Married Filing Jointly"),
    MARRIED_SEPARATE("Married Filing Separately"),
    HEAD_OF_HOUSEHOLD("Head of Household")
}

data class TaxBracket(val upTo: Double, val rate: Double)

data class UsStateTaxInfo(val code: String, val name: String, val estRate: Double, val kind: String)

data class UsTaxResult(
    val taxYear: Int,
    val filingStatus: FilingStatus,
    val state: UsStateTaxInfo,
    val grossIncome: Double,
    val preTaxDeductions: Double,
    val standardDeduction: Double,
    val taxableIncome: Double,
    val federalIncomeTax: Double,
    val socialSecurityTax: Double,
    val medicareTax: Double,
    val additionalMedicareTax: Double,
    val stateIncomeTax: Double,
    val totalTax: Double,
    val netAnnualIncome: Double,
    val netMonthlyIncome: Double,
    val netBiweeklyIncome: Double,
    val effectiveTaxRate: Double,
    val marginalFederalRate: Double,
    val federalBreakdown: List<Pair<String, Double>>
)

object UsTaxEngine {
    const val TAX_YEAR = 2025
    const val SOURCE_REFERENCE = "IRS Rev. Proc. 2024-40 (2025 Federal) & SSA 2025 Wage Base (\$176,100)"
    const val SS_WAGE_BASE_2025 = 176100.0
    const val SS_RATE = 0.062
    const val MEDICARE_RATE = 0.0145
    const val ADDITIONAL_MEDICARE_RATE = 0.009

    fun standardDeduction2025(status: FilingStatus): Double = when (status) {
        FilingStatus.SINGLE, FilingStatus.MARRIED_SEPARATE -> 15000.0
        FilingStatus.MARRIED_JOINT -> 30000.0
        FilingStatus.HEAD_OF_HOUSEHOLD -> 22500.0
    }

    fun federalBrackets2025(status: FilingStatus): List<TaxBracket> = when (status) {
        FilingStatus.SINGLE -> listOf(
            TaxBracket(11925.0, 0.10), TaxBracket(48475.0, 0.12), TaxBracket(103350.0, 0.22),
            TaxBracket(197300.0, 0.24), TaxBracket(250525.0, 0.32), TaxBracket(626350.0, 0.35), TaxBracket(Double.MAX_VALUE, 0.37)
        )
        FilingStatus.MARRIED_JOINT -> listOf(
            TaxBracket(23850.0, 0.10), TaxBracket(96950.0, 0.12), TaxBracket(206700.0, 0.22),
            TaxBracket(394600.0, 0.24), TaxBracket(501050.0, 0.32), TaxBracket(751600.0, 0.35), TaxBracket(Double.MAX_VALUE, 0.37)
        )
        FilingStatus.MARRIED_SEPARATE -> listOf(
            TaxBracket(11925.0, 0.10), TaxBracket(48475.0, 0.12), TaxBracket(103350.0, 0.22),
            TaxBracket(197300.0, 0.24), TaxBracket(250525.0, 0.32), TaxBracket(375800.0, 0.35), TaxBracket(Double.MAX_VALUE, 0.37)
        )
        FilingStatus.HEAD_OF_HOUSEHOLD -> listOf(
            TaxBracket(17000.0, 0.10), TaxBracket(64850.0, 0.12), TaxBracket(103350.0, 0.22),
            TaxBracket(197300.0, 0.24), TaxBracket(250500.0, 0.32), TaxBracket(626350.0, 0.35), TaxBracket(Double.MAX_VALUE, 0.37)
        )
    }

    val allStates: List<UsStateTaxInfo> = listOf(
        UsStateTaxInfo("AL", "Alabama", 0.042, "Progressive est."), UsStateTaxInfo("AK", "Alaska", 0.0, "None"),
        UsStateTaxInfo("AZ", "Arizona", 0.025, "Flat"), UsStateTaxInfo("AR", "Arkansas", 0.039, "Progressive est."),
        UsStateTaxInfo("CA", "California", 0.068, "Progressive est."), UsStateTaxInfo("CO", "Colorado", 0.044, "Flat"),
        UsStateTaxInfo("CT", "Connecticut", 0.050, "Progressive est."), UsStateTaxInfo("DE", "Delaware", 0.052, "Progressive est."),
        UsStateTaxInfo("DC", "District of Columbia", 0.065, "Progressive est."), UsStateTaxInfo("FL", "Florida", 0.0, "None"),
        UsStateTaxInfo("GA", "Georgia", 0.0539, "Flat"), UsStateTaxInfo("HI", "Hawaii", 0.068, "Progressive est."),
        UsStateTaxInfo("ID", "Idaho", 0.05695, "Flat"), UsStateTaxInfo("IL", "Illinois", 0.0495, "Flat"),
        UsStateTaxInfo("IN", "Indiana", 0.030, "Flat"), UsStateTaxInfo("IA", "Iowa", 0.038, "Flat"),
        UsStateTaxInfo("KS", "Kansas", 0.052, "Progressive est."), UsStateTaxInfo("KY", "Kentucky", 0.040, "Flat"),
        UsStateTaxInfo("LA", "Louisiana", 0.030, "Flat"), UsStateTaxInfo("ME", "Maine", 0.058, "Progressive est."),
        UsStateTaxInfo("MD", "Maryland", 0.0475, "Progressive est."), UsStateTaxInfo("MA", "Massachusetts", 0.050, "Flat"),
        UsStateTaxInfo("MI", "Michigan", 0.0425, "Flat"), UsStateTaxInfo("MN", "Minnesota", 0.065, "Progressive est."),
        UsStateTaxInfo("MS", "Mississippi", 0.044, "Flat"), UsStateTaxInfo("MO", "Missouri", 0.047, "Progressive est."),
        UsStateTaxInfo("MT", "Montana", 0.054, "Progressive est."), UsStateTaxInfo("NE", "Nebraska", 0.050, "Progressive est."),
        UsStateTaxInfo("NV", "Nevada", 0.0, "None"), UsStateTaxInfo("NH", "New Hampshire", 0.0, "None"),
        UsStateTaxInfo("NJ", "New Jersey", 0.052, "Progressive est."), UsStateTaxInfo("NM", "New Mexico", 0.046, "Progressive est."),
        UsStateTaxInfo("NY", "New York", 0.062, "Progressive est."), UsStateTaxInfo("NC", "North Carolina", 0.0425, "Flat"),
        UsStateTaxInfo("ND", "North Dakota", 0.0195, "Progressive est."), UsStateTaxInfo("OH", "Ohio", 0.030, "Progressive est."),
        UsStateTaxInfo("OK", "Oklahoma", 0.042, "Progressive est."), UsStateTaxInfo("OR", "Oregon", 0.078, "Progressive est."),
        UsStateTaxInfo("PA", "Pennsylvania", 0.0307, "Flat"), UsStateTaxInfo("RI", "Rhode Island", 0.045, "Progressive est."),
        UsStateTaxInfo("SC", "South Carolina", 0.050, "Progressive est."), UsStateTaxInfo("SD", "South Dakota", 0.0, "None"),
        UsStateTaxInfo("TN", "Tennessee", 0.0, "None"), UsStateTaxInfo("TX", "Texas", 0.0, "None"),
        UsStateTaxInfo("UT", "Utah", 0.0455, "Flat"), UsStateTaxInfo("VT", "Vermont", 0.055, "Progressive est."),
        UsStateTaxInfo("VA", "Virginia", 0.051, "Progressive est."), UsStateTaxInfo("WA", "Washington", 0.0, "None"),
        UsStateTaxInfo("WV", "West Virginia", 0.045, "Progressive est."), UsStateTaxInfo("WI", "Wisconsin", 0.053, "Progressive est."),
        UsStateTaxInfo("WY", "Wyoming", 0.0, "None")
    )

    fun calculate(grossIncome: Double, status: FilingStatus, stateCode: String, preTax401kOrHsa: Double = 0.0): UsTaxResult {
        val safeGross = grossIncome.coerceAtLeast(0.0)
        val safePreTax = preTax401kOrHsa.coerceIn(0.0, safeGross)
        val state = allStates.firstOrNull { it.code == stateCode } ?: allStates.first { it.code == "TX" }
        val stdDed = standardDeduction2025(status)
        val taxable = (safeGross - safePreTax - stdDed).coerceAtLeast(0.0)
        var prevLimit = 0.0; var federalTax = 0.0; var marginalRate = 0.10
        val breakdown = mutableListOf<Pair<String, Double>>()
        for (b in federalBrackets2025(status)) {
            if (taxable > prevLimit) {
                val slice = (minOf(taxable, b.upTo) - prevLimit).coerceAtLeast(0.0)
                val taxForSlice = slice * b.rate
                federalTax += taxForSlice; marginalRate = b.rate
                breakdown.add("${(b.rate * 100).toInt()}% bracket" to taxForSlice)
                prevLimit = b.upTo
            } else break
        }
        val socialSecurity = minOf(safeGross, SS_WAGE_BASE_2025) * SS_RATE
        val medicare = safeGross * MEDICARE_RATE
        val addlThreshold = when (status) {
            FilingStatus.MARRIED_JOINT -> 250000.0
            FilingStatus.MARRIED_SEPARATE -> 125000.0
            else -> 200000.0
        }
        val additionalMedicare = (safeGross - addlThreshold).coerceAtLeast(0.0) * ADDITIONAL_MEDICARE_RATE
        val stateTax = (safeGross - safePreTax).coerceAtLeast(0.0) * state.estRate
        val totalTax = federalTax + socialSecurity + medicare + additionalMedicare + stateTax
        val netAnnual = (safeGross - safePreTax - totalTax).coerceAtLeast(0.0)
        return UsTaxResult(
            TAX_YEAR, status, state, safeGross, safePreTax, stdDed, taxable,
            federalTax, socialSecurity, medicare, additionalMedicare, stateTax, totalTax,
            netAnnual, netAnnual / 12.0, netAnnual / 26.0,
            if (safeGross > 0) (totalTax / safeGross) * 100.0 else 0.0, marginalRate * 100.0, breakdown
        )
    }
}
