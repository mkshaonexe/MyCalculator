package com.my.calculator.display

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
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
import kotlin.math.max

private const val CURSOR_BLINK_MS = 530L
private val LCD_INK = 0xFF3F4266.toInt()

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
    scale: Float = 1f,
    showCursor: Boolean = true,
    staticCursor: Boolean = false,
    alignRight: Boolean = false,
    showArrows: Boolean = false,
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
            color = LCD_INK
            textSize = rootFontSizePx
            typeface = regularTypeface
        }
    }

    val linePaint = remember(rootFontSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LCD_INK
            strokeWidth = 0.111f * rootFontSizePx
            style = Paint.Style.STROKE
        }
    }

    val cursorPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LCD_INK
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
            val width = layoutBox.width * scale
            val height = layoutBox.height * scale

            // Results hug the bottom right corner; typed lines start at the top left.
            val startX = if (alignRight) max(0f, size.width - width) else padLeft - scrollX
            val startY = if (alignRight) max(0f, size.height - height) else padTop - scrollY

            nativeCanvas.translate(startX, startY)
            nativeCanvas.scale(scale, scale)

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

            // Small triangles show that part of the line is off screen, like on the real LCD.
            if (showArrows) {
                textPaint.typeface = regularTypeface
                textPaint.textSize = 0.45f * rootFontSizePx
                val y = size.height - textPaint.fontMetrics.descent
                if (scrollX > 1f) nativeCanvas.drawText("◀", 0f, y, textPaint)
                if (width + padLeft - scrollX > size.width + 1f) {
                    nativeCanvas.drawText("▶", size.width - textPaint.measureText("▶"), y, textPaint)
                }
            }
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
        is DisplayNode.Bracket -> {
            val fontSize = if (box.fontSize > 0f) box.fontSize else rootFontSizePx
            textPaint.typeface = regularTypeface
            textPaint.textSize = fontSize
            val normal = textPaint.fontMetrics.let { it.descent - it.ascent }
            if (box.height <= normal * 1.15f) {
                canvas.drawText(if (node.open) "(" else ")", x, y + box.ascent, textPaint)
            } else {
                val near = if (node.open) x + box.width * 0.75f else x + box.width * 0.25f
                val far = if (node.open) x + box.width * 0.05f else x + box.width * 0.95f
                val inset = box.height * 0.04f
                val path = Path().apply {
                    moveTo(near, y + inset)
                    cubicTo(far, y + box.height * 0.22f, far, y + box.height * 0.78f, near, y + box.height - inset)
                }
                strokeThin(canvas, path, linePaint, 0.08f * fontSize)
            }
        }
        is DisplayNode.Integral -> {
            val fontSize = if (box.fontSize > 0f) box.fontSize else rootFontSizePx
            val w = 0.45f * fontSize
            val path = Path().apply {
                moveTo(x + w, y + box.height * 0.06f)
                cubicTo(x + w * 0.35f, y - box.height * 0.04f, x + w * 0.55f, y + box.height * 0.3f, x + w * 0.5f, y + box.height * 0.5f)
                cubicTo(x + w * 0.45f, y + box.height * 0.7f, x + w * 0.65f, y + box.height * 1.04f, x, y + box.height * 0.94f)
            }
            strokeThin(canvas, path, linePaint, 0.09f * fontSize)
            for (ch in box.children) {
                drawLayout(
                    canvas, ch, x, y,
                    textPaint, linePaint, cursorPaint,
                    regularTypeface, italicTypeface, rootFontSizePx, cursorVisible
                )
            }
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
                val barY = y + topChild.height + 0.167f * rootFontSizePx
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

private fun strokeThin(canvas: Canvas, path: Path, paint: Paint, width: Float) {
    val previous = paint.strokeWidth
    paint.strokeWidth = width
    canvas.drawPath(path, paint)
    paint.strokeWidth = previous
}
