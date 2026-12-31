package com.my.calculator.ui

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.core.graphics.PathParser
import com.my.calculator.generated.CALC_VIEWPORT_HEIGHT
import com.my.calculator.generated.CALC_VIEWPORT_WIDTH
import com.my.calculator.generated.OVERLAY_VECTORS

private data class PreparedOverlayPath(
    val tx: Float,
    val ty: Float,
    val fillArgb: Int,
    val strokeArgb: Int,
    val strokeWidth: Float,
    val cap: Paint.Cap,
    val join: Paint.Join,
    val path: Path
)

private fun parseCap(name: String): Paint.Cap = when (name) {
    "ROUND" -> Paint.Cap.ROUND
    "SQUARE" -> Paint.Cap.SQUARE
    else -> Paint.Cap.BUTT
}

private fun parseJoin(name: String): Paint.Join = when (name) {
    "ROUND" -> Paint.Join.ROUND
    "BEVEL" -> Paint.Join.BEVEL
    else -> Paint.Join.MITER
}

@Composable
fun IndicatorLayer(
    modes: Map<String, Boolean>,
    calcMode: String,
    angleMode: String,
    roundingMode: String,
    isComma: Boolean = false,
    modifier: Modifier = Modifier
) {
    val prepared = remember {
        OVERLAY_VECTORS.mapValues { (_, list) ->
            list.map { p ->
                PreparedOverlayPath(
                    tx = p.tx,
                    ty = p.ty,
                    fillArgb = p.fillArgb,
                    strokeArgb = p.strokeArgb,
                    strokeWidth = p.strokeWidth,
                    cap = parseCap(p.cap),
                    join = parseJoin(p.join),
                    path = PathParser.createPathFromPathData(p.pathData)
                )
            }
        }
    }

    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val strokePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    // The CALC key has no printed label, so EQN mode marks it as the "=" key.
    val equalsSignPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF7001E.toInt()
            textSize = 170f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val scaleX = size.width / CALC_VIEWPORT_WIDTH
        val scaleY = size.height / CALC_VIEWPORT_HEIGHT

        drawIntoCanvas { composeCanvas ->
            val nativeCanvas = composeCanvas.nativeCanvas
            nativeCanvas.save()
            nativeCanvas.scale(scaleX, scaleY)

            fun drawKey(key: String) {
                val paths = prepared[key] ?: return
                for (p in paths) {
                    nativeCanvas.save()
                    if (p.tx != 0f || p.ty != 0f) {
                        nativeCanvas.translate(p.tx, p.ty)
                    }
                    if (p.fillArgb != 0) {
                        fillPaint.color = p.fillArgb
                        nativeCanvas.drawPath(p.path, fillPaint)
                    }
                    if (p.strokeArgb != 0 && p.strokeWidth > 0f) {
                        strokePaint.color = p.strokeArgb
                        strokePaint.strokeWidth = p.strokeWidth
                        strokePaint.strokeCap = p.cap
                        strokePaint.strokeJoin = p.join
                        nativeCanvas.drawPath(p.path, strokePaint)
                    }
                    nativeCanvas.restore()
                }
            }

            // Comma / decimal dot label on keypad (no full-screen Bitmap!)
            drawKey(if (isComma) "label_comma_de" else "label_comma_en")

            // LCD status indicators (no full-screen Bitmaps!)
            if (modes["shift"] == true) drawKey("ind_shift")
            if (modes["alpha"] == true) drawKey("ind_alpha")
            if (modes["STO"] == true) drawKey("ind_sto")
            if (calcMode == "CMPLX") drawKey("ind_cmplx")
            if (calcMode == "EQN") nativeCanvas.drawText("=", 377f, 2230f, equalsSignPaint)
            if (roundingMode.startsWith("Fix")) drawKey("ind_fix")
            when (angleMode) {
                "Deg" -> drawKey("ind_deg")
                "Rad" -> drawKey("ind_rad")
                "Gra" -> drawKey("ind_gra")
            }

            nativeCanvas.restore()
        }
    }
}
