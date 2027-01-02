package com.example.engine

import java.text.DecimalFormat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object ScientificParser {

    fun evaluate(expression: String, useDegrees: Boolean = true): Result<Double> {
        val cleaned = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "pi")
            .replace("√", "sqrt")
            .trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Enter an expression."))
        return try {
            val value = Parser(cleaned, useDegrees).parse()
            if (value.isNaN() || value.isInfinite()) {
                Result.failure(ArithmeticException("Undefined or infinite result."))
            } else Result.success(value)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatResult(value: Double): String {
        if (abs(value) >= 1e12 || (abs(value) > 0 && abs(value) < 1e-8)) {
            return String.format(java.util.Locale.US, "%.8e", value)
        }
        val rounded = if (abs(value) < 1e-12) 0.0 else value
        val symbols = java.text.DecimalFormatSymbols(java.util.Locale.US)
        return DecimalFormat("#,##0.##########", symbols).format(rounded)
    }

    private class Parser(private val str: String, private val useDegrees: Boolean) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            pos++
            ch = if (pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Char): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat.code) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            while (ch == ' '.code) nextChar()
            if (pos < str.length) throw IllegalArgumentException("Unexpected character '${ch.toChar()}' at position ${pos + 1}.")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*') -> x * parseFactor()
                    eat('/') -> {
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("Division by zero.")
                        x / d
                    }
                    eat('%') -> x % parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+')) return +parseFactor()
            if (eat('-')) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('(')) {
                x = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("Missing closing parenthesis ')'.")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                val numStr = str.substring(startPos, pos)
                x = numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$numStr'.")
            } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
                while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code || ch in '0'.code..'9'.code) nextChar()
                val name = str.substring(startPos, pos).lowercase()
                x = when (name) {
                    "pi" -> PI
                    "e" -> kotlin.math.E
                    else -> {
                        val arg = parseFactor()
                        val angleRad = if (useDegrees) Math.toRadians(arg) else arg
                        when (name) {
                            "sin" -> sin(angleRad)
                            "cos" -> cos(angleRad)
                            "tan" -> tan(angleRad)
                            "asin" -> if (useDegrees) Math.toDegrees(asin(arg)) else asin(arg)
                            "acos" -> if (useDegrees) Math.toDegrees(acos(arg)) else acos(arg)
                            "atan" -> if (useDegrees) Math.toDegrees(atan(arg)) else atan(arg)
                            "sqrt" -> { if (arg < 0) throw ArithmeticException("Square root of negative number."); sqrt(arg) }
                            "log" -> { if (arg <= 0) throw ArithmeticException("Logarithm domain error."); log10(arg) }
                            "ln" -> { if (arg <= 0) throw ArithmeticException("Natural log domain error."); ln(arg) }
                            "abs" -> abs(arg)
                            "exp" -> exp(arg)
                            else -> throw IllegalArgumentException("Unknown function '$name'.")
                        }
                    }
                }
            } else {
                throw IllegalArgumentException("Unexpected token near position ${pos + 1}.")
            }

            if (eat('!')) {
                if (x < 0 || x != kotlin.math.floor(x) || x > 170) throw ArithmeticException("Factorial supports integers 0 to 170.")
                var fact = 1.0
                for (i in 2..x.toInt()) fact *= i
                x = fact
            }
            if (eat('^')) x = x.pow(parseFactor())
            return x
        }
    }
}
