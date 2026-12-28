package com.itachi.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.android.ai.AiProvider
import com.itachi.android.core.Autonomy
import com.itachi.android.core.Origin
import com.itachi.android.core.Phrase
import com.itachi.android.service.ItachiKernel
import com.itachi.android.service.ItachiUiState
import com.itachi.android.system.ItachiAccessibilityService
import kotlinx.coroutines.launch

enum class SettingsTab(val label: String) {
    START("Start"),
    AI("AI"),
    VOICE("Voice"),
    PERMISSIONS("Permissions"),
    MEMORY("Memory"),
    HISTORY("History"),
    ABOUT("About")
}

/**
 * Clean minimal dark settings layout matching ITACHI's first-steps.jpg.
 */
@Composable
fun SettingsScreen(
    kernel: ItachiKernel,
    state: ItachiUiState,
    onBack: () -> Unit
) {
    var tab by remember { mutableStateOf(SettingsTab.START) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedProviderId by remember { mutableStateOf(kernel.settings.get("cloud.provider", "gemini")) }
    var apiKeyInput by remember { mutableStateOf("") }
    var customUrlInput by remember { mutableStateOf(kernel.settings.get("cloud.url", "")) }
    var modelInput by remember { mutableStateOf(kernel.ai.model(AiProvider.of(selectedProviderId))) }
    var testStatus by remember { mutableStateOf("") }
    var discoveredModels by remember { mutableStateOf<List<String>>(emptyList()) }

    var addressInput by remember { mutableStateOf(kernel.settings.get("address", "sir")) }
    var aboutInput by remember { mutableStateOf(kernel.settings.get("about", "")) }

    var soundEnabled by remember { mutableStateOf(kernel.settings.flag("sound.enabled", true)) }
    var autoSpeak by remember { mutableStateOf(kernel.settings.flag("voice.autospeak", true)) }
    var voiceLang by remember { mutableStateOf(kernel.settings.get("voice.lang", "en-IN")) }
    var autonomy by remember { mutableStateOf(kernel.guardian.mode) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0F11))
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = ItachiColors.Ice,
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onBack() }
                    .padding(4.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text("ITACHI Settings", fontFamily = OxaniumFont, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = ItachiColors.Ice)
        }

        // Tab strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsTab.entries.forEach { t ->
                val active = tab == t
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) ItachiColors.Signal.copy(alpha = 0.16f) else Color.Transparent)
                        .border(1.dp, if (active) ItachiColors.Signal else Color(0xFF262D35), RoundedCornerShape(6.dp))
                        .clickable { tab = t }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = t.label,
                        fontFamily = AnekFont,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 13.sp,
                        color = if (active) ItachiColors.Signal else ItachiColors.Mist
                    )
                }
            }
        }

        HorizontalDivider(color = Color(0xFF20262C))

        // Content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (tab) {
                SettingsTab.START -> {
                    Text("Welcome. Three short steps and I'm ready.", fontFamily = AnekFont, fontSize = 19.sp, color = ItachiColors.Ice)
                    SectionHeading("1. Something to think with")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("The quickest way: a free Gemini key", fontFamily = AnekFont, fontWeight = FontWeight.Medium, color = ItachiColors.Ice)
                        Text(
                            "Get a free key",
                            fontFamily = AnekFont,
                            color = ItachiColors.Signal,
                            modifier = Modifier.clickable {
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) }
                            }
                        )
                    }
                    Text(
                        "Create a key in Google AI Studio and paste it below. Stored encrypted on this device with Android Keystore.",
                        fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist
                    )
                    DarkLineField("Paste Gemini API key…", apiKeyInput, isSecret = true) { apiKeyInput = it }
                    ActionButton("Save Gemini Key") {
                        if (apiKeyInput.isNotBlank()) {
                            kernel.settings.set("cloud.provider", "gemini")
                            kernel.settings.setSecret("gemini", apiKeyInput.trim())
                            kernel.settings.setFlag("mind.cloud", true)
                            apiKeyInput = ""
                            kernel.refreshAll()
                            testStatus = "Gemini key saved securely!"
                        }
                    }
                    if (testStatus.isNotBlank()) {
                        Text(testStatus, fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Verified)
                    }

                    HorizontalDivider(color = Color(0xFF20262C))
                    SectionHeading("2. About you")
                    Text("Call you", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                    DarkLineField("e.g. sir, boss, your name", addressInput) { addressInput = it }
                    Text("What you do", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                    DarkLineField("e.g. developer and creator", aboutInput) { aboutInput = it }
                    ActionButton("Save Profile") {
                        kernel.settings.set("address", addressInput.trim().ifBlank { "sir" })
                        kernel.settings.set("about", aboutInput.trim())
                        kernel.showNotice("Profile saved.")
                    }

                    HorizontalDivider(color = Color(0xFF20262C))
                    SectionHeading("3. Screen Hands (Optional)")
                    val accOn = ItachiAccessibilityService.isEnabled
                    Text(
                        if (accOn) "ITACHI Screen Hands Accessibility Service is ENABLED."
                        else "Enable Accessibility Service if you want ITACHI to inspect visible buttons and press/scroll on your behalf.",
                        fontFamily = AnekFont, fontSize = 13.sp, color = if (accOn) ItachiColors.Verified else ItachiColors.Mist
                    )
                    ActionButton("Open Accessibility Settings") {
                        kernel.device.openSystemSettings("accessibility")
                    }
                }

                SettingsTab.AI -> {
                    SectionHeading("Choose AI Provider")
                    AiProvider.all.forEach { p ->
                        val active = selectedProviderId == p.id
                        val hasKey = kernel.settings.hasSecret(p.secretName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFF141C24) else Color(0xFF111418))
                                .border(1.dp, if (active) ItachiColors.Signal else Color(0xFF222830), RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedProviderId = p.id
                                    modelInput = kernel.ai.model(p)
                                    discoveredModels = emptyList()
                                    testStatus = ""
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, fontFamily = AnekFont, fontWeight = FontWeight.Medium, color = ItachiColors.Ice)
                                Text(p.costHint, fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
                            }
                            Text(
                                when {
                                    p.id == "custom" -> "URL"
                                    hasKey -> "KEY SET"
                                    else -> "NO KEY"
                                },
                                fontFamily = OxaniumFont,
                                fontSize = 10.sp,
                                color = if (hasKey) ItachiColors.Verified else ItachiColors.Gold
                            )
                        }
                    }

                    val curProvider = AiProvider.of(selectedProviderId)
                    if (curProvider.id == "custom") {
                        Text("Base URL (OpenAI format)", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                        DarkLineField("http://192.168.1.5:11434/v1", customUrlInput) { customUrlInput = it }
                    } else {
                        Text("${curProvider.name} API Key", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                        DarkLineField("Paste API key…", apiKeyInput, isSecret = true) { apiKeyInput = it }
                    }
                    Text("Model ID", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                    DarkLineField("e.g. gemini-2.0-flash", modelInput) { modelInput = it }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActionButton("Save & Activate") {
                            kernel.settings.set("cloud.provider", curProvider.id)
                            kernel.settings.setFlag("mind.cloud", true)
                            if (curProvider.id == "custom") {
                                kernel.settings.set("cloud.url", customUrlInput.trim())
                            } else if (apiKeyInput.isNotBlank()) {
                                kernel.settings.setSecret(curProvider.secretName, apiKeyInput.trim())
                                apiKeyInput = ""
                            }
                            if (modelInput.isNotBlank()) {
                                kernel.settings.set("cloud.model.${curProvider.id}", modelInput.trim())
                            }
                            kernel.refreshAll()
                            testStatus = "Saved ${curProvider.name}."
                        }
                        ActionButton("Verify & Fetch Models") {
                            if (apiKeyInput.isNotBlank() && curProvider.id != "custom") {
                                kernel.settings.setSecret(curProvider.secretName, apiKeyInput.trim())
                                apiKeyInput = ""
                            }
                            if (curProvider.id == "custom") {
                                kernel.settings.set("cloud.url", customUrlInput.trim())
                            }
                            testStatus = "Checking…"
                            scope.launch {
                                runCatching { kernel.ai.fetchModels(curProvider.id) }
                                    .onSuccess { (list, best) ->
                                        discoveredModels = list.take(15)
                                        if (best != null) modelInput = best
                                        testStatus = "Connected! Found ${list.size} models."
                                    }
                                    .onFailure { err ->
                                        testStatus = err.message ?: "Connection failed."
                                    }
                            }
                        }
                    }

                    if (testStatus.isNotBlank()) {
                        Text(testStatus, fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Signal)
                    }
                    if (discoveredModels.isNotEmpty()) {
                        Text("Suggested models (tap to pick):", fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist)
                        discoveredModels.forEach { m ->
                            Text(
                                text = m,
                                fontFamily = OxaniumFont,
                                fontSize = 12.sp,
                                color = if (modelInput == m) ItachiColors.Verified else ItachiColors.Ice,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { modelInput = m }
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }

                SettingsTab.VOICE -> {
                    SectionHeading("Voice & Sound")
                    ToggleRow("Synthesized Cockpit Sounds", soundEnabled) {
                        soundEnabled = it
                        kernel.settings.setFlag("sound.enabled", it)
                    }
                    ToggleRow("Auto-speak ITACHI Replies", autoSpeak) {
                        autoSpeak = it
                        kernel.settings.setFlag("voice.autospeak", it)
                    }
                    HorizontalDivider(color = Color(0xFF20262C))
                    SectionHeading("Speech Recognition Language")
                    listOf(
                        "en-IN" to "English (India) / Hinglish",
                        "bn-IN" to "বাংলা (Bengali)",
                        "hi-IN" to "हिन्दी (Hindi)",
                        "en-US" to "English (US)"
                    ).forEach { (tag, label) ->
                        val active = voiceLang == tag
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    voiceLang = tag
                                    kernel.settings.set("voice.lang", tag)
                                }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, fontFamily = AnekFont, color = if (active) ItachiColors.Signal else ItachiColors.Ice)
                            if (active) Text("ACTIVE", fontFamily = OxaniumFont, fontSize = 10.sp, color = ItachiColors.Signal)
                        }
                    }
                }

                SettingsTab.PERMISSIONS -> {
                    SectionHeading("Guardian Autonomy Mode")
                    Autonomy.entries.forEach { mode ->
                        val active = autonomy == mode
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, if (active) ItachiColors.Signal else Color(0xFF222830), RoundedCornerShape(8.dp))
                                .clickable {
                                    autonomy = mode
                                    kernel.settings.set("autonomy", mode.name)
                                }
                                .padding(12.dp)
                        ) {
                            Text(mode.name, fontFamily = OxaniumFont, fontWeight = FontWeight.SemiBold, color = if (active) ItachiColors.Signal else ItachiColors.Ice)
                            Text(
                                when (mode) {
                                    Autonomy.OBSERVER -> "Asks permission before every action."
                                    Autonomy.BALANCED -> "Runs safe reversible actions; asks for consequential or irreversible ones."
                                    Autonomy.AUTONOMOUS -> "Runs granted actions smoothly; still asks before irreversible ones."
                                },
                                fontFamily = AnekFont, fontSize = 12.sp, color = ItachiColors.Mist
                            )
                        }
                    }
                }

                SettingsTab.MEMORY -> {
                    SectionHeading("Remembered Facts (${state.memories.size})")
                    if (state.memories.isEmpty()) {
                        Text("No facts remembered yet. Say 'remember that I film on Sundays'.", fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Mist)
                    } else {
                        state.memories.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.entity.name} · ${entry.fact.key}", fontFamily = OxaniumFont, fontSize = 11.sp, color = ItachiColors.Signal)
                                    Text(entry.fact.value, fontFamily = AnekFont, fontSize = 14.sp, color = ItachiColors.Ice)
                                }
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Forget",
                                    tint = ItachiColors.Mist,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable {
                                            kernel.memory.forget(entry.fact.id, Origin.OWNER)
                                            kernel.refreshAll()
                                        }
                                )
                            }
                            HorizontalDivider(color = Color(0xFF1A2026))
                        }
                    }
                }

                SettingsTab.HISTORY -> {
                    SectionHeading("Guardian Append-Only Ledger")
                    Text(
                        if (state.ledgerIntact) "Hash chain verified: INTACT" else "WARNING: Hash chain mismatch detected",
                        fontFamily = OxaniumFont,
                        fontSize = 12.sp,
                        color = if (state.ledgerIntact) ItachiColors.Verified else ItachiColors.Danger
                    )
                    state.ledger.take(30).forEach { e ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text("#${e.seq} · ${e.phase.uppercase()} · ${e.capability}", fontFamily = OxaniumFont, fontSize = 10.sp, color = ItachiColors.Signal)
                            Text(e.objective, fontFamily = AnekFont, fontSize = 13.sp, color = ItachiColors.Ice)
                            Text("${Phrase.ago(e.at)} · ${e.detail}", fontFamily = AnekFont, fontSize = 11.sp, color = ItachiColors.Mist)
                        }
                        HorizontalDivider(color = Color(0xFF1A2026))
                    }
                }

                SettingsTab.ABOUT -> {
                    SectionHeading("ITACHI for Android · v0.9.0")
                    Text(
                        "Native Kotlin + Jetpack Compose port of ITACHI personal AI assistant.\n\n" +
                            "• Multi-provider AI (Gemini, OpenAI, Claude, OpenRouter, Groq, Ollama/Custom)\n" +
                            "• English, বাংলা (Bengali), हिन्दी (Hindi), Hinglish fast-path router\n" +
                            "• Original Anek & Oxanium typefaces + synthesized v2 cockpit sound cues\n" +
                            "• Append-only SHA-256 hash-chained Guardian action ledger\n" +
                            "• Deep Focus gold geometric lattice (MIT-licensed original pattern)\n" +
                            "• Live public research (Wikipedia, Google News, Hacker News, GitHub, Weather)",
                        fontFamily = AnekFont, fontSize = 13.sp, lineHeight = 20.sp, color = ItachiColors.Mist
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text, fontFamily = OxaniumFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ItachiColors.Ice)
}

@Composable
private fun DarkLineField(placeholder: String, value: String, isSecret: Boolean = false, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = TextStyle(fontFamily = AnekFont, fontSize = 15.sp, color = ItachiColors.Ice),
        cursorBrush = SolidColor(ItachiColors.Signal),
        singleLine = true,
        visualTransformation = if (isSecret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0xFF2D3640), RoundedCornerShape(6.dp))
            .background(Color(0xFF12161B), RoundedCornerShape(6.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        decorationBox = { inner ->
            if (value.isEmpty()) Text(placeholder, fontFamily = AnekFont, fontSize = 14.sp, color = ItachiColors.Dim)
            inner()
        }
    )
}

@Composable
private fun ActionButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ItachiColors.Signal.copy(alpha = 0.16f))
            .border(1.dp, ItachiColors.Signal, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(label, fontFamily = OxaniumFont, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = ItachiColors.Signal)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontFamily = AnekFont, fontSize = 14.sp, color = ItachiColors.Ice)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ItachiColors.Ground,
                checkedTrackColor = ItachiColors.Signal
            )
        )
    }
}
