package com.my.calculator.core.tools

import kotlin.math.sqrt

/** One and two variable statistics, as in the STAT mode of a scientific calculator. */
object Statistics {

    data class Summary(
        val n: Int,
        val sum: Double,
        val sumOfSquares: Double,
        val mean: Double,
        val median: Double,
        val modes: List<Double>,
        val min: Double,
        val max: Double,
        /** σ, divided by n. */
        val populationDeviation: Double,
        /** s, divided by n − 1; null for a single value. */
        val sampleDeviation: Double?
    )

    /** y = a + bx with correlation r. */
    data class Regression(val n: Int, val a: Double, val b: Double, val r: Double?)

    /** Numbers separated by spaces, commas, semicolons or new lines; "5x3" means 5 three times. */
    fun parseValues(text: String): List<Double>? {
        val values = mutableListOf<Double>()
        for (item in text.split(' ', ',', ';', '\n', '\t').filter { it.isNotBlank() }) {
            val parts = item.lowercase().split('x', '×', '*')
            val value = parts[0].toDoubleOrNull() ?: return null
            val times = if (parts.size == 1) 1 else parts.getOrNull(1)?.toIntOrNull() ?: return null
            if (parts.size > 2 || times < 0 || values.size + times > 10_000) return null
            repeat(times) { values.add(value) }
        }
        return values
    }

    fun summarize(values: List<Double>): Summary? {
        if (values.isEmpty()) return null
        val n = values.size
        val sum = values.sum()
        val mean = sum / n
        val sorted = values.sorted()
        val squares = values.sumOf { (it - mean) * (it - mean) }
        val counts = sorted.groupingBy { it }.eachCount()
        val highest = counts.values.max()
        return Summary(
            n = n,
            sum = sum,
            sumOfSquares = values.sumOf { it * it },
            mean = mean,
            median = (sorted[(n - 1) / 2] + sorted[n / 2]) / 2,
            modes = if (highest == 1) emptyList() else counts.filterValues { it == highest }.keys.toList(),
            min = sorted.first(),
            max = sorted.last(),
            populationDeviation = sqrt(squares / n),
            sampleDeviation = if (n > 1) sqrt(squares / (n - 1)) else null
        )
    }

    fun regression(x: List<Double>, y: List<Double>): Regression? {
        if (x.size != y.size || x.size < 2) return null
        val mx = x.average()
        val my = y.average()
        val sxx = x.sumOf { (it - mx) * (it - mx) }
        val syy = y.sumOf { (it - my) * (it - my) }
        val sxy = x.indices.sumOf { (x[it] - mx) * (y[it] - my) }
        if (sxx == 0.0) return null
        val b = sxy / sxx
        return Regression(x.size, my - b * mx, b, if (syy == 0.0) null else sxy / sqrt(sxx * syy))
    }
}
