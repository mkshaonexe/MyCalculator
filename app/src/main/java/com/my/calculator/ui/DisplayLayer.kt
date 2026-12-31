package com.my.calculator.ui

import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.my.calculator.R
import com.my.calculator.display.HtmlToDisplayNode
import com.my.calculator.display.MathCanvas
import com.my.calculator.display.MathMeasurer
import com.my.calculator.display.cursorRect
import com.my.calculator.generated.CALC_VIEWPORT_HEIGHT
import com.my.calculator.generated.CALC_VIEWPORT_WIDTH
import com.my.calculator.generated.DISPLAY_INPUT
import com.my.calculator.generated.DISPLAY_OUTPUT
import kotlin.math.abs

@Composable
fun DisplayLayer(
    displayInput: String,
    displayOutput: String,
    showCursor: Boolean = true,
    staticCursor: Boolean = false,
    inputScale: Float = 1f,
    tap: LcdTap? = null,
    previewCursor: (Int) -> String? = { null },
    onMoveCursor: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val regularTypeface = remember {
        ResourcesCompat.getFont(context, R.font.schulrechner_regular) ?: Typeface.DEFAULT
    }
    val italicTypeface = remember {
        ResourcesCompat.getFont(context, R.font.schulrechner_italic) ?: Typeface.DEFAULT_BOLD
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalWidth = maxWidth
        val totalHeight = maxHeight

        val scaleX = totalWidth.value / CALC_VIEWPORT_WIDTH
        val scaleY = totalHeight.value / CALC_VIEWPORT_HEIGHT

        val inX = DISPLAY_INPUT.left * scaleX
        val inY = DISPLAY_INPUT.top * scaleY
        val inW = DISPLAY_INPUT.width * scaleX
        val inH = DISPLAY_INPUT.height * scaleY

        val outX = DISPLAY_OUTPUT.left * scaleX
        val outY = DISPLAY_OUTPUT.top * scaleY
        val outW = DISPLAY_OUTPUT.width * scaleX
        val outH = DISPLAY_OUTPUT.height * scaleY

        val rootFontSizePx = with(density) { (outH.dp.toPx() * 0.29180534f) }

        val measurer = remember(rootFontSizePx, regularTypeface, italicTypeface) {
            MathMeasurer(regularTypeface, italicTypeface, rootFontSizePx)
        }

        // Input Box
        val inputFontSizePx = rootFontSizePx * inputScale
        val inputMeasurer = remember(inputFontSizePx, regularTypeface, italicTypeface) {
            MathMeasurer(regularTypeface, italicTypeface, inputFontSizePx)
        }
        val inputNode = remember(displayInput) { HtmlToDisplayNode.parse(displayInput) }
        val inputBox = remember(inputNode, inputMeasurer) { inputMeasurer.measure(inputNode, inputFontSizePx) }

        // Output Box
        val outputNode = remember(displayOutput) { HtmlToDisplayNode.parse(displayOutput) }
        val outputBox = remember(outputNode, measurer) { measurer.measure(outputNode, rootFontSizePx) }

        val inWPx = with(density) { inW.dp.toPx() }
        val outWPx = with(density) { outW.dp.toPx() }
        val outHPx = with(density) { outH.dp.toPx() }
        // The whole LCD, from the top of the typed line to the bottom of the result.
        val lcdHPx = with(density) { (outY + outH - inY).dp.toPx() }

        val padTop = 0.222f * inputFontSizePx
        val inputHeight = inputBox.height + padTop

        // A large result is shrunk to fit; a tall typed line makes it give up some more room.
        val resultFit = minOf(1f, outWPx / outputBox.width.coerceAtLeast(1f), 0.65f * lcdHPx / outputBox.height.coerceAtLeast(1f))
            .coerceAtLeast(0.45f)
        val outScale = if (displayOutput.isEmpty()) 1f else
            minOf(resultFit, maxOf(0.6f, (lcdHPx - inputHeight) / outputBox.height.coerceAtLeast(1f)))
        val outputHeight = if (displayOutput.isEmpty()) 0f else outputBox.height * outScale
        val inHPx = (lcdHPx - outputHeight).coerceAtLeast(0.35f * lcdHPx)

        val cursor = remember(inputBox) { inputBox.cursorRect() }
        // While typing, a tall line shrinks only a little and then scrolls with the cursor. A solved
        // line has no cursor to follow, so it shrinks until all of it can be seen.
        val smallest = if (cursor != null && showCursor) 0.65f else 0.4f
        val fit = (inHPx / inputHeight).coerceIn(smallest, 1f)
        val scroll = remember { FloatArray(2) }
        val margin = 0.8f * inputFontSizePx
        if (cursor == null || !showCursor) {
            scroll[0] = 0f
            scroll[1] = 0f
        } else {
            val cx = cursor.x * fit
            val top = cursor.y * fit
            val bottom = (cursor.y + cursor.height) * fit
            scroll[0] = scroll[0].coerceAtLeast(cx - inWPx + margin).coerceAtMost(cx - margin)
                .coerceIn(0f, (inputBox.width * fit - inWPx + margin).coerceAtLeast(0f))
            scroll[1] = scroll[1].coerceAtLeast(bottom + padTop - inHPx).coerceAtMost(top)
                .coerceIn(0f, (inputBox.height * fit + padTop - inHPx).coerceAtLeast(0f))
        }
        val scrollX = scroll[0]
        val scrollY = scroll[1]

        // A tap moves the cursor to the closest place it can stand.
        val handledTap = remember { arrayOfNulls<LcdTap>(1) }
        LaunchedEffect(tap) {
            if (tap == null || tap === handledTap[0]) return@LaunchedEffect
            handledTap[0] = tap
            val targetX = (tap.x * inWPx + scrollX - 0.111f * inputFontSizePx) / fit
            val targetY = (tap.y * lcdHPx + scrollY - padTop) / fit
            var bestSteps = 0
            var bestDistance = Float.MAX_VALUE
            for (direction in intArrayOf(-1, 1)) {
                var previous: String? = null
                for (steps in 0..80) {
                    val html = previewCursor(steps * direction) ?: return@LaunchedEffect
                    if (html == previous) break
                    previous = html
                    val rect = inputMeasurer.measure(HtmlToDisplayNode.parse(html), inputFontSizePx).cursorRect() ?: continue
                    val distance = abs(rect.x - targetX) + 2 * abs(rect.y + rect.height / 2 - targetY)
                    if (distance < bestDistance) {
                        bestDistance = distance
                        bestSteps = steps * direction
                    }
                }
            }
            onMoveCursor(bestSteps)
        }

        // Input Canvas
        Box(
            modifier = Modifier
                .offset(x = inX.dp, y = inY.dp)
                .size(width = inW.dp, height = with(density) { inHPx.toDp() })
                .clipToBounds()
        ) {
            MathCanvas(
                layoutBox = inputBox,
                regularTypeface = regularTypeface,
                italicTypeface = italicTypeface,
                rootFontSizePx = inputFontSizePx,
                scrollX = scrollX,
                scrollY = scrollY,
                scale = fit,
                showCursor = showCursor,
                staticCursor = staticCursor,
                alignRight = false,
                showArrows = true
            )
        }

        // Output Canvas
        Box(
            modifier = Modifier
                .offset(x = outX.dp, y = outY.dp)
                .size(width = outW.dp, height = outH.dp)
                .clipToBounds()
        ) {
            MathCanvas(
                layoutBox = outputBox,
                regularTypeface = regularTypeface,
                italicTypeface = italicTypeface,
                rootFontSizePx = rootFontSizePx,
                scale = outScale,
                showCursor = false,
                alignRight = true
            )
        }
    }
}
