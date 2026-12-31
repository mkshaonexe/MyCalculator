package com.my.calculator.ui

import android.app.ActivityManager
import android.content.Context
import android.graphics.Paint
import android.graphics.Path
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.my.calculator.R
import com.my.calculator.generated.CALC_VIEWPORT_HEIGHT
import com.my.calculator.generated.CALC_VIEWPORT_WIDTH
import com.my.calculator.generated.KEY_BACKGROUND_VECTORS
import com.my.calculator.generated.KEY_BG_TRANSLATE_X
import com.my.calculator.generated.KEY_BG_TRANSLATE_Y
import com.my.calculator.ui.tools.BaseNSheet
import com.my.calculator.ui.tools.ConstantsSheet
import com.my.calculator.ui.tools.HelpSheet
import com.my.calculator.ui.tools.HistorySheet
import com.my.calculator.ui.tools.MatrixSheet
import com.my.calculator.ui.tools.StatisticsSheet
import com.my.calculator.ui.tools.TableSheet
import com.my.calculator.ui.tools.ToolContext
import com.my.calculator.ui.tools.UnitsSheet
import com.my.calculator.ui.tools.VectorSheet
import com.my.calculator.ui.tools.copyText

private data class PreparedKeyPath(
    val code: String,
    val colorArgb: Int,
    val darkenedArgb: Int,
    val path: Path
)

