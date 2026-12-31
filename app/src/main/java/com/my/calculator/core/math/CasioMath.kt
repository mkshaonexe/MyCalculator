package com.my.calculator.core.math

import com.my.calculator.core.format.ContinuedFraction
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** Thrown for anything a Casio reports as "Math ERROR". */
class MathError(message: String) : ArithmeticException(message)

/** Range and domain rules of the fx-991ES PLUS. */
object CasioMath {
    /** Results must stay below 10^100. */
    const val LIMIT = 1e100

    fun fail(message: String): Nothing = throw MathError(message)

    fun checked(v: Double): Double {
        if (v.isNaN() || abs(v) >= LIMIT) fail("Out of range")
        return if (abs(v) < 1e-99) 0.0 else v
    }

    fun checked(v: MathValue): MathValue = when (v) {
        is MathValue.Real -> MathValue.Real(checked(v.value))
        is MathValue.Cx -> MathValue.Cx(checked(v.re), checked(v.im))
    }

    /** Sum that returns a clean 0 when binary rounding leaves only noise, e.g. 1.1-1-0.1. */
    fun add(a: Double, b: Double): Double {
        val sum = a + b
        return if (abs(sum) <= 1e-14 * maxOf(abs(a), abs(b))) 0.0 else sum
    }

    fun factorial(v: Double): Double {
        if (v < 0.0 || v != floor(v) || v > 69.0) fail("x! needs a whole number from 0 to 69")
        var res = 1.0
        for (i in 2..v.toInt()) res *= i
        return res
    }

    fun nPr(n: Double, r: Double): Double {
        checkCombinatorics(n, r)
        var res = 1.0
        var k = 0.0
        while (k < r) {
            res = checked(res * (n - k))
            k++
        }
        return res
    }

    fun nCr(n: Double, r: Double): Double {
        checkCombinatorics(n, r)
        val small = minOf(r, n - r)
        var res = 1.0
        var k = 1.0
        while (k <= small) {
            res = checked(res * (n - small + k) / k)
            k++
        }
        return floor(res + 0.5)
    }

    private fun checkCombinatorics(n: Double, r: Double) {
        if (n != floor(n) || r != floor(r) || r < 0.0 || r > n || n >= 1e10) fail("nCr / nPr needs 0 ≤ r ≤ n")
        if (minOf(r, n) > 1e6) fail("Too large")
    }

    /** x^y for real numbers, or null when the answer is not real. */
    fun realPow(x: Double, y: Double): Double? {
        if (x == 0.0 && y <= 0.0) fail("0 cannot be raised to 0 or a negative power")
        if (x >= 0.0 || y == floor(y)) return x.pow(y)
        // A negative base still has a real root when the exponent is p/q with q odd, e.g. (-8)^(1/3).
        if (abs(y) > 1e6) return null
        val (p, q) = ContinuedFraction.decimalToContinuedFraction(y, 1e-14).second
        if (q % 2L == 0L || q > 1000L) return null
        val magnitude = (-x).pow(y)
        return if (p % 2L == 0L) magnitude else -magnitude
    }
}
