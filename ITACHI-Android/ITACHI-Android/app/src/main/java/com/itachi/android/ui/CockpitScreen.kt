package com.itachi.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.android.service.ItachiKernel
import com.itachi.android.service.ItachiUiState
import kotlinx.coroutines.delay

enum class CockpitPanel { OVERVIEW, TODAY, SYSTEM, RESEARCH, CHAT }

@Composable
fun CockpitScreen(
    kernel: ItachiKernel,
    state: ItachiUiState,
    onRequestMic: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var activePanel by remember { mutableStateOf(CockpitPanel.OVERVIEW) }
    var showCommandBar by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var quickTaskText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000)
        }
    }

    val accent = ItachiColors.accent(state.deepFocus)
    val bgTop = if (state.deepFocus) Color(0xFF140D05) else Color(0xFF060B13)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgTop, ItachiColors.Ground, bgTop)
                )
            )
            .drawBehind {
                // Subtle cockpit scan grid lines
                val step = 42.dp.toPx()
                val lineColor = accent.copy(alpha = 0.045f)
                var x = 0f
                while (x < size.width) {
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopTelemetryBar(
                isListening = state.isListening,
                statusLine = state.statusLine,
                deepFocus = state.deepFocus,
                nowMillis = nowMillis,
                onMicClick = {
                    if (state.isListening) kernel.stopVoiceOrInterrupt() else onRequestMic()
                },
                onStatusClick = onOpenSettings
            )

            // Emergency stop banner
            AnimatedVisibility(visible = state.halted) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xEE2C0F12))
                        .border(1.dp, ItachiColors.Danger, RoundedCornerShape(8.dp))
                        .clickable { kernel.resumeFromStop() }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, null, tint = ItachiColors.Danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Emergency stop active", fontFamily = OxaniumFont, fontSize = 12.sp, color = ItachiColors.Ice)
                    }
                    Text("TAP TO RESUME", fontFamily = OxaniumFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ItachiColors.Gold)
                }
            }

            // Live notice toast
            AnimatedVisibility(visible = state.noticeText != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ItachiColors.panelBg(state.deepFocus))
                        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(state.noticeText.orEmpty(), fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Ice)
                }
            }

            // Guardian pending approvals
            if (state.pendingApprovals.isNotEmpty()) {
                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    val ap = state.pendingApprovals.first()
                    ApprovalBanner(
                        approval = ap,
                        onApprove = { kernel.decideApproval(ap.id, true) },
                        onDecline = { kernel.decideApproval(ap.id, false) }
                    )
                }
            }

            // Responsive Body: Tablet 3-Column Cockpit vs Phone Vertical Cockpit
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWide = maxWidth >= 760.dp
                if (isWide) {
                    WideCockpitLayout(kernel, state, onRequestMic)
                } else {
                    PhoneCockpitLayout(
                        kernel = kernel,
                        state = state,
                        panel = activePanel,
                        quickTaskText = quickTaskText,
                        onQuickTaskChange = { quickTaskText = it },
                        onQuickTaskSubmit = {
                            if (quickTaskText.isNotBlank()) {
                                kernel.addQuickTask(quickTaskText)
                                quickTaskText = ""
                            }
                        },
                        onRequestMic = onRequestMic
                    )
                }
            }

            // Expandable command bar for typing in EN / বাংলা / हिंदी / Hinglish
            AnimatedVisibility(visible = showCommandBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xF0070C14))
                        .border(1.dp, accent.copy(alpha = 0.4f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Quick chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Plan today", "Status", "Torch on", "Deep focus").forEach { chip ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        kernel.ask(chip, via = "typed")
                                        showCommandBar = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(chip, fontFamily = OxaniumFont, fontSize = 10.sp, color = accent)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = TextStyle(fontFamily = AnekFont, fontSize = 15.sp, color = ItachiColors.Ice),
                            cursorBrush = SolidColor(accent),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                if (inputText.isNotBlank()) {
                                    kernel.ask(inputText, via = "typed")
                                    inputText = ""
                                    showCommandBar = false
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0E1724))
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            decorationBox = { inner ->
                                if (inputText.isEmpty()) {
                                    Text("Ask ITACHI in English, বাংলা or हिंदी…", fontFamily = AnekFont, fontSize = 14.sp, color = ItachiColors.Dim)
                                }
                                inner()
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(accent)
                                .clickable {
                                    if (inputText.isNotBlank()) {
                                        kernel.ask(inputText, via = "typed")
                                        inputText = ""
                                        showCommandBar = false
                                    } else {
                                        onRequestMic()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (inputText.isNotBlank()) Icons.Rounded.Send else Icons.Rounded.Mic,
                                contentDescription = "Send",
                                tint = ItachiColors.Ground,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            BottomCockpitDock(
                deepFocus = state.deepFocus,
                isListening = state.isListening,
                onTalk = {
                    if (state.isListening) kernel.stopVoiceOrInterrupt() else onRequestMic()
                },
                onType = {
                    showCommandBar = !showCommandBar
                    if (showCommandBar) activePanel = CockpitPanel.CHAT
                },
                onToday = { activePanel = if (activePanel == CockpitPanel.TODAY) CockpitPanel.OVERVIEW else CockpitPanel.TODAY },
                onSystem = { activePanel = if (activePanel == CockpitPanel.SYSTEM) CockpitPanel.OVERVIEW else CockpitPanel.SYSTEM },
                onResearch = { activePanel = if (activePanel == CockpitPanel.RESEARCH) CockpitPanel.OVERVIEW else CockpitPanel.RESEARCH },
                onDeepFocus = { kernel.toggleDeepFocus() },
                onSettings = onOpenSettings,
                onStop = {
                    if (state.halted) kernel.resumeFromStop() else kernel.emergencyStop()
                }
            )
        }
    }
}

@Composable
private fun WideCockpitLayout(
    kernel: ItachiKernel,
    state: ItachiUiState,
    onRequestMic: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Column: System Status + 3D Cores + Voice
        Column(
            modifier = Modifier
                .weight(0.28f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SystemStatusCard(state.telemetry, state.deepFocus)
            CoreActivityGraphCard(state.telemetry, state.deepFocus)
            VoiceAssistantCard(
                isListening = state.isListening,
                partial = state.partialSpeech,
                lastAnswer = state.lastAnswer,
                audioLevel = state.audioLevel,
                deepFocus = state.deepFocus,
                onTalkClick = { if (state.isListening) kernel.stopVoiceOrInterrupt() else onRequestMic() }
            )
        }

        // Center Column: Hero Aperture Eye + Execution / Research
        Column(
            modifier = Modifier
                .weight(0.44f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            ApertureEye(
                mood = state.mood,
                deepFocus = state.deepFocus,
                audioLevel = state.audioLevel,
                size = 280.dp,
                onTap = { if (state.isListening) kernel.stopVoiceOrInterrupt() else onRequestMic() }
            )
            state.stepProgress?.let { StepProgressCard(it, state.deepFocus) }
            state.researchCard?.let { ResearchNodeCard(it, state.deepFocus) }
        }

        // Right Column: Today Timeline + Storage + Accounts
        Column(
            modifier = Modifier
                .weight(0.28f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TodayTimelineCard(state.tasks, state.deepFocus, onComplete = { kernel.completeTask(it) })
            StorageBarsCard(state.telemetry.storageBars, state.telemetry.storageFreeGb, state.deepFocus)
            AccountsStatusCard(state)
        }
    }
}

@Composable
private fun PhoneCockpitLayout(
    kernel: ItachiKernel,
    state: ItachiUiState,
    panel: CockpitPanel,
    quickTaskText: String,
    onQuickTaskChange: (String) -> Unit,
    onQuickTaskSubmit: () -> Unit,
    onRequestMic: () -> Unit
) {
    val accent = ItachiColors.accent(state.deepFocus)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Center hero eye always visible
        ApertureEye(
            mood = state.mood,
            deepFocus = state.deepFocus,
            audioLevel = state.audioLevel,
            size = if (panel == CockpitPanel.OVERVIEW) 248.dp else 148.dp,
            onTap = { if (state.isListening) kernel.stopVoiceOrInterrupt() else onRequestMic() }
        )

        if (!state.aiReady && panel == CockpitPanel.OVERVIEW) {
            Text(
                text = "Tap Config to add a free Gemini API key for full AI reasoning",
                fontFamily = OxaniumFont,
                fontSize = 10.sp,
                color = ItachiColors.Gold
            )
        }

        state.stepProgress?.let { StepProgressCard(it, state.deepFocus) }

        when (panel) {
            CockpitPanel.OVERVIEW -> {
                VoiceAssistantCard(
                    isListening = state.isListening,
                    partial = state.partialSpeech,
                    lastAnswer = state.lastAnswer,
                    audioLevel = state.audioLevel,
                    deepFocus = state.deepFocus,
                    onTalkClick = { if (state.isListening) kernel.stopVoiceOrInterrupt() else onRequestMic() }
                )
                TodayTimelineCard(state.tasks, state.deepFocus, onComplete = { kernel.completeTask(it) })
                SystemStatusCard(state.telemetry, state.deepFocus)
                CoreActivityGraphCard(state.telemetry, state.deepFocus)
                StorageBarsCard(state.telemetry.storageBars, state.telemetry.storageFreeGb, state.deepFocus)
            }

            CockpitPanel.TODAY -> {
                TodayTimelineCard(state.tasks, state.deepFocus, onComplete = { kernel.completeTask(it) })
                // Quick add task box
                ChamferedHudCard(title = "Quick Add Task", deepFocus = state.deepFocus) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = quickTaskText,
                            onValueChange = onQuickTaskChange,
                            textStyle = TextStyle(fontFamily = AnekFont, fontSize = 14.sp, color = ItachiColors.Ice),
                            cursorBrush = SolidColor(accent),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 6.dp),
                            decorationBox = { inner ->
                                if (quickTaskText.isEmpty()) Text("New task…", color = ItachiColors.Dim, fontSize = 14.sp)
                                inner()
                            }
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent)
                                .clickable { onQuickTaskSubmit() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Add", fontFamily = OxaniumFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ItachiColors.Ground)
                        }
                    }
                }
            }

            CockpitPanel.SYSTEM -> {
                SystemStatusCard(state.telemetry, state.deepFocus)
                CoreActivityGraphCard(state.telemetry, state.deepFocus)
                StorageBarsCard(state.telemetry.storageBars, state.telemetry.storageFreeGb, state.deepFocus)
                AccountsStatusCard(state)
            }

            CockpitPanel.RESEARCH -> {
                val card = state.researchCard
                if (card != null) {
                    ResearchNodeCard(card, state.deepFocus)
                } else {
                    ChamferedHudCard(title = "Research Lab", deepFocus = state.deepFocus) {
                        Text(
                            "No research cards yet. Tap Type and ask: 'research local AI agents' or 'রিসার্চ করো quantum computing'.",
                            fontFamily = AnekFont,
                            fontSize = 13.sp,
                            color = ItachiColors.Mist
                        )
                    }
                }
            }

            CockpitPanel.CHAT -> {
                ChamferedHudCard(title = "Conversation", deepFocus = state.deepFocus, trailing = "${state.messages.size} turns") {
                    if (state.messages.isEmpty()) {
                        Text("Start talking or typing to ITACHI.", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                    } else {
                        state.messages.takeLast(14).forEach { m ->
                            val isOwner = m.who == "owner"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = if (isOwner) Alignment.End else Alignment.Start
                            ) {
                                Text(
                                    text = if (isOwner) "YOU" else "ITACHI",
                                    fontFamily = OxaniumFont,
                                    fontSize = 9.sp,
                                    color = if (isOwner) ItachiColors.Gold else accent
                                )
                                Text(
                                    text = m.text,
                                    fontFamily = AnekFont,
                                    fontSize = 14.sp,
                                    color = ItachiColors.Ice
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AccountsStatusCard(state: ItachiUiState) {
    ChamferedHudCard(title = "Core & Accounts", deepFocus = state.deepFocus) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("AI Provider", fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
            Text(state.aiProviderName, fontFamily = OxaniumFont, fontSize = 11.sp, color = if (state.aiReady) ItachiColors.Verified else ItachiColors.Gold)
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Model", fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
            Text(state.aiModelName.ifBlank { "None" }, fontFamily = OxaniumFont, fontSize = 11.sp, color = ItachiColors.Ice)
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Guardian Ledger", fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
            Text(
                if (state.ledgerIntact) "INTACT" else "CHECK",
                fontFamily = OxaniumFont,
                fontSize = 11.sp,
                color = if (state.ledgerIntact) ItachiColors.Verified else ItachiColors.Danger
            )
        }
    }
}
