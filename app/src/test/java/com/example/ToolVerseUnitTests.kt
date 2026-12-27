package com.example

import com.example.engine.FilingStatus
import com.example.engine.FinancialEngine
import com.example.engine.HealthAndUnitEngine
import com.example.engine.ScientificParser
import com.example.engine.TextDevSecurityEngine
import com.example.engine.UsTaxEngine
import com.example.registry.ToolRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ToolVerseUnitTests {

    @Test
    fun registryContains250UniqueToolsAcross16Categories() {
        assertEquals(16, ToolRegistry.categories.size)
        assertEquals(250, ToolRegistry.allTools.size)
        assertEquals(250, ToolRegistry.allTools.map { it.id }.toSet().size)
        assertEquals(250, ToolRegistry.allTools.map { it.slug }.toSet().size)
    }

    @Test
    fun scientificParserEvaluatesExpressionsAccurately() {
        assertEquals(14.0, ScientificParser.evaluate("2 + 3 * 4").getOrThrow(), 1e-6)
        assertEquals(1.0, ScientificParser.evaluate("sin(90)", useDegrees = true).getOrThrow(), 1e-6)
        assertEquals(120.0, ScientificParser.evaluate("5!").getOrThrow(), 1e-6)
        assertEquals(12.5, ScientificParser.evaluate("sin(30) + sqrt(144)", useDegrees = true).getOrThrow(), 1e-6)
        assertTrue(ScientificParser.evaluate("10 / 0").isFailure)
    }

    @Test
    fun financialEngineCalculatesMortgageAndLoan() {
        val mortgage = FinancialEngine.calculateMortgage(
            homePrice = 400000.0, downPayment = 80000.0, annualRatePercent = 6.0, termYears = 30,
            annualPropertyTax = 4800.0, annualInsurance = 1200.0, monthlyHoa = 0.0
        )
        assertEquals(320000.0, mortgage.loanAmount, 0.01)
        assertEquals(0.0, mortgage.monthlyPmi, 0.01)
        assertEquals(1918.56, mortgage.monthlyPrincipalAndInterest, 0.5)
        assertEquals(30, mortgage.yearlySchedule.size)

        val loan = FinancialEngine.calculateLoan(25000.0, 6.0, 60, extraMonthlyPayment = 100.0)
        assertTrue(loan.interestSavedWithExtra > 0.0)
        assertTrue(loan.monthsSavedWithExtra > 0)
    }

    @Test
    fun usTaxEngineEnforces2025CapsAndAllStates() {
        assertEquals(51, UsTaxEngine.allStates.size)
        val highEarner = UsTaxEngine.calculate(250000.0, FilingStatus.SINGLE, "TX", 0.0)
        assertEquals(UsTaxEngine.SS_WAGE_BASE_2025 * UsTaxEngine.SS_RATE, highEarner.socialSecurityTax, 0.01)
        assertEquals(0.0, highEarner.stateIncomeTax, 0.01)
        assertTrue(highEarner.additionalMedicareTax > 0.0)
        assertEquals(15000.0, highEarner.standardDeduction, 0.01)

        val mfj = UsTaxEngine.calculate(120000.0, FilingStatus.MARRIED_JOINT, "CA", 10000.0)
        assertEquals(30000.0, mfj.standardDeduction, 0.01)
        assertTrue(mfj.stateIncomeTax > 0.0)
    }

    @Test
    fun healthAndUnitEngineConvertsCorrectly() {
        val bmi = HealthAndUnitEngine.calculateBmiMetric(70.0, 175.0)
        assertEquals(22.86, bmi.bmi, 0.05)
        assertEquals("Healthy Weight", bmi.category)

        val fahrenheit = HealthAndUnitEngine.convert("temperature", "°C", "°F", 100.0)
        assertEquals(212.0, fahrenheit, 0.01)

        val km = HealthAndUnitEngine.convert("length", "mi", "km", 1.0)
        assertEquals(1.609344, km, 1e-5)
    }

    @Test
    fun textDevSecurityEngineUtilitiesWork() {
        val json = TextDevSecurityEngine.formatJson("{\"b\":1,\"a\":2}", indent = 2, minify = false, sortKeys = true)
        assertTrue(json.isValid)
        assertTrue(json.formatted.indexOf("\"a\"") < json.formatted.indexOf("\"b\""))

        val invalid = TextDevSecurityEngine.formatJson("{bad json}")
        assertFalse(invalid.isValid)

        val pw = TextDevSecurityEngine.generatePassword(20)
        assertEquals(20, pw.length)
        assertEquals("snake_case_name", TextDevSecurityEngine.toSnakeCase("Snake Case Name"))
        assertEquals("camelCaseName", TextDevSecurityEngine.toCamelCase("camel_case-name"))
    }
}
