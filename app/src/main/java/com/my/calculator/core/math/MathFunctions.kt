package com.my.calculator.core.math

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.*

object MathFunctions {

    fun round(v: Double, decimals: Int): Double {
        if (!v.isFinite()) return v
        return try {
            BigDecimal.valueOf(v).setScale(decimals, RoundingMode.HALF_UP).toDouble()
        } catch (e: Exception) {
            v
        }
    }

    fun roundSignificant(v: Double, places: Int): Double {
        if (v == 0.0 || !v.isFinite()) return v
        val absV = abs(v)
        val exp = ceil(log10(absV))
        val factor = 10.0.pow(exp)
        val divided = v / factor
        val rounded = round(divided, places)
        return rounded * factor
    }

    // Degrees, gradians and radians share the same rules: exact zeros stay zero, tan of a
    // right angle is an error and very large angles are refused, as on a Casio.
    fun sind(x: Double): Double = trig(x, Math.PI / 180.0, 9e9, ::kotlinSin)
    fun cosd(x: Double): Double = trig(x, Math.PI / 180.0, 9e9, ::kotlinCos)
    fun tand(x: Double): Double = tangent(x, 180.0, 9e9)

    fun sing(x: Double): Double = trig(x, Math.PI / 200.0, 1e10, ::kotlinSin)
    fun cosg(x: Double): Double = trig(x, Math.PI / 200.0, 1e10, ::kotlinCos)
    fun tang(x: Double): Double = tangent(x, 200.0, 1e10)

    fun sin(x: Double): Double = trig(x, 1.0, 157_079_632.7, ::kotlinSin)
    fun cos(x: Double): Double = trig(x, 1.0, 157_079_632.7, ::kotlinCos)
    fun tan(x: Double): Double = tangent(x, Math.PI, 157_079_632.7)

    private fun kotlinSin(x: Double): Double = kotlin.math.sin(x)
    private fun kotlinCos(x: Double): Double = kotlin.math.cos(x)

    private fun trig(x: Double, toRadians: Double, limit: Double, f: (Double) -> Double): Double {
        if (abs(x) >= limit) CasioMath.fail("Angle too large")
        // Whole turns are removed first, which is exact for degrees and gradians.
        val radians = if (toRadians == 1.0) x else toRadians * (x % if (toRadians == Math.PI / 180.0) 360.0 else 400.0)
        val value = f(radians)
        // sin(π) is 1.2e-16 in binary; only angles that are not tiny themselves snap to 0.
        if (toRadians != 1.0) return round(value, 15)
        return if (abs(value) < 4e-16 * maxOf(1.0, abs(radians)) && abs(radians) > 1.0) 0.0 else value
    }

    private fun tangent(x: Double, halfTurn: Double, limit: Double): Double {
        if (abs(x) >= limit) CasioMath.fail("Angle too large")
        var r = x % halfTurn
        if (r < 0) r += halfTurn
        val tolerance = 1e-12 * maxOf(1.0, abs(x))
        if (abs(r - halfTurn / 2) < tolerance) CasioMath.fail("tan is undefined here")
        if (r < tolerance || halfTurn - r < tolerance) return 0.0
        return kotlin.math.tan(Math.PI * (r / halfTurn))
    }

    fun nthRootComplex(nVal: Double, input: MathValue): MathValue {
        val n = nVal.toInt()
        require(n > 0) { "Root degree must be positive" }

        val cx = when (input) {
            is MathValue.Real -> MathValue.Cx(input.value, 0.0)
            is MathValue.Cx -> input
        }

        // Fast path for real roots
        if (cx.im == 0.0) {
            val x = cx.re
            if (x >= 0.0) {
                return MathValue.Real(x.pow(1.0 / n))
            } else if (n % 2 != 0) {
                return MathValue.Real(-((-x).pow(1.0 / n)))
            }
        }

        val roots = ComplexMath.nthRoots(cx, n)
        val sorted = roots.sortedWith { a, b -> ComplexMath.compareRoots(a, b) }
        val best = sorted.last()
        return if (best.im == 0.0) {
            MathValue.Real(best.re)
        } else {
            best
        }
    }
}
