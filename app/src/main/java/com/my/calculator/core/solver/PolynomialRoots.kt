package com.my.calculator.core.solver

import com.my.calculator.core.math.MathValue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** All roots of a polynomial in one unknown, real and complex. */
object PolynomialRoots {

    private data class C(val re: Double, val im: Double) {
        operator fun plus(o: C) = C(re + o.re, im + o.im)
        operator fun minus(o: C) = C(re - o.re, im - o.im)
        operator fun times(o: C) = C(re * o.re - im * o.im, re * o.im + im * o.re)
        operator fun div(o: C): C {
            val d = o.re * o.re + o.im * o.im
            return C((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
        }
        val abs: Double get() = hypot(re, im)
    }

    /**
     * @param coefficients highest power first; the first one must not be zero.
     * @return one entry per root (a double root appears twice), real roots first in ascending order.
     */
    fun solve(coefficients: DoubleArray): List<MathValue> {
        require(coefficients.size >= 2 && coefficients[0] != 0.0)
        var zeroRoots = 0
        var size = coefficients.size
        while (size > 1 && coefficients[size - 1] == 0.0) {
            zeroRoots++
            size--
        }
        val reduced = coefficients.copyOfRange(0, size)
        val roots = when (reduced.size) {
            1 -> emptyList()
            2 -> listOf(C(-reduced[1] / reduced[0], 0.0))
            3 -> quadratic(reduced[0], reduced[1], reduced[2])
            else -> general(reduced)
        } + List(zeroRoots) { C(0.0, 0.0) }

        return roots
            .map { clean(it, reduced) }
            .sortedWith(compareBy<C> { it.im != 0.0 }.thenBy { it.re }.thenByDescending { it.im })
            .map { if (it.im == 0.0) MathValue.Real(it.re) else MathValue.Cx(it.re, it.im) }
    }

    private fun quadratic(a: Double, b: Double, c: Double): List<C> {
        var disc = b * b - 4 * a * c
        if (abs(disc) <= 1e-14 * max(b * b, abs(4 * a * c))) disc = 0.0
        return if (disc >= 0) {
            // Avoids subtracting two nearly equal numbers.
            val q = -0.5 * (b + if (b >= 0) sqrt(disc) else -sqrt(disc))
            if (q == 0.0) listOf(C(0.0, 0.0), C(0.0, 0.0))
            else listOf(C(q / a, 0.0), C(c / q, 0.0))
        } else {
            val re = -b / (2 * a)
            val im = abs(sqrt(-disc) / (2 * a))
            listOf(C(re, im), C(re, -im))
        }
    }

    /** Durand-Kerner: refines all roots of the monic polynomial at once. */
    private fun general(coefficients: DoubleArray): List<C> {
        val monic = DoubleArray(coefficients.size) { coefficients[it] / coefficients[0] }
        val n = monic.size - 1
        val radius = (1..n).maxOf { abs(monic[it]).pow(1.0 / it) } * 1.2 + 1e-3
        val z = Array(n) { k ->
            val angle = 2 * Math.PI * k / n + 0.4
            C(radius * cos(angle), radius * sin(angle))
        }
        repeat(1000) {
            var largestStep = 0.0
            for (i in 0 until n) {
                var denominator = C(1.0, 0.0)
                for (j in 0 until n) if (i != j) denominator *= z[i] - z[j]
                if (denominator.abs == 0.0) {
                    z[i] += C(1e-8, 1e-8)
                    continue
                }
                val step = evaluate(monic, z[i]) / denominator
                z[i] -= step
                largestStep = max(largestStep, step.abs / max(1.0, z[i].abs))
            }
            if (largestStep < 1e-15) return polishRepeated(monic, z.toList())
        }
        return polishRepeated(monic, z.toList())
    }

    /**
     * A root of multiplicity m is only found to about 1/m of full precision. It is a simple root of
     * the (m-1)th derivative, so Newton's method on that derivative recovers the lost digits.
     */
    private fun polishRepeated(monic: DoubleArray, roots: List<C>): List<C> {
        val remaining = roots.toMutableList()
        val out = mutableListOf<C>()
        while (remaining.isNotEmpty()) {
            val first = remaining.removeAt(0)
            val cluster = mutableListOf(first)
            val near = remaining.filter { (it - first).abs < 1e-2 * max(1.0, first.abs) }
            cluster += near
            for (r in near) remaining.remove(r)

            var shared: C? = null
            if (cluster.size > 1) {
                var z = cluster.reduce { a, b -> a + b } / C(cluster.size.toDouble(), 0.0)
                var derivative = monic
                repeat(cluster.size - 1) { derivative = derive(derivative) }
                val slope = derive(derivative)
                repeat(30) {
                    val d = evaluate(slope, z)
                    if (d.abs != 0.0) z -= evaluate(derivative, z) / d
                }
                if (evaluate(monic, z).abs <= 1e-12 * magnitude(monic, z.abs)) shared = z
            }
            if (shared != null) repeat(cluster.size) { out.add(shared) } else out.addAll(cluster)
        }
        return out
    }

    private fun evaluate(coefficients: DoubleArray, x: C): C {
        var acc = C(0.0, 0.0)
        for (c in coefficients) acc = acc * x + C(c, 0.0)
        return acc
    }

    private fun magnitude(coefficients: DoubleArray, x: Double): Double {
        var acc = 0.0
        for (c in coefficients) acc = acc * x + abs(c)
        return acc
    }

    private fun derive(coefficients: DoubleArray): DoubleArray {
        val n = coefficients.size - 1
        return DoubleArray(n) { coefficients[it] * (n - it) }
    }

    /** Removes floating point dust: 0.9999999999999998 -> 1, and a 1e-17 imaginary part -> 0. */
    private fun clean(root: C, coefficients: DoubleArray): C {
        val scale = max(1.0, root.abs)
        var re = snap(root.re, scale)
        var im = snap(root.im, scale)
        if (im != 0.0 && abs(im) < 1e-7 * scale) {
            val real = C(re, 0.0)
            if (evaluate(coefficients, real).abs <= 1e-12 * magnitude(coefficients, abs(re))) im = 0.0
        }
        if (re == 0.0) re = 0.0 // turns -0.0 into 0.0
        if (im == 0.0) im = 0.0
        return C(re, im)
    }

    private fun snap(v: Double, scale: Double): Double {
        if (abs(v) < 1e-13 * scale) return 0.0
        val nearest = round(v)
        return if (abs(v - nearest) < 1e-11 * scale) nearest else v
    }
}
