package com.my.calculator.core.solver

import com.my.calculator.core.math.AstNode
import com.my.calculator.core.math.BinaryOp
import com.my.calculator.core.math.BinaryOpNode
import com.my.calculator.core.math.Evaluator
import com.my.calculator.core.math.FunctionCallNode
import com.my.calculator.core.math.IdentifierNode
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.math.MatrixIndexNode
import com.my.calculator.core.math.NumberNode
import com.my.calculator.core.math.PlaceholderNode
import com.my.calculator.core.math.UnaryOp
import com.my.calculator.core.math.UnaryOpNode
import kotlin.math.abs
import kotlin.math.floor

/** Letters on the keypad that EQN mode treats as unknowns. */
val UNKNOWN_NAMES: Set<String> = setOf("A", "B", "C", "D", "E", "F", "X", "Y", "M")

/** A monomial maps each variable to its power. The empty map is the constant term. */
typealias Monomial = Map<String, Int>

/**
 * A polynomial in several unknowns. [sizes] keeps, per monomial, the magnitude of everything that
 * was added into it, so that leftovers of a cancellation (0.1+0.2-0.3) can be told apart from
 * genuinely small coefficients (the gravitational constant).
 */
class Polynomial private constructor(
    val terms: Map<Monomial, Double>,
    private val sizes: Map<Monomial, Double>
) {
    val variables: Set<String> get() = terms.keys.flatMapTo(mutableSetOf()) { it.keys }

    val degree: Int get() = terms.keys.maxOfOrNull { it.values.sum() } ?: 0

    val constant: Double get() = terms[emptyMap()] ?: 0.0

    fun coefficient(monomial: Monomial): Double = terms[monomial] ?: 0.0

    operator fun plus(other: Polynomial): Polynomial {
        val outTerms = HashMap(terms)
        val outSizes = HashMap(sizes)
        for ((mono, c) in other.terms) {
            outTerms[mono] = (outTerms[mono] ?: 0.0) + c
            outSizes[mono] = (outSizes[mono] ?: 0.0) + other.sizes.getValue(mono)
        }
        return of(outTerms, outSizes)
    }

    operator fun unaryMinus(): Polynomial = Polynomial(terms.mapValues { -it.value }, sizes)

    operator fun minus(other: Polynomial): Polynomial = this + (-other)

    operator fun times(other: Polynomial): Polynomial {
        val outTerms = HashMap<Monomial, Double>()
        val outSizes = HashMap<Monomial, Double>()
        for ((m1, c1) in terms) {
            for ((m2, c2) in other.terms) {
                val mono = HashMap(m1)
                for ((name, power) in m2) mono[name] = (mono[name] ?: 0) + power
                if (mono.values.sum() > MAX_DEGREE) unsupported()
                outTerms[mono] = (outTerms[mono] ?: 0.0) + c1 * c2
                outSizes[mono] = (outSizes[mono] ?: 0.0) + abs(c1 * c2)
            }
        }
        if (outTerms.size > MAX_TERMS) unsupported()
        return of(outTerms, outSizes)
    }

    companion object {
        const val MAX_DEGREE = 10
        private const val MAX_TERMS = 400
        private const val CANCEL_TOLERANCE = 1e-13

        private fun unsupported(): Nothing = throw UnsupportedEquationException()

        private fun of(terms: Map<Monomial, Double>, sizes: Map<Monomial, Double>): Polynomial {
            val kept = terms.filter { (mono, c) ->
                if (!c.isFinite()) unsupported()
                abs(c) > CANCEL_TOLERANCE * sizes.getValue(mono)
            }
            return Polynomial(kept, kept.mapValues { sizes.getValue(it.key) })
        }

        fun constantOf(value: Double): Polynomial {
            if (!value.isFinite()) unsupported()
            return if (value == 0.0) Polynomial(emptyMap(), emptyMap())
            else Polynomial(mapOf(emptyMap<String, Int>() to value), mapOf(emptyMap<String, Int>() to abs(value)))
        }

        fun variable(name: String): Polynomial {
            val mono = mapOf(name to 1)
            return Polynomial(mapOf(mono to 1.0), mapOf(mono to 1.0))
        }

        /** Expands an expression tree. Throws [UnsupportedEquationException] if it is not a polynomial. */
        fun from(node: AstNode): Polynomial = when (node) {
            is NumberNode -> constantOf(node.value)
            is IdentifierNode ->
                if (node.name in UNKNOWN_NAMES) variable(node.name) else constantOf(evaluateConstant(node))
            is PlaceholderNode -> unsupported()
            is MatrixIndexNode -> from(node.target)
            is UnaryOpNode -> when (node.op) {
                UnaryOp.NEGATE -> -from(node.expr)
                UnaryOp.FACTORIAL -> constantOf(evaluateConstant(node))
            }
            is BinaryOpNode -> when (node.op) {
                BinaryOp.ADD -> from(node.left) + from(node.right)
                BinaryOp.SUBTRACT -> from(node.left) - from(node.right)
                BinaryOp.MULTIPLY -> from(node.left) * from(node.right)
                BinaryOp.DIVIDE -> divide(from(node.left), from(node.right))
                BinaryOp.POWER -> power(from(node.left), from(node.right))
            }
            // A function is fine as long as no unknown is inside it, e.g. sqrt(2) or sin(30).
            is FunctionCallNode -> constantOf(evaluateConstant(node))
        }

        private fun evaluateConstant(node: AstNode): Double {
            val value = try {
                Evaluator().evaluate(node)
            } catch (e: IllegalArgumentException) {
                unsupported()
            }
            // Unknown letters are not in the Evaluator scope, so they end up in the catch above,
            // except X and E which the Evaluator would silently read as 0 and Euler's number.
            if (mentionsUnknown(node)) unsupported()
            return (value as? MathValue.Real)?.value ?: unsupported()
        }

        private fun mentionsUnknown(node: AstNode): Boolean = when (node) {
            is IdentifierNode -> node.name in UNKNOWN_NAMES
            is UnaryOpNode -> mentionsUnknown(node.expr)
            is BinaryOpNode -> mentionsUnknown(node.left) || mentionsUnknown(node.right)
            is FunctionCallNode -> node.args.any { mentionsUnknown(it) }
            is MatrixIndexNode -> mentionsUnknown(node.target)
            is NumberNode, is PlaceholderNode -> false
        }

        private fun divide(a: Polynomial, b: Polynomial): Polynomial {
            if (b.variables.isNotEmpty() || b.constant == 0.0) unsupported()
            return a * constantOf(1.0 / b.constant)
        }

        private fun power(base: Polynomial, exponent: Polynomial): Polynomial {
            if (exponent.variables.isNotEmpty()) unsupported()
            val e = exponent.constant
            if (base.variables.isEmpty()) return constantOf(Math.pow(base.constant, e))
            if (e != floor(e) || e < 0 || e > MAX_DEGREE) unsupported()
            var out = constantOf(1.0)
            repeat(e.toInt()) { out *= base }
            return out
        }
    }
}

class UnsupportedEquationException : RuntimeException()
