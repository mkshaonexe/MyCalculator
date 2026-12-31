package com.my.calculator.core.input

import com.my.calculator.core.format.NumberFormatter
import com.my.calculator.core.math.MathValue
import kotlin.math.max
import kotlin.math.min

/** Owns the solved lines (for ▲ ▼ replay), the memories and Ans. */
class EquationListHandler(
    val context: CalculatorContext
) : InputHandler() {

    val equations: MutableList<EquationInputHandler> = mutableListOf()
    val inputStrings: MutableList<String> = mutableListOf()
    val results: MutableList<MathValue> = mutableListOf()
    val userVars: MutableMap<String, MathValue> = mutableMapOf("M" to MathValue.Real(0.0))
    var displayEquationIndex: Int = 0
    var formatAs: String = defaultFormat()
    /** The value of the Ans key; it survives AC, mode changes and turning off. */
    var ans: MathValue? = null

    private class Line(val keys: List<String>, val output: String?, val format: String)

    private val lines = mutableListOf<Line>()

    init {
        equations.add(newEditor())
        context.activeHandler = equations[0]
    }

    private fun defaultFormat() = if (context.preferDecimal) "decimal" else "fraction"

    private fun newEditor(): EquationInputHandler =
        if (context.calcMode == "CMPLX") ComplexEquationHandler(this, context)
        else EquationInputHandler(this, context)

    /** Makes a fresh line with these keys the active screen. */
    fun edit(keys: MutableList<String>): EquationInputHandler {
        val editor = newEditor()
        editor.inputCodeHistory = keys
        context.activeHandler = editor
        return editor
    }

    fun remember(value: MathValue) {
        ans = value
    }

    /** Stores a solved line. [output] replaces the formatted value, for Pol( and Rec(. */
    fun record(keys: List<String>, display: String, value: MathValue, format: String, output: String? = null) {
        inputStrings.add(display)
        results.add(value)
        lines.add(Line(keys.filter { it != "key_equals" }, output, format))
        if (lines.size > MAX_LINES) {
            inputStrings.removeAt(0)
            results.removeAt(0)
            lines.removeAt(0)
        }
        ans = value
        displayEquationIndex = results.lastIndex
        formatAs = format
        updateDisplay(false)
        context.onRecord?.invoke(lines.last().keys, display, displayOutput)
    }

    /** ▲ on an empty line brings back the last solved one. */
    fun replayLast(): Boolean {
        if (results.isEmpty()) return false
        show(results.lastIndex)
        context.activeHandler = this
        return true
    }

    private fun show(index: Int) {
        displayEquationIndex = index
        formatAs = lines[index].format
        updateDisplay(false)
    }

    private fun currentKeys(): MutableList<String> =
        lines.getOrNull(displayEquationIndex)?.keys?.toMutableList() ?: mutableListOf()

    override fun handle(inputCode: String) {
        var mappedCode = inputCode
        when {
            context.modes["shift"] == true -> {
                context.toggleMode("none")
                mappedCode = SHIFT_MAP[inputCode] ?: inputCode
            }
            context.modes["alpha"] == true -> {
                context.toggleMode("none")
                mappedCode = ALPHA_MAP[inputCode] ?: inputCode
            }
            context.modes["STO"] == true -> {
                context.toggleMode("none")
                mappedCode = STO_MAP[inputCode] ?: inputCode
            }
            context.modes["RCL"] == true -> {
                context.toggleMode("none")
                val name = STO_MAP[inputCode]?.removePrefix("key_STO_")
                if (name != null) {
                    val editor = edit(mutableListOf("key_uservar_$name"))
                    editor.handle("key_equals")
                    return
                }
            }
        }

        when (mappedCode) {
            "key_equals", "key_approx" -> edit(currentKeys()).handle(mappedCode)
            "key_dir0" -> edit(currentKeys()).handle("end")
            "key_dir2" -> edit(currentKeys()).handle("pos1")
            "key_calc" -> CalcHandler(this, context, currentKeys(), solving = false).start()
            "key_solve" -> CalcHandler(this, context, currentKeys(), solving = true).start()
            "key_SD" -> {
                formatAs = if (formatAs == "fraction") "decimal" else "fraction"
                updateDisplay(false)
            }
            "key_deg" -> {
                formatAs = if (formatAs == "sexagesimal") "decimal" else "sexagesimal"
                updateDisplay(false)
            }
            "key_eng", "key_back" -> {
                if (formatAs.startsWith("eng")) {
                    val currentLevel = formatAs.substring(3).toIntOrNull() ?: 4
                    val dir = if (mappedCode == "key_back") -1 else 1
                    val newLevel = (currentLevel + dir).coerceIn(1, 9)
                    formatAs = "eng$newLevel"
                } else {
                    formatAs = "eng4"
                }
                updateDisplay(false)
            }
            "key_dir1" -> {
                if (results.isNotEmpty()) show(min(displayEquationIndex + 1, results.lastIndex))
            }
            "key_dir3" -> {
                if (results.isNotEmpty()) show(max(displayEquationIndex - 1, 0))
            }
            "key_shift" -> context.toggleMode("shift")
            "key_alpha" -> context.toggleMode("alpha")
            "key_STO" -> context.toggleMode("STO")
            "key_rcl" -> context.toggleMode("RCL")
            else -> {
                val editor = edit(mutableListOf())
                // These continue from the last answer, e.g. "+ 5" means "Ans + 5".
                if (mappedCode in CONTINUES_FROM_ANS || mappedCode.startsWith("key_STO_")) {
                    editor.handle("key_Ans")
                }
                editor.handle(mappedCode)
            }
        }
    }

    fun updateDisplay(showCursor: Boolean = false) {
        if (displayEquationIndex in inputStrings.indices) {
            displayInput = inputStrings[displayEquationIndex]
            displayOutput = lines[displayEquationIndex].output ?: NumberFormatter.formatNumber(
                value = results[displayEquationIndex],
                formatAs = formatAs,
                userLang = context.userLang,
                roundingMode = context.roundingMode
            )
        }
    }

    private companion object {
        const val MAX_LINES = 100
        val CONTINUES_FROM_ANS = setOf(
            "key_plus", "key_minus", "key_div", "key_x", "key_nCr", "key_nPr", "key_pow2", "key_pow3",
            "key_pow_minus1", "key_pown", "key_faculty", "key_M_plus", "key_M_minus"
        )
    }
}
