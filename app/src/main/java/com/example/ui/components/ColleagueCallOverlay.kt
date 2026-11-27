package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RoadCallSession
import com.example.data.model.RoadCallStatus

/**
 * Persistent top call banner displayed across every tab while ringing or connected
 * on a 1-to-1 Colleague Road Call via Firestore voice chunks.
 */
@Composable
fun ColleagueCallOverlay(
    call: RoadCallSession,
    currentUid: String,
    durationSeconds: Int,
    isTalkActive: Boolean,
    isContinuousMic: Boolean,
    isSpeakerphoneOn: Boolean,
    audioAmplitude: Int,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeakerphone: () -> Unit,
    onToggleTalkTurn: () -> Unit,
    onToggleContinuousMic: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = call.callStatus()
    val isIncomingRinging = status == RoadCallStatus.RINGING && call.calleeId == currentUid
    val isOutgoingRinging = status == RoadCallStatus.RINGING && call.callerId == currentUid
    val isActive = status == RoadCallStatus.ACTIVE

    val peerName = call.peerName(currentUid)
    val peerVehicle = call.peerVehicle(currentUid)
    val isLocalMuted = call.isLocalMuted(currentUid)
    val isPeerMuted = call.isPeerMuted(currentUid)
    val isPeerSpeaking = isActive && call.activeSpeakerId.isNotBlank() && call.activeSpeakerId != currentUid

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            isIncomingRinging -> Color(0xFF064E3B)
            isOutgoingRinging -> Color(0xFF0C4A6E)
            else -> Color(0xFF0F172A)
        },
        label = "call_bg"
    )
    val borderColor = when {
        isIncomingRinging -> Color(0xFF34D399)
        isOutgoingRinging -> Color(0xFF38BDF8)
        isPeerSpeaking -> Color(0xFF22C55E)
        else -> Color(0xFF0284C7)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.5.dp, borderColor),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("colleague_call_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(borderColor.copy(alpha = 0.25f))
                            .alpha(if (isIncomingRinging || isOutgoingRinging) pulseAlpha else 1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhoneInTalk,
                            contentDescription = null,
                            tint = borderColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = when {
                                isIncomingRinging -> stringResource(R.string.incoming_call_title)
                                isOutgoingRinging -> "Calling Colleague…"
                                else -> stringResource(R.string.active_call_title)
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = borderColor
                        )
                        Text(
                            text = peerName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DirectionsCar,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = buildString {
                                    append(peerVehicle)
                                    if (isActive && isPeerSpeaking) append(" • Speaking")
                                    else if (isActive && isPeerMuted) append(" • Peer Muted")
                                },
                                fontSize = 11.sp,
                                color = if (isPeerSpeaking) Color(0xFF4ADE80) else Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B)
                    ) {
                        Text(
                            text = formatCallElapsed(durationSeconds),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF34D399),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (isIncomingRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onDecline,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("decline_road_call_button")
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.call_decline), fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("accept_road_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.call_answer), fontWeight = FontWeight.Bold)
                    }
                }
            } else if (isOutgoingRinging) {
                Button(
                    onClick = onEndCall,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("end_road_call_button")
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel Ringing", fontWeight = FontWeight.Bold)
                }
            } else if (isActive) {
                if (isTalkActive) {
                    val norm = (audioAmplitude / 16000f).coerceIn(0.08f, 1f)
                    LinearProgressIndicator(
                        progress = { norm },
                        color = Color(0xFF34D399),
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Single Turn PTT / Speak
                    Button(
                        onClick = onToggleTalkTurn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTalkActive && !isContinuousMic) Color(0xFFEF4444) else Color(0xFF0284C7)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("call_talk_button")
                    ) {
                        Icon(
                            imageVector = if (isTalkActive && !isContinuousMic) Icons.Default.RecordVoiceOver else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isTalkActive && !isContinuousMic) stringResource(R.string.call_stop_turn) else stringResource(R.string.call_ptt_turn),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    // Hands-Free Auto-Streaming Mic
                    OutlinedButton(
                        onClick = onToggleContinuousMic,
                        border = BorderStroke(
                            1.dp,
                            if (isContinuousMic) Color(0xFF10B981) else Color(0xFF475569)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isContinuousMic) Color(0xFF065F46) else Color.Transparent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("call_handsfree_button")
                    ) {
                        Text(
                            text = if (isContinuousMic) "Live Mic ON" else stringResource(R.string.call_hands_free_mic),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    // Mute Toggle
                    OutlinedButton(
                        onClick = onToggleMute,
                        border = BorderStroke(
                            1.dp,
                            if (isLocalMuted) Color(0xFFEF4444) else Color(0xFF475569)
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("call_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isLocalMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (isLocalMuted) stringResource(R.string.call_unmute) else stringResource(R.string.call_mute),
                            tint = if (isLocalMuted) Color(0xFFEF4444) else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Speakerphone Toggle
                    OutlinedButton(
                        onClick = onToggleSpeakerphone,
                        border = BorderStroke(
                            1.dp,
                            if (isSpeakerphoneOn) Color(0xFF38BDF8) else Color(0xFF475569)
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("call_speaker_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(R.string.call_speaker),
                            tint = if (isSpeakerphoneOn) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // End Call
                    Button(
                        onClick = onEndCall,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("end_road_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = stringResource(R.string.call_end),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatCallElapsed(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return String.format("%02d:%02d", mins, secs)
}
