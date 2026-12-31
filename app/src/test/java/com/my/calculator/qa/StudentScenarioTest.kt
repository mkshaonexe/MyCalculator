package com.my.calculator.qa

import com.my.calculator.core.format.DigitGroups
import com.my.calculator.core.input.CalculatorContext
import com.my.calculator.core.input.EquationInputHandler
import com.my.calculator.core.input.EquationListHandler
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.tools.BaseN
import com.my.calculator.core.tools.Matrix
import com.my.calculator.core.tools.Statistics
import com.my.calculator.data.HistoryEntry
import com.my.calculator.data.HistoryStore
import com.my.calculator.data.SessionState
import com.my.calculator.display.PlainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Presses keys the way a student does and reads the screen as plain text. */
class StudentScenarioTest {

    private class Calculator(angle: String = "Deg", mode: String = "COMP") {
        val context = CalculatorContext(angleMode = angle, calcMode = mode)
        val list = EquationListHandler(context)
        val recorded = mutableListOf<Pair<List<String>, String?>>()

        init {
            context.onRecord = { keys, _, result -> recorded.add(keys to result) }
        }

        /** Keys are names without "key_"; a run of digits and points types each of them. */
        fun press(keys: String): Calculator {
            for (name in keys.split(" ").filter { it.isNotEmpty() }) {
                val codes = if (name.all { it.isDigit() || it == '.' }) {
                    name.map { if (it == '.') "key_comma" else "key_$it" }
                } else {
                    listOf("key_$name")
                }
                codes.forEach { (context.activeHandler ?: list).handle(it) }
            }
            return this
        }

        val input get() = PlainText.of((context.activeHandler ?: list).displayInput)
        val output get() = PlainText.of((context.activeHandler ?: list).displayOutput)
    }

    private fun result(keys: String, angle: String = "Deg"): String {
        val calc = Calculator(angle).press("$keys equals")
        return calc.output.ifEmpty { calc.input }
    }

    private fun assertResult(expected: String, keys: String, angle: String = "Deg") =
        assertEquals(keys, expected, result(keys, angle))

    private fun assertMathError(keys: String, angle: String = "Deg") =
        assertTrue("$keys should be a math error but was ${result(keys, angle)}", result(keys, angle).startsWith("MATH ERR0R"))

    private fun assertSyntaxError(keys: String) =
        assertTrue("$keys should be a syntax error but was ${result(keys)}", result(keys).startsWith("SYNTAX ERR0R"))

    @Test
    fun largeNumbers() {
        assertResult("6.02×⒑^23", "6.02 pow10 23")
        assertResult("1×⒑^20", "1 pow10 20 plus 1")
        assertResult("9.999600006×⒑^19", "99999 x 99999 x 99999 x 99999")
        assertMathError("70 shift pow_minus1")
        assertMathError("shift ln 1000")
        assertMathError("1 pow10 60 x 1 pow10 60")
        assertMathError("1 div 0")
        assertResult("1.711224524×⒑^98", "69 shift pow_minus1")
    }

    @Test
    fun openBrackets() {
        assertResult("1/2", "sin 30")
        assertResult("14", "2 x lparen 3 plus 4")
        assertResult("2", "log 100")
        assertResult("13", "lparen 2 plus 3 rparen x lparen 4 minus 1 rparen minus 2")
        assertSyntaxError("2 plus 3 rparen")
        assertSyntaxError("5 plus x 3")
        assertSyntaxError("1.2.3")
        assertSyntaxError("5 pow10")
    }

    @Test
    fun orderOfOperations() {
        assertResult("14", "2 plus 3 x 4")
        assertResult("1", "6 div 2 lparen 1 plus 2 rparen")
        assertResult("9", "6 div 2 x lparen 1 plus 2 rparen")
        assertResult("-9", "neg 3 pow2")
        assertResult("9", "lparen neg 3 rparen pow2")
        assertResult("18", "2 lparen 3 rparen pow2")
        assertResult("32", "2 lparen 3 plus 1 rparen pow2")
        assertResult("19.7392088", "2 shift pow10 pow2 shift")
        assertResult("7", "1 plus 2 x 3")
        assertResult("0", "1.1 minus 1 minus 0.1")
    }

