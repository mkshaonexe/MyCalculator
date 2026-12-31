package com.my.calculator.ui.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.my.calculator.core.math.EvalResult
import com.my.calculator.core.math.MathEngine
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.tools.TypedExpression
import com.my.calculator.core.tools.Units

@Composable
fun TableSheet(tools: ToolContext, onDismiss: () -> Unit) {
    var function by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf("1") }
    var end by rememberSaveable { mutableStateOf("5") }
    var step by rememberSaveable { mutableStateOf("1") }

    ToolDialog("Table  f(x)", onDismiss) {
        Field(function, { function = it }, "f(x) =   for example x^2+3x+2 or sin(x)")
        ChipRow {
            Field(start, { start = it }, "Start", Modifier.weight(1f), KeyboardType.Phone)
            Field(end, { end = it }, "End", Modifier.weight(1f), KeyboardType.Phone)
            Field(step, { step = it }, "Step", Modifier.weight(1f), KeyboardType.Phone)
        }
        val from = tools.number(start)
        val to = tools.number(end)
        val by = tools.number(step)
        val text = when {
            function.isBlank() -> ""
            from == null || to == null || by == null || by == 0.0 -> "Check start, end and step."
            (to - from) / by < 0 || (to - from) / by > 200 -> "The table can have 1 to 200 rows."
            else -> {
                val expr = TypedExpression.prepare(function, tools.angleMode)
                val rows = ((to - from) / by + 1e-9).toInt()
                (0..rows).joinToString("\n") { i ->
                    val x = from + i * by
                    val result = MathEngine.evaluate(expr, scope = mapOf("X" to MathValue.Real(x)))
                    val y = ((result as? EvalResult.Success)?.value as? MathValue.Real)?.value
                    "x = ${tools.show(x)}      f(x) = ${y?.let { tools.show(it) } ?: "ERROR"}"
                }
            }
        }
        ResultCard(text)
    }
}

@Composable
fun UnitsSheet(tools: ToolContext, onDismiss: () -> Unit) {
    var group by rememberSaveable { mutableIntStateOf(0) }
    var from by rememberSaveable { mutableIntStateOf(0) }
    var value by rememberSaveable { mutableStateOf("1") }
    val units = Units.GROUPS[group].second
    val source = units[from.coerceIn(units.indices)]

    ToolDialog("Unit converter", onDismiss) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Units.GROUPS.forEachIndexed { i, (name, _) -> Chip(name, group == i) { group = i; from = 0 } }
        }
        Field(value, { value = it }, "Value in ${source.name}", keyboard = KeyboardType.Phone)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            units.forEachIndexed { i, unit -> Chip(unit.name, from == i) { from = i } }
        }
        val number = tools.number(value)
        ResultCard(
            if (number == null) ""
            else units.filter { it != source }.joinToString("\n") { "${tools.show(Units.convert(number, source, it))}  ${it.name}" }
        )
    }
}
