package com.my.calculator.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.my.calculator.data.CalculatorSettings
import com.my.calculator.ui.tools.reportIssue

private val SheetBg = Color(0xFF1A1C26)
private val SheetBorder = Color(0xFF2D3142)
private val CardBg = Color(0xFF232634)
private val SegmentTrack = Color(0xFF12141C)
private val SegmentActive = Color(0xFF4F5973)
private val SwitchOnTrack = Color(0xFF5E7CE2)
private val SwitchOffTrack = Color(0xFF363B4E)
private val TextPrimary = Color(0xFFF3F5FA)
private val TextMuted = Color(0xFF8F97AD)
private val LinkColor = Color(0xFF7CB7FF)
private val ChipBg = Color(0xFF282C3C)

private const val DEVELOPER_NAME = "MK Shaon Labs"
private const val DEVELOPER_EMAIL = "hi@mkshaon.com"
private const val PRIVACY_POLICY_URL = "https://github.com/mkshaonexe/MyCalculator/blob/main/PRIVACY_POLICY.md"

@Composable
fun SettingsSheet(
    settings: CalculatorSettings,
    onUpdatePreferDecimal: (Boolean) -> Unit,
    onUpdateDecimalFormat: (String) -> Unit,
    onOpenLicenses: () -> Unit,
    onDismiss: () -> Unit,
    onUpdateVibrate: (Boolean) -> Unit,
    onUpdateDigitGrouping: (String) -> Unit,
    onOpenTool: (Tool) -> Unit
) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.3"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SheetBg,
            border = BorderStroke(1.dp, SheetBorder),
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 292.dp)
                .fillMaxWidth(0.84f)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Header: Title + Version badge + Compact Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Settings",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ChipBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v$versionName",
                                color = TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(ChipBg)
                            .clickable(role = Role.Button, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(9.dp)) {
                            val stroke = 1.6.dp.toPx()
                            drawLine(
                                color = TextMuted,
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = TextMuted,
                                start = Offset(size.width, 0f),
                                end = Offset(0f, size.height),
                                strokeWidth = stroke,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Decimal Format segmented control
                Text(
                    text = "DECIMAL FORMAT",
                    color = TextMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                    modifier = Modifier.padding(start = 2.dp, bottom = 5.dp)
                )
                val isPoint = !CalculatorViewModel.isCommaDecimal(settings.decimalFormat)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(SegmentTrack)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    SegmentOption(
                        label = "π = 3.14159",
                        selected = isPoint,
                        onClick = { onUpdateDecimalFormat("point") },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentOption(
                        label = "π = 3,14159",
                        selected = !isPoint,
                        onClick = { onUpdateDecimalFormat("comma") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact toggle card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBg)
                ) {
                    CompactSwitchRow(
                        title = "Prefer decimal numbers",
                        checked = settings.preferDecimal,
                        onToggle = { onUpdatePreferDecimal(!settings.preferDecimal) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBg)
                ) {
                    CompactSwitchRow(
                        title = "Key vibration",
                        checked = settings.vibrate,
                        onToggle = { onUpdateVibrate(!settings.vibrate) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("DIGIT SEPARATOR (RESULTS)", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(SegmentTrack)
                        .padding(3.dp)
                ) {
                    listOf("off" to "Off", "thousand" to "1,234,567", "lakh" to "12,34,567").forEach { (value, label) ->
                        SegmentOption(
                            label = label,
                            selected = settings.digitGrouping == value,
                            onClick = { onUpdateDigitGrouping(value) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("TOOLS", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Tool.entries.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { tool ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardBg)
                                    .clickable(role = Role.Button) { onOpenTool(tool) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(tool.title, color = TextPrimary, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SegmentActive)
                        .clickable(role = Role.Button) { reportIssue(context) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Report a problem / request a feature", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Compact Developer card (MK Shaon & email only)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardBg)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = "DEVELOPER",
                        color = TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.7.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DEVELOPER_NAME,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = DEVELOPER_EMAIL,
                        color = LinkColor,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            context.openSafe(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$DEVELOPER_EMAIL"))
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Privacy Policy",
                            color = LinkColor,
                            fontSize = 11.5.sp,
                            modifier = Modifier.clickable(role = Role.Button) {
                                context.openSafe(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL))
                                )
                            }
                        )
                        Text(
                            text = "Licenses",
                            color = LinkColor,
                            fontSize = 11.5.sp,
                            modifier = Modifier.clickable(role = Role.Button) {
                                onOpenLicenses()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) SegmentActive else Color.Transparent,
        animationSpec = tween(150),
        label = "segmentBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else TextMuted,
        animationSpec = tween(150),
        label = "segmentText"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun CompactSwitchRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clickable(
                role = Role.Switch,
                onClick = onToggle
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        CompactToggle(checked = checked, onToggle = onToggle)
    }
}

@Composable
private fun CompactToggle(
    checked: Boolean,
    onToggle: () -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) SwitchOnTrack else SwitchOffTrack,
        animationSpec = tween(150),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 14.dp else 0.dp,
        animationSpec = tween(150),
        label = "switchThumb"
    )

    Box(
        modifier = Modifier
            .width(34.dp)
            .height(20.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(14.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

private fun Context.openSafe(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}
