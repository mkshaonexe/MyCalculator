package com.my.calculator.core.tools

/** Rewrites text typed with a phone keyboard (TABLE) into the math engine's syntax. */
object TypedExpression {

    fun prepare(text: String, angleMode: String): String {
        val suffix = when (angleMode) {
            "Deg" -> "d"
            "Gra" -> "g"
            else -> ""
        }
        var expr = text.lowercase()
            .replace("×", "*").replace("÷", "/").replace("−", "-")
            .replace("π", " pi ").replace("√", "sqrt")
        expr = Regex("""(a?)(sin|cos|tan)\(""").replace(expr) { m ->
            val (arc, name) = m.destructured
            "$arc$name$suffix("
        }
        expr = expr.replace("log(", "log10(").replace("ln(", "log(")
        return expr.replace("x", "X")
    }
}