    @Test
    fun trigonometry() {
        assertMathError("tan 90 rparen")
        assertMathError("tan 270")
        assertMathError("tan shift pow10 div 2", "Rad")
        assertMathError("shift sin 2")
        assertMathError("shift cos neg 2")
        assertMathError("log 0")
        assertMathError("log neg 5")
        assertMathError("sqrt neg 4")
        assertResult("0", "sin 180")
        assertResult("0", "cos 90")
        assertResult("0", "sin shift pow10", "Rad")
        assertResult("(√2)/2", "sin 45")
        assertResult("√3", "tan 60")
        assertResult("1", "sin 30 rparen pow2 plus cos 30 rparen pow2")
        assertResult("60", "2 shift sin 0.5")
        assertResult("1/5", "6 div shift sin 0.5")
    }

    @Test
    fun exactForms() {
        assertResult("2√2", "sqrt 8")
        assertResult("14π", "2 shift pow10 x 7")
        assertResult("π/6", "shift pow10 div 6")
        assertResult("-(√3)/2", "cos 150")
        assertResult("2.828427125", "sqrt 8 shift")
    }

    @Test
    fun newShiftFunctions() {
        assertResult("10", "5 shift div 2")
        assertResult("20", "5 shift x 2")
        assertResult("1000", "shift log 3")
        assertResult("5", "shift hyp neg 5")
        assertResult("-8", "lparen neg 2 rparen pown 3")
        assertResult("-2", "lparen neg 8 rparen pown lparen 1 div 3 rparen")
        assertMathError("2 shift div 5")
        assertResult("r=5 θ=53.13010235", "shift plus 3 shift rparen 4 rparen")
    }

    @Test
    fun calculus() {
        assertResult("9", "integ alpha rparen pow2 dir2 0 dir2 3")
        assertResult("1/3", "integ alpha rparen pow2 dir2 0 dir2 1")
        assertResult("300", "shift integ alpha rparen shift pow2 dir2 10")
    }

    @Test
    fun degreesMinutesSeconds() {
        val calc = Calculator().press("neg 1.5 equals deg")
        assertEquals("-1°30′0‴", calc.output)
        assertEquals("3°45′0‴", Calculator().press("1 deg 30 deg 0 deg plus 2 deg 15 deg 0 deg equals").output)
    }

    @Test
    fun engineeringNotationOfZeroAndNegative() {
        assertEquals("0×⒑^0", Calculator().press("0 equals eng").output)
        assertEquals("-5×⒑^3", Calculator().press("neg 5000 equals eng").output)
    }

    @Test
    fun errorScreenKeepsTheLine() {
        val calc = Calculator().press("5 div 0 equals")
        assertTrue(calc.input.startsWith("MATH ERR0R"))
        calc.press("7")
        assertTrue("digits are ignored on the error screen", calc.input.startsWith("MATH ERR0R"))
        calc.press("dir0")
        assertEquals("5÷0", calc.input)
        calc.press("del 2 equals")
        assertEquals("5/2", calc.output)
    }

    @Test
    fun replayAfterAllClear() {
        val calc = Calculator().press("11 plus 11 equals 22 x 2 equals ac dir3")
        assertEquals("22×2", calc.input)
        assertEquals("44", calc.output)
        calc.press("dir3")
        assertEquals("22", calc.output)
    }

    @Test
    fun answerSurvivesAllClear() {
        assertEquals("10", Calculator().press("9 equals ac Ans plus 1 equals").output)
    }

    @Test
    fun solvedAndClearedLinesAreRecorded() {
        val calc = Calculator().press("65 x 96 equals 12 plus 3 ac")
        assertEquals(2, calc.recorded.size)
        assertEquals("6240", calc.recorded[0].second)
        assertNull(calc.recorded[1].second)
        assertEquals(listOf("key_1", "key_2", "key_plus", "key_3"), calc.recorded[1].first)
    }

    @Test
    fun recallAndMemory() {
        val calc = Calculator().press("7 shift rcl neg ac rcl neg")
        assertEquals("A", calc.input)
        assertEquals("7", calc.output)
        assertEquals("8", Calculator().press("8 M_plus ac rcl M_plus").output)
        assertEquals("13", Calculator().press("5 equals M_plus 8 M_plus ac rcl M_plus").output)
    }

    @Test
    fun calcAsksForEveryLetter() {
        val calc = Calculator().press("2 alpha rparen plus 3 calc")
        assertTrue(calc.input.startsWith("X?"))
        calc.press("5 equals")
        assertEquals("13", calc.output)
        calc.press("equals 10 equals")
        assertEquals("23", calc.output)
    }

