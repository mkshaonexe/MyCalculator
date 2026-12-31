package com.my.calculator.core.solver

import kotlin.math.abs

/** Newton's method for SOLVE, retried from several starting points. */
object NewtonSolver {

    data class Root(val x: Double, val residual: Double)

    /** [f] returns null where the expression has no real value. */
    fun solve(start: Double, f: (Double) -> Double?): Root? {
        for (guess in doubleArrayOf(start, 1.0, -1.0, 0.0, 10.0, -10.0, 0.5, 100.0, -100.0, 1000.0, 1e-3)) {
            iterate(guess, f)?.let { return it }
        }
        return null
    }

    private fun iterate(guess: Double, f: (Double) -> Double?): Root? {
        var x = guess
        var y = f(x) ?: return null
        val scale = maxOf(1.0, abs(y))
        var step = 0.0
        for (i in 0 until 60) {
            if (y == 0.0) break
            val h = 1e-7 * maxOf(1e-3, abs(x))
            val right = f(x + h) ?: return null
            val left = f(x - h) ?: return null
            val slope = (right - left) / (2 * h)
            if (slope == 0.0 || !slope.isFinite()) return null
            var next = x - y / slope
            var value = f(next)
            // Step back while the new point is undefined or clearly worse.
            var halvings = 0
            while ((value == null || abs(value) > 2 * abs(y)) && halvings < 30) {
                next = (next + x) / 2
                value = f(next)
                halvings++
            }
            if (value == null) return null
            step = abs(next - x)
            x = next
            y = value
            if (step <= 1e-13 * maxOf(1.0, abs(x))) break
        }
        // A small value is not enough (e^x near -∞ is tiny too): the steps must have settled.
        if (abs(y) > 1e-8 * scale || step > 1e-6 * maxOf(1.0, abs(x))) return null
        val rounded = java.math.BigDecimal(x).round(java.math.MathContext(12)).toDouble()
        val exact = if (abs(rounded) < 1e-10) 0.0 else rounded
        val residual = f(exact) ?: return Root(x, y)
        return Root(exact, if (abs(residual) < 1e-9 * scale) 0.0 else residual)
    }
}
