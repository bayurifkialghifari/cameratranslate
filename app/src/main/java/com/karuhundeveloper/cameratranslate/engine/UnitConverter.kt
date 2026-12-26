package com.karuhundeveloper.cameratranslate.engine

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure-Kotlin offline imperial-to-metric unit converter.
 * Replaces °F, lb, oz, mi, ft, in, gal, fl oz inline for travelers and product labels.
 */
object UnitConverter {

    private data class Rule(
        val regex: Regex,
        val convert: (Double) -> String,
    )

    private val RULES = listOf(
        // Fahrenheit -> Celsius
        Rule(Regex("""(-?\d+(?:\.\d+)?)\s*°\s*F\b""")) { f ->
            val c = (f - 32.0) * 5.0 / 9.0
            "${c.roundToInt()}°C"
        },
        // Fluid ounces -> ml
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*fl\.?\s*oz\b""")) { flOz ->
            val ml = flOz * 29.5735
            "${ml.roundToInt()} ml"
        },
        // Gallons -> L
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*(?:gal|gallon|gallons)\b""")) { gal ->
            val l = gal * 3.78541
            String.format(Locale.US, "%.1f L", l)
        },
        // Pounds -> kg
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*(?:lbs?|pounds?)\b""")) { lb ->
            val kg = lb * 0.453592
            String.format(Locale.US, "%.1f kg", kg)
        },
        // Ounces -> g
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*oz\b""")) { oz ->
            val g = oz * 28.3495
            "${g.roundToInt()} g"
        },
        // Miles -> km
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*(?:mi|miles?)\b""")) { mi ->
            val km = mi * 1.60934
            String.format(Locale.US, "%.1f km", km)
        },
        // Feet -> m
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*(?:ft|feet)\b""")) { ft ->
            val m = ft * 0.3048
            String.format(Locale.US, "%.1f m", m)
        },
        // Inches -> cm
        Rule(Regex("""(?i)(\d+(?:\.\d+)?)\s*(?:inches|inch)\b""")) { inch ->
            val cm = inch * 2.54
            String.format(Locale.US, "%.1f cm", cm)
        },
    )

    fun convertInline(text: String): Pair<String, List<ConvertedValue>> {
        var out = text
        val found = ArrayList<ConvertedValue>()
        for (rule in RULES) {
            out = rule.regex.replace(out) { m ->
                val value = m.groupValues[1].toDoubleOrNull() ?: return@replace m.value
                val converted = rule.convert(value)
                found.add(ConvertedValue(original = m.value.trim(), converted = converted, isCurrency = false))
                converted
            }
        }
        return out to found
    }
}
