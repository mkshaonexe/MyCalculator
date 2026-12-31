package com.my.calculator.core.format

import com.my.calculator.core.math.MathValue
import com.my.calculator.core.solver.Answer
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.max

/**
 * Lays the answers of an equation out as LCD lines. A stacked fraction is twice as tall as a line,
 * so fractions are written as 7/3 here to keep three answers on one screen.
 */
object EqnFormatter {

    /**
     * The LCD font is taller than its line height, so plain lines overlap. An empty subscript at the
     * end of a line adds the missing space.
     */
    const val LINE_BREAK = "<span class='logn_bottom'></span><br>"

    /** Characters of the LCD font that fit on one line. */
    const val LINE_CHARS = 16
    private const val SCREEN_LINES = 3

    /** Pages of HTML lines; when everything fits there is exactly one page. */
    fun pages(
        answers: List<Answer>,
        decimal: Boolean,
        userLang: String,
        roundingMode: String
    ): List<List<String>> {
        val blocks = answers.map { lines(it, decimal, userLang, roundingMode) }
        val total = blocks.sumOf { it.size }
        // With more than one page the bottom line is needed for the page number.
        val perPage = if (total <= SCREEN_LINES) SCREEN_LINES else SCREEN_LINES - 1
        val pages = mutableListOf<MutableList<String>>()
        for (block in blocks) {
            val last = pages.lastOrNull()
            if (last != null && last.size + block.size <= perPage) last.addAll(block)
            else pages.add(block.toMutableList())
        }
        return pages
    }

    private fun lines(answer: Answer, decimal: Boolean, userLang: String, roundingMode: String): List<String> {
        val label = answer.name +
            (answer.index?.let { "<span class='logn_bottom'>$it</span>" } ?: "") + "="
        val labelWidth = answer.name.length + (if (answer.index != null) 1 else 0) + 1

        return when (val value = answer.value) {
            is MathValue.Real -> {
                val number = number(value.value, decimal, 10, userLang, roundingMode)
                listOf(label + number.html)
            }
            is MathValue.Cx -> {
                val re = if (value.re == 0.0) null else number(value.re, decimal, 6, userLang, roundingMode)
                val magnitude = number(abs(value.im), decimal, 6, userLang, roundingMode)
                val sign = if (value.im < 0) "-" else if (re != null) "+" else ""
                val imaginary = Text(
                    sign + (if (magnitude.html == "1") "" else magnitude.html) + "i",
                    sign.length + (if (magnitude.html == "1") 0 else magnitude.width) + 1
                )
                val real = re ?: Text("", 0)
                if (labelWidth + real.width + imaginary.width <= LINE_CHARS) {
                    listOf(label + real.html + imaginary.html)
                } else {
                    listOf(label + real.html, "&nbsp;&nbsp;" + imaginary.html)
                }
            }
        }
    }

    /** HTML together with the number of characters it takes on screen. */
    private class Text(val html: String, val width: Int)

    private fun number(
        value: Double,
        decimal: Boolean,
        digits: Int,
        userLang: String,
        roundingMode: String
    ): Text {
        if (!decimal) fraction(value)?.let { return Text(it, it.length) }
        val rounded = if (value == 0.0) 0.0 else BigDecimal(value, MathContext(digits)).toDouble()
        val html = NumberFormatter.formatDouble(rounded, "decimal", userLang, roundingMode)
        return Text(html, html.replace(Regex("<[^>]*>"), "").length)
    }

    private fun fraction(value: Double): String? {
        val (top, bottom) = ContinuedFraction
            .decimalToContinuedFraction(value, 1e-12 * max(1.0, abs(value))).second
        val sign = if (bottom < 0) -1 else 1
        if (abs(bottom) == 1L || "$top".trimStart('-').length + "$bottom".trimStart('-').length > 8) return null
        return "${top * sign}/${bottom * sign}"
    }
}
