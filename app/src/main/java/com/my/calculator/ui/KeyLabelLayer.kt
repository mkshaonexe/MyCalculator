package com.my.calculator.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.my.calculator.generated.CALC_VIEWPORT_HEIGHT
import com.my.calculator.generated.CALC_VIEWPORT_WIDTH
import com.my.calculator.generated.DISPLAY_INPUT
import com.my.calculator.generated.KEY_AREAS

private const val SHIFT_COLOR = 0xFFE0A018.toInt()
private const val ALPHA_COLOR = 0xFFD6142C.toInt()

private enum class Place { ABOVE, ABOVE_LEFT, ON_KEY }

private data class Label(val key: String, val text: String, val color: Int, val place: Place = Place.ABOVE)

/** The names the artwork does not have, drawn as text so that no image has to be added. */
private val LABELS = listOf(
    Label("key_calc", "SOLVE", SHIFT_COLOR, Place.ABOVE_LEFT),
    Label("key_calc", "CALC", 0xFFFFFFFF.toInt(), Place.ON_KEY),
    Label("key_rcl", "RCL", 0xFFFFFFFF.toInt(), Place.ON_KEY),
    Label("key_log", "10ˣ", SHIFT_COLOR),
    Label("key_x", "nPr", SHIFT_COLOR),
    Label("key_div", "nCr", SHIFT_COLOR),
    Label("key_plus", "Pol", SHIFT_COLOR),
    Label("key_minus", "Rec", SHIFT_COLOR),
    Label("key_hyp", "Abs", SHIFT_COLOR, Place.ABOVE_LEFT),
    Label("key_comma", "Ran#", SHIFT_COLOR),
    Label("key_rparen", ",", SHIFT_COLOR, Place.ABOVE_LEFT),
    Label("key_equals", "≈", SHIFT_COLOR)
)

/** Also shows the M and RCL indicators, which the artwork has no drawings for. */
@Composable
fun KeyLabelLayer(memoryInUse: Boolean, recall: Boolean, modifier: Modifier = Modifier) {
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    }
    val areas = remember { KEY_AREAS.associateBy { it.code } }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        drawIntoCanvas { composeCanvas ->
            val canvas = composeCanvas.nativeCanvas
            canvas.save()
            canvas.scale(size.width / CALC_VIEWPORT_WIDTH, size.height / CALC_VIEWPORT_HEIGHT)
            for (label in LABELS) {
                val area = areas[label.key] ?: continue
                paint.color = label.color
                paint.textSize = when {
                    label.place == Place.ON_KEY -> 92f
                    label.key == "key_comma" -> 62f
                    else -> 76f
                }
                paint.textAlign = if (label.place == Place.ABOVE_LEFT) Paint.Align.LEFT else Paint.Align.CENTER
                val x = if (label.place == Place.ABOVE_LEFT) area.left + 24f else (area.left + area.right) / 2
                val y = when {
                    label.place == Place.ON_KEY -> (area.top + area.bottom) / 2 + 32f
                    label.key == "key_comma" -> area.top + 4f
                    else -> area.top - 8f
                }
                canvas.drawText(label.text, x, y, paint)
            }
            paint.color = 0xFF3F4266.toInt()
            paint.textSize = 68f
            paint.textAlign = Paint.Align.LEFT
            if (memoryInUse) canvas.drawText("M", DISPLAY_INPUT.left + 190f, DISPLAY_INPUT.top - 18f, paint)
            if (recall) canvas.drawText("RCL", DISPLAY_INPUT.left + 290f, DISPLAY_INPUT.top - 18f, paint)
            canvas.restore()
        }
    }
}
