package com.my.calculator.display

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import kotlin.math.max

data class LayoutBox(
    val node: DisplayNode,
    var width: Float = 0f,
    var height: Float = 0f,
    var ascent: Float = 0f,
    var descent: Float = 0f,
    var x: Float = 0f,
    var y: Float = 0f,
    val children: MutableList<LayoutBox> = mutableListOf(),
    var isCursor: Boolean = false,
    var fontSize: Float = 0f
)

/** Where the cursor is, relative to the top left corner of the measured root box. */
data class CursorRect(val x: Float, val y: Float, val height: Float)

fun LayoutBox.cursorRect(originX: Float = 0f, originY: Float = 0f): CursorRect? {
    val left = originX + x
    val top = originY + y
    if (node is DisplayNode.Cursor) return CursorRect(left, top, height)
    for (child in children) {
        child.cursorRect(left, top)?.let { return it }
    }
    return null
}

class MathMeasurer(
    private val regularTypeface: Typeface,
    private val italicTypeface: Typeface,
    val rootFontSizePx: Float
) {
    private val scratchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = regularTypeface
        textSize = rootFontSizePx
        color = 0xFF3F4266.toInt()
    }

    /** Height of the middle of a digit above the baseline: fraction bars sit on this line. */
    private fun mathAxis(fontSize: Float): Float {
        scratchPaint.typeface = regularTypeface
        scratchPaint.textSize = fontSize
        val bounds = Rect()
        scratchPaint.getTextBounds("0", 0, 1, bounds)
        return -bounds.top / 2f
    }

    fun measure(node: DisplayNode, fontSize: Float = rootFontSizePx): LayoutBox {
        scratchPaint.typeface = regularTypeface
        scratchPaint.textSize = fontSize
        val fm = scratchPaint.fontMetrics
        val baseAscent = -fm.ascent
        val baseDescent = fm.descent
        val baseHeight = baseAscent + baseDescent
        val rem = rootFontSizePx

        return when (node) {
            is DisplayNode.Text -> {
                scratchPaint.typeface = if (node.italic) italicTypeface else regularTypeface
                scratchPaint.textSize = fontSize
                val w = scratchPaint.measureText(node.text)
                LayoutBox(node, width = w, height = baseHeight, ascent = baseAscent, descent = baseDescent, fontSize = fontSize)
            }
            is DisplayNode.Placeholder -> {
                val w = scratchPaint.measureText("▯")
                LayoutBox(node, width = w, height = baseHeight, ascent = baseAscent, descent = baseDescent, fontSize = fontSize)
            }
            is DisplayNode.Bracket -> {
                val w = scratchPaint.measureText("(")
                LayoutBox(node, width = w, height = baseHeight, ascent = baseAscent, descent = baseDescent, fontSize = fontSize)
            }
            is DisplayNode.Cursor -> {
                LayoutBox(node, width = 4f, height = baseHeight, ascent = baseAscent, descent = baseDescent, isCursor = true, fontSize = fontSize)
            }
            is DisplayNode.LineBreak -> {
                LayoutBox(node, width = 0f, height = baseHeight, ascent = baseAscent, descent = baseDescent, fontSize = fontSize)
            }
            is DisplayNode.Small -> {
                val content = measure(node.content, 0.72f * fontSize)
                val box = LayoutBox(node, width = content.width, height = content.height, ascent = content.ascent, descent = content.descent, fontSize = fontSize)
                box.children.add(content)
                box
            }
            is DisplayNode.Frac -> {
                val fracFontSize = 0.667f * rem
                val topBox = measure(node.top, fracFontSize)
                val bottomBox = measure(node.bottom, fracFontSize)
                val padLeft = 0.111f * rem
                val marginR = 0.111f * rem
                val barW = max(topBox.width, bottomBox.width) + 2 * padLeft
                val totalW = barW + marginR

                topBox.x = (barW - topBox.width) / 2f
                bottomBox.x = (barW - bottomBox.width) / 2f

                val barThickness = 0.111f * rem
                val gap = 0.111f * rem

                topBox.y = 0f
                bottomBox.y = topBox.height + barThickness + 2 * gap

                val totalH = bottomBox.y + bottomBox.height
                // The bar is level with the middle of the digits beside the fraction.
                val ascent = topBox.height + gap + barThickness / 2f + mathAxis(fontSize)
                val box = LayoutBox(node, width = totalW, height = totalH, ascent = ascent, descent = totalH - ascent, fontSize = fontSize)
                box.children.add(topBox)
                box.children.add(bottomBox)
                box
            }
            is DisplayNode.Integral -> {
                val limitSize = 0.6f * rem
                val body = measure(node.body, fontSize)
                val lower = measure(node.lower, limitSize)
                val upper = measure(node.upper, limitSize)
                val axis = mathAxis(fontSize)
                val gap = 0.1f * rem
                val height = max(
                    upper.height + lower.height + gap,
                    max(2 * (body.ascent - axis), 2 * (body.descent + axis))
                )
                val signWidth = 0.45f * fontSize
                val limitWidth = max(upper.width, lower.width) + gap
                val ascent = height / 2f + axis

                upper.x = signWidth
                upper.y = 0f
                lower.x = signWidth
                lower.y = height - lower.height
                body.x = signWidth + limitWidth
                body.y = ascent - body.ascent

                val box = LayoutBox(node, width = body.x + body.width + gap, height = height, ascent = ascent, descent = height - ascent, fontSize = fontSize)
                box.children.add(body)
                box.children.add(lower)
                box.children.add(upper)
                box
            }
            is DisplayNode.Sqrt -> {
                val radBox = measure(node.radicand, fontSize)
                scratchPaint.typeface = regularTypeface
                scratchPaint.textSize = fontSize
                val sqrtW = scratchPaint.measureText("√")
                val padR = 0.222f * fontSize
                val barThickness = 0.111f * fontSize
                val gap = 0.111f * fontSize
                val topPadding = barThickness + gap
                val totalW = sqrtW + radBox.width + padR
                val totalH = radBox.height + topPadding

                radBox.x = sqrtW
                radBox.y = topPadding

                val ascent = topPadding + radBox.ascent
                val descent = radBox.descent

                val box = LayoutBox(node, width = totalW, height = totalH, ascent = ascent, descent = descent, fontSize = fontSize)
                box.children.add(radBox)
                box
            }
            is DisplayNode.SupScript -> {
                val subFontSize = 0.667f * rem
                val contentBox = measure(node.content, subFontSize)
                val shiftUp = 0.45f * fontSize
                val ascent = contentBox.ascent + shiftUp
                val descent = max(0f, contentBox.descent - shiftUp)
                val totalH = ascent + descent
                contentBox.x = 0f
                contentBox.y = 0f
                val box = LayoutBox(node, width = contentBox.width, height = totalH, ascent = ascent, descent = descent, fontSize = fontSize)
                box.children.add(contentBox)
                box
            }
            is DisplayNode.SubScript -> {
                val subFontSize = 0.667f * rem
                val contentBox = measure(node.content, subFontSize)
                val shiftDown = 0.25f * fontSize
                val ascent = max(0f, contentBox.ascent - shiftDown)
                val descent = contentBox.descent + shiftDown
                val totalH = ascent + descent
                contentBox.x = 0f
                contentBox.y = if (contentBox.ascent < shiftDown) shiftDown - contentBox.ascent else 0f
                val box = LayoutBox(node, width = contentBox.width, height = totalH, ascent = ascent, descent = descent, fontSize = fontSize)
                box.children.add(contentBox)
                box
            }
            is DisplayNode.Pow -> {
                val baseBox = measure(node.base, fontSize)
                val subFontSize = 0.667f * rem
                val expBox = measure(node.exp, subFontSize)
                val shiftUp = 0.45f * fontSize
                val maxAscent = max(baseBox.ascent, expBox.ascent + shiftUp)
                val maxDescent = max(baseBox.descent, expBox.descent - shiftUp)
                val totalH = maxAscent + maxDescent
                val totalW = baseBox.width + expBox.width

                baseBox.x = 0f
                baseBox.y = maxAscent - baseBox.ascent

                expBox.x = baseBox.width
                expBox.y = maxAscent - (expBox.ascent + shiftUp)

                val box = LayoutBox(node, width = totalW, height = totalH, ascent = maxAscent, descent = maxDescent, fontSize = fontSize)
                box.children.add(baseBox)
                box.children.add(expBox)
                box
            }
            is DisplayNode.Row -> measureRow(node, fontSize, baseAscent, baseDescent)
        }
    }

    private fun measureRow(node: DisplayNode.Row, fontSize: Float, baseAscent: Float, baseDescent: Float): LayoutBox {
        val lines = mutableListOf(mutableListOf<LayoutBox>())
        for (child in node.children) {
            when {
                child is DisplayNode.LineBreak -> lines.add(mutableListOf())
                child is DisplayNode.Text && child.text.any { it == '(' || it == ')' } ->
                    splitBrackets(child).forEach { lines.last().add(measure(it, fontSize)) }
                else -> lines.last().add(measure(child, fontSize))
            }
        }
        // A trailing line break does not open an empty line.
        if (lines.size > 1 && lines.last().isEmpty()) lines.removeAt(lines.lastIndex)

        val box = LayoutBox(node, fontSize = fontSize)
        var curY = 0f
        var maxWidth = 0f
        var rootAscent = baseAscent
        lines.forEachIndexed { index, line ->
            stretchBrackets(line, baseAscent, baseDescent)
            raiseExponents(line, baseAscent)
            var curX = 0f
            var lineAscent = baseAscent
            var lineDescent = baseDescent
            for (cb in line) {
                cb.x = curX
                curX += cb.width
                lineAscent = max(lineAscent, cb.ascent)
                lineDescent = max(lineDescent, cb.descent)
            }
            for (cb in line) cb.y = curY + lineAscent - cb.ascent
            if (index == 0) rootAscent = lineAscent
            maxWidth = max(maxWidth, curX)
            curY += lineAscent + lineDescent
            if (index < lines.lastIndex) curY += 0.15f * fontSize
            box.children.addAll(line)
        }

        box.width = maxWidth
        box.height = curY
        box.ascent = rootAscent
        box.descent = max(0f, curY - rootAscent)
        return box
    }

    private fun splitBrackets(node: DisplayNode.Text): List<DisplayNode> {
        val parts = mutableListOf<DisplayNode>()
        var start = 0
        node.text.forEachIndexed { i, c ->
            if (c == '(' || c == ')') {
                if (i > start) parts.add(node.copy(text = node.text.substring(start, i)))
                parts.add(DisplayNode.Bracket(open = c == '('))
                start = i + 1
            }
        }
        if (start < node.text.length) parts.add(node.copy(text = node.text.substring(start)))
        return parts
    }

    /** Gives each bracket the height of the content up to its partner (or the end of the line). */
    private fun stretchBrackets(line: List<LayoutBox>, baseAscent: Float, baseDescent: Float) {
        fun stretch(from: Int, to: Int, brackets: List<Int>) {
            var ascent = baseAscent
            var descent = baseDescent
            for (i in from until to) {
                val cb = line[i]
                if (cb.node is DisplayNode.SupScript || cb.node is DisplayNode.SubScript) continue
                ascent = max(ascent, cb.ascent)
                descent = max(descent, cb.descent)
            }
            for (i in brackets) {
                line[i].ascent = ascent
                line[i].descent = descent
                line[i].height = ascent + descent
            }
        }

        val open = ArrayDeque<Int>()
        line.forEachIndexed { i, cb ->
            val bracket = cb.node as? DisplayNode.Bracket ?: return@forEachIndexed
            if (bracket.open) {
                open.addLast(i)
            } else {
                val partner = open.removeLastOrNull()
                if (partner == null) stretch(0, i, listOf(i)) else stretch(partner + 1, i, listOf(partner, i))
            }
        }
        while (open.isNotEmpty()) {
            val i = open.removeLast()
            stretch(i + 1, line.size, listOf(i))
        }
    }

    /** An exponent after a tall bracket or fraction goes to its top, not to its middle. */
    private fun raiseExponents(line: List<LayoutBox>, baseAscent: Float) {
        for (i in 1 until line.size) {
            val cb = line[i]
            if (cb.node !is DisplayNode.SupScript) continue
            val extra = line[i - 1].ascent - baseAscent
            if (extra > 0f && line[i - 1].node !is DisplayNode.SupScript) {
                cb.ascent += extra
                cb.height += extra
            }
        }
    }
}
