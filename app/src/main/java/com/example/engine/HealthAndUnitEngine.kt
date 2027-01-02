package com.example.engine

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

data class BmiResult(
    val bmi: Double,
    val category: String,
    val healthyRangeMinKg: Double,
    val healthyRangeMaxKg: Double,
    val healthyRangeDisplay: String,
    val gaugeFraction: Float
)

data class UnitCategoryDef(val id: String, val label: String, val units: List<UnitDef>)
data class UnitDef(val symbol: String, val label: String, val toBase: (Double) -> Double, val fromBase: (Double) -> Double)

object HealthAndUnitEngine {

    fun calculateBmiMetric(weightKg: Double, heightCm: Double): BmiResult {
        val hM = (heightCm / 100.0).coerceAtLeast(0.5)
        return buildBmiResult((weightKg / (hM * hM)).coerceIn(0.0, 90.0), 18.5 * hM * hM, 24.9 * hM * hM, false)
    }

    fun calculateBmiImperial(weightLbs: Double, feet: Double, inches: Double): BmiResult {
        val totalInches = (feet * 12.0 + inches).coerceAtLeast(24.0)
        val hM = totalInches * 0.0254
        return buildBmiResult((703.0 * weightLbs / (totalInches * totalInches)).coerceIn(0.0, 90.0), 18.5 * hM * hM, 24.9 * hM * hM, true)
    }

    private fun buildBmiResult(bmi: Double, minKg: Double, maxKg: Double, useImperial: Boolean): BmiResult {
        val category = when {
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Healthy Weight"
            bmi < 30.0 -> "Overweight"
            bmi < 35.0 -> "Obesity (Class I)"
            bmi < 40.0 -> "Obesity (Class II)"
            else -> "Obesity (Class III)"
        }
        val range = if (useImperial) String.format(Locale.US, "%.0f – %.0f lbs", minKg * 2.20462, maxKg * 2.20462)
        else String.format(Locale.US, "%.1f – %.1f kg", minKg, maxKg)
        return BmiResult(bmi, category, minKg, maxKg, range, ((bmi - 12.0) / 30.0).toFloat().coerceIn(0f, 1f))
    }

    fun bmrMifflinStJeor(weightKg: Double, heightCm: Double, ageYears: Int, isMale: Boolean): Double {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
        return if (isMale) base + 5.0 else base - 161.0
    }

    data class HealthMacroSummary(
        val bmr: Double,
        val tdee: Double,
        val lossCalories: Double,
        val gainCalories: Double,
        val proteinGrams: Double,
        val carbsGrams: Double,
        val fatGrams: Double
    )

    fun calculateHealthMacros(weightLbs: Double, heightInches: Double, ageYears: Int, isMale: Boolean, activityMultiplier: Double): HealthMacroSummary {
        val safeW = weightLbs.coerceIn(40.0, 800.0)
        val safeH = heightInches.coerceIn(36.0, 100.0)
        val safeAge = ageYears.coerceIn(10, 120)
        val bmr = bmrMifflinStJeor(safeW * 0.45359237, safeH * 2.54, safeAge, isMale).coerceAtLeast(800.0)
        val tdee = bmr * activityMultiplier.coerceIn(1.1, 2.4)
        val proteinG = (safeW * 0.8).coerceAtLeast(40.0)
        val fatG = (tdee * 0.27 / 9.0).coerceAtLeast(25.0)
        val carbsG = ((tdee - proteinG * 4.0 - fatG * 9.0) / 4.0).coerceAtLeast(40.0)
        return HealthMacroSummary(
            bmr = bmr,
            tdee = tdee,
            lossCalories = (tdee - 500).coerceAtLeast(1200.0),
            gainCalories = tdee + 300,
            proteinGrams = proteinG,
            carbsGrams = carbsG,
            fatGrams = fatG
        )
    }

    fun calculateHealthSuite(weightLbs: Double, heightInches: Double, ageYears: Int, isMale: Boolean, activityMultiplier: Double): GenericCalcResult {
        val safeW = weightLbs.coerceIn(40.0, 800.0)
        val safeH = heightInches.coerceIn(36.0, 100.0)
        val safeAge = ageYears.coerceIn(10, 120)
        val macros = calculateHealthMacros(safeW, safeH, safeAge, isMale, activityMultiplier)
        val maxHr = (220 - safeAge).coerceAtLeast(100)
        val idealKg = (if (isMale) 50.0 + 2.3 * (safeH - 60.0) else 45.5 + 2.3 * (safeH - 60.0)).coerceAtLeast(35.0)
        return GenericCalcResult(
            "Daily Maintenance (TDEE)", "${macros.tdee.toInt()} kcal",
            listOf(
                "BMR (Resting Burn)" to "${macros.bmr.toInt()} kcal",
                "Weight Loss (~500 deficit)" to "${macros.lossCalories.toInt()} kcal",
                "Lean Gain (~300 surplus)" to "${macros.gainCalories.toInt()} kcal",
                "Protein Target (0.8g/lb)" to "${macros.proteinGrams.toInt()} g",
                "Carbs / Fat Target" to "${macros.carbsGrams.toInt()} g / ${macros.fatGrams.toInt()} g",
                "Hydration Guide" to "${(safeW * 0.5).toInt()} fl oz",
                "Ideal Weight (Devine)" to String.format(Locale.US, "%.0f lbs", idealKg * 2.20462),
                "Zone 2 Heart Rate" to "${(maxHr * 0.6).toInt()}–${(maxHr * 0.7).toInt()} bpm"
            ),
            "Mifflin-St Jeor & Devine formulas. Informational estimate only — not medical advice."
        )
    }

