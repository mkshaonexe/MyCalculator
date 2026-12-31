package com.my.calculator.core.solver

import com.my.calculator.core.math.MathValue
import com.my.calculator.core.math.Parser
import com.my.calculator.core.math.Tokenizer
import kotlin.math.abs
import kotlin.math.max

/** One answer line: [index] numbers the roots (X1, X2) and is null when the letter has one value. */
data class Answer(val name: String, val index: Int?, val value: MathValue)

sealed interface SolveResult {
    data class Solved(val answers: List<Answer>) : SolveResult

    /** More unknowns than equations so far: the user has to enter another one. */
    object NeedMore : SolveResult

    object NoSolution : SolveResult
    object InfiniteSolutions : SolveResult
    object Unsupported : SolveResult
    object SyntaxError : SolveResult
}

/** One equation as expression strings; a missing "=" means "= 0". */
data class Equation(val left: String, val right: String = "0")

object EquationSolver {

    fun solve(equations: List<Equation>): SolveResult {
        val polynomials = try {
            equations.map { toPolynomial(it.left) - toPolynomial(it.right) }
        } catch (e: UnsupportedEquationException) {
            return SolveResult.Unsupported
        } catch (e: IllegalArgumentException) {
            return SolveResult.SyntaxError
        } catch (e: ArithmeticException) {
            // A constant part such as 1÷0 or 70! is out of range.
            return SolveResult.Unsupported
        }

        val unknowns = polynomials.flatMapTo(mutableSetOf()) { it.variables }.sorted()
        // An equation whose unknowns all cancel out is either always true or never true.
        if (polynomials.any { it.variables.isEmpty() && it.constant != 0.0 }) return SolveResult.NoSolution
        if (unknowns.isEmpty()) return SolveResult.InfiniteSolutions

        if (unknowns.size == 1 && polynomials.size == 1) return solveSingle(polynomials[0], unknowns[0])
        if (polynomials.size < unknowns.size) return SolveResult.NeedMore
        if (polynomials.all { it.degree <= 1 }) return solveLinear(polynomials, unknowns)
        return SolveResult.Unsupported
    }

    private fun toPolynomial(expression: String): Polynomial =
        Polynomial.from(Parser(Tokenizer(expression).tokenize()).parse())

    private fun solveSingle(p: Polynomial, name: String): SolveResult {
        val degree = p.degree
        val coefficients = DoubleArray(degree + 1) { i ->
            val power = degree - i
            p.coefficient(if (power == 0) emptyMap() else mapOf(name to power))
        }
        val roots = PolynomialRoots.solve(coefficients)
        return SolveResult.Solved(
            roots.mapIndexed { i, root -> Answer(name, if (roots.size == 1) null else i + 1, root) }
        )
    }

    /** Gauss-Jordan elimination with partial pivoting. */
    private fun solveLinear(polynomials: List<Polynomial>, unknowns: List<String>): SolveResult {
        val n = unknowns.size
        val rows = polynomials.map { p ->
            val row = DoubleArray(n + 1) { i ->
                if (i < n) p.coefficient(mapOf(unknowns[i] to 1)) else -p.constant
            }
            // Scaling each row keeps one tolerance valid for large and tiny coefficients alike.
            val largest = (0 until n).maxOf { abs(row[it]) }
            DoubleArray(n + 1) { row[it] / largest }
        }.toMutableList()

        var rank = 0
        for (col in 0 until n) {
            val pivot = (rank until rows.size).maxByOrNull { abs(rows[it][col]) } ?: break
            if (abs(rows[pivot][col]) < 1e-10) continue
            rows[pivot] = rows[rank].also { rows[rank] = rows[pivot] }
            for (r in rows.indices) {
                if (r == rank) continue
                val factor = rows[r][col] / rows[rank][col]
                for (c in col..n) rows[r][c] -= factor * rows[rank][c]
            }
            rank++
        }

        val rightScale = rows.maxOf { abs(it[n]) }
        for (r in rank until rows.size) {
            if (abs(rows[r][n]) > 1e-9 * max(1.0, rightScale)) return SolveResult.NoSolution
        }
        if (rank < n) return SolveResult.InfiniteSolutions

        val values = DoubleArray(n) { rows[it][n] / rows[it][it] }
        val scale = max(1.0, values.maxOf { abs(it) })
        return SolveResult.Solved(
            unknowns.mapIndexed { i, name -> Answer(name, null, MathValue.Real(snap(values[i], scale))) }
        )
    }

    private fun snap(v: Double, scale: Double): Double {
        if (abs(v) < 1e-12 * scale) return 0.0
        val nearest = kotlin.math.round(v)
        return if (abs(v - nearest) < 1e-10 * scale) nearest else v
    }
}
