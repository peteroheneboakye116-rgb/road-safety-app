package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.util.GeminiLiveVoice
import com.example.util.LiveConnectionState
import com.example.util.LiveSpeaker
import com.example.util.LiveTranscriptTurn
import com.example.util.LiveVoiceUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiLiveConversationSheet(
    liveState: LiveVoiceUiState,
    onDismiss: () -> Unit,
    onStartConversation: () -> Unit,
    onStopConversation: () -> Unit,
    onSendTextPrompt: (String) -> Unit,
    onSelectVoice: (GeminiLiveVoice) -> Unit,
    onToggleInterruptions: (Boolean) -> Unit,
    onClearTranscript: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var textDraft by remember { mutableStateOf("") }
    var permissionDeniedError by remember { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedError = false
            onStartConversation()
        } else {
            permissionDeniedError = true
        }
    }

    fun requestMicAndStart() {
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudio) {
            permissionDeniedError = false
            onStartConversation()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(liveState.turns.size, liveState.turns.lastOrNull()?.text) {
        if (liveState.turns.isNotEmpty()) {
            listState.animateScrollToItem(liveState.turns.lastIndex)
        }
    }

    val isConnected = liveState.connectionState is LiveConnectionState.Connected
    val isConnecting = liveState.connectionState is LiveConnectionState.Connecting

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with Live API model badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0EA5E9), Color(0xFF10B981))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = stringResource(R.string.live_voice_sheet_title),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.live_voice_sheet_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Live API • ${liveState.modelName}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveStatusPill(connectionState = liveState.connectionState)
                    if (liveState.turns.isNotEmpty()) {
                        IconButton(
                            onClick = onClearTranscript,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("live_clear_transcript_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.live_clear_transcript_cd)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("live_close_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.live_close_cd)
                        )
                    }
                }
            }

            // Animated Real-Time Audio Waveform Card
            LiveAudioWaveformVisualizer(
                isConnected = isConnected,
                isConnecting = isConnecting
            )

            // Voice Persona + Barge-in Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GeminiLiveVoice.values().forEach { voice ->
                        FilterChip(
                            selected = liveState.selectedVoice == voice,
                            enabled = !isConnected && !isConnecting,
                            onClick = { onSelectVoice(voice) },
                            label = { Text(voice.label, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.live_interruptions_label),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = liveState.interruptionsEnabled,
                        enabled = !isConnected && !isConnecting,
                        onCheckedChange = onToggleInterruptions
                    )
                }
            }

            // Permission or API Error Surface (Transparent error propagation)
            val errorMsg = when {
                permissionDeniedError -> stringResource(R.string.live_mic_permission_needed)
                liveState.connectionState is LiveConnectionState.Error -> liveState.connectionState.message
                else -> null
            }

            AnimatedVisibility(visible = errorMsg != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = errorMsg.orEmpty(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Streaming Transcript Feed or Quick Conversation Starters
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 260.dp)
            ) {
                if (liveState.turns.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = stringResource(R.string.live_empty_hint),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val starters = listOf(
                            "Identify everything on my screen right now",
                            "Scan & identify road safety signs on my route",
                            "Open the Radar screen and check traffic",
                            "Switch map to Dark Nav and zoom in",
                            "Start routing simulator and watch for signs",
                            "Speak to me in Twi about hazards ahead"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            starters.forEach { starter ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(enabled = isConnected) {
                                            onSendTextPrompt(starter)
                                        }
                                ) {
                                    Text(
                                        text = starter,
                                        fontSize = 11.sp,
                                        color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(liveState.turns, key = { it.id }) { turn ->
                            LiveTranscriptBubble(turn = turn)
                        }
                    }
                }
            }

            // Text turn input (usable while connected) + Primary Start/Stop Voice Call button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    enabled = isConnected && !liveState.isSendingText,
                    placeholder = {
                        Text(
                            text = if (isConnected) stringResource(R.string.live_type_message_hint)
                            else stringResource(R.string.live_connect_first_hint),
                            fontSize = 12.sp
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_text_input")
                )

                IconButton(
                    onClick = {
                        val trimmed = textDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendTextPrompt(trimmed)
                            textDraft = ""
                        }
                    },
                    enabled = isConnected && textDraft.isNotBlank() && !liveState.isSendingText,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_send_text_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.live_send_text_cd)
                    )
                }
            }

            // Main Start / End Real-Time Conversation CTA
            Button(
                onClick = {
                    when {
                        isConnected -> onStopConversation()
                        isConnecting -> onStopConversation()
                        else -> requestMicAndStart()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isConnected -> Color(0xFFDC2626)
                        isConnecting -> Color(0xFFD97706)
                        else -> Color(0xFF047857)
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("gemini_live_toggle_button")
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.live_connecting_cancel),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                } else if (isConnected) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.live_end_conversation),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.live_start_conversation),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveStatusPill(connectionState: LiveConnectionState) {
    val (bg, fg, label) = when (connectionState) {
        is LiveConnectionState.Connected -> Triple(Color(0xFFDCFCE7), Color(0xFF047857), "LIVE")
        is LiveConnectionState.Connecting -> Triple(Color(0xFFFEF3C7), Color(0xFFB45309), "CONNECTING")
        is LiveConnectionState.Error -> Triple(Color(0xFFFEE2E2), Color(0xFFB91C1C), "ERROR")
        is LiveConnectionState.Disconnected -> Triple(Color(0xFFE2E8F0), Color(0xFF475569), "READY")
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun LiveAudioWaveformVisualizer(
    isConnected: Boolean,
    isConnecting: Boolean
) {
    val transition = rememberInfiniteTransition(label = "liveWaveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0F172A),
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                val barCount = 28
                val gap = 4.dp.toPx()
                val totalGap = gap * (barCount - 1)
                val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(2f)
                val centerY = size.height / 2f

                for (i in 0 until barCount) {
                    val norm = when {
                        isConnected -> {
                            0.25f + 0.72f * abs(sin(phase + i * 0.42f))
                        }
                        isConnecting -> {
                            0.18f + 0.35f * abs(sin(phase * 0.8f + i * 0.25f))
                        }
                        else -> 0.14f
                    }
                    val barHeight = (size.height * norm).coerceAtLeast(6f)
                    val x = i * (barWidth + gap)
                    val topY = centerY - barHeight / 2f

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (isConnected) {
                                listOf(Color(0xFF34D399), Color(0xFF38BDF8))
                            } else if (isConnecting) {
                                listOf(Color(0xFFFBBF24), Color(0xFFF59E0B))
                            } else {
                                listOf(Color(0xFF475569), Color(0xFF334155))
                            }
                        ),
                        topLeft = Offset(x, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = when {
                        isConnected -> "Listening & Speaking"
                        isConnecting -> "Opening Live Audio…"
                        else -> "Tap Start Below"
                    },
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Full-duplex audio",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun LiveTranscriptBubble(turn: LiveTranscriptTurn) {
    when (turn.speaker) {
        LiveSpeaker.SYSTEM -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = turn.text,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        LiveSpeaker.USER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = turn.text,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
        LiveSpeaker.MODEL -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = GEMINI_LABEL,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0284C7)
                        )
                        Text(
                            text = turn.text,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

private const val GEMINI_LABEL = "gemini-3.8-live"
