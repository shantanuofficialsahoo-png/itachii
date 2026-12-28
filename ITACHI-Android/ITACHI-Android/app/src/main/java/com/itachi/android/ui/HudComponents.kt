package com.itachi.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.android.core.ApprovalItem
import com.itachi.android.core.Phrase
import com.itachi.android.core.ResearchCard
import com.itachi.android.core.StepProgress
import com.itachi.android.core.WorkTask
import com.itachi.android.system.StorageBar
import com.itachi.android.system.TelemetrySnapshot

/**
 * Chamfered glass holographic HUD card mirroring ITACHI's cockpit.jpg frames.
 */
@Composable
fun ChamferedHudCard(
    title: String,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = ItachiColors.accent(deepFocus)
    val bg = ItachiColors.panelBg(deepFocus)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val cut = 14.dp.toPx()
                val w = size.width
                val h = size.height
                val p = Path().apply {
                    moveTo(cut, 0f)
                    lineTo(w - cut, 0f)
                    lineTo(w, cut)
                    lineTo(w, h - cut)
                    lineTo(w - cut, h)
                    lineTo(cut, h)
                    lineTo(0f, h - cut)
                    lineTo(0f, cut)
                    close()
                }
                drawPath(path = p, color = bg)
                drawPath(path = p, color = accent.copy(alpha = 0.52f), style = Stroke(width = 1.4.dp.toPx()))
                // Subtle top accent bar
                drawLine(
                    color = accent.copy(alpha = 0.9f),
                    start = Offset(cut, 0f),
                    end = Offset(cut + 42.dp.toPx(), 0f),
                    strokeWidth = 2.6.dp.toPx()
                )
            }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title.uppercase(),
                fontFamily = OxaniumFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = accent
            )
            if (trailing != null) {
                Text(
                    text = trailing,
                    fontFamily = OxaniumFont,
                    fontSize = 11.sp,
                    color = ItachiColors.Mist
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(accent.copy(alpha = 0.2f))
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
fun TopTelemetryBar(
    isListening: Boolean,
    statusLine: String,
    deepFocus: Boolean,
    nowMillis: Long,
    onMicClick: () -> Unit,
    onStatusClick: () -> Unit
) {
    val accent = ItachiColors.accent(deepFocus)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Mic pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ItachiColors.panelBg(deepFocus))
                .border(1.dp, if (isListening) ItachiColors.Verified else accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .clickable { onMicClick() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = "Microphone",
                tint = if (isListening) ItachiColors.Verified else ItachiColors.Gold,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (isListening) "Listening" else "Mic ready",
                fontFamily = OxaniumFont,
                fontSize = 10.sp,
                color = ItachiColors.Ice
            )
        }

        // Digital Clock & Date
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "ITACHI",
                fontFamily = OxaniumFont,
                fontSize = 9.sp,
                letterSpacing = 2.5.sp,
                color = accent.copy(alpha = 0.85f)
            )
            Text(
                text = Phrase.clock(nowMillis),
                fontFamily = OxaniumFont,
                fontWeight = FontWeight.Medium,
                fontSize = 24.sp,
                color = ItachiColors.Ice
            )
            Text(
                text = Phrase.fullDate(nowMillis),
                fontFamily = AnekFont,
                fontSize = 11.sp,
                color = ItachiColors.Mist
            )
        }

        // Core status pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ItachiColors.panelBg(deepFocus))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                .clickable { onStatusClick() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (statusLine.contains("Offline") || statusLine.contains("stop")) ItachiColors.Gold else accent)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = statusLine.take(14),
                fontFamily = OxaniumFont,
                fontSize = 10.sp,
                color = ItachiColors.Ice,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SystemStatusCard(telemetry: TelemetrySnapshot, deepFocus: Boolean, modifier: Modifier = Modifier) {
    val accent = ItachiColors.accent(deepFocus)
    ChamferedHudCard(title = "System Status", deepFocus = deepFocus, trailing = telemetry.networkLabel, modifier = modifier) {
        HudMeterRow("Processor", "${telemetry.cpuPercent}%", telemetry.cpuPercent / 100f, accent)
        Spacer(Modifier.height(8.dp))
        HudMeterRow("Memory", "${telemetry.ramPercent}% (${"%.1f".format(telemetry.ramUsedGb)}G)", telemetry.ramPercent / 100f, accent)
        Spacer(Modifier.height(8.dp))
        val batColor = if (telemetry.batteryPercent < 20) ItachiColors.Danger else if (telemetry.isCharging) ItachiColors.Verified else accent
        HudMeterRow("Battery", "${telemetry.batteryPercent}% · ${"%.1f".format(telemetry.batteryTempC)}°C", telemetry.batteryPercent / 100f, batColor)
        Spacer(Modifier.height(8.dp))
        HudMeterRow("Storage", "${"%.0f".format(telemetry.storageFreeGb)} GB free", telemetry.storageUsedFraction, ItachiColors.Gold)
    }
}

@Composable
private fun HudMeterRow(label: String, value: String, fraction: Float, color: Color) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
            Text(value, fontFamily = OxaniumFont, fontSize = 11.sp, color = ItachiColors.Ice)
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF172230))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color)))
            )
        }
    }
}

