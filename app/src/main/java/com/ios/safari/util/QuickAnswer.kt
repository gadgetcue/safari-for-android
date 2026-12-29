package com.ios.safari.util

import java.math.BigDecimal
import java.math.MathContext

/** The instant answers Safari's search field gives for sums and unit conversions. */
object QuickAnswer {
    fun of(input: String): String? {
        val text = input.trim().lowercase()
        if (text.length < 3 || text.length > 60) return null
        return conversion(text) ?: sum(text)
    }

    private fun format(value: Double): String? =
        if (value.isNaN() || value.isInfinite()) null
        else BigDecimal(value).round(MathContext(10)).stripTrailingZeros().toPlainString()

    // value in the group's base unit = amount * factor
    private val units: List<Triple<String, Double, List<String>>> = listOf(
        Triple("length", 0.001, listOf("mm")),
        Triple("length", 0.01, listOf("cm")),
        Triple("length", 1.0, listOf("m", "meter", "meters", "metre", "metres")),
        Triple("length", 1000.0, listOf("km", "kilometer", "kilometers", "kilometre", "kilometres")),
        Triple("length", 0.0254, listOf("in", "inch", "inches")),
        Triple("length", 0.3048, listOf("ft", "foot", "feet")),
        Triple("length", 1609.344, listOf("mi", "mile", "miles")),
        Triple("mass", 0.001, listOf("g", "gram", "grams")),
        Triple("mass", 1.0, listOf("kg", "kilo", "kilos", "kilogram", "kilograms")),
        Triple("mass", 0.45359237, listOf("lb", "lbs", "pound", "pounds")),
        Triple("mass", 0.028349523125, listOf("oz", "ounce", "ounces"))
    )

    private val convert = Regex("""^(-?\d+(?:\.\d+)?)\s*°?\s*([a-z]+)\s+(?:in|to)\s+°?\s*([a-z]+)$""")

    private fun conversion(text: String): String? {
        val (amountText, from, to) = convert.find(text)?.destructured ?: return null
        val amount = amountText.toDouble()
        val scale = mapOf("c" to "°C", "celsius" to "°C", "f" to "°F", "fahrenheit" to "°F")
        val a = scale[from]
        val b = scale[to]
        if (a != null && b != null) {
            if (a == b) return null
            val result = if (a == "°C") amount * 9 / 5 + 32 else (amount - 32) * 5 / 9
            return format(Math.round(result * 100) / 100.0)?.let { "$it $b" }
        }
        val source = units.firstOrNull { from in it.third } ?: return null
        val target = units.firstOrNull { to in it.third } ?: return null
        if (source.first != target.first) return null
        val result = amount * source.second / target.second
        // Four decimal places, unless that would call a small amount nothing
        val rounded = Math.round(result * 10000) / 10000.0
        return format(if (rounded == 0.0) result else rounded)?.let { "$it $to" }
    }

    private fun sum(text: String): String? {
        val s = text.replace('×', '*').replace('÷', '/').replace('x', '*').replace(",", "").replace(" ", "").removeSuffix("=")
        if (!s.matches(Regex("""[0-9.+\-*/()%]+"""))) return null
        // A sum, not a date, a phone number or a plain negative number
        if (!s.matches(Regex(""".*[0-9)%][+\-*/][0-9(\-].*"""))) return null
        if (s.matches(Regex("""\d+([\-/]\d+){2,}"""))) return null
        var pos = 0
        fun peek() = s.getOrNull(pos)
        fun expression(): Double {
            fun factor(): Double {
                if (peek() == '-') { pos++; return -factor() }
                var value = if (peek() == '(') {
                    pos++
                    val inner = expression()
                    require(peek() == ')')
                    pos++
                    inner
                } else {
                    val start = pos
                    while (peek()?.let { it.isDigit() || it == '.' } == true) pos++
                    s.substring(start, pos).toDouble()
                }
                while (peek() == '%') { pos++; value /= 100 }
                return value
            }
            fun term(): Double {
                var value = factor()
                while (peek() == '*' || peek() == '/') {
                    value = if (s[pos++] == '*') value * factor() else value / factor()
                }
                return value
            }
            var value = term()
            while (peek() == '+' || peek() == '-') {
                value = if (s[pos++] == '+') value + term() else value - term()
            }
            return value
        }
        return runCatching {
            val value = expression()
            require(pos == s.length)
            format(value)
        }.getOrNull()
    }
}
