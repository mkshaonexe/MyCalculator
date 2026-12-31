package com.my.calculator.core.input

import com.my.calculator.core.format.EqnFormatter
import com.my.calculator.core.model.TreeBuilder
import com.my.calculator.core.solver.Equation
import com.my.calculator.core.solver.EquationSolver
import com.my.calculator.core.solver.SolveResult
import com.my.calculator.core.solver.UNKNOWN_NAMES

/**
 * EQN mode: the user types an equation as written on paper and presses =. With as many unknown
 * letters as equations the answers are shown, otherwise the next equation is asked for.
 */
class EqnHandler(
    private val context: CalculatorContext
) : InputHandler(), ExpressionEditor {

    override var inputCodeHistory: MutableList<String> = mutableListOf()

    private class Entry(val history: List<String>, val equation: Equation)

    /** Equations of the system that have been entered before the one being typed. */
    private val entered = mutableListOf<Entry>()

    /** The last typed equation while its outcome is on screen. */
    private var submitted: Entry? = null
    private var result: SolveResult? = null
    private var page = 0
    private var decimal = false

    init {
        updateDisplay(true)
    }

    override fun handle(inputCode: String) {
        if (inputCode == "key_shift" || inputCode == "key_alpha") {
            context.toggleMode(inputCode.removePrefix("key_"))
            return
        }

        val mapped: String? = when {
            // "=" is the red label above CALC; the key needs no ALPHA here.
            inputCode == "key_calc" && context.modes["shift"] != true -> EQUALS_SIGN
            context.modes["shift"] == true -> SHIFT_MAP[inputCode]
            context.modes["alpha"] == true -> ALPHA_MAP[inputCode]
            else -> inputCode
        }
        context.toggleMode("none")

        when (mapped) {
            null -> Unit
            "key_on" -> context.onReloadApp?.invoke()
            "key_off" -> turnOff()
            "key_ac" -> reset()
            "key_mode" -> context.activeHandler = ModeSelectHandler(this, context)
            "key_setup" -> context.activeHandler = SetupSelectHandler(this, context)
            "key_CONST" -> context.activeHandler = ConstSelectHandler(this, context)
            "key_hyp" -> context.activeHandler = HypSelectHandler(this, context)
            else -> if (result == null) edit(mapped) else afterResult(mapped)
        }
    }

    private fun edit(code: String) {
        when {
            code == "key_equals" -> solve()
            code == "key_del" && isBlankInput() && entered.isNotEmpty() -> {
                // Nothing left to delete here, so go back to the previous equation.
                inputCodeHistory = entered.removeAt(entered.lastIndex).history.toMutableList()
                updateDisplay(true)
            }
            code in UNUSED_KEYS || code.startsWith("key_STO") -> Unit
            else -> {
                inputCodeHistory.add(code)
                updateDisplay(true)
            }
        }
    }

    private fun afterResult(code: String) {
        val solved = result as? SolveResult.Solved
        val pageCount = solved?.let { pages(it).size } ?: 1
        when {
            code == "key_dir1" -> show(minOf(page + 1, pageCount - 1))
            code == "key_dir3" -> show(maxOf(page - 1, 0))
            code == "key_dir0" || code == "key_dir2" || code == "key_del" -> backToEditing()
            code == "key_SD" && solved != null -> {
                decimal = !decimal
                show(0)
            }
            code == "key_equals" -> if (page + 1 < pageCount) show(page + 1) else reset()
            code == "key_SD" || code in UNUSED_KEYS || code.startsWith("key_STO") -> Unit
            // A typing key: keep editing after an error, otherwise start the next equation.
            else -> {
                if (result == SolveResult.SyntaxError || result == SolveResult.Unsupported) backToEditing()
                else reset()
                edit(code)
            }
        }
    }

    private fun solve() {
        if (isBlankInput()) return
        val built = build(showCursor = false)
        val sides = built.exprString.split("=")
        val equation = when {
            sides.size == 1 -> Equation(sides[0])
            sides.size == 2 && sides.all { it.isNotBlank() } -> Equation(sides[0], sides[1])
            else -> null
        }
        val outcome =
            if (equation == null) SolveResult.SyntaxError
            else EquationSolver.solve(entered.map { it.equation } + equation)

        if (outcome == SolveResult.NeedMore) {
            entered.add(Entry(inputCodeHistory.toList(), equation!!))
            inputCodeHistory = mutableListOf()
            updateDisplay(true)
            return
        }
        submitted = Entry(inputCodeHistory.toList(), equation ?: Equation(""))
        result = outcome
        decimal = context.preferDecimal
        show(0)
    }

    private fun backToEditing() {
        inputCodeHistory = submitted?.history?.toMutableList() ?: mutableListOf()
        submitted = null
        result = null
        updateDisplay(true)
    }

    private fun reset() {
        entered.clear()
        inputCodeHistory = mutableListOf()
        submitted = null
        result = null
        updateDisplay(true)
    }

    private fun turnOff() {
        if (context.turnOffClose) {
            context.onCloseApp?.invoke()
        } else {
            context.activeHandler = TurnedOffHandler(context)
        }
    }

    private fun build(showCursor: Boolean) = TreeBuilder.build(
        history = inputCodeHistory,
        angleMode = context.angleMode,
        userLang = context.userLang,
        showCursor = showCursor,
        symbols = UNKNOWN_NAMES
    )

    override fun updateDisplay(showCursor: Boolean) {
        inputScale = 1f
        displayInput = build(showCursor).displayString
        displayOutput = "EQN&nbsp;${entered.size + 1}"
    }

    private fun pages(solved: SolveResult.Solved) =
        EqnFormatter.pages(solved.answers, decimal, context.userLang, context.roundingMode)

    private fun show(newPage: Int) {
        page = newPage
        displayOutput = ""
        inputScale = ANSWER_SCALE
        displayInput = when (val outcome = result) {
            is SolveResult.Solved -> {
                val pages = pages(outcome)
                if (pages.size > 1) {
                    val arrow = if (page + 1 < pages.size) "▼" else "▲"
                    displayOutput = "$arrow&nbsp;${page + 1}/${pages.size}"
                }
                pages[page].joinToString(EqnFormatter.LINE_BREAK)
            }
            SolveResult.NoSolution -> "No solution"
            SolveResult.InfiniteSolutions -> "Infinite${EqnFormatter.LINE_BREAK}solutions"
            SolveResult.Unsupported -> "Can't solve${EqnFormatter.LINE_BREAK}this type"
            SolveResult.SyntaxError -> "Syntax ERROR"
            SolveResult.NeedMore, null -> ""
        }
    }

    private fun isBlankInput(): Boolean = build(showCursor = false).displayString == "\u00A0"

    private companion object {
        const val EQUALS_SIGN = "key_eq_sign"
        /** Lets three answer lines fit on the LCD. */
        const val ANSWER_SCALE = 0.82f
        /** Keys that belong to other modes: memory, answers, calculus and result formats. */
        val UNUSED_KEYS = setOf(
            "key_SD", "key_M_plus", "key_M_minus", "key_rcl", "key_Ans", "key_eng", "key_back",
            "key_integ", "key_deriv", "key_i", "key_solve", "key_approx", "key_pol", "key_rec", "key_sep",
            "key_ran"
        )
    }
}
