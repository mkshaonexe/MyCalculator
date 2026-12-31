package com.my.calculator.ui.tools

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.my.calculator.core.tools.Matrix
import com.my.calculator.core.tools.Vectors

private class MatrixInput {
    var rows by mutableIntStateOf(2)
    var cols by mutableIntStateOf(2)
    val cells = mutableStateListOf(*Array(9) { "" })

    /** Empty cells count as 0; a cell that cannot be read makes the matrix invalid. */
    fun read(tools: ToolContext): Matrix? {
        val values = DoubleArray(rows * cols) { i ->
            val text = cells[(i / cols) * 3 + i % cols]
            if (text.isBlank()) 0.0 else tools.number(text) ?: return null
        }
        return Matrix(rows, cols, values)
    }
}

@Composable
private fun MatrixEditor(name: String, input: MatrixInput) {
    ChipRow {
        Note("$name rows")
        (1..3).forEach { Chip("$it", input.rows == it) { input.rows = it } }
        Note("cols")
        (1..3).forEach { Chip("$it", input.cols == it) { input.cols = it } }
    }
    for (r in 0 until input.rows) {
        ChipRow {
            for (c in 0 until input.cols) {
                Field(
                    input.cells[r * 3 + c], { input.cells[r * 3 + c] = it }, "$name${r + 1}${c + 1}",
                    modifier = Modifier.weight(1f), keyboard = KeyboardType.Phone
                )
            }
        }
    }
}

@Composable
fun MatrixSheet(tools: ToolContext, onDismiss: () -> Unit) {
    val a = remember { MatrixInput() }
    val b = remember { MatrixInput() }
    var operation by remember { mutableStateOf("det A") }

    ToolDialog("Matrix", onDismiss) {
        MatrixEditor("A", a)
        MatrixEditor("B", b)
        ChipRow { listOf("A+B", "A−B", "A×B", "B×A").forEach { Chip(it, operation == it) { operation = it } } }
        ChipRow { listOf("det A", "A⁻¹", "Aᵀ", "det B").forEach { Chip(it, operation == it) { operation = it } } }

        val x = a.read(tools)
        val y = b.read(tools)
        fun show(m: Matrix?, problem: String): String = m?.let { matrix ->
            (0 until matrix.rows).joinToString("\n") { r ->
                (0 until matrix.cols).joinToString("     ") { c -> tools.show(matrix[r, c]) }
            }
        } ?: problem

        val result = if (x == null || y == null) "Check the numbers." else when (operation) {
            "A+B" -> show(x + y, "A and B need the same size.")
            "A−B" -> show(x - y, "A and B need the same size.")
            "A×B" -> show(x * y, "Columns of A must equal rows of B.")
            "B×A" -> show(y * x, "Columns of B must equal rows of A.")
            "det A" -> x.determinant()?.let { "det A = ${tools.show(it)}" } ?: "A must be square."
            "det B" -> y.determinant()?.let { "det B = ${tools.show(it)}" } ?: "B must be square."
            "Aᵀ" -> show(x.transpose(), "")
            else -> show(x.inverse(), "A has no inverse (not square, or det = 0).")
        }
        ResultCard(result)
    }
}

@Composable
fun VectorSheet(tools: ToolContext, onDismiss: () -> Unit) {
    val a = remember { mutableStateListOf("", "", "") }
    val b = remember { mutableStateListOf("", "", "") }

    ToolDialog("Vector", onDismiss) {
        listOf("A" to a, "B" to b).forEach { (name, cells) ->
            ChipRow {
                listOf("x", "y", "z").forEachIndexed { i, axis ->
                    Field(cells[i], { cells[i] = it }, "$name $axis", modifier = Modifier.weight(1f), keyboard = KeyboardType.Phone)
                }
            }
        }
        Note("Leave z empty for a 2D vector.")
        fun read(cells: List<String>): DoubleArray? =
            DoubleArray(3) { i -> if (cells[i].isBlank()) 0.0 else tools.number(cells[i]) ?: return null }

        val x = read(a)
        val y = read(b)
        val show = tools::show
        fun vector(v: DoubleArray) = "(${v.joinToString(", ") { show(it) }})"
        ResultCard(
            if (x == null || y == null) "Check the numbers."
            else "A + B = ${vector(DoubleArray(3) { x[it] + y[it] })}\n" +
                "A − B = ${vector(DoubleArray(3) { x[it] - y[it] })}\n" +
                "A · B = ${show(Vectors.dot(x, y))}\n" +
                "A × B = ${vector(Vectors.cross(x, y))}\n" +
                "|A| = ${show(Vectors.length(x))}\n|B| = ${show(Vectors.length(y))}\n" +
                "Angle = ${Vectors.angle(x, y)?.let { "${show(it)}°" } ?: "—"}"
        )
        Note("")
    }
}