    @Test
    fun solveFindsX() {
        val linear = Calculator().press("2 alpha rparen plus 3 alpha calc 11 shift calc equals")
        assertEquals("X=4", linear.output)
        val square = Calculator().press("alpha rparen pow2 minus 9 shift calc 1 equals")
        assertEquals("X=3", square.output)
        val none = Calculator().press("alpha rparen pow2 plus 1 shift calc equals")
        assertTrue(none.input.startsWith("Can't Solve"))
    }

    @Test
    fun percentAndSciMode() {
        assertResult("20", "200 x 10 shift lparen")
        val context = CalculatorContext(roundingMode = "Sci_3")
        val list = EquationListHandler(context)
        val editor = context.activeHandler as EquationInputHandler
        "1 2 3 4 5".split(" ").forEach { editor.handle("key_$it") }
        editor.handle("key_equals")
        assertEquals("1.23×⒑^4", PlainText.of(list.displayOutput))
    }

    @Test
    fun digitGroups() {
        assertEquals("1,234,567.891", DigitGroups.apply("1234567.891", DigitGroups.THOUSAND, false))
        assertEquals("12,34,567", DigitGroups.apply("1234567", DigitGroups.LAKH, false))
        assertEquals("123", DigitGroups.apply("123", DigitGroups.LAKH, false))
    }

    @Test
    fun historyFileRoundTrip() {
        val file = File.createTempFile("history", ".json").apply { delete() }
        val store = HistoryStore(file)
        store.add(HistoryEntry(listOf("key_1", "key_plus", "key_1"), "1+1", "2", 5L))
        store.add(HistoryEntry(listOf("key_9"), "9", null, 6L))
        store.add(HistoryEntry(listOf("key_9"), "9", null, 7L))
        store.updateSession(SessionState(mapOf("A" to 7.0), 2.0, listOf("key_9")))
        store.write(store.snapshot())

        val read = HistoryStore(file)
        assertEquals(2, read.entries.size)
        assertEquals(7L, read.entries[0].time)
        assertTrue(read.entries[1].solved)
        assertEquals(7.0, read.session.memory.getValue("A"), 0.0)
        assertEquals(listOf("key_9"), read.session.draft)
        file.delete()
    }

    @Test
    fun studentTools() {
        val s = Statistics.summarize(Statistics.parseValues("2, 4, 4, 4, 5, 5, 7, 9")!!)!!
        assertEquals(5.0, s.mean, 1e-12)
        assertEquals(2.0, s.populationDeviation, 1e-12)
        assertEquals(listOf(4.0), s.modes)
        assertEquals(2.0, Statistics.regression(listOf(1.0, 2.0, 3.0), listOf(3.0, 5.0, 7.0))!!.b, 1e-12)
        assertEquals("1010", BaseN.convert("10", 10, 2))
        assertEquals("5.75", BaseN.convert("101.11", 2, 10))
        assertEquals("FF", BaseN.convert("255", 10, 16))
        assertEquals("1111 1011", BaseN.twosComplement(-5)!!.second)
        val m = Matrix(2, 2, doubleArrayOf(4.0, 7.0, 2.0, 6.0))
        assertEquals(10.0, m.determinant()!!, 1e-12)
        assertEquals(0.6, m.inverse()!![0, 0], 1e-12)
        assertNull(Matrix(2, 2, doubleArrayOf(1.0, 2.0, 2.0, 4.0)).inverse())
    }

    @Test
    fun complexModeStillWorks() {
        val calc = Calculator(mode = "CMPLX").press("sqrt neg 4 equals")
        assertEquals("2i", calc.output)
        assertTrue(calc.list.results.last() is MathValue.Cx)
    }

    @Test
    fun constantListOpensOnceAndAcceptsAPick() {
        val calc = Calculator()
        var opened = 0
        calc.context.onOpenTool = { opened++ }
        calc.press("shift 7")
        calc.press("0")
        assertEquals(1, opened)
        calc.press("1")
        assertEquals("mP", calc.input)
    }

    @Test
    fun unfinishedLinesAreSyntaxErrors() {
        assertSyntaxError("sin")
        assertSyntaxError("5 plus")
        assertSyntaxError("lparen")
        assertSyntaxError("2 x lparen")
        // EQN calls the parser directly, so it must not overflow either.
        val calc = Calculator(mode = "EQN")
        calc.context.activeHandler = com.my.calculator.core.input.EqnHandler(calc.context)
        calc.press("cos equals")
        assertTrue(calc.input, calc.input.contains("ERR"))
    }
}