/**
 * Isometric 3D glowing bar graph inspired by "PROCESSOR CORES" in cockpit.jpg / deep-focus.jpg.
 */
@Composable
fun CoreActivityGraphCard(telemetry: TelemetrySnapshot, deepFocus: Boolean, modifier: Modifier = Modifier) {
    val accent = ItachiColors.accent(deepFocus)
    val bright = ItachiColors.accentBright(deepFocus)
    ChamferedHudCard(title = "Processor Cores", deepFocus = deepFocus, trailing = "${telemetry.coreCount} cores", modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val count = telemetry.coreHistory.size.coerceAtLeast(1)
            val gap = 8.dp.toPx()
            val barW = ((size.width - gap * (count + 1)) / count).coerceAtLeast(8f)
            val maxH = size.height - 16.dp.toPx()
            val depthX = 6.dp.toPx()
            val depthY = 5.dp.toPx()

            telemetry.coreHistory.forEachIndexed { idx, value ->
                val h = (maxH * value.coerceIn(0.12f, 1f))
                val x = gap + idx * (barW + gap)
                val y = size.height - h - 4.dp.toPx()

                // Front glowing column
                drawRect(
                    brush = Brush.verticalGradient(listOf(ItachiColors.Ice.copy(alpha = 0.9f), bright, accent.copy(alpha = 0.25f))),
                    topLeft = Offset(x, y),
                    size = Size(barW, h)
                )
                // 3D Top bevel
                val top = Path().apply {
                    moveTo(x, y)
                    lineTo(x + depthX, y - depthY)
                    lineTo(x + barW + depthX, y - depthY)
                    lineTo(x + barW, y)
                    close()
                }
                drawPath(top, color = ItachiColors.Ice.copy(alpha = 0.85f))
                // 3D Side bevel
                val side = Path().apply {
                    moveTo(x + barW, y)
                    lineTo(x + barW + depthX, y - depthY)
                    lineTo(x + barW + depthX, y + h - depthY)
                    lineTo(x + barW, y + h)
                    close()
                }
                drawPath(side, color = accent.copy(alpha = 0.45f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("Height is live load · updated every 2.5s", fontFamily = AnekFont, fontSize = 11.sp, color = ItachiColors.Dim)
    }
}

@Composable
fun StorageBarsCard(bars: List<StorageBar>, freeGb: Float, deepFocus: Boolean, modifier: Modifier = Modifier) {
    val accent = ItachiColors.accent(deepFocus)
    ChamferedHudCard(title = "Storage & Resources", deepFocus = deepFocus, trailing = "${"%.0f".format(freeGb)} GB free", modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEachIndexed { idx, bar ->
                val barColor = when (idx) {
                    0 -> ItachiColors.Gold
                    2 -> ItachiColors.Verified
                    else -> accent
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(58.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF141D29))
                            .border(1.dp, barColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((58 * bar.usedFraction.coerceIn(0.10f, 1f)).dp)
                                .background(Brush.verticalGradient(listOf(ItachiColors.Ice.copy(alpha = 0.85f), barColor)))
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(bar.label, fontFamily = OxaniumFont, fontSize = 10.sp, color = ItachiColors.Ice)
                }
            }
        }
    }
}

@Composable
fun TodayTimelineCard(
    tasks: List<WorkTask>,
    deepFocus: Boolean,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = ItachiColors.accent(deepFocus)
    ChamferedHudCard(title = "Today", deepFocus = deepFocus, trailing = "${tasks.size} active", modifier = modifier) {
        if (tasks.isEmpty()) {
            Text("Nothing scheduled yet. Say or type 'add task ...'", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
        } else {
            tasks.take(5).forEachIndexed { idx, t ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onComplete(t.id) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Glowing timeline rail dot
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (idx == 0) ItachiColors.Gold else accent)
                        )
                        if (idx < tasks.take(5).lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(1.5.dp)
                                    .height(22.dp)
                                    .background(accent.copy(alpha = 0.3f))
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = t.title,
                            fontFamily = AnekFont,
                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 14.sp,
                            color = ItachiColors.Ice,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = buildString {
                            if (t.dueAt != null) append("${Phrase.day(t.dueAt)} · ${Phrase.clock(t.dueAt)}")
                            else append("${t.estimateMinutes} min")
                        }
                        Text(meta, fontFamily = OxaniumFont, fontSize = 10.sp, color = if (idx == 0) ItachiColors.Gold else ItachiColors.Mist)
                    }
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Mark done",
                        tint = accent.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceAssistantCard(
    isListening: Boolean,
    partial: String,
    lastAnswer: String,
    audioLevel: Float,
    deepFocus: Boolean,
    onTalkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = ItachiColors.accent(deepFocus)
    ChamferedHudCard(title = "Voice Assistant", deepFocus = deepFocus, trailing = if (isListening) "LIVE" else "STANDBY", modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onTalkClick() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                    contentDescription = "Talk",
                    tint = if (isListening) ItachiColors.Verified else accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isListening && partial.isNotBlank() -> partial
                        isListening -> "Listening… speak in English, বাংলা or हिंदी"
                        lastAnswer.isNotBlank() -> lastAnswer
                        else -> "Tap the eye or Talk to speak with ITACHI"
                    },
                    fontFamily = AnekFont,
                    fontSize = 13.sp,
                    color = ItachiColors.Ice,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (isListening || audioLevel > 0.05f) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (i in 0 until 14) {
                            val h = (4f + (audioLevel * 18f) * (0.4f + ((i * 31) % 7) / 10f)).coerceIn(4f, 22f)
                            Box(
                                Modifier
                                    .width(4.dp)
                                    .height(h.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isListening) ItachiColors.Verified else accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Source-node convergence research card inspired by research.jpg.
 */
@Composable
fun ResearchNodeCard(card: ResearchCard, deepFocus: Boolean, modifier: Modifier = Modifier) {
    val accent = ItachiColors.accent(deepFocus)
    ChamferedHudCard(
        title = "Research · ${card.title}",
        deepFocus = deepFocus,
        trailing = "${card.sourceCount} sources",
        modifier = modifier
    ) {
        Text(
            text = card.answer,
            fontFamily = AnekFont,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            color = ItachiColors.Ice
        )
        if (card.findings.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            card.findings.take(4).forEach { f ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (f.verified) ItachiColors.Verified else ItachiColors.Gold)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(f.claim, fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Ice)
                        if (f.sources.isNotEmpty()) {
                            Text(f.sources.joinToString(" · "), fontFamily = OxaniumFont, fontSize = 10.sp, color = accent)
                        }
                    }
                }
            }
        }
        if (card.unknown.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("Open question: ${card.unknown}", fontFamily = AnekFont, fontSize = 11.sp, color = ItachiColors.Mist)
        }
    }
}

@Composable
fun StepProgressCard(progress: StepProgress, deepFocus: Boolean) {
    val accent = ItachiColors.accent(deepFocus)
    ChamferedHudCard(
        title = "Agent Execution · ${progress.state.uppercase()}",
        deepFocus = deepFocus,
        trailing = "${progress.currentIndex}/${progress.steps.size}"
    ) {
        progress.steps.forEachIndexed { idx, s ->
            val dotColor = when {
                idx < progress.currentIndex -> ItachiColors.Verified
                idx == progress.currentIndex -> accent
                else -> ItachiColors.Dim
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                Spacer(Modifier.width(8.dp))
                Text(s, fontFamily = AnekFont, fontSize = 12.sp, color = if (idx <= progress.currentIndex) ItachiColors.Ice else ItachiColors.Mist)
            }
        }
    }
}

@Composable
fun ApprovalBanner(approval: ApprovalItem, onApprove: () -> Unit, onDecline: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xEE1F160A))
            .border(1.4.dp, ItachiColors.Gold, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ItachiColors.Gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("GUARDIAN APPROVAL", fontFamily = OxaniumFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ItachiColors.Gold)
        }
        Spacer(Modifier.height(6.dp))
        Text(approval.summary, fontFamily = AnekFont, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = ItachiColors.Ice)
        Text(approval.reason, fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ItachiColors.Gold)
                    .clickable { onApprove() }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Approve", fontFamily = OxaniumFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ItachiColors.Ground)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, ItachiColors.Mist.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .clickable { onDecline() }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Decline", fontFamily = OxaniumFont, fontSize = 12.sp, color = ItachiColors.Ice)
            }
        }
    }
}

