package com.my.calculator.core.tools

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt

/** Small dense matrices (up to 3×3) and 2D/3D vectors for higher math. */
class Matrix(val rows: Int, val cols: Int, private val data: DoubleArray) {

    init {
        require(data.size == rows * cols)
    }

    operator fun get(r: Int, c: Int): Double = data[r * cols + c]

    private fun build(rows: Int, cols: Int, value: (Int, Int) -> Double) =
        Matrix(rows, cols, DoubleArray(rows * cols) { value(it / cols, it % cols) })

    operator fun plus(o: Matrix): Matrix? =
        if (rows != o.rows || cols != o.cols) null else build(rows, cols) { r, c -> this[r, c] + o[r, c] }

    operator fun minus(o: Matrix): Matrix? =
        if (rows != o.rows || cols != o.cols) null else build(rows, cols) { r, c -> this[r, c] - o[r, c] }

    operator fun times(o: Matrix): Matrix? =
        if (cols != o.rows) null
        else build(rows, o.cols) { r, c -> (0 until cols).sumOf { this[r, it] * o[it, c] } }

    fun transpose(): Matrix = build(cols, rows) { r, c -> this[c, r] }

    fun determinant(): Double? {
        if (rows != cols) return null
        if (rows == 1) return this[0, 0]
        if (rows == 2) return clean(this[0, 0] * this[1, 1], this[0, 1] * this[1, 0])
        return (0 until cols).sumOf { c -> this[0, c] * cofactor(0, c) }
            .let { if (abs(it) < 1e-12 * scale()) 0.0 else it }
    }

    /** null when the matrix is not square or is singular. */
    fun inverse(): Matrix? {
        val det = determinant() ?: return null
        if (det == 0.0) return null
        if (rows == 1) return build(1, 1) { _, _ -> 1.0 / det }
        return build(rows, cols) { r, c -> cofactor(c, r) / det }
    }

    private fun cofactor(row: Int, col: Int): Double {
        val rest = DoubleArray((rows - 1) * (cols - 1))
        var i = 0
        for (r in 0 until rows) for (c in 0 until cols) {
            if (r != row && c != col) rest[i++] = this[r, c]
        }
        val sign = if ((row + col) % 2 == 0) 1.0 else -1.0
        return sign * Matrix(rows - 1, cols - 1, rest).determinant()!!
    }

    private fun scale(): Double {
        val largest = data.maxOf { abs(it) }
        return largest * largest * largest
    }

    private fun clean(a: Double, b: Double): Double = if (abs(a - b) <= 1e-14 * maxOf(abs(a), abs(b))) 0.0 else a - b
}

object Vectors {
    fun dot(a: DoubleArray, b: DoubleArray): Double = a.indices.sumOf { a[it] * b[it] }

    fun length(a: DoubleArray): Double = sqrt(dot(a, a))

    fun cross(a: DoubleArray, b: DoubleArray): DoubleArray {
        val x = DoubleArray(3) { a.getOrElse(it) { 0.0 } }
        val y = DoubleArray(3) { b.getOrElse(it) { 0.0 } }
        return doubleArrayOf(
            x[1] * y[2] - x[2] * y[1],
            x[2] * y[0] - x[0] * y[2],
            x[0] * y[1] - x[1] * y[0]
        )
    }

    /** Angle between the vectors in degrees, or null if one of them is zero. */
    fun angle(a: DoubleArray, b: DoubleArray): Double? {
        val product = length(a) * length(b)
        if (product == 0.0) return null
        return Math.toDegrees(acos((dot(a, b) / product).coerceIn(-1.0, 1.0)))
    }
}
