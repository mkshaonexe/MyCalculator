package com.my.calculator.core.input

/** A screen that owns a typed expression, so that the CONST and hyp menus can add to it. */
interface ExpressionEditor {
    val inputCodeHistory: MutableList<String>
    fun updateDisplay(showCursor: Boolean = true)
}