@Composable
fun BottomCockpitDock(
    deepFocus: Boolean,
    isListening: Boolean,
    onTalk: () -> Unit,
    onType: () -> Unit,
    onToday: () -> Unit,
    onSystem: () -> Unit,
    onResearch: () -> Unit,
    onDeepFocus: () -> Unit,
    onSettings: () -> Unit,
    onStop: () -> Unit
) {
    val accent = ItachiColors.accent(deepFocus)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ItachiColors.panelBg(deepFocus))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockIcon(Icons.Rounded.Mic, "Talk", if (isListening) ItachiColors.Verified else accent, isListening, onTalk)
        DockIcon(Icons.Rounded.Keyboard, "Type", accent, false, onType)
        DockIcon(Icons.Rounded.Schedule, "Today", accent, false, onToday)
        DockIcon(Icons.Rounded.Memory, "Sys", accent, false, onSystem)
        DockIcon(Icons.Rounded.Science, "Lab", accent, false, onResearch)
        DockIcon(Icons.Rounded.AutoAwesome, "Focus", ItachiColors.Gold, deepFocus, onDeepFocus)
        DockIcon(Icons.Rounded.Settings, "Config", accent, false, onSettings)
        DockIcon(Icons.Rounded.Close, "Stop", ItachiColors.Danger, false, onStop)
    }
}

@Composable
private fun DockIcon(
    icon: ImageVector,
    label: String,
    color: Color,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (active) color.copy(alpha = 0.25f) else Color.Transparent)
                .border(1.dp, color.copy(alpha = if (active) 0.95f else 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(label, fontFamily = OxaniumFont, fontSize = 9.sp, color = if (active) ItachiColors.Ice else ItachiColors.Mist)
    }
}