    private fun linear(symbol: String, label: String, factorToBase: Double) = UnitDef(symbol, label, { it * factorToBase }, { it / factorToBase })

    val unitCategories: List<UnitCategoryDef> = listOf(
        UnitCategoryDef("length", "Length", listOf(
            linear("in", "Inches (in)", 0.0254), linear("ft", "Feet (ft)", 0.3048), linear("yd", "Yards (yd)", 0.9144),
            linear("mi", "Miles (mi)", 1609.344), linear("mm", "Millimeters", 0.001), linear("cm", "Centimeters", 0.01),
            linear("m", "Meters (m)", 1.0), linear("km", "Kilometers (km)", 1000.0)
        )),
        UnitCategoryDef("weight", "Weight", listOf(
            linear("oz", "Ounces", 0.028349523125), linear("lb", "Pounds (lb)", 0.45359237), linear("ton", "US Tons", 907.18474),
            linear("g", "Grams (g)", 0.001), linear("kg", "Kilograms (kg)", 1.0), linear("t", "Metric Tonnes", 1000.0)
        )),
        UnitCategoryDef("temperature", "Temperature", listOf(
            UnitDef("°F", "Fahrenheit (°F)", { (it - 32.0) * 5.0 / 9.0 }, { it * 9.0 / 5.0 + 32.0 }),
            UnitDef("°C", "Celsius (°C)", { it }, { it }),
            UnitDef("K", "Kelvin (K)", { it - 273.15 }, { it + 273.15 })
        )),
        UnitCategoryDef("volume", "Volume", listOf(
            linear("gal", "US Gallons", 3.785411784), linear("qt", "US Quarts", 0.946352946), linear("pt", "US Pints", 0.473176473),
            linear("cup", "US Cups", 0.2365882365), linear("fl oz", "Fluid Ounces", 0.02957352956),
            linear("tbsp", "Tablespoons", 0.01478676478), linear("tsp", "Teaspoons", 0.00492892159),
            linear("mL", "Milliliters", 0.001), linear("L", "Liters (L)", 1.0)
        )),
        UnitCategoryDef("area", "Area", listOf(
            linear("ft²", "Square Feet", 0.09290304), linear("yd²", "Square Yards", 0.83612736),
            linear("ac", "Acres", 4046.8564224), linear("m²", "Square Meters", 1.0), linear("ha", "Hectares", 10000.0), linear("km²", "Square Km", 1_000_000.0)
        )),
        UnitCategoryDef("speed", "Speed", listOf(
            linear("mph", "Miles/hour", 0.44704), linear("km/h", "km/hour", 1.0 / 3.6), linear("m/s", "Meters/sec", 1.0), linear("kn", "Knots", 0.514444)
        )),
        UnitCategoryDef("data", "Data Storage", listOf(
            linear("B", "Bytes", 1.0), linear("KB", "Kilobytes", 1000.0), linear("MB", "Megabytes", 1_000_000.0),
            linear("GB", "Gigabytes", 1_000_000_000.0), linear("TB", "Terabytes", 1_000_000_000_000.0),
            linear("MiB", "Mebibytes", 1024.0.pow(2)), linear("GiB", "Gibibytes", 1024.0.pow(3))
        )),
        UnitCategoryDef("energy", "Energy", listOf(
            linear("J", "Joules", 1.0), linear("kJ", "Kilojoules", 1000.0), linear("cal", "Calories", 4.184),
            linear("kcal", "Kilocalories", 4184.0), linear("Wh", "Watt-hours", 3600.0), linear("kWh", "Kilowatt-hours", 3_600_000.0)
        )),
        UnitCategoryDef("pressure", "Pressure", listOf(
            linear("psi", "PSI", 6894.757), linear("bar", "Bar", 100000.0), linear("atm", "Atmospheres", 101325.0),
            linear("kPa", "Kilopascals", 1000.0), linear("mmHg", "mmHg", 133.322)
        )),
        UnitCategoryDef("power", "Power", listOf(
            linear("W", "Watts", 1.0), linear("kW", "Kilowatts", 1000.0), linear("MW", "Megawatts", 1_000_000.0), linear("hp", "Horsepower", 745.699872)
        ))
    )

    fun convert(categoryId: String, fromSymbol: String, toSymbol: String, value: Double): Double {
        val cat = unitCategories.firstOrNull { it.id == categoryId } ?: unitCategories.first()
        val from = cat.units.firstOrNull { it.symbol == fromSymbol } ?: cat.units.first()
        val to = cat.units.firstOrNull { it.symbol == toSymbol } ?: cat.units.last()
        return to.fromBase(from.toBase(value))
    }

    fun formatConverted(value: Double): String = when {
        value == 0.0 -> "0"
        abs(value) >= 1e9 || abs(value) < 1e-5 -> String.format(Locale.US, "%.6e", value)
        else -> String.format(Locale.US, "%,.6f", value).trimEnd('0').trimEnd('.')
    }
}
