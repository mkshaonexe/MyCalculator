package com.my.calculator.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.my.calculator.core.input.CalculatorContext
import com.my.calculator.core.input.EqnHandler
import com.my.calculator.core.input.EquationListHandler
import com.my.calculator.core.input.InputHandler
import com.my.calculator.data.CalculatorSettings
import com.my.calculator.data.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DecimalFormatSymbols
import java.util.Locale

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    val settingsRepository = SettingsRepository(application)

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

    var pressedKey by mutableStateOf<String?>(null)
        private set

    var showSettings by mutableStateOf(false)
    var showLicenses by mutableStateOf(false)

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
            }
        }
    }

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
        calcContext = CalculatorContext(
            calcMode = s.calcMode,
            angleMode = s.angleMode,
            roundingMode = s.roundingMode,
            preferDecimal = s.preferDecimal,
            userLang = resolveUserLang(s.decimalFormat),
            onReloadApp = { reloadApp() },
            onSetCalcMode = { mode -> updateCalcMode(mode) },
            onSetSetupSetting = { setting -> updateSetupSetting(setting) }
        )

        listHandler = EquationListHandler(calcContext)
        calcContext.activeHandler =
            if (s.calcMode == "EQN") EqnHandler(calcContext) else listHandler.equations[0]
        updateUiState()
    }

    fun onKeyPressed(code: String) {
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
        displayOutput = curHandler.displayOutput
        inputScale = curHandler.inputScale
        modes = calcContext.modes.toMap()
    }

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
        val updated = when {
            setting in listOf("Deg", "Rad", "Gra") -> settings.copy(angleMode = setting)
            setting.startsWith("Fix") || setting.startsWith("Norm") -> settings.copy(roundingMode = setting)
            else -> settings
        }
        settings = updated
        initCalculator(updated)
        viewModelScope.launch {
            when {
                setting in listOf("Deg", "Rad", "Gra") -> settingsRepository.setAngleMode(setting)
                setting.startsWith("Fix") || setting.startsWith("Norm") -> settingsRepository.setRoundingMode(setting)
            }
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
}
