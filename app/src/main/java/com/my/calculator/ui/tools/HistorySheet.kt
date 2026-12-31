package com.my.calculator.ui.tools

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.my.calculator.data.HistoryEntry
import com.my.calculator.display.PlainText

private val LcdBg = Color(0xFF8A9A92)
private val LcdInk = Color(0xFF1F2340)
private const val PAGE = 30

@Composable
fun HistorySheet(
    entries: List<HistoryEntry>,
    onRestore: (HistoryEntry) -> Unit,
    onCopy: (String) -> Unit,
    onRemove: (HistoryEntry) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    var confirmClear by remember { mutableStateOf(false) }
    val shown = entries.filter { filter == "All" || (filter == "Solved") == it.solved }

    var pageSize by remember { mutableIntStateOf(PAGE) }
    ToolDialog("History", onDismiss) {
        ChipRow {
            listOf("All", "Solved", "Typed").forEach { Chip(it, filter == it) { filter = it } }
            if (entries.isNotEmpty()) {
                Chip(if (confirmClear) "Tap again to clear" else "Clear all") {
                    if (confirmClear) onClear()
                    confirmClear = !confirmClear
                }
            }
        }
        if (shown.isEmpty()) {
            Note("Nothing here yet. Every calculation you solve, and every line you clear with AC, is kept here.")
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.take(pageSize).forEach { entry ->
                val expression = PlainText.of(entry.display)
                val result = entry.result?.let { PlainText.of(it) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(LcdBg)
                        .clickable { onRestore(entry) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(expression, color = LcdInk, fontSize = 17.sp)
                    Text(
                        result?.let { "= $it" } ?: "not solved",
                        color = LcdInk,
                        fontSize = if (result != null) 19.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.End)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            DateUtils.getRelativeTimeSpanString(entry.time).toString(),
                            color = LcdInk, fontSize = 11.sp, modifier = Modifier.weight(1f)
                        )
                        Text("Copy", color = LcdInk, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onCopy(result ?: expression) }.padding(8.dp))
                        Text("Delete", color = LcdInk, fontSize = 12.sp,
                            modifier = Modifier.clickable { onRemove(entry) }.padding(8.dp))
                    }
                }
            }
            if (shown.size > pageSize) Chip("Show older") { pageSize += PAGE }
        }
    }
}
