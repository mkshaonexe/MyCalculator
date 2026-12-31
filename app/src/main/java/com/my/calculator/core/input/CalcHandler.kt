package com.my.calculator.core.input

import com.my.calculator.core.format.NumberFormatter
import com.my.calculator.core.math.CalcMode
import com.my.calculator.core.math.ErrorKind
import com.my.calculator.core.math.EvalResult
import com.my.calculator.core.math.MathEngine
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.model.TreeBuilder
import com.my.calculator.core.solver.NewtonSolver

/**
 * CALC asks for the value of every letter in a formula and works it out; SOLVE (SHIFT CALC)
 * finds the letter X, or the first letter, that makes the equation true.
 */
class CalcHandler(
    private val parent: EquationListHandler,
    private val context: CalculatorContext,
    private val formula: List<String>,
    private val solving: Boolean
) : InputHandler(), ExpressionEditor {

    private val letters: List<String> = formula
        .filter { it.startsWith("key_uservar_") }
        .map { it.removePrefix("key_uservar_") }
        .distinct()

    private val unknown: String? =
        if (!solving) null else letters.firstOrNull { it == "X" } ?: letters.firstOrNull()

    /** Letters that are asked for; SOLVE asks the unknown last, as its starting value. */
    private val asked: List<String> =
        if (unknown == null) letters else letters.filter { it != unknown } + unknown

    private var index = 0
    private var finished = false
    private var failed = false

    /** The value being typed for the current letter. */
    override val inputCodeHistory: MutableList<String> = mutableListOf()

    fun start() {
        context.activeHandler = this
        if (solving && unknown == null) showError(ErrorKind.SYNTAX)
        else if (asked.isEmpty()) finish()
        else updateDisplay(true)
    }

    override fun handle(inputCode: String) {
        if (inputCode == "key_shift" || inputCode == "key_alpha") {
            context.toggleMode(inputCode.removePrefix("key_"))
            return
        }
        val code = when {
            context.modes["shift"] == true -> SHIFT_MAP[inputCode]
            context.modes["alpha"] == true -> ALPHA_MAP[inputCode]
            else -> inputCode
        }
        context.toggleMode("none")

        when {
            code == null -> Unit
            code == "key_on" -> context.onReloadApp?.invoke()
            // AC ends CALC with an empty line; ◀ ▶ go back to the formula.
            code == "key_ac" -> parent.edit(mutableListOf()).updateDisplay(true)
            code == "key_mode" || code == "key_dir0" || code == "key_dir2" -> leave()
            failed -> Unit
            finished -> if (code == "key_equals") restart()
            code == "key_equals" || code == "key_approx" -> accept()
            // Menus, memory and result keys do not belong in a value.
            code in NOT_A_VALUE || code.startsWith("key_STO") -> Unit
            code == "key_del" -> {
                inputCodeHistory.removeLastOrNull()
                updateDisplay(true)
            }
            else -> {
                inputCodeHistory.add(code)
                updateDisplay(true)
            }
        }
    }

    private fun leave() {
        parent.edit(formula.toMutableList()).updateDisplay(true)
    }

    private fun restart() {
        index = 0
        finished = false
        inputCodeHistory.clear()
        if (asked.isEmpty()) finish() else updateDisplay(true)
    }

    private fun accept() {
        val typed = build(inputCodeHistory, emptySet(), false)
        if (typed.displayString != BLANK) {
            val value = MathEngine.evaluate(typed.exprString, calcMode = mode())
            if (value !is EvalResult.Success) {
                showError((value as EvalResult.Error).kind)
                return
            }
            parent.userVars[asked[index]] = value.value
        }
        inputCodeHistory.clear()
        index++
        if (index < asked.size) updateDisplay(true) else finish()
    }

    override fun updateDisplay(showCursor: Boolean) {
        val name = asked[index]
        val typed = build(inputCodeHistory, emptySet(), showCursor).displayString
        val current = parent.userVars[name] ?: MathValue.Real(0.0)
        // For SOLVE the unknown's own value is only where the search begins.
        val prompt = if (name == unknown) "Guess $name?" else "$name?"
        displayInput = "$prompt<br>$typed"
        displayOutput = if (inputCodeHistory.isEmpty()) format(current) else ""
    }

    private fun finish() {
        finished = true
        val built = build(formula, letters.toSet(), false)
        val sides = built.exprString.split("=")
        val scope = letters.associateWith { parent.userVars[it] ?: MathValue.Real(0.0) }
        if (sides.size > 2) {
            showError(ErrorKind.SYNTAX)
            return
        }
        if (solving) solve(sides, scope, built.displayString) else calculate(sides, scope, built.displayString)
    }

    private fun calculate(sides: List<String>, scope: Map<String, MathValue>, shown: String) {
        // "Y = 2X + 1" works out the right side and keeps it in Y.
        val target = if (sides.size == 2) {
            letters.firstOrNull { sides[0].trim() == "($it)" } ?: return showError(ErrorKind.SYNTAX)
        } else null
        when (val result = MathEngine.evaluate(sides.last(), scope = scope, calcMode = mode())) {
            is EvalResult.Error -> showError(result.kind)
            is EvalResult.Success -> {
                if (target != null) parent.userVars[target] = result.value
                done(shown, format(result.value), result.value)
            }
        }
    }

    private fun solve(sides: List<String>, scope: Map<String, MathValue>, shown: String) {
        val name = unknown ?: return showError(ErrorKind.SYNTAX)
        val expression = if (sides.size == 2) "(${sides[0]})-(${sides[1]})" else sides[0]
        val start = (scope[name] as? MathValue.Real)?.value ?: 0.0
        val root = NewtonSolver.solve(start) { x ->
            val result = MathEngine.evaluate(expression, scope = scope + (name to MathValue.Real(x)))
            ((result as? EvalResult.Success)?.value as? MathValue.Real)?.value
        }
        if (root == null) {
            failed = true
            displayInput = "Can't Solve<br>AC : Cancel"
            displayOutput = ""
            return
        }
        parent.userVars[name] = MathValue.Real(root.x)
        done(shown, "$name=" + format(MathValue.Real(root.x)), MathValue.Real(root.x))
        displayInput = "$shown<br>L−R = " + format(MathValue.Real(root.residual))
    }

    private fun done(shown: String, output: String, value: MathValue) {
        displayInput = shown
        displayOutput = output
        parent.remember(value)
        context.onRecord?.invoke(formula, shown, output)
    }

    private fun showError(kind: ErrorKind) {
        finished = true
        failed = true
        displayInput = "${kind.label}<br>AC : Cancel"
        displayOutput = ""
    }

    private fun format(value: MathValue): String = NumberFormatter.formatNumber(
        value = value,
        formatAs = if (context.preferDecimal || solving) "decimal" else "fraction",
        userLang = context.userLang,
        roundingMode = context.roundingMode
    )

    private fun mode() = if (context.calcMode == "CMPLX") CalcMode.CMPLX else CalcMode.COMP

    private fun build(keys: List<String>, symbols: Set<String>, showCursor: Boolean) = TreeBuilder.build(
        history = keys,
        angleMode = context.angleMode,
        userLang = context.userLang,
        userVars = parent.userVars,
        lastResult = parent.ans,
        showCursor = showCursor,
        symbols = symbols
    )

    private companion object {
        const val BLANK = "\u00A0"
        val NOT_A_VALUE = setOf(
            "key_CONST", "key_hyp", "key_setup", "key_off", "key_rcl", "key_calc", "key_solve", "key_eng",
            "key_back", "key_SD", "key_M_plus", "key_M_minus", "key_eq_sign", "key_integ", "key_deriv"
        )
    }
}
