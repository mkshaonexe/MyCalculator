package com.my.calculator.core.math

import kotlin.math.abs

object SubresProcessor {

    fun process(
        expr: String,
        evalFunction: (String, Map<String, MathValue>) -> MathValue
    ): String {
        var res = expr
        while (res.contains("subres")) {
            val subresIdx = res.indexOf("subres")
            val afterSubres = res.substring(subresIdx + "subres".length)
            val idEndIdx = afterSubres.indexOf("id")
            if (idEndIdx == -1) break
            val id = afterSubres.substring(0, idEndIdx)

            val startIndicator = "subres${id}idstart"
            val endIndicator = "subres${id}idend"
            val insertIndicator = "subres${id}idinsert"
            val paramIndicator = "subres${id}idparam"

            val startIdx = res.indexOf(startIndicator)
            val endIdx = res.indexOf(endIndicator)
            val insertIdx = res.indexOf(insertIndicator)

            if (startIdx == -1 || endIdx == -1 || insertIdx == -1) break

            val paramsStr = res.substring(startIdx + startIndicator.length, endIdx)
            val params = paramsStr.split(paramIndicator)

            val computedValue = if (params.size == 2) {
                derivate(params[0], params[1], evalFunction)
            } else if (params.size == 3) {
                integrate(params[0], params[1], params[2], evalFunction)
            } else {
                throw IllegalArgumentException("Invalid subres parameter count: ${params.size}")
            }

            val valStr = when (computedValue) {
                is MathValue.Real -> computedValue.value.toString()
                is MathValue.Cx -> if (computedValue.im == 0.0) computedValue.re.toString() else "(${computedValue.re}+${computedValue.im}i)"
            }

            res = res.substring(0, insertIdx) + valStr + res.substring(insertIdx + insertIndicator.length)

            val newStartIdx = res.indexOf(startIndicator)
            val newEndIdx = res.indexOf(endIndicator)
            res = res.substring(0, newStartIdx) + res.substring(newEndIdx + endIndicator.length)
        }
        return res
    }

    /** Five-point central difference: exact for polynomials up to degree 4. */
    fun derivate(
        eq: String,
        xExpr: String,
        evalFunction: (String, Map<String, MathValue>) -> MathValue
    ): MathValue {
        val x = realPart(evalFunction(xExpr, emptyMap()))
        val h = 1e-3 * maxOf(1.0, abs(x))
        fun at(point: Double) = toCx(evalFunction(eq, mapOf("X" to MathValue.Real(point))))
        val far = ComplexMath.sub(at(x - 2 * h), at(x + 2 * h))
        val near = ComplexMath.sub(at(x + h), at(x - h))
        val re = (far.re + 8 * near.re) / (12 * h)
        val im = (far.im + 8 * near.im) / (12 * h)
        return result(tidy(re), tidy(im))
    }

    /**
     * Adaptive Gauss-Kronrod quadrature, the same family of method a Casio uses. The interval
     * ends are never evaluated, so integrals such as ln x from 0 work.
     */
    fun integrate(
        eq: String,
        aExpr: String,
        bExpr: String,
        evalFunction: (String, Map<String, MathValue>) -> MathValue
    ): MathValue {
        val a = realPart(evalFunction(aExpr, emptyMap()))
        val b = realPart(evalFunction(bExpr, emptyMap()))

        val ast = Parser(Tokenizer(eq).tokenize()).parse()
        val scope = HashMap<String, MathValue>(2)
        val evaluator = Evaluator(scope = scope)

        class Piece(val from: Double, val to: Double, val re: Double, val im: Double, val error: Double)

        fun quadrature(from: Double, to: Double): Piece {
            val mid = (from + to) / 2
            val half = (to - from) / 2
            var kr = 0.0
            var ki = 0.0
            var gr = 0.0
            var gi = 0.0
            for (i in KRONROD_NODES.indices) {
                val offsets = if (KRONROD_NODES[i] == 0.0) doubleArrayOf(0.0)
                else doubleArrayOf(-KRONROD_NODES[i], KRONROD_NODES[i])
                for (t in offsets) {
                    scope["X"] = MathValue.Real(mid + half * t)
                    val y = toCx(evaluator.evaluate(ast))
                    kr += KRONROD_WEIGHTS[i] * y.re
                    ki += KRONROD_WEIGHTS[i] * y.im
                    if (i % 2 == 1) {
                        gr += GAUSS_WEIGHTS[i / 2] * y.re
                        gi += GAUSS_WEIGHTS[i / 2] * y.im
                    }
                }
            }
            return Piece(from, to, kr * half, ki * half, (abs(kr - gr) + abs(ki - gi)) * abs(half))
        }

        val pieces = mutableListOf(quadrature(a, b))
        while (pieces.size < MAX_PIECES) {
            val total = pieces.sumOf { abs(it.re) + abs(it.im) }
            if (pieces.sumOf { it.error } <= 1e-13 * maxOf(1.0, total)) break
            val worst = pieces.indices.maxByOrNull { pieces[it].error } ?: break
            val piece = pieces.removeAt(worst)
            val mid = (piece.from + piece.to) / 2
            pieces.add(quadrature(piece.from, mid))
            pieces.add(quadrature(mid, piece.to))
        }

        val re = pieces.sumOf { it.re }
        val im = pieces.sumOf { it.im }
        // A large remaining error means the integral does not exist, e.g. 1/x across 0.
        if (pieces.sumOf { it.error } > 1e-5 * maxOf(1.0, abs(re) + abs(im))) {
            CasioMath.fail("Integral does not converge")
        }
        return result(tidy(re), tidy(im))
    }

    private fun tidy(v: Double): Double =
        if (abs(v) < 1e-11) 0.0 else MathFunctions.roundSignificant(v, 11)

    private fun result(re: Double, im: Double): MathValue =
        if (im == 0.0) MathValue.Real(re) else MathValue.Cx(re, im)

    private fun realPart(v: MathValue): Double = when (v) {
        is MathValue.Real -> v.value
        is MathValue.Cx -> v.re
    }

    private fun toCx(v: MathValue): MathValue.Cx = when (v) {
        is MathValue.Real -> MathValue.Cx(v.value, 0.0)
        is MathValue.Cx -> v
    }

    private const val MAX_PIECES = 200

    private val KRONROD_NODES = doubleArrayOf(
        0.991455371120812639, 0.949107912342758525, 0.864864423359769073, 0.741531185599394440,
        0.586087235467691130, 0.405845151377397167, 0.207784955007898468, 0.0
    )
    private val KRONROD_WEIGHTS = doubleArrayOf(
        0.022935322010529225, 0.063092092629978553, 0.104790010322250184, 0.140653259715525919,
        0.169004726639267903, 0.190350578064785410, 0.204432940075298892, 0.209482141084727828
    )
    private val GAUSS_WEIGHTS = doubleArrayOf(
        0.129484966168869693, 0.279705391489276668, 0.381830050505118945, 0.417959183673469388
    )
}
