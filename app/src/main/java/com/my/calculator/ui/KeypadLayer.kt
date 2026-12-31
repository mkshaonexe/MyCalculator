package com.my.calculator.ui

import android.graphics.RectF
import android.graphics.Region
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.core.graphics.PathParser
import com.my.calculator.generated.CALC_VIEWPORT_HEIGHT
import com.my.calculator.generated.CALC_VIEWPORT_WIDTH
import com.my.calculator.generated.DISPLAY_INPUT
import com.my.calculator.generated.DISPLAY_OUTPUT
import com.my.calculator.generated.KEY_AREAS

class KeyHitTester {
    private val regions: List<Pair<String, Region>> = KEY_AREAS.map { area ->
        val androidPath = PathParser.createPathFromPathData(area.pathData)
        val r = RectF()
        androidPath.computeBounds(r, true)
        val region = Region().apply {
            setPath(
                androidPath,
                Region(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
            )
        }
        area.code to region
    }

    fun hitTest(vx: Float, vy: Float): String? {
        val x = vx.toInt()
        val y = vy.toInt()
        return regions.asReversed().firstOrNull { it.second.contains(x, y) }?.first
    }
}

/** Holding these keys down repeats them. */
private val REPEATING = setOf("key_del", "key_dir0", "key_dir2")
private const val REPEAT_DELAY_MS = 450L
private const val REPEAT_INTERVAL_MS = 90L

/** What TalkBack reads for each key. */
private val KEY_NAMES = mapOf(
    "key_shift" to "Shift", "key_alpha" to "Alpha", "key_mode" to "Mode", "key_on" to "On",
    "key_calc" to "Calculate formula", "key_integ" to "Integral", "key_pow_minus1" to "Reciprocal",
    "key_logn" to "Logarithm with base", "key_frac" to "Fraction", "key_sqrt" to "Square root",
    "key_pow2" to "Square", "key_pown" to "Power", "key_log" to "Log", "key_ln" to "Natural log",
    "key_neg" to "Negative", "key_deg" to "Degrees minutes seconds", "key_hyp" to "Hyperbolic",
    "key_sin" to "Sine", "key_cos" to "Cosine", "key_tan" to "Tangent", "key_rcl" to "Recall memory",
    "key_eng" to "Engineering notation", "key_lparen" to "Open bracket", "key_rparen" to "Close bracket",
    "key_SD" to "Fraction or decimal", "key_M_plus" to "Memory plus", "key_del" to "Delete",
    "key_ac" to "All clear", "key_div" to "Divide", "key_x" to "Multiply", "key_plus" to "Plus",
    "key_minus" to "Minus", "key_equals" to "Equals", "key_Ans" to "Last answer",
    "key_pow10" to "Times ten to the power", "key_comma" to "Decimal point",
    "key_dir0" to "Cursor left", "key_dir1" to "Down", "key_dir2" to "Cursor right", "key_dir3" to "Up"
)

/**
 * @param onLcdTap called with the position inside the LCD (0..1 each way) for a short tap.
 * @param onLcdLongPress called when the LCD is pressed and held.
 */
@Composable
fun KeypadLayer(
    onKeyDown: (String) -> Unit,
    vibrate: Boolean,
    onLcdTap: (Float, Float) -> Unit,
    onLcdLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hitTester = remember { KeyHitTester() }
    val view = LocalView.current
    val keyDown = rememberUpdatedState(onKeyDown)
    val haptics = rememberUpdatedState(vibrate)
    val lcdTap = rememberUpdatedState(onLcdTap)
    val lcdLongPress = rememberUpdatedState(onLcdLongPress)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val size = this.size
                    if (size.width <= 0 || size.height <= 0) return@awaitEachGesture
                    val vx = (down.position.x / size.width.toFloat()) * CALC_VIEWPORT_WIDTH
                    val vy = (down.position.y / size.height.toFloat()) * CALC_VIEWPORT_HEIGHT
                    val key = hitTester.hitTest(vx, vy)
                    if (key != null) {
                        down.consume()
                        if (haptics.value) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        keyDown.value(key)
                        if (key in REPEATING) {
                            var wait = REPEAT_DELAY_MS
                            while (true) {
                                var released = false
                                withTimeoutOrNull(wait) {
                                    waitForUpOrCancellation()
                                    released = true
                                }
                                if (released) break
                                keyDown.value(key)
                                wait = REPEAT_INTERVAL_MS
                            }
                        }
                        return@awaitEachGesture
                    }
                    val lx = (vx - DISPLAY_INPUT.left) / DISPLAY_INPUT.width
                    val bottom = DISPLAY_OUTPUT.top + DISPLAY_OUTPUT.height
                    val ly = (vy - DISPLAY_INPUT.top) / (bottom - DISPLAY_INPUT.top)
                    if (lx in 0f..1f && ly in 0f..1f) {
                        var released = false
                        var cancelled = false
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            if (waitForUpOrCancellation() == null) cancelled = true else released = true
                        }
                        when {
                            released -> lcdTap.value(lx, ly)
                            !cancelled -> {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                lcdLongPress.value()
                            }
                        }
                    }
                }
            }
    ) {
        // Invisible boxes that give every key a name for screen readers.
        val scaleX = maxWidth / CALC_VIEWPORT_WIDTH
        val scaleY = maxHeight / CALC_VIEWPORT_HEIGHT
        for (area in KEY_AREAS) {
            Box(
                Modifier
                    .offset(x = scaleX * area.left, y = scaleY * area.top)
                    .size(width = scaleX * (area.right - area.left), height = scaleY * (area.bottom - area.top))
                    .semantics {
                        contentDescription = KEY_NAMES[area.code] ?: area.code.removePrefix("key_")
                        role = Role.Button
                        onClick {
                            keyDown.value(area.code)
                            true
                        }
                    }
            )
        }
    }
}
