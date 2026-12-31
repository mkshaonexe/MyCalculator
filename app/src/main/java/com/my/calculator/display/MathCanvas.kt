package com.my.calculator.display

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

private const val CURSOR_BLINK_MS = 530L

private fun LayoutBox.containsCursor(): Boolean {
    if (isCursor || node is DisplayNode.Cursor) return true
    for (ch in children) {
        if (ch.containsCursor()) return true
    }
    return false
}

@Composable
fun MathCanvas(
    layoutBox: LayoutBox,
    regularTypeface: Typeface,
    italicTypeface: Typeface,
    rootFontSizePx: Float,
    scrollX: Float = 0f,
    scrollY: Float = 0f,
    showCursor: Boolean = true,
    staticCursor: Boolean = false,
    alignRight: Boolean = false,
    availableWidth: Float = 0f,
    availableHeight: Float = 0f,
    modifier: Modifier = Modifier
) {
    val hasCursor = remember(layoutBox, showCursor) { showCursor && layoutBox.containsCursor() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isResumed = remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed.value = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Discrete blink state read only in draw phase: ~1.9 FPS instead of 120 FPS.
    // On low-RAM (<=3 GB) or Battery Saver devices (staticCursor=true), 0 idle redraws.
    val cursorVisibleState = remember { mutableStateOf(true) }
    val shouldBlink = hasCursor && !staticCursor && isResumed.value

    LaunchedEffect(shouldBlink, layoutBox) {
        cursorVisibleState.value = true
        if (!shouldBlink) return@LaunchedEffect
        while (true) {
            delay(CURSOR_BLINK_MS)
            cursorVisibleState.value = !cursorVisibleState.value
        }
    }

    // Remember native Skia Paint objects to avoid per-frame native heap churn.
    val textPaint = remember(regularTypeface, rootFontSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3F4266.toInt()
            textSize = rootFontSizePx
            typeface = regularTypeface
        }
    }

    val linePaint = remember(rootFontSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3F4266.toInt()
            strokeWidth = 0.111f * rootFontSizePx
            style = Paint.Style.STROKE
        }
    }

    val cursorPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF3F4266.toInt()
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cursorVisible = hasCursor && cursorVisibleState.value
        drawIntoCanvas { composeCanvas ->
            val nativeCanvas = composeCanvas.nativeCanvas
            nativeCanvas.save()

            val padLeft = if (!alignRight) 0.111f * rootFontSizePx else 0f
            val padTop = if (!alignRight) 0.222f * rootFontSizePx else 0f

            val startX = if (alignRight && availableWidth > layoutBox.width) {
                availableWidth - layoutBox.width
            } else {
                padLeft - scrollX
            }

            val startY = if (alignRight && availableHeight > layoutBox.height) {
                availableHeight - layoutBox.height
            } else {
                padTop - scrollY
            }

            nativeCanvas.translate(startX, startY)

            drawLayout(
                canvas = nativeCanvas,
                box = layoutBox,
                curX = 0f,
                curY = 0f,
                textPaint = textPaint,
                linePaint = linePaint,
                cursorPaint = cursorPaint,
                regularTypeface = regularTypeface,
                italicTypeface = italicTypeface,
                rootFontSizePx = rootFontSizePx,
                cursorVisible = cursorVisible
            )

            nativeCanvas.restore()
        }
    }
}

private fun drawLayout(
    canvas: Canvas,
    box: LayoutBox,
    curX: Float,
    curY: Float,
    textPaint: Paint,
    linePaint: Paint,
    cursorPaint: Paint,
    regularTypeface: Typeface,
    italicTypeface: Typeface,
    rootFontSizePx: Float,
    cursorVisible: Boolean
) {
    val x = curX + box.x
    val y = curY + box.y

    when (val node = box.node) {
        is DisplayNode.Text -> {
            textPaint.typeface = if (node.italic) italicTypeface else regularTypeface
            textPaint.textSize = if (box.fontSize > 0f) box.fontSize else rootFontSizePx
            canvas.drawText(node.text, x, y + box.ascent, textPaint)
        }
        is DisplayNode.Placeholder -> {
            textPaint.typeface = regularTypeface
            textPaint.textSize = if (box.fontSize > 0f) box.fontSize else rootFontSizePx
            canvas.drawText("▯", x, y + box.ascent, textPaint)
        }
        is DisplayNode.Cursor -> {
            if (cursorVisible) {
                canvas.drawLine(x, y, x, y + box.height, cursorPaint)
            }
        }
        is DisplayNode.Frac -> {
            for (ch in box.children) {
                drawLayout(
                    canvas, ch, x, y,
                    textPaint, linePaint, cursorPaint,
                    regularTypeface, italicTypeface, rootFontSizePx, cursorVisible
                )
            }
            if (box.children.size >= 2) {
                val topChild = box.children[0]
                val barY = y + topChild.height + 0.111f * rootFontSizePx
                val barW = box.width - 0.111f * rootFontSizePx
                canvas.drawLine(x, barY, x + barW, barY, linePaint)
            }
        }
        is DisplayNode.Sqrt -> {
            val sqrtFontSize = if (box.fontSize > 0f) box.fontSize else rootFontSizePx
            val barThickness = 0.111f * sqrtFontSize
            textPaint.typeface = regularTypeface
            textPaint.textSize = sqrtFontSize
            val sqrtW = textPaint.measureText("√")

            for (ch in box.children) {
                drawLayout(
                    canvas, ch, x, y,
                    textPaint, linePaint, cursorPaint,
                    regularTypeface, italicTypeface, rootFontSizePx, cursorVisible
                )
            }

            val scaleY = if (sqrtFontSize > 0f) box.height / sqrtFontSize else 1f
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(1f, scaleY)
            textPaint.typeface = regularTypeface
            textPaint.textSize = sqrtFontSize
            canvas.drawText("√", 0f, sqrtFontSize, textPaint)
            canvas.restore()

            val oldStrokeWidth = linePaint.strokeWidth
            val oldCap = linePaint.strokeCap
            linePaint.strokeWidth = barThickness
            linePaint.strokeCap = Paint.Cap.BUTT
            val barY = y + barThickness / 2f
            val startBarX = x + sqrtW - barThickness
            val endBarX = x + box.width
            canvas.drawLine(startBarX, barY, endBarX, barY, linePaint)
            linePaint.strokeWidth = oldStrokeWidth
            linePaint.strokeCap = oldCap
        }
        else -> {
            for (ch in box.children) {
                drawLayout(
                    canvas, ch, x, y,
                    textPaint, linePaint, cursorPaint,
                    regularTypeface, italicTypeface, rootFontSizePx, cursorVisible
                )
            }
        }
    }
}
