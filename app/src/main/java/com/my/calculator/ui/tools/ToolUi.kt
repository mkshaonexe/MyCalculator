package com.my.calculator.ui.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.my.calculator.core.format.NumberFormatter
import com.my.calculator.core.math.EvalResult
import com.my.calculator.core.math.MathEngine
import com.my.calculator.core.math.MathValue
import com.my.calculator.core.tools.TypedExpression

/** Settings the tool screens need to read and show numbers like the calculator does. */
data class ToolContext(val angleMode: String, val userLang: String) {

    /** Accepts plain numbers as well as input such as 1/3, -2.5 or sqrt(2). */
    fun number(text: String): Double? {
        val expr = TypedExpression.prepare(text.replace(',', '.'), angleMode)
        if (expr.isBlank()) return null
        val result = MathEngine.evaluate(expr) as? EvalResult.Success ?: return null
        return (result.value as? MathValue.Real)?.value
    }

    fun show(value: Double): String = NumberFormatter.formatDouble(value, "decimal", userLang)
        .replace("<span class=\"pow10\">×⒑</span><span class=\"pow_top\">", "×10^")
        .replace("</span>", "")
}

internal val SheetBg = Color(0xFF1A1C26)
internal val SheetBorder = Color(0xFF2D3142)
internal val CardBg = Color(0xFF232634)
internal val Active = Color(0xFF5E7CE2)
internal val TextPrimary = Color(0xFFF3F5FA)
internal val TextMuted = Color(0xFF8F97AD)

@Composable
fun ToolDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SheetBg,
            border = BorderStroke(1.dp, SheetBorder),
            modifier = Modifier
                .safeDrawingPadding()
                .imePadding()
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.9f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Chip("✕", onClick = onDismiss)
                }
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun Chip(label: String, selected: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Active else CardBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ChipRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = TextStyle(color = TextPrimary, fontSize = 15.sp),
        cursorBrush = SolidColor(TextPrimary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        singleLine = lines == 1,
        minLines = lines,
        modifier = modifier,
        decorationBox = { inner ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(label, color = TextMuted, fontSize = 10.sp)
                inner()
            }
        }
    )
}

/** A result box; tapping it copies the text. */
@Composable
fun ResultCard(text: String) {
    if (text.isEmpty()) return
    val context = LocalContext.current
    Text(
        text,
        color = TextPrimary,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CardBg)
            .clickable { copyText(context, text) }
            .padding(12.dp)
    )
}

@Composable
fun Note(text: String) {
    Text(text, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
}
