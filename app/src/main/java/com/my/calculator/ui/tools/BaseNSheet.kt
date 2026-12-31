package com.my.calculator.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.my.calculator.core.tools.BaseN

@Composable
fun BaseNSheet(onDismiss: () -> Unit) {
    var base by rememberSaveable { mutableIntStateOf(10) }
    var a by rememberSaveable { mutableStateOf("") }
    var b by rememberSaveable { mutableStateOf("") }
    var operation by rememberSaveable { mutableStateOf("+") }

    ToolDialog("Number bases (BASE-N)", onDismiss) {
        ChipRow { BaseN.BASES.forEach { (value, name) -> Chip(name, base == value) { base = value } } }
        Field(a, { a = it }, "Number A")

        fun all(text: String): String = BaseN.BASES.joinToString("\n") { (value, name) ->
            "$name  ${BaseN.convert(text, base, value) ?: "—"}"
        }

        if (a.isNotBlank()) {
            val valid = BaseN.convert(a, base, 2) != null
            val whole = BaseN.parse(a, base)
            val complement = whole?.let { BaseN.twosComplement(it) }
            ResultCard(
                if (!valid) "Not a valid number in this base."
                else all(a) + (complement?.let { (bits, pattern) -> "\n\n2's complement ($bits bit)\n$pattern" } ?: "")
            )
        }

        Note("Calculate with a second number (same base):")
        ChipRow { listOf("+", "−", "×", "AND", "OR", "XOR").forEach { Chip(it, operation == it) { operation = it } } }
        Field(b, { b = it }, "Number B")
        val x = BaseN.parse(a, base)
        val y = BaseN.parse(b, base)
        if (x != null && y != null) {
            val result = when (operation) {
                "+" -> x + y
                "−" -> x - y
                "×" -> x * y
                "AND" -> x and y
                "OR" -> x or y
                else -> x xor y
            }
            ResultCard("A $operation B\n\n" + BaseN.BASES.joinToString("\n") { (value, name) ->
                "$name  ${result.toString(value).uppercase()}"
            })
        }
    }
}
