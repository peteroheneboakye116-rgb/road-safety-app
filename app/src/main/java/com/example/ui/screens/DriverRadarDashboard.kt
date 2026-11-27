package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.ConferenceChannel
import com.example.data.model.NearbyDriver
import com.example.data.model.QuickDispatchPhrase
import com.example.data.model.RadioTransmission
import com.example.data.model.RelativePosition
import com.example.data.model.StandardDispatchPhrases
import com.example.ui.components.OvertakingSafetyCard
import com.example.util.OvertakingAssessment
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DriverRadarDashboard(
    userSpeedKmh: Double,
    roadSpeedLimitKmh: Int,
    nearbyDrivers: List<NearbyDriver>,
    selectedRadarRadiusMeters: Double,
    onRadiusSelected: (Double) -> Unit,
    isBroadcastingTelemetry: Boolean,
    onToggleBroadcastTelemetry: (Boolean) -> Unit,
    activeChannel: ConferenceChannel,
    availableChannels: List<ConferenceChannel>,
    onSelectChannel: (ConferenceChannel) -> Unit,
    isTalking: Boolean,
    onToggleTalking: () -> Unit,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    recentTransmissions: List<RadioTransmission>,
    onSendQuickDispatch: (QuickDispatchPhrase) -> Unit,
    playingClipId: String? = null,
    onPlayTransmission: (RadioTransmission) -> Unit = {},
    onOpenFullRadioSheet: () -> Unit = {},
    onCallDriver: (NearbyDriver) -> Unit = {},
    overtakingAssessment: OvertakingAssessment? = null,
    isDriveSimulatorActive: Boolean = false,
    onSpeakOvertakeCheck: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedFilterTab by remember { mutableIntStateOf(0) } // 0: All, 1: Ahead, 2: Behind
    var selectedDriverId by remember { mutableStateOf<String?>(null) }
    var showChannelSelector by remember { mutableStateOf(false) }

    val carsAhead = remember(nearbyDrivers, selectedRadarRadiusMeters) {
        nearbyDrivers.filter { it.relativePosition == RelativePosition.AHEAD && it.distanceMeters <= selectedRadarRadiusMeters }
            .sortedBy { it.distanceMeters }
    }

    val carsBehind = remember(nearbyDrivers, selectedRadarRadiusMeters) {
        nearbyDrivers.filter { it.relativePosition == RelativePosition.BEHIND && it.distanceMeters <= selectedRadarRadiusMeters }
            .sortedBy { it.distanceMeters }
    }

    val displayedList = remember(selectedFilterTab, nearbyDrivers, carsAhead, carsBehind, selectedRadarRadiusMeters) {
        when (selectedFilterTab) {
            1 -> carsAhead
            2 -> carsBehind
            else -> nearbyDrivers.filter { it.distanceMeters <= selectedRadarRadiusMeters }
                .sortedBy { it.distanceMeters }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A)) // Cockpit dark midnight background
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("driver_radar_dashboard")
    ) {
        // TOP COCKPIT BAR: Live Speedometer + Speed Limit + Radio Channel Info
        CockpitTopBar(
            userSpeedKmh = userSpeedKmh,
            roadSpeedLimitKmh = roadSpeedLimitKmh,
            activeChannel = activeChannel,
            totalNearby = nearbyDrivers.size,
            isBroadcasting = isBroadcastingTelemetry,
            onToggleBroadcast = onToggleBroadcastTelemetry,
            onOpenChannelSelector = { showChannelSelector = true }
        )

        if (overtakingAssessment != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OvertakingSafetyCard(
                assessment = overtakingAssessment,
                userSpeedKmh = userSpeedKmh.toInt(),
                nearbyDevicesCount = nearbyDrivers.size,
                isDriveSimulatorActive = isDriveSimulatorActive,
                onSpeakCheck = onSpeakOvertakeCheck
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // RADAR RANGE SELECTOR CHIPS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Radar Range:",
                fontSize = 12.sp,
                color = Color(0xFF94A3B8),
                fontWeight = FontWeight.Medium
            )
            listOf(300.0 to "300m", 500.0 to "500m", 1000.0 to "1km", 2000.0 to "2km", 5000.0 to "5km").forEach { (meters, label) ->
                FilterChip(
                    selected = selectedRadarRadiusMeters == meters,
                    onClick = { onRadiusSelected(meters) },
                    label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF0EA5E9),
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFF1E293B),
                        labelColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.height(32.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // CENTER RADAR VISUALIZER (Cars Ahead / Cars Behind Relative Canvas)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B132B))
                .border(1.dp, Color(0xFF1E3A8A).copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            RadarDisplayCanvas(
                maxRadiusMeters = selectedRadarRadiusMeters,
                nearbyDrivers = nearbyDrivers,
                selectedDriverId = selectedDriverId,
                onDriverSelected = { selectedDriverId = it },
                modifier = Modifier.fillMaxSize()
            )

            // Top Ahead indicator
            Text(
                text = "▲ FRONT / AHEAD (${carsAhead.size})",
                color = Color(0xFF38BDF8),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            )

            // Bottom Behind indicator
            Text(
                text = "▼ REAR / BEHIND (${carsBehind.size})",
                color = Color(0xFFF43F5E),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // TAB SWITCHER: ALL / AHEAD / BEHIND
        TabRow(
            selectedTabIndex = selectedFilterTab,
            containerColor = Color(0xFF1E293B),
            contentColor = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
        ) {
            Tab(
                selected = selectedFilterTab == 0,
                onClick = { selectedFilterTab = 0 },
                text = { Text("All Cars (${nearbyDrivers.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedFilterTab == 1,
                onClick = { selectedFilterTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ahead (${carsAhead.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
            Tab(
                selected = selectedFilterTab == 2,
                onClick = { selectedFilterTab = 2 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = Color(0xFFF43F5E), modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Behind (${carsBehind.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // SPLIT / LIST OF CARS AHEAD & BEHIND
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (displayedList.isEmpty()) {
                item {
                    EmptyRadarState(selectedFilterTab, selectedRadarRadiusMeters)
                }
            } else {
                items(displayedList, key = { it.id }) { driver ->
                    DriverTelemetryCard(
                        driver = driver,
                        roadSpeedLimit = roadSpeedLimitKmh,
                        isSelected = driver.id == selectedDriverId,
                        onCallDriver = { onCallDriver(driver) },
                        onClick = {
                            selectedDriverId = if (selectedDriverId == driver.id) null else driver.id
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // BOTTOM CONFERENCE CALL AUDIO DOCK (Hands-Free PTT & Canned Safety Dispatch)
        ConferenceCallDock(
            activeChannel = activeChannel,
            isTalking = isTalking,
            onToggleTalking = onToggleTalking,
            isMuted = isMuted,
            onToggleMute = onToggleMute,
            recentTransmissions = recentTransmissions,
            playingClipId = playingClipId,
            onPlayTransmission = onPlayTransmission,
            onOpenFullRadioSheet = onOpenFullRadioSheet,
            onSendQuickDispatch = onSendQuickDispatch
        )
    }

    // CHANNEL SELECTOR MODAL
    if (showChannelSelector) {
        ChannelSelectorDialog(
            currentChannel = activeChannel,
            channels = availableChannels,
            onDismiss = { showChannelSelector = false },
            onSelect = {
                onSelectChannel(it)
                showChannelSelector = false
            }
        )
    }
}

// -------------------------------------------------------------
// SUB-COMPONENTS
// -------------------------------------------------------------

@Composable
private fun CockpitTopBar(
    userSpeedKmh: Double,
    roadSpeedLimitKmh: Int,
    activeChannel: ConferenceChannel,
    totalNearby: Int,
    isBroadcasting: Boolean,
    onToggleBroadcast: (Boolean) -> Unit,
    onOpenChannelSelector: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Speedometer & Speed Limit Circle
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Digital Speedometer
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${userSpeedKmh.toInt()}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                    Text("KM/H", fontSize = 9.sp, color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Standard Circular Speed Limit Badge
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(4.dp, Color(0xFFEF4444), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$roadSpeedLimitKmh",
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = Color.Black
                    )
                }
            }

            // Radio Conference Channel Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0F172A),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0284C7)),
                modifier = Modifier.clickable { onOpenChannelSelector() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Radio,
                        contentDescription = "Radio Channel",
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = activeChannel.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$totalNearby cars in range",
                            fontSize = 9.sp,
                            color = Color(0xFF38BDF8)
                        )
                    }
                }
            }

            // Broadcast Switch
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("Broadcast", fontSize = 10.sp, color = Color(0xFF94A3B8))
                    Text(
                        if (isBroadcasting) "LIVE" else "OFF",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isBroadcasting) Color(0xFF10B981) else Color(0xFF64748B)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Switch(
                    checked = isBroadcasting,
                    onCheckedChange = onToggleBroadcast,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF10B981),
                        checkedTrackColor = Color(0xFF064E3B),
                        uncheckedThumbColor = Color(0xFF64748B),
                        uncheckedTrackColor = Color(0xFF334155)
                    ),
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

/**
 * Custom Animated Polar Radar Canvas.
 * Plots user's vehicle at the center and projects vehicles ahead (+Y) and behind (-Y).
 */
@Composable
private fun RadarDisplayCanvas(
    maxRadiusMeters: Double,
    nearbyDrivers: List<NearbyDriver>,
    selectedDriverId: String?,
    onDriverSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )

    Canvas(modifier = modifier) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val radarRadius = (size.height.coerceAtMost(size.width) / 2f) - 16.dp.toPx()

        // 1. Draw Concentric Range Rings
        val ringCount = 3
        for (i in 1..ringCount) {
            val r = (radarRadius / ringCount) * i
            drawCircle(
                color = Color(0xFF1E3A8A).copy(alpha = 0.4f),
                radius = r,
                center = Offset(centerX, centerY),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Crosshairs (Ahead / Behind, Left / Right)
        drawLine(
            color = Color(0xFF1E3A8A).copy(alpha = 0.6f),
            start = Offset(centerX, centerY - radarRadius),
            end = Offset(centerX, centerY + radarRadius),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = Color(0xFF1E3A8A).copy(alpha = 0.6f),
            start = Offset(centerX - radarRadius, centerY),
            end = Offset(centerX + radarRadius, centerY),
            strokeWidth = 1.dp.toPx()
        )

        // 2. Sweeping Radar Line with gradient
        rotate(degrees = sweepAngle, pivot = Offset(centerX, centerY)) {
            val sweepPath = Path().apply {
                moveTo(centerX, centerY)
                lineTo(centerX + radarRadius * cos(Math.toRadians(0.0)).toFloat(), centerY + radarRadius * sin(Math.toRadians(0.0)).toFloat())
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(centerX - radarRadius, centerY - radarRadius, centerX + radarRadius, centerY + radarRadius),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = -35f,
                    forceMoveTo = false
                )
                close()
            }
            drawPath(
                path = sweepPath,
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF0284C7).copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(centerX, centerY),
                    radius = radarRadius
                )
            )
        }

        // 3. Center Car Marker (User)
        drawCircle(
            color = Color(0xFF38BDF8),
            radius = 7.dp.toPx(),
            center = Offset(centerX, centerY)
        )
        drawCircle(
            color = Color.White,
            radius = 3.dp.toPx(),
            center = Offset(centerX, centerY)
        )

        // 4. Plot Nearby Vehicles
        nearbyDrivers.forEach { driver ->
            if (driver.distanceMeters <= maxRadiusMeters) {
                val normalizedDistance = (driver.distanceMeters / maxRadiusMeters).coerceIn(0.05, 1.0)
                val pixelDistance = (normalizedDistance * radarRadius).toFloat()

                // Angle relative to driver heading: 0° is straight ahead (up, -Y in Canvas)
                // -90 is Left, +90 is Right, 180 is Behind (+Y in Canvas)
                val canvasAngleDeg = driver.relativeAngleDegrees - 90.0 // rotate so 0° points UP (-Y)
                val canvasAngleRad = Math.toRadians(canvasAngleDeg)

                val blipX = (centerX + pixelDistance * cos(canvasAngleRad)).toFloat()
                val blipY = (centerY + pixelDistance * sin(canvasAngleRad)).toFloat()

                val isSelected = driver.id == selectedDriverId
                val blipColor = when {
                    driver.isTalking -> Color(0xFF22C55E) // Green: Transmitting voice
                    driver.isSpeeding -> Color(0xFFEF4444) // Red: Speeding over limit
                    driver.relativePosition == RelativePosition.AHEAD -> Color(0xFF38BDF8) // Cyan: Ahead in speed limit
                    else -> Color(0xFFF59E0B) // Amber: Behind in speed limit
                }

                // Outer Halo if selected or speeding
                if (isSelected || driver.isSpeeding || driver.isTalking) {
                    drawCircle(
                        color = blipColor.copy(alpha = 0.35f),
                        radius = (if (isSelected) 14.dp else 10.dp).toPx(),
                        center = Offset(blipX, blipY)
                    )
                }

                // Core Blip
                drawCircle(
                    color = blipColor,
                    radius = (if (isSelected) 7.dp else 5.dp).toPx(),
                    center = Offset(blipX, blipY)
                )

                // Small directional tip
                val headingDiff = (driver.heading - canvasAngleDeg)
                val tipX = blipX + 8.dp.toPx() * cos(Math.toRadians(headingDiff)).toFloat()
                val tipY = blipY + 8.dp.toPx() * sin(Math.toRadians(headingDiff)).toFloat()
                drawLine(
                    color = blipColor,
                    start = Offset(blipX, blipY),
                    end = Offset(tipX, tipY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Detailed telemetry card for a car ahead or behind.
 */
@Composable
private fun DriverTelemetryCard(
    driver: NearbyDriver,
    roadSpeedLimit: Int,
    isSelected: Boolean,
    onCallDriver: () -> Unit,
    onClick: () -> Unit
) {
    val borderColor = when {
        isSelected -> Color(0xFF38BDF8)
        driver.isSpeeding -> Color(0xFFEF4444).copy(alpha = 0.5f)
        driver.relativePosition == RelativePosition.AHEAD -> Color(0xFF0284C7).copy(alpha = 0.3f)
        else -> Color(0xFF475569).copy(alpha = 0.3f)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF1E293B) else Color(0xFF0F172A)
        ),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Row 1: Position Badge + Callsign + Distance
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Ahead / Behind Icon Badge
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (driver.relativePosition == RelativePosition.AHEAD) Color(0xFF0284C7).copy(alpha = 0.2f) else Color(0xFFF43F5E).copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (driver.relativePosition == RelativePosition.AHEAD) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                contentDescription = null,
                                tint = if (driver.relativePosition == RelativePosition.AHEAD) Color(0xFF38BDF8) else Color(0xFFF43F5E),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = driver.relativePosition.label.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = if (driver.relativePosition == RelativePosition.AHEAD) Color(0xFF38BDF8) else Color(0xFFF43F5E)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column {
                        Text(
                            text = driver.vehicleName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${driver.driverName} • ${driver.laneOffset.label}",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }

                // Large Distance Indicator
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = driver.formattedDistance,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = if (driver.distanceMeters < 100) Color(0xFFF59E0B) else Color.White
                    )
                    Text(
                        text = "distance",
                        fontSize = 9.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: Speed vs Speed Limit Telemetry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1E293B).copy(alpha = 0.6f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Vehicle Speed
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = if (driver.isSpeeding) Color(0xFFEF4444) else Color(0xFF10B981),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${driver.speedKmh.toInt()} km/h",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = " (Limit: $roadSpeedLimit)",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                // Speed Limit Status Tag
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        driver.isSpeeding -> Color(0xFFEF4444).copy(alpha = 0.2f)
                        driver.isSignificantlyUnderLimit -> Color(0xFFF59E0B).copy(alpha = 0.2f)
                        else -> Color(0xFF10B981).copy(alpha = 0.2f)
                    }
                ) {
                    Text(
                        text = driver.statusDescription,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            driver.isSpeeding -> Color(0xFFEF4444)
                            driver.isSignificantlyUnderLimit -> Color(0xFFF59E0B)
                            else -> Color(0xFF10B981)
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Close Following Distance Warning (Tailgating alert)
            if (driver.relativePosition == RelativePosition.BEHIND && driver.distanceMeters < 60 && driver.speedKmh > 40) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF7F1D1D).copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Caution: Close following distance from rear vehicle",
                        fontSize = 10.sp,
                        color = Color(0xFFFCA5A5),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Direct Colleague Call button for real connected app drivers
            if (!driver.isSimulated && driver.isVerifiedCompanion) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onCallDriver,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("radar_call_driver_${driver.id}")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call ${driver.driverName} on Road Radio", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Conference Call Bottom Dock featuring Push-To-Talk, Mute, and Quick Safety Dispatch buttons.
 */
@Composable
private fun ConferenceCallDock(
    activeChannel: ConferenceChannel,
    isTalking: Boolean,
    onToggleTalking: () -> Unit,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    recentTransmissions: List<RadioTransmission>,
    playingClipId: String?,
    onPlayTransmission: (RadioTransmission) -> Unit,
    onOpenFullRadioSheet: () -> Unit,
    onSendQuickDispatch: (QuickDispatchPhrase) -> Unit
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleTalking()
        } else {
            Toast.makeText(context, "Microphone permission required for voice radio", Toast.LENGTH_SHORT).show()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Header Row: Active Channel + Colleagues Sheet Button + Mute toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenFullRadioSheet() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isTalking) Color(0xFFEF4444) else Color(0xFF10B981))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "RADIO NET: ${activeChannel.name}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenFullRadioSheet,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("radar_open_radio_sheet_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call / Feed", fontSize = 10.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                    }

                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = "Mute Toggle",
                            tint = if (isMuted) Color(0xFFEF4444) else Color(0xFF10B981),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Latest Radio Message Ticker with audio playback
            recentTransmissions.lastOrNull()?.let { tx ->
                val isPlaying = playingClipId == tx.id
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A))
                        .clickable { onPlayTransmission(tx) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${tx.senderName} (${tx.vehicleName}): ",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8)
                        )
                        Text(
                            text = "\"${tx.text}\"",
                            fontSize = 11.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = "Play radio message",
                        tint = if (tx.hasAudio || isPlaying) Color(0xFF38BDF8) else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Big Ergonomic PUSH-TO-TALK (PTT) Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasMic || isTalking) {
                            onToggleTalking()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isTalking) Color(0xFFDC2626) else Color(0xFF0284C7)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("push_to_talk_button")
                ) {
                    Icon(
                        imageVector = if (isTalking) Icons.Default.Stop else Icons.Default.Radio,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTalking) "TRANSMITTING VOICE (TAP TO SEND)" else "PUSH TO TALK (VOICE PTT)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick Canned Driver Dispatch Phrases
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StandardDispatchPhrases.list.forEach { phrase ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0F172A),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF334155)),
                        modifier = Modifier.clickable { onSendQuickDispatch(phrase) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(phrase.type.iconEmoji, fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(phrase.text, fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyRadarState(filterTab: Int, radiusMeters: Double) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.DirectionsCar,
                contentDescription = null,
                tint = Color(0xFF475569),
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (filterTab) {
                    1 -> "No cars detected ahead within ${(radiusMeters).toInt()}m"
                    2 -> "No cars detected behind within ${(radiusMeters).toInt()}m"
                    else -> "No vehicles within ${(radiusMeters).toInt()}m range"
                },
                fontSize = 13.sp,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ChannelSelectorDialog(
    currentChannel: ConferenceChannel,
    channels: List<ConferenceChannel>,
    onDismiss: () -> Unit,
    onSelect: (ConferenceChannel) -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Radio, contentDescription = null, tint = Color(0xFF0284C7))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Convoy Radio Net", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                channels.forEach { ch ->
                    val isSelected = ch.id == currentChannel.id
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) Color(0xFF0284C7).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF0284C7)) else null,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(ch) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ch.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(ch.frequencyLabel, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(ch.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
