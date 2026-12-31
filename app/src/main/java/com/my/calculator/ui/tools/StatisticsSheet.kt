package com.my.calculator.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.my.calculator.core.tools.Statistics

@Composable
fun StatisticsSheet(tools: ToolContext, onDismiss: () -> Unit) {
    var two by rememberSaveable { mutableStateOf(false) }
    var x by rememberSaveable { mutableStateOf("") }
    var y by rememberSaveable { mutableStateOf("") }

    ToolDialog("Statistics (STAT)", onDismiss) {
        ChipRow {
            Chip("1 variable", !two) { two = false }
            Chip("2 variables (y = a + bx)", two) { two = true }
        }
        Field(x, { x = it }, if (two) "x values" else "Values", lines = 2)
        if (two) Field(y, { y = it }, "y values", lines = 2)
        Note("Separate values with a space or comma. 5x3 means the value 5 three times.")

        val xs = Statistics.parseValues(x)
        val ys = Statistics.parseValues(y)
        val show = tools::show
        val text = when {
            xs == null || (two && ys == null) -> "Check the values."
            two -> Statistics.regression(xs, ys!!)?.let { r ->
                "n = ${r.n}\na = ${show(r.a)}\nb = ${show(r.b)}\nr = ${r.r?.let(show) ?: "—"}\n" +
                    "y = ${show(r.a)} + ${show(r.b)}x"
            } ?: if (x.isBlank() && y.isBlank()) "" else "Enter the same number of x and y values (at least 2)."
            else -> Statistics.summarize(xs)?.let { s ->
                "n = ${s.n}\nΣx = ${show(s.sum)}\nΣx² = ${show(s.sumOfSquares)}\n" +
                    "Mean x̄ = ${show(s.mean)}\nMedian = ${show(s.median)}\n" +
                    "Mode = ${if (s.modes.isEmpty()) "none" else s.modes.joinToString(", ") { show(it) }}\n" +
                    "Min = ${show(s.min)}   Max = ${show(s.max)}\n" +
                    "σx = ${show(s.populationDeviation)}\nsx = ${s.sampleDeviation?.let(show) ?: "—"}\n" +
                    "Variance σ² = ${show(s.populationDeviation * s.populationDeviation)}"
            } ?: ""
        }
        ResultCard(text)
    }
}
