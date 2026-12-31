package com.my.calculator.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.my.calculator.core.format.DigitGroups
import com.my.calculator.core.input.CalculatorContext
import com.my.calculator.core.input.ConstSelectHandler
import com.my.calculator.core.input.EqnHandler
import com.my.calculator.core.input.EquationInputHandler
import com.my.calculator.core.input.EquationListHandler
import com.my.calculator.core.input.ExpressionEditor
import com.my.calculator.core.input.InputHandler
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.model.TreeBuilder
import com.my.calculator.core.solver.UNKNOWN_NAMES
import com.my.calculator.data.CalculatorSettings
import com.my.calculator.data.HistoryEntry
import com.my.calculator.data.HistoryStore
import com.my.calculator.data.SessionState
import com.my.calculator.data.SettingsRepository
import com.my.calculator.display.PlainText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** A tap on the LCD, as a fraction of its width and height. */
class LcdTap(val x: Float, val y: Float)

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    val settingsRepository = SettingsRepository(application)
    private val store = HistoryStore(File(application.filesDir, "history.json"))

    lateinit var calcContext: CalculatorContext
        private set

    lateinit var listHandler: EquationListHandler
        private set

    var activeHandler by mutableStateOf<InputHandler?>(null)
        private set

    var displayInput by mutableStateOf("")
        private set

    var displayOutput by mutableStateOf("")
        private set

    var inputScale by mutableStateOf(1f)
        private set

    var modes by mutableStateOf<Map<String, Boolean>>(emptyMap())
        private set

    var memoryInUse by mutableStateOf(false)
        private set

    var pressedKey by mutableStateOf<String?>(null)
        private set

    var history by mutableStateOf(store.entries)
        private set

    var lcdTap by mutableStateOf<LcdTap?>(null)
        private set

    var showSettings by mutableStateOf(false)
    var showLicenses by mutableStateOf(false)
    var tool by mutableStateOf<Tool?>(null)

    var settings by mutableStateOf(CalculatorSettings())
        private set

    private var keyPressJob: Job? = null

    init {
        viewModelScope.launch {
            val initialSettings = settingsRepository.settingsFlow.first()
            settings = initialSettings
            initCalculator(initialSettings)

            settingsRepository.settingsFlow.collect { newSettings ->
                settings = newSettings
                if (::listHandler.isInitialized) updateUiState()
            }
        }
    }

    val userLang: String get() = resolveUserLang(settings.decimalFormat)

    private fun resolveUserLang(decimalFormat: String): String =
        if (isCommaDecimal(decimalFormat)) "de-DE" else "en-US"

    companion object {
        fun isCommaDecimal(decimalFormat: String): Boolean = when (decimalFormat) {
            "comma" -> true
            "point" -> false
            else -> DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator == ','
        }
    }

    fun initCalculator(s: CalculatorSettings) {
        val previous = if (::listHandler.isInitialized) listHandler else null
        calcContext = CalculatorContext(
            calcMode = s.calcMode,
            angleMode = s.angleMode,
            roundingMode = s.roundingMode,
            preferDecimal = s.preferDecimal,
            userLang = resolveUserLang(s.decimalFormat),
            onReloadApp = { reloadApp() },
            onSetCalcMode = { mode -> updateCalcMode(mode) },
            onSetSetupSetting = { setting -> updateSetupSetting(setting) },
            onOpenTool = { name -> tool = Tool.valueOf(name) },
            onRecord = { keys, display, result -> record(keys, display, result) }
        )

        listHandler = EquationListHandler(calcContext)
        // Memories and Ans survive ON, mode changes and restarts, as on a real calculator.
        if (previous != null) {
            listHandler.userVars.putAll(previous.userVars)
            listHandler.ans = previous.ans
        } else {
            store.session.memory.forEach { (name, value) -> listHandler.userVars[name] = MathValue.Real(value) }
            listHandler.ans = store.session.ans?.let { MathValue.Real(it) }
        }
        calcContext.activeHandler = when {
            s.calcMode == "EQN" -> EqnHandler(calcContext)
            // Bring back the line that was being typed when the app was closed.
            previous == null && store.session.draft.isNotEmpty() ->
                listHandler.edit(store.session.draft.toMutableList()).also { it.updateDisplay(true) }
            else -> listHandler.equations[0]
        }
        updateUiState()
    }

    fun onKeyPressed(code: String) {
        if (!::listHandler.isInitialized) return
        // Visual press brightness animation (150ms)
        pressedKey = code
        keyPressJob?.cancel()
        keyPressJob = viewModelScope.launch {
            delay(150)
            if (pressedKey == code) {
                pressedKey = null
            }
        }

        val handler = calcContext.activeHandler ?: listHandler
        handler.handle(code)
        updateUiState()
    }

    fun updateUiState() {
        val curHandler = calcContext.activeHandler ?: listHandler
        activeHandler = curHandler
        displayInput = curHandler.displayInput
        displayOutput = DigitGroups.apply(
            curHandler.displayOutput, settings.digitGrouping, isCommaDecimal(settings.decimalFormat)
        )
        inputScale = curHandler.inputScale
        modes = calcContext.modes.toMap()
        memoryInUse = (listHandler.userVars["M"] as? MathValue.Real)?.value.let { it != null && it != 0.0 }
    }

    // ---- LCD gestures ----

    fun onLcdTap(x: Float, y: Float) {
        lcdTap = LcdTap(x, y)
    }

    /** The editor whose cursor can be moved by touch, if one is on screen. */
    private fun touchEditor(): ExpressionEditor? {
        if (!::calcContext.isInitialized) return null
        return when (val handler = calcContext.activeHandler) {
            is EquationInputHandler -> if (handler.error == null) handler else null
            is EqnHandler -> if (handler.displayOutput.startsWith("EQN")) handler else null
            else -> null
        }
    }

    private fun cursorKeys(steps: Int) = List(abs(steps)) { if (steps < 0) "key_dir0" else "key_dir2" }

    /** How the line would look with the cursor moved [steps] places. */
    fun previewCursor(steps: Int): String? {
        val editor = touchEditor() ?: return null
        return TreeBuilder.build(
            history = editor.inputCodeHistory + cursorKeys(steps),
            angleMode = calcContext.angleMode,
            userLang = calcContext.userLang,
            userVars = listHandler.userVars,
            lastResult = listHandler.ans,
            showCursor = true,
            symbols = if (editor is EqnHandler) UNKNOWN_NAMES else emptySet()
        ).displayString
    }

    fun moveCursor(steps: Int) {
        val editor = touchEditor() ?: return
        if (steps == 0) return
        editor.inputCodeHistory.addAll(cursorKeys(steps))
        editor.updateDisplay(true)
        updateUiState()
    }

    /** The result on screen, or the typed line, as plain text. */
    fun screenText(): String {
        val result = if (::listHandler.isInitialized) PlainText.of(displayOutput) else ""
        return result.ifEmpty { PlainText.of(displayInput) }
    }

    // ---- History ----

    private fun record(keys: List<String>, display: String, result: String?) {
        store.add(HistoryEntry(keys, display, result, System.currentTimeMillis()))
        history = store.entries
        persist(draft = emptyList(), now = false)
    }

    fun restore(entry: HistoryEntry) {
        tool = null
        if (settings.calcMode == "EQN") updateCalcMode("COMP")
        listHandler.edit(entry.keys.filter { it != "key_equals" }.toMutableList()).updateDisplay(true)
        updateUiState()
    }

    fun removeHistory(entry: HistoryEntry) {
        store.remove(entry)
        history = store.entries
        persist(draft = emptyList(), now = false)
    }

    fun clearHistory() {
        store.clear()
        history = store.entries
        persist(draft = emptyList(), now = false)
    }

    /** Called when the app leaves the screen: Android may close it at any time after this. */
    fun onStop() {
        if (!::listHandler.isInitialized) return
        val editor = calcContext.activeHandler as? EquationInputHandler
        var draft = emptyList<String>()
        if (editor != null && !editor.isBlank()) {
            draft = editor.inputCodeHistory.toList()
            if (editor.error == null) {
                val shown = TreeBuilder.build(draft, calcContext.angleMode, calcContext.userLang, showCursor = false)
                store.add(HistoryEntry(draft, shown.displayString, null, System.currentTimeMillis()))
                history = store.entries
            }
        }
        persist(draft, now = true)
    }

    private fun persist(draft: List<String>, now: Boolean) {
        val memory = listHandler.userVars.mapNotNull { (name, value) ->
            (value as? MathValue.Real)?.let { name to it.value }
        }.toMap()
        store.updateSession(SessionState(memory, (listHandler.ans as? MathValue.Real)?.value, draft))
        val text = store.snapshot()
        if (now) store.write(text) else viewModelScope.launch(Dispatchers.IO) { store.write(text) }
    }

    /** Puts constant 1–40 into the line (chosen from the list). */
    fun insertConstant(number: Int) {
        tool = null
        val code = "%02d".format(Locale.US, number)
        val handler = calcContext.activeHandler
        if (handler is ConstSelectHandler) {
            // A digit may already have been typed before the list was used.
            handler.numbers.clear()
            handler.handle("key_${code[0]}")
            handler.handle("key_${code[1]}")
        } else if (handler is ExpressionEditor) {
            handler.inputCodeHistory.add("key_CONST_$code")
            handler.updateDisplay(true)
        } else {
            listHandler.edit(mutableListOf("key_CONST_$code")).updateDisplay(true)
        }
        updateUiState()
    }

    // ---- Settings ----

    fun reloadApp() {
        initCalculator(settings)
    }

    fun updateCalcMode(mode: String) {
        val updated = settings.copy(calcMode = mode)
        settings = updated
        initCalculator(updated)
        viewModelScope.launch {
            settingsRepository.setCalcMode(mode)
        }
    }

    fun updateSetupSetting(setting: String) {
        val isAngle = setting in listOf("Deg", "Rad", "Gra")
        val isRounding = listOf("Fix", "Sci", "Norm").any { setting.startsWith(it) }
        val updated = when {
            isAngle -> settings.copy(angleMode = setting)
            isRounding -> settings.copy(roundingMode = setting)
            else -> settings
        }
        settings = updated
        initCalculator(updated)
        viewModelScope.launch {
            if (isAngle) settingsRepository.setAngleMode(setting)
            if (isRounding) settingsRepository.setRoundingMode(setting)
        }
    }

    fun updatePreferDecimal(value: Boolean) {
        settings = settings.copy(preferDecimal = value)
        calcContext.preferDecimal = value
        listHandler.formatAs = if (value) "decimal" else "fraction"
        listHandler.updateDisplay()
        updateUiState()
        viewModelScope.launch {
            settingsRepository.setPreferDecimal(value)
        }
    }

    fun updateDecimalFormat(format: String) {
        val updated = settings.copy(decimalFormat = format)
        settings = updated
        initCalculator(updated)
        viewModelScope.launch {
            settingsRepository.setDecimalFormat(format)
        }
    }

    fun updateVibrate(value: Boolean) {
        settings = settings.copy(vibrate = value)
        viewModelScope.launch { settingsRepository.setVibrate(value) }
    }

    fun updateDigitGrouping(value: String) {
        settings = settings.copy(digitGrouping = value)
        updateUiState()
        viewModelScope.launch { settingsRepository.setDigitGrouping(value) }
    }
}
