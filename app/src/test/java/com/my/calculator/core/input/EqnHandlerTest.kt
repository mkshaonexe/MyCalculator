package com.my.calculator.core.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EqnHandlerTest {

    private val context = CalculatorContext(calcMode = "EQN")
    private val handler = EqnHandler(context).also { context.activeHandler = it }

    private fun press(vararg keys: String) = keys.forEach { context.activeHandler!!.handle(it) }

    private val x = arrayOf("key_alpha", "key_rparen")
    private val y = arrayOf("key_alpha", "key_SD")

    private fun screen() = handler.displayInput.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    @Test
    fun quadraticShowsBothRoots() {
        press(*x, "key_pow2", "key_minus", "key_1", "key_equals")
        assertEquals("X 1 =-1 X 2 =1", screen())
    }

    @Test
    fun calcKeyTypesEqualsSign() {
        press("key_2", *x, "key_calc", "key_7", "key_equals")
        assertEquals("X=7/2", screen())
        press("key_SD")
        assertEquals("X=3.5", screen())
    }

    @Test
    fun systemAsksForTheSecondEquation() {
        press(*x, "key_plus", *y, "key_alpha", "key_calc", "key_5", "key_equals")
        assertTrue(handler.displayOutput.endsWith("2"))
        press(*x, "key_minus", *y, "key_calc", "key_1", "key_equals")
        assertEquals("X=3 Y=2", screen())
    }

    @Test
    fun deleteOnBlankLineReturnsToPreviousEquation() {
        press(*x, "key_plus", *y, "key_equals")
        press("key_1", "key_del", "key_del")
        assertTrue(handler.displayOutput.endsWith("1"))
        assertTrue(screen().contains("+"))
    }

    @Test
    fun arrowReturnsToTheEquationAndAcClears() {
        press(*x, "key_minus", "key_4", "key_equals")
        assertEquals("X=4", screen())
        press("key_dir0")
        assertTrue(screen().startsWith("X"))
        press("key_equals", "key_ac")
        assertEquals("", screen().replace("\uE000", "").trim())
    }

    @Test
    fun typingAfterAnAnswerStartsANewEquation() {
        press(*x, "key_minus", "key_4", "key_equals")
        press(*x, "key_minus", "key_9", "key_equals")
        assertEquals("X=9", screen())
    }

    @Test
    fun longAnswerListsArePaged() {
        press(*x, "key_pown", "key_4", "key_dir2", "key_minus", "key_1", "key_equals")
        assertTrue(handler.displayOutput.contains("1/2"))
        press("key_equals")
        assertTrue(handler.displayOutput.contains("2/2"))
        press("key_equals")
        assertTrue(handler.displayOutput.startsWith("EQN"))
    }

    @Test
    fun squareAppliesToTheLetterNotItsCoefficient() {
        press("key_3", *x, "key_pow2", "key_minus", "key_7", *x, "key_plus", "key_2", "key_equals")
        assertEquals("X 1 =1/3 X 2 =2", screen())
    }

    @Test
    fun squareAppliesToTheBracketNotItsCoefficient() {
        press("key_2", "key_lparen", *x, "key_plus", "key_1", "key_rparen", "key_pow2")
        press("key_calc", "key_8", "key_equals")
        assertEquals("X 1 =-3 X 2 =1", screen())
    }

    @Test
    fun coefficientSurvivesHigherAndMultiDigitPowers() {
        press("key_2", *x, "key_pown", "key_3", "key_dir2", "key_minus", "key_1", "key_6", "key_equals")
        assertTrue(screen().startsWith("X 1 =2 "))
        press("key_ac", *x, "key_minus", "key_1", "key_2", "key_pow2", "key_equals")
        assertEquals("X=144", screen())
    }

    @Test
    fun modeMenuOffersEqn() {
        var chosen: String? = null
        context.onSetCalcMode = { chosen = it }
        press("key_mode")
        assertTrue(context.activeHandler!!.displayInput.contains("5:EQN"))
        press("key_5")
        assertEquals("EQN", chosen)
    }
}
