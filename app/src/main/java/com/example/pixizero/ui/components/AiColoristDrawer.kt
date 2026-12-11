package com.example.pixizero.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.pixizero.state.CameraState
import com.example.ui.theme.PixiBorderHairline
import com.example.ui.theme.PixiBorderStrong
import com.example.ui.theme.PixiMutedDim
import com.example.ui.theme.PixiObsidian
import com.example.ui.theme.PixiObsidianElevated
import com.example.ui.theme.PixiPitchBlack
import com.example.ui.theme.PixiPureWhite
import com.example.ui.theme.PixiRecordingRed
import com.example.ui.theme.PixiSecondarySilver

private val QUICK_CINEMA_PROMPTS = listOf(
    "BLADE RUNNER NIGHT" to "Grade this like a moody rain-soaked Blade Runner night scene with cyan shadows, amber neon highlights, subtle halation and 35mm grain.",
    "KODAK PORTRA" to "Recover bright highlights and give warm natural Kodak Portra skin tones with soft shadow lift and subtle organic grain.",
    "LEICA MONO NOIR" to "Create a crisp high-contrast Leica Monochrom street noir black and white grade with deep blacks and micro-grain.",
    "ANAMORPHIC TEAL" to "Apply a classic cinema teal-and-orange split tone with filmic contrast, subtle halation glow, and gentle lens vignette."
)

/**
 * Compact, non-blocking `#121214` AI Colorist overlay drawer positioned directly above the dock
 * so the live GPU viewfinder remains clearly visible while Gemini 2.5 Flash adjusts the grade.
 */
@Composable
fun AiColoristDrawer(
    state: CameraState,
    onSubmitPrompt: (String) -> Unit,
    onPickReferenceImage: (String) -> Unit,
    onOpenKeySettings: () -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var promptText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(PixiObsidian.copy(alpha = 0.96f))
            .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("ai_colorist_drawer")
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = PixiPureWhite,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AI COLORIST // GEMINI 2.5",
                    style = MaterialTheme.typography.labelMedium,
                    color = PixiPureWhite
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (state.geminiApiKeySaved) PixiObsidianElevated else PixiRecordingRed.copy(alpha = 0.2f))
                        .border(
                            1.dp,
                            if (state.geminiApiKeySaved) PixiBorderHairline else PixiRecordingRed,
                            RoundedCornerShape(2.dp)
                        )
                        .testTag("ai_key_status_badge")
                        .clickable(onClick = onOpenKeySettings)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = if (state.geminiApiKeySaved) PixiPureWhite else PixiRecordingRed,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (state.geminiApiKeySaved) "BYOK ARMED" else "SET KEY",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.geminiApiKeySaved) PixiSecondarySilver else PixiPureWhite
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.aiLogs.isNotEmpty()) {
                    Text(
                        text = "CLEAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver,
                        modifier = Modifier
                            .testTag("ai_clear_logs_button")
                            .clickable(onClick = onClearLogs)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .testTag("ai_drawer_close_button")
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close AI Colorist drawer",
                        tint = PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        if (state.aiBusy) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = PixiPureWhite,
                trackColor = PixiObsidianElevated
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick Cinema Prompts Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            QUICK_CINEMA_PROMPTS.forEach { (label, fullPrompt) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .background(PixiObsidianElevated)
                        .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                        .clickable(enabled = !state.aiBusy) {
                            promptText = fullPrompt
                            onSubmitPrompt(fullPrompt)
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiSecondarySilver
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Prompt Input + Live Grade + Reference Still Color Match
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(3.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (promptText.isEmpty()) {
                    Text(
                        text = "Describe grade (e.g. moody neon rain...)",
                        style = MaterialTheme.typography.bodySmall,
                        color = PixiMutedDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = PixiPureWhite),
                    cursorBrush = SolidColor(PixiPureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_prompt_input")
                )
            }

            // Workflow 1: Live Viewfinder Grade
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (promptText.isNotBlank() && !state.aiBusy) PixiPureWhite else PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("ai_submit_prompt_button")
                    .clickable(enabled = promptText.isNotBlank() && !state.aiBusy) {
                        onSubmitPrompt(promptText)
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = "Grade live viewfinder",
                        tint = if (promptText.isNotBlank() && !state.aiBusy) PixiPitchBlack else PixiMutedDim,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "GRADE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (promptText.isNotBlank() && !state.aiBusy) PixiPitchBlack else PixiMutedDim
                    )
                }
            }

            // Workflow 2: Match Reference Still (Zero-permission Photo Picker)
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(PixiObsidianElevated)
                    .border(1.dp, PixiBorderStrong, RoundedCornerShape(3.dp))
                    .testTag("ai_match_reference_button")
                    .clickable(enabled = !state.aiBusy) {
                        onPickReferenceImage(promptText)
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ImageSearch,
                        contentDescription = "Match reference image",
                        tint = PixiPureWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "MATCH REF",
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite
                    )
                }
            }
        }

        // Colorist Note + Monospace Function-Call Execution Log
        if (state.aiLastNote != null || state.aiLogs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(PixiPitchBlack)
                    .border(1.dp, PixiBorderHairline, RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                state.aiLastNote?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = PixiPureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.aiLogs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
                if (state.aiLogs.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 78.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(state.aiLogs, key = { it.id }) { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "[${entry.timestamp}]",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PixiMutedDim
                                )
                                Text(
                                    text = "${entry.toolName}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.isError) PixiRecordingRed else PixiPureWhite
                                )
                                Text(
                                    text = entry.summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.isError) PixiRecordingRed else PixiSecondarySilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
