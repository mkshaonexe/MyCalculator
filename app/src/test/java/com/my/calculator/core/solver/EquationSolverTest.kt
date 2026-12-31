package com.my.calculator.core.solver

import com.my.calculator.core.math.MathValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class EquationSolverTest {

    private fun solve(vararg equations: String): SolveResult = EquationSolver.solve(
        equations.map {
            val sides = it.split("=")
            if (sides.size == 2) Equation(sides[0], sides[1]) else Equation(it)
        }
    )

    /** Expects exactly these roots, as (re, im) pairs in display order. */
    private fun assertRoots(expected: List<Pair<Double, Double>>, vararg equations: String) {
        val answers = (solve(*equations) as SolveResult.Solved).answers
        assertEquals(equations.joinToString(), expected.size, answers.size)
        expected.zip(answers).forEach { (want, got) ->
            val (re, im) = when (val v = got.value) {
                is MathValue.Real -> v.value to 0.0
                is MathValue.Cx -> v.re to v.im
            }
            val error = hypot(re - want.first, im - want.second)
            assertTrue("${equations.joinToString()}: want $want got ${got.value}", error < 1e-9 * (1 + hypot(re, im)))
        }
    }

    private fun real(vararg values: Double) = values.map { it to 0.0 }

    @Test
    fun linearInTwoUnknowns() {
        assertEquals(SolveResult.NeedMore, solve("X+Y=5"))
        val answers = (solve("X+Y=5", "X-Y=1") as SolveResult.Solved).answers
        assertEquals(listOf("X", "Y"), answers.map { it.name })
        assertRoots(real(3.0, 2.0), "X+Y=5", "X-Y=1")
        assertRoots(real(2.0, 3.0), "2*A+3*B=13", "A=B-1")
    }

    @Test
    fun linearInThreeUnknowns() {
        assertEquals(SolveResult.NeedMore, solve("A+B+C=6", "A-B=0-1"))
        assertRoots(real(1.0, 2.0, 3.0), "A+B+C=6", "A-B=0-1", "2*C-A=5")
    }

    @Test
    fun linearWithExtremeCoefficients() {
        assertRoots(real(2e9, 3e9), "X*1e-9+Y*1e-9=5", "X*1e-9-Y*1e-9=0-1")
        assertRoots(real(0.1, 0.2), "X+Y=0.3", "X-Y=0-0.1")
    }

    @Test
    fun quadratic() {
        assertRoots(real(-1.0, 1.0), "X^2-1=0")
        assertRoots(real(-1.0, 1.0), "X^2-1")
        assertRoots(real(2.0, 3.0), "X^2+6=5*X")
        assertRoots(real(-1.0, -1.0), "A^2+2*A+1=0")
        assertRoots(listOf(0.0 to 1.0, 0.0 to -1.0), "X^2+1=0")
        assertRoots(listOf(-1.0 to 2.0, -1.0 to -2.0), "X^2+2*X+5=0")
        assertRoots(real(1.0, 1e8), "(X-1)*(X-100000000)=0")
        assertRoots(real(0.0, 0.5), "2X^2=X")
    }

    @Test
    fun cubicAndHigher() {
        assertRoots(real(1.0, 2.0, 3.0), "X^3-6X^2+11X-6=0")
        assertRoots(real(2.0, 2.0, 2.0), "(X-2)^3=0")
        assertRoots(real(-2.0, 1.0, 1.0), "(X-1)^2*(X+2)=0")
        assertRoots(listOf(1.0 to 0.0, -0.5 to 0.8660254037844386, -0.5 to -0.8660254037844386), "X^3=1")
        assertRoots(real(0.0, 0.0, 0.0), "X^3=0")
        assertRoots(real(1.0, 1.0001, 3.0), "(X-1)*(X-1.0001)*(X-3)=0")
        assertRoots(real(-2.0, -1.0, 1.0, 2.0), "X^4-5X^2+4=0")
    }

    @Test
    fun degenerateCases() {
        assertEquals(SolveResult.NoSolution, solve("X+1=X+2"))
        assertEquals(SolveResult.NoSolution, solve("5=6"))
        assertEquals(SolveResult.InfiniteSolutions, solve("X+1=1+X"))
        assertEquals(SolveResult.InfiniteSolutions, solve("0.1*X+0.2*X=0.3*X"))
        assertEquals(SolveResult.NoSolution, solve("X+Y=1", "X+Y=2"))
        assertEquals(SolveResult.InfiniteSolutions, solve("X+Y=2", "2*X+2*Y=4"))
        assertEquals(SolveResult.Unsupported, solve("X*Y=1", "X+Y=2"))
        assertEquals(SolveResult.Unsupported, solve("1/X=2"))
        assertEquals(SolveResult.Unsupported, solve("sind(X)=1"))
        assertEquals(SolveResult.Unsupported, solve("nthRootComplex(2,[(E)][1])=1"))
        assertEquals(SolveResult.Unsupported, solve("X^11=1"))
        assertEquals(SolveResult.SyntaxError, solve("X+=2+"))
    }
}
