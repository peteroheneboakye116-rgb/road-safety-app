package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.model.NearbyDriver
import com.example.util.OvertakingAssessment
import com.example.util.OvertakingVerdict

/**
 * Always-visible live speedometer gauge showing vehicle speed in km/h,
 * physical device motion state (MOVING vs STATIONARY), and current road speed limit.
 */
@Composable
fun LiveSpeedometerPod(
    currentSpeedKmh: Int,
    speedLimitKmh: Int,
    isDeviceMoving: Boolean,
    isDriveSimulatorActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOverLimit = currentSpeedKmh > speedLimitKmh
    val dialAccent = when {
        isOverLimit -> Color(0xFFEF4444)
        isDeviceMoving || currentSpeedKmh > 0 -> Color(0xFF10B981)
        else -> Color(0xFF38BDF8)
    }

    val motionLabel = when {
        isDriveSimulatorActive -> "SIM DRIVE"
        isDeviceMoving || currentSpeedKmh >= 3 -> stringResource(R.string.device_moving_label)
        else -> stringResource(R.string.device_stationary_label)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, dialAccent.copy(alpha = 0.75f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .clickable { onClick() }
            .minimumInteractiveComponentSize()
            .testTag("live_speedometer_pod")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$currentSpeedKmh",
                    color = dialAccent,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 26.sp
                )
                Text(
                    text = "km/h",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isDriveSimulatorActive -> Color(0xFFF59E0B)
                                    isDeviceMoving || currentSpeedKmh >= 3 -> Color(0xFF10B981)
                                    else -> Color(0xFF64748B)
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = motionLabel,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                // Speed limit sign pill
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.5.dp, Color(0xFFDC2626), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$speedLimitKmh",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isOverLimit) "SLOW" else "LIMIT",
                        color = if (isOverLimit) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Overtaking Safety & Clash-Prevention Card displaying real-time speed and distance of
 * nearby app users' vehicles ahead and behind, plus traffic slowdown warnings.
 */
@Composable
fun OvertakingSafetyCard(
    assessment: OvertakingAssessment,
    userSpeedKmh: Int,
    nearbyDevicesCount: Int,
    isDriveSimulatorActive: Boolean,
    onSpeakCheck: () -> Unit,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = when (assessment.verdict) {
        OvertakingVerdict.DANGER_DO_NOT_PASS -> Color(0xFFEF4444)
        OvertakingVerdict.CAUTION_MONITOR -> Color(0xFFF59E0B)
        OvertakingVerdict.CLEAR_TO_PASS -> Color(0xFF10B981)
        OvertakingVerdict.NO_VEHICLES_NEARBY -> Color(0xFF38BDF8)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F172A).copy(alpha = 0.95f)
        ),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.85f)),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("overtaking_safety_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Verdict Banner Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.22f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (assessment.verdict == OvertakingVerdict.DANGER_DO_NOT_PASS) {
                                    Icons.Default.Warning
                                } else if (assessment.verdict == OvertakingVerdict.CLEAR_TO_PASS) {
                                    Icons.Default.VerifiedUser
                                } else {
                                    Icons.Default.DirectionsCar
                                },
                                contentDescription = assessment.headline,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = assessment.headline,
                                color = accentColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isDriveSimulatorActive) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = Color(0xFFF59E0B)
                                ) {
                                    Text(
                                        text = "SIM MODE",
                                        color = Color.Black,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = assessment.detail,
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSpeakCheck,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speak_overtake_check_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = stringResource(R.string.speak_overtake_check_cd),
                            tint = Color(0xFF38BDF8)
                        )
                    }
                    if (onDismiss != null) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hide Overtaking Guard",
                                tint = Color(0xFF94A3B8)
                            )
                        }
                    }
                }
            }

            // Ahead vs Behind Live Vehicle Telemetry Comparison Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VehicleCorridorTile(
                    title = "CAR AHEAD",
                    vehicle = assessment.leadVehicle,
                    userSpeedKmh = userSpeedKmh,
                    accent = Color(0xFF38BDF8),
                    isAhead = true,
                    modifier = Modifier.weight(1f)
                )
                VehicleCorridorTile(
                    title = "CAR BEHIND",
                    vehicle = assessment.rearVehicle,
                    userSpeedKmh = userSpeedKmh,
                    accent = Color(0xFFF43F5E),
                    isAhead = false,
                    modifier = Modifier.weight(1f)
                )
            }

            // Traffic Congestion / Slowdown Avoidance Banner
            assessment.trafficSummary?.let { traffic ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF78350F).copy(alpha = 0.6f))
                        .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Traffic,
                        contentDescription = stringResource(R.string.traffic_avoidance_label),
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = traffic.advisoryText,
                        color = Color(0xFFFEF3C7),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Footer meta count
            Text(
                text = if (isDriveSimulatorActive) {
                    "Safety Simulation Mode • $nearbyDevicesCount vehicles tracked on radar"
                } else {
                    "Live Multi-Device Telemetry • $nearbyDevicesCount active app cars in range"
                },
                color = Color(0xFF94A3B8),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun VehicleCorridorTile(
    title: String,
    vehicle: NearbyDriver?,
    userSpeedKmh: Int,
    accent: Color,
    isAhead: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E293B),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isAhead) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black
                )
            }
            if (vehicle != null) {
                Text(
                    text = "${vehicle.speedKmh.toInt()} km/h • ${vehicle.formattedDistance}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${vehicle.driverName} (${vehicle.relativeSpeedLabel(userSpeedKmh)})",
                    color = Color(0xFFCBD5E1),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "None detected",
                    color = Color(0xFF64748B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Corridor clear",
                    color = Color(0xFF475569),
                    fontSize = 10.sp
                )
            }
        }
    }
}
