package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.data.model.RoadFurnitureType
import com.example.util.ActiveHazardAlert
import com.example.util.VoiceLanguage

@Composable
fun DriverCoPilotCard(
    isCoPilotActive: Boolean,
    isDriveSimulatorActive: Boolean,
    currentSpeedKmh: Int,
    activeSpeedLimitKmh: Int,
    isListeningForVoice: Boolean,
    voiceTranscript: String?,
    isVoiceMuted: Boolean,
    selectedVoiceLanguage: VoiceLanguage = VoiceLanguage.TWI,
    activeAlert: ActiveHazardAlert?,
    onToggleCoPilot: () -> Unit,
    onToggleDriveSimulator: () -> Unit,
    onToggleVoiceListening: () -> Unit,
    onToggleVoiceMute: () -> Unit,
    onSelectVoiceLanguage: (VoiceLanguage) -> Unit = {},
    onQuickVoiceCommand: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val micScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "micScale"
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F172A).copy(alpha = 0.94f)
        ),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("driver_copilot_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Speedometer + Speed Limit Badge + Audio Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Speedometer
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isOverSpeed = currentSpeedKmh > activeSpeedLimitKmh
                    val speedColor = if (isOverSpeed) Color(0xFFEF4444) else Color(0xFF10B981)

                    Surface(
                        shape = CircleShape,
                        color = speedColor.copy(alpha = 0.2f),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$currentSpeedKmh",
                                color = speedColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("km/h", color = Color.LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isOverSpeed) "OVER LIMIT" else "NORMAL",
                            color = speedColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Speed limit circular sign
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        border = androidx.compose.foundation.BorderStroke(3.dp, Color(0xFFDC2626)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$activeSpeedLimitKmh",
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                // Controls: Mute & Simulator
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleVoiceMute,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isVoiceMuted) Icons.Default.VolumeMute else Icons.Default.VolumeUp,
                            contentDescription = "Mute Voice",
                            tint = if (isVoiceMuted) Color.Gray else Color(0xFF38BDF8)
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleDriveSimulator,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isDriveSimulatorActive) Color(0xFFF59E0B) else Color.White
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sim_drive_button")
                    ) {
                        Icon(
                            imageVector = if (isDriveSimulatorActive) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (isDriveSimulatorActive) "Stop Drive Simulation" else "Start Drive Simulation",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isDriveSimulatorActive) "Stop Sim" else "Sim Drive",
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Road Hazard Awareness Alert Banner
            activeAlert?.let { alert ->
                val hazard = alert.hazard
                val hazardColor = when (hazard.type) {
                    RoadFurnitureType.SPEED_RAMP -> Color(0xFFF59E0B)
                    RoadFurnitureType.ZEBRA_CROSSING -> Color(0xFF38BDF8)
                    RoadFurnitureType.SPEED_LIMIT -> Color(0xFFEF4444)
                    RoadFurnitureType.SHARP_CURVE -> Color(0xFFEAB308)
                    RoadFurnitureType.SCHOOL_ZONE -> Color(0xFFF97316)
                    else -> Color(0xFFF59E0B)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = hazardColor.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, hazardColor.copy(alpha = 0.8f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = hazardColor,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = hazard.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = hazardColor
                                ) {
                                    Text(
                                        text = "${alert.distanceMeters}m",
                                        color = Color.Black,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = hazard.description,
                                color = Color.LightGray,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Ghanaian & Global Voice Language Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceLanguage.values().forEach { lang ->
                    val isSelected = lang == selectedVoiceLanguage
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clickable { onSelectVoiceLanguage(lang) }
                            .minimumInteractiveComponentSize()
                            .testTag("copilot_lang_${lang.name.lowercase()}")
                    ) {
                        Text(
                            text = lang.shortBadge,
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Hands-Free Driver Voice Control Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mic Button
                Surface(
                    shape = CircleShape,
                    color = if (isListeningForVoice) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(48.dp)
                        .scale(if (isListeningForVoice) micScale else 1f)
                        .clickable { onToggleVoiceListening() }
                        .testTag("driver_voice_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Driver Voice Control (${selectedVoiceLanguage.displayName})",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isListeningForVoice) {
                            selectedVoiceLanguage.listeningLabel()
                        } else {
                            "Voice Control • ${selectedVoiceLanguage.displayName}"
                        },
                        color = if (isListeningForVoice) Color(0xFFFCA5A5) else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = voiceTranscript ?: selectedVoiceLanguage.promptHint(),
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }

            // Localized Quick Voice Command Pills (Twi / Ga / Ewe / Dagbani / Hausa / EN-GH)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                selectedVoiceLanguage.sampleCommands().forEach { (label, commandText) ->
                    QuickCommandPill(label) { onQuickVoiceCommand(commandText) }
                }
            }
        }
    }
}

@Composable
private fun QuickCommandPill(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.15f),
        modifier = Modifier
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
