package com.my.calculator.core.input

data class CalculatorContext(
    var calcMode: String = "COMP",
    var angleMode: String = "Deg",
    var roundingMode: String = "Norm_1",
    var turnOffClose: Boolean = false,
    var preferDecimal: Boolean = false,
    var userLang: String = "en-US",
    val modes: MutableMap<String, Boolean> = mutableMapOf(
        "shift" to false,
        "alpha" to false,
        "STO" to false
    ),
    var activeHandler: InputHandler? = null,
    var onReloadApp: (() -> Unit)? = null,
    var onCloseApp: (() -> Unit)? = null,
    var onSetCalcMode: ((String) -> Unit)? = null,
    var onSetSetupSetting: ((String) -> Unit)? = null,
    /** Opens one of the screens behind the MODE and CONST keys, by its name. */
    var onOpenTool: ((String) -> Unit)? = null,
    /** Keeps a line in history; the result is null for a line that was not solved. */
    var onRecord: ((keys: List<String>, display: String, result: String?) -> Unit)? = null
) {
    fun toggleMode(target: String?) {
        for (key in listOf("shift", "alpha", "STO", "RCL")) {
            modes[key] = (key == target) && !(modes[key] ?: false)
        }
    }
}

abstract class InputHandler {
    var displayInput: String = ""
    var displayOutput: String = ""
    /** Text size of the upper display lines relative to the normal size. */
    var inputScale: Float = 1f
    var isAppClosed: Boolean = false

    abstract fun handle(inputCode: String)
}