private fun darkenColor(argb: Int, factor: Float = 0.85f): Int {
    val a = (argb ushr 24) and 0xFF
    val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
    val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
    val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

private fun isLowRamOrPowerSave(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = if (am != null) {
        if (am.isLowRamDevice) {
            true
        } else {
            val memInfo = ActivityManager.MemoryInfo()
            am.getMemoryInfo(memInfo)
            memInfo.totalMem in 1L..3_500_000_000L
        }
    } else {
        false
    }
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isPowerSave = pm?.isPowerSaveMode == true
    return isLowRam || isPowerSave
}

@Composable
fun CalculatorScreen(
    viewModel: CalculatorViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val staticCursorState = remember(context) { mutableStateOf(isLowRamOrPowerSave(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                staticCursorState.value = isLowRamOrPowerSave(context)
            }
            if (event == Lifecycle.Event.ON_STOP) viewModel.onStop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val staticCursor = staticCursorState.value
    val isComma = CalculatorViewModel.isCommaDecimal(viewModel.settings.decimalFormat)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .safeDrawingPadding()
                .aspectRatio(CALC_VIEWPORT_WIDTH / CALC_VIEWPORT_HEIGHT)
                .fillMaxSize()
        ) {
            // 1. Static calculator chassis cached on its own layer
            Image(
                painter = painterResource(R.drawable.calc_body),
                contentDescription = "Calculator Body",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer()
            )

            // 2. All 50 key backgrounds drawn in ONE Canvas using vector Paths
            //    (replaces 50 full-screen Bitmaps ≈ ~180 MB saved on Native Heap!)
            KeyBackgroundCanvas(
                pressedKeyProvider = { viewModel.pressedKey },
                modifier = Modifier.fillMaxSize()
            )

            // 3. Static labels layer cached independently of display updates
            Image(
                painter = painterResource(R.drawable.calc_labels),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer()
            )

            // 4. LCD Display Layer (discrete ~1.9 FPS blink; static on <=3.5 GB RAM or Power Saver)
            DisplayLayer(
                displayInput = viewModel.displayInput,
                displayOutput = viewModel.displayOutput,
                inputScale = viewModel.inputScale,
                showCursor = true,
                staticCursor = staticCursor,
                tap = viewModel.lcdTap,
                previewCursor = viewModel::previewCursor,
                onMoveCursor = viewModel::moveCursor,
                modifier = Modifier.fillMaxSize()
            )

            // 5. Indicators + comma/point dot (all drawn in ONE lightweight Canvas — 0 Bitmaps!)
            IndicatorLayer(
                modes = viewModel.modes,
                calcMode = viewModel.settings.calcMode,
                angleMode = viewModel.settings.angleMode,
                roundingMode = viewModel.settings.roundingMode,
                isComma = isComma,
                modifier = Modifier.fillMaxSize()
            )

            // Names the artwork does not have, plus the M and RCL indicators.
            KeyLabelLayer(
                memoryInUse = viewModel.memoryInUse,
                recall = viewModel.modes["RCL"] == true,
                modifier = Modifier.fillMaxSize()
            )

            // 6. Keypad Touch Handler
            KeypadLayer(
                onKeyDown = { key -> viewModel.onKeyPressed(key) },
                vibrate = viewModel.settings.vibrate,
                onLcdTap = viewModel::onLcdTap,
                onLcdLongPress = { copyText(context, viewModel.screenText()) },
                modifier = Modifier.fillMaxSize()
            )
        }

        // History button, opposite the settings button
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .safeDrawingPadding()
                .padding(start = 4.dp, bottom = 4.dp)
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .semantics { contentDescription = "History" }
                .clickable(role = Role.Button) { viewModel.tool = Tool.HISTORY },
            contentAlignment = Alignment.BottomStart
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 8.dp, bottom = 4.dp)
                    .background(Color(0xFF1E1E2F), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(text = "🕘", fontSize = 12.sp)
            }
        }

        // 7. Settings Button (outer bottom-right corner with safeDrawingPadding & 48dp touch target)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(end = 4.dp, bottom = 4.dp)
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .semantics { contentDescription = "Settings" }
                .clickable(role = Role.Button) { viewModel.showSettings = true },
            contentAlignment = Alignment.BottomEnd
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp, bottom = 4.dp)
                    .background(Color(0xFF1E1E2F), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "⚙️",
                    fontSize = 12.sp
                )
            }
        }

        // Settings Dialog
        if (viewModel.showSettings) {
            SettingsSheet(
                settings = viewModel.settings,
                onUpdatePreferDecimal = { viewModel.updatePreferDecimal(it) },
                onUpdateDecimalFormat = { viewModel.updateDecimalFormat(it) },
                onOpenLicenses = {
                    viewModel.showSettings = false
                    viewModel.showLicenses = true
                },
                onDismiss = { viewModel.showSettings = false },
                onUpdateVibrate = { viewModel.updateVibrate(it) },
                onUpdateDigitGrouping = { viewModel.updateDigitGrouping(it) },
                onOpenTool = {
                    viewModel.showSettings = false
                    viewModel.tool = it
                }
            )
        }

        viewModel.tool?.let { tool ->
            val tools = ToolContext(viewModel.settings.angleMode, viewModel.userLang)
            val close = { viewModel.tool = null }
            when (tool) {
                Tool.HISTORY -> HistorySheet(
                    entries = viewModel.history,
                    onRestore = viewModel::restore,
                    onCopy = { copyText(context, it) },
                    onRemove = viewModel::removeHistory,
                    onClear = viewModel::clearHistory,
                    onDismiss = close
                )
                Tool.CONSTANTS -> ConstantsSheet(tools, viewModel::insertConstant, close)
                Tool.STATISTICS -> StatisticsSheet(tools, close)
                Tool.BASE_N -> BaseNSheet(close)
                Tool.MATRIX -> MatrixSheet(tools, close)
                Tool.VECTOR -> VectorSheet(tools, close)
                Tool.TABLE -> TableSheet(tools, close)
                Tool.UNITS -> UnitsSheet(tools, close)
                Tool.HELP -> HelpSheet(close)
            }
        }

        // Licenses Dialog
        if (viewModel.showLicenses) {
            LicensesSheet(onDismiss = { viewModel.showLicenses = false })
        }
    }
}

@Composable
private fun KeyBackgroundCanvas(
    pressedKeyProvider: () -> String?,
    modifier: Modifier = Modifier
) {
    val preparedKeys = remember {
        KEY_BACKGROUND_VECTORS.map { vec ->
            PreparedKeyPath(
                code = vec.code,
                colorArgb = vec.colorArgb,
                darkenedArgb = darkenColor(vec.colorArgb),
                path = PathParser.createPathFromPathData(vec.pathData)
            )
        }
    }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    Canvas(modifier = modifier) {
        val pressedKey = pressedKeyProvider()
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val scaleX = size.width / CALC_VIEWPORT_WIDTH
        val scaleY = size.height / CALC_VIEWPORT_HEIGHT
        drawIntoCanvas { composeCanvas ->
            val nativeCanvas = composeCanvas.nativeCanvas
            nativeCanvas.save()
            nativeCanvas.scale(scaleX, scaleY)
            nativeCanvas.translate(KEY_BG_TRANSLATE_X, KEY_BG_TRANSLATE_Y)
            for (k in preparedKeys) {
                paint.color = if (k.code == pressedKey) k.darkenedArgb else k.colorArgb
                nativeCanvas.drawPath(k.path, paint)
            }
            nativeCanvas.restore()
        }
    }
}
