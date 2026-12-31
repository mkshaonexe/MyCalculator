package com.my.calculator.core.format

import kotlin.math.abs
import kotlin.math.round

/** Recognises results that are a simple surd or a simple multiple of π. */
object ExactForm {

    private const val TOLERANCE = 2e-14

    fun of(value: Double): String? {
        val x = abs(value)
        if (!x.isFinite() || x < 1e-3 || x >= 1e5) return null
        val sign = if (value < 0) "-" else ""
        piMultiple(x)?.let { return sign + it }
        return surd(x)?.let { sign + it }
    }

    private fun piMultiple(x: Double): String? {
        val (p, q) = simpleRatio(x / Math.PI, 360) ?: return null
        if (p > 10_000) return null
        val top = if (p == 1L) "π" else "${p}π"
        return if (q == 1L) top else fraction(top, "$q")
    }

    /** x = a√b / c when x² is a simple ratio. */
    private fun surd(x: Double): String? {
        val (p, q) = simpleRatio(x * x, 10_000) ?: return null
        // √(p/q) = √(pq) / q
        if (p > 1_000_000_000_000L / q) return null
        var inside = p * q
        var outside = 1L
        var factor = 2L
        while (factor * factor <= inside) {
            while (inside % (factor * factor) == 0L) {
                inside /= factor * factor
                outside *= factor
            }
            factor++
        }
        if (inside == 1L) return null
        var bottom = q
        val common = gcd(outside, bottom)
        outside /= common
        bottom /= common
        if (outside > 1_000 || inside > 1_000 || bottom > 1_000) return null
        val root = "<span class=\"sqrt_wrapper\"><span class=\"scale_height\">√</span><span class=\"sqrt\">$inside</span></span>"
        val top = if (outside == 1L) root else "$outside$root"
        return if (bottom == 1L) top else fraction(top, "$bottom")
    }

    private fun simpleRatio(x: Double, maxDenominator: Int): Pair<Long, Long>? {
        for (q in 1..maxDenominator) {
            val p = round(x * q)
            if (p < 1 || p > 1e9) continue
            if (abs(x - p / q) <= TOLERANCE * x) return p.toLong() to q.toLong()
        }
        return null
    }

    private fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

    private fun fraction(top: String, bottom: String): String =
        "<span class=\"frac_wrapper\"><span class=\"frac_top\">$top</span><span class=\"frac_bottom\">$bottom</span></span>"
}
