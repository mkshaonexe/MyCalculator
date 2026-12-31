package com.my.calculator.qa

import com.my.calculator.core.input.CalculatorContext
import com.my.calculator.core.input.EqnHandler
import com.my.calculator.core.input.EquationListHandler
import com.my.calculator.generated.KEY_AREAS
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

/** Presses keys at random: whatever a student does, the app must not crash. */
class RandomKeysTest {

    private val keys = KEY_AREAS.map { it.code }

    /** Keys that matter are pressed more often, so that lines get solved and menus entered. */
    private val weighted = keys + List(6) { "key_equals" } + List(4) { "key_shift" } +
        List(3) { "key_alpha" } + List(3) { "key_dir2" } + List(2) { "key_dir0" } + List(8) { "key_1" }

    private fun run(seed: Int, mode: String) {
        val random = Random(seed)
        val context = CalculatorContext(calcMode = mode, angleMode = listOf("Deg", "Rad", "Gra")[seed % 3])
        var list = EquationListHandler(context)
        fun reset() {
            list = EquationListHandler(context)
            if (mode == "EQN") context.activeHandler = EqnHandler(context)
        }
        reset()
        context.onReloadApp = { reset() }
        val pressed = mutableListOf<String>()
        try {
            repeat(60) {
                val key = weighted[random.nextInt(weighted.size)]
                pressed.add(key.removePrefix("key_"))
                (context.activeHandler ?: list).handle(key)
            }
        } catch (e: Throwable) {
            fail("seed=$seed mode=$mode ${e.javaClass.simpleName} ${e.message} after ${pressed.joinToString(" ")}")
        }
    }

    @Test
    fun randomKeysNeverCrash() {
        for (seed in 0 until 6000) run(seed, listOf("COMP", "COMP", "COMP", "CMPLX", "EQN", "COMP")[seed % 6])
    }
}
