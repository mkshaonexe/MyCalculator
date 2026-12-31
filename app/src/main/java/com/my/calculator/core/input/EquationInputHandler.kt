package com.my.calculator.core.input

import com.my.calculator.core.format.NumberFormatter
import com.my.calculator.core.math.CalcMode
import com.my.calculator.core.math.ErrorKind
import com.my.calculator.core.math.EvalResult
import com.my.calculator.core.math.MathEngine
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.model.TreeBuildResult
import com.my.calculator.core.model.TreeBuilder
import kotlin.math.atan2
import kotlin.math.hypot

open class EquationInputHandler(
    val parentHandler: EquationListHandler,
    val context: CalculatorContext
) : InputHandler(), ExpressionEditor {

    override var inputCodeHistory: MutableList<String> = mutableListOf()

    /** Set while "Math ERROR" or "Syntax ERROR" is on the screen. */
    var error: ErrorKind? = null
        private set

    private var approximate = false

    /** True when nothing is visible on the line. */
    fun isBlank(): Boolean = build(showCursor = false).displayString == "\u00A0"

    override fun handle(inputCode: String) {
        if (inputCode == "key_shift") {
            context.toggleMode("shift")
            refresh()
            return
        }
        if (inputCode == "key_alpha") {
            context.toggleMode("alpha")
            refresh()
            return
        }

        var mappedCode: String? = inputCode
        when {
            context.modes["shift"] == true -> {
                context.toggleMode("none")
                mappedCode = SHIFT_MAP[inputCode]
                if (mappedCode == "key_STO") {
                    context.toggleMode("STO")
                    refresh()
                    return
                }
            }
            context.modes["alpha"] == true -> {
                context.toggleMode("none")
                mappedCode = ALPHA_MAP[inputCode]
            }
            context.modes["STO"] == true -> {
                context.toggleMode("none")
                mappedCode = STO_MAP[inputCode]
            }
            context.modes["RCL"] == true -> {
                context.toggleMode("none")
                val name = STO_MAP[inputCode]?.removePrefix("key_STO_")
                if (name != null) {
                    // RCL on an empty line shows the memory; inside a line it types its name.
                    val show = isBlank()
                    inputCodeHistory.add("key_uservar_$name")
                    if (show) inputCodeHistory.add("key_equals")
                    updateDisplay(true)
                    return
                }
            }
        }

        if (mappedCode == null) {
            refresh()
            return
        }

        if (error != null) {
            // Only ◀ ▶ (go back to the line), AC, ON and the menus do anything on the error screen.
            when (mappedCode) {
                "key_dir0", "key_dir2" -> {
                    error = null
                    updateDisplay(true)
                    return
                }
                "key_ac", "key_on", "key_off", "key_mode", "key_setup" -> error = null
                else -> return
            }
        }

        when (mappedCode) {
            "key_rcl" -> {
                context.toggleMode("RCL")
                updateDisplay(true)
                return
            }
            "key_calc", "key_solve" -> {
                if (!isBlank()) {
                    CalcHandler(parentHandler, context, inputCodeHistory.toList(), mappedCode == "key_solve").start()
                }
                return
            }
            "key_dir3" -> if (isBlank() && parentHandler.replayLast()) return
            "key_ac" -> if (!isBlank()) {
                context.onRecord?.invoke(inputCodeHistory.toList(), build(showCursor = false).displayString, null)
            }
        }

        approximate = mappedCode == "key_approx"
        inputCodeHistory.add(if (approximate) "key_equals" else mappedCode)

        val lastCode = inputCodeHistory.lastOrNull()
        if (lastCode in listOf(
            "key_STO_A", "key_STO_B", "key_STO_C", "key_STO_D", "key_STO_E", "key_STO_F",
            "key_STO_X", "key_STO_Y", "key_STO_M", "key_M_plus", "key_M_minus"
        )) {
            inputCodeHistory.add(inputCodeHistory.size - 1, "end")
            inputCodeHistory.add("key_equals")
        }

        val finalLastCode = inputCodeHistory.lastOrNull()
        when (finalLastCode) {
            "key_ac" -> {
                inputCodeHistory.clear()
                context.toggleMode("none")
            }
            "key_CONST" -> {
                inputCodeHistory.removeLastOrNull()
                val h = ConstSelectHandler(this, context)
                context.activeHandler = h
                h.updateDisplay()
                return
            }
            "key_hyp" -> {
                inputCodeHistory.removeLastOrNull()
                val h = HypSelectHandler(this, context)
                context.activeHandler = h
                h.updateDisplay()
                return
            }
            "key_mode" -> {
                inputCodeHistory.removeLastOrNull()
                val h = ModeSelectHandler(this, context)
                context.activeHandler = h
                h.updateDisplay()
                return
            }
            "key_setup" -> {
                inputCodeHistory.removeLastOrNull()
                val h = SetupSelectHandler(this, context)
                context.activeHandler = h
                h.updateDisplay()
                return
            }
            "key_off" -> {
                inputCodeHistory.removeLastOrNull()
                if (context.turnOffClose) {
                    context.onCloseApp?.invoke()
                } else {
                    val h = TurnedOffHandler(context)
                    context.activeHandler = h
                    h.updateDisplay()
                }
                return
            }
        }

        updateDisplay(true)
    }

    /** Redraws without evaluating; the error screen stays as it is. */
    private fun refresh() {
        if (error == null) updateDisplay(true)
    }

    private fun build(showCursor: Boolean): TreeBuildResult = TreeBuilder.build(
        history = inputCodeHistory,
        angleMode = context.angleMode,
        userLang = context.userLang,
        userVars = parentHandler.userVars,
        lastResult = parentHandler.ans,
        showCursor = showCursor
    )

    override fun updateDisplay(showCursor: Boolean) {
        error = null
        val treeRes = build(showCursor)

        if (!treeRes.calcOutput) {
            displayInput = treeRes.displayString
            displayOutput = ""
            return
        }

        val noCursorRes = build(showCursor = false)
        val expr = noCursorRes.exprString
        val xVal = parentHandler.userVars["X"] ?: MathValue.Real(0.0)
        val mode = if (context.calcMode == "CMPLX") CalcMode.CMPLX else CalcMode.COMP

        val eval = MathEngine.evaluate(
            exprString = expr,
            scope = mapOf("X" to xVal),
            calcMode = mode
        )

        when (eval) {
            is EvalResult.Error -> {
                inputCodeHistory.removeLastOrNull()
                error = eval.kind
                displayInput = "<span class='frac_top'>${eval.kind.label}<br><br>AC&nbsp;: Cancel<br>◀▶ : Goto</span>"
                displayOutput = ""
            }
            is EvalResult.Success -> {
                val resVal = eval.value
                val sto = treeRes.stoNode
                if (sto != null) {
                    val varName = sto.varName ?: "M"
                    if (varName == "M" && inputCodeHistory.any { it == "key_M_plus" || it == "key_M_minus" }) {
                        val currentM = (parentHandler.userVars["M"] as? MathValue.Real)?.value ?: 0.0
                        val addVal = (resVal as? MathValue.Real)?.value ?: 0.0
                        parentHandler.userVars["M"] = MathValue.Real(currentM + sto.sign * addVal)
                    } else {
                        parentHandler.userVars[varName] = resVal
                    }
                }

                context.activeHandler = parentHandler
                val coordinates = coordinates(expr)
                val format = when {
                    // A random number reads as 0.565, not as 113/200.
                    approximate || "key_ran" in inputCodeHistory -> "decimal"
                    isDegreesMinutesSeconds() && resVal is MathValue.Real -> "sexagesimal"
                    context.preferDecimal -> "decimal"
                    else -> "fraction"
                }
                parentHandler.record(inputCodeHistory.toList(), noCursorRes.displayString, resVal, format, coordinates)
            }
        }
    }

    /** A line of degrees° minutes° seconds° that is only added, subtracted or scaled. */
    private fun isDegreesMinutesSeconds(): Boolean =
        "key_deg" in inputCodeHistory && inputCodeHistory.all { it in SEXAGESIMAL_KEYS || it.matches(DIGIT_KEY) }

    /** Pol( and Rec( written on their own show both values and keep them in X and Y. */
    private fun coordinates(expr: String): String? {
        val match = COORDINATES.matchEntire(expr) ?: return null
        val name = match.groupValues[1]
        val body = match.groupValues[2].removeSuffix(")")
        var depth = 0
        var comma = -1
        body.forEachIndexed { i, c ->
            when (c) {
                '(', '[' -> depth++
                ')', ']' -> depth--
                ',' -> if (depth == 0) comma = i
            }
        }
        if (comma < 0 || depth != 0) return null
        fun value(text: String) =
            ((MathEngine.evaluate(text) as? EvalResult.Success)?.value as? MathValue.Real)?.value
        val a = value(body.substring(0, comma)) ?: return null
        val b = value(body.substring(comma + 1)) ?: return null

        val halfTurn = when (context.angleMode) {
            "Deg" -> 180.0
            "Gra" -> 200.0
            else -> Math.PI
        }
        val polar = name.startsWith("pol")
        val x: Double
        val y: Double
        if (polar) {
            x = hypot(a, b)
            y = atan2(b, a) * halfTurn / Math.PI
        } else {
            val angle = b * Math.PI / halfTurn
            x = a * kotlin.math.cos(angle)
            y = a * kotlin.math.sin(angle)
        }
        parentHandler.userVars["X"] = MathValue.Real(x)
        parentHandler.userVars["Y"] = MathValue.Real(y)
        fun show(v: Double) = NumberFormatter.formatDouble(
            if (kotlin.math.abs(v) < 1e-12) 0.0 else v, "decimal", context.userLang, context.roundingMode
        )
        val (first, second) = if (polar) "r" to "θ" else "X" to "Y"
        return "$first=${show(x)}<br>$second=${show(y)}"
    }

    private companion object {
        val SEXAGESIMAL_KEYS = setOf(
            "key_deg", "key_comma", "key_plus", "key_minus", "key_neg", "key_x", "key_div", "key_equals",
            "key_del", "key_dir0", "key_dir2", "end", "pos1", "key_Ans"
        )
        val DIGIT_KEY = Regex("key_[0-9]")
        val COORDINATES = Regex("""(pold|polg|pol|recd|recg|rec)\((.*)""")
    }
}
