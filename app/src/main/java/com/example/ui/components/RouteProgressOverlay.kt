package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.util.ArrivalStatus
import com.example.util.RouteProgressTracker
import com.example.util.RouteTravelProgress

@Composable
fun RouteProgressOverlay(
    progress: RouteTravelProgress,
    isExpanded: Boolean,
    isDriveSimulatorActive: Boolean = false,
    showOpenMapButton: Boolean = false,
    onToggleExpanded: () -> Unit,
    onExportRouteClick: (() -> Unit)? = null,
    onFitRouteClick: (() -> Unit)? = null,
    onOpenMapClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = when {
        progress.isOffRoute -> Color(0xFFF59E0B)
        progress.arrivalStatus == ArrivalStatus.ARRIVED -> Color(0xFF10B981)
        progress.arrivalStatus == ArrivalStatus.APPROACHING -> Color(0xFFF59E0B)
        progress.arrivalStatus == ArrivalStatus.EN_ROUTE -> Color(0xFF00F5D4)
        else -> Color(0xFF38BDF8)
    }

    val statusBgColor = when {
        progress.isOffRoute -> Color(0xFFF59E0B).copy(alpha = 0.2f)
        progress.arrivalStatus == ArrivalStatus.ARRIVED -> Color(0xFF10B981).copy(alpha = 0.22f)
        progress.arrivalStatus == ArrivalStatus.APPROACHING -> Color(0xFFF59E0B).copy(alpha = 0.22f)
        progress.arrivalStatus == ArrivalStatus.EN_ROUTE -> Color(0xFF0EA5E9).copy(alpha = 0.22f)
        else -> Color(0xFF38BDF8).copy(alpha = 0.16f)
    }

    val statusIcon = when {
        progress.isOffRoute -> Icons.Default.Warning
        progress.arrivalStatus == ArrivalStatus.ARRIVED -> Icons.Default.CheckCircle
        progress.arrivalStatus == ArrivalStatus.APPROACHING -> Icons.Default.Flag
        progress.arrivalStatus == ArrivalStatus.EN_ROUTE -> Icons.Default.NearMe
        else -> Icons.Default.DirectionsCar
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress.progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 260f),
        label = "routeTravelProgressAnim"
    )

    val traveledText = RouteProgressTracker.formatDistanceKm(progress.distanceTraveledKm)
    val remainingText = RouteProgressTracker.formatDistanceKm(progress.distanceRemainingKm)
    val etaDurationText = if (progress.arrivalStatus == ArrivalStatus.ARRIVED) {
        "Arrived"
    } else {
        RouteProgressTracker.formatDurationMinutes(progress.estimatedMinutesRemaining)
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF0F172A).copy(alpha = 0.95f)
        ),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("route_progress_overlay")
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "routeProgressExpandTransition"
        ) { expanded ->
            if (!expanded) {
                // Compact persistent strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleExpanded() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = progress.routeTitle,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$traveledText done • $etaDurationText • ${progress.arrivalStatus.label}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    ArrivalStatusBadge(
                        label = progress.arrivalStatus.label,
                        accentColor = accentColor,
                        bgColor = statusBgColor,
                        icon = statusIcon
                    )

                    IconButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("route_progress_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExpandLess,
                            contentDescription = stringResource(R.string.route_progress_expand_cd),
                            tint = Color.White
                        )
                    }
                }
            } else {
                // Full real-time travel progress overlay card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header: Route title + Destination + Arrival Status Badge + Collapse Button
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
                                color = accentColor.copy(alpha = 0.16f),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = progress.routeTitle,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isDriveSimulatorActive) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFFF59E0B).copy(alpha = 0.25f)
                                        ) {
                                            Text(
                                                text = "SIM",
                                                color = Color(0xFFFCD34D),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (progress.isOffRoute) {
                                        "Off corridor • To ${progress.destinationName}"
                                    } else {
                                        "Stop ${progress.completedStopsCount}/${progress.totalStopsCount} • To ${progress.destinationName}"
                                    },
                                    color = if (progress.isOffRoute) Color(0xFFFCD34D) else Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArrivalStatusBadge(
                                label = progress.arrivalStatus.label,
                                accentColor = accentColor,
                                bgColor = statusBgColor,
                                icon = statusIcon
                            )
                            IconButton(
                                onClick = onToggleExpanded,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("route_progress_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ExpandMore,
                                    contentDescription = stringResource(R.string.route_progress_collapse_cd),
                                    tint = Color(0xFF94A3B8)
                                )
                            }
                        }
                    }

                    // Progress track with percentage label
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accentColor,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            strokeCap = StrokeCap.Round
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${(animatedProgress * 100).toInt()}% completed",
                                color = accentColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total ${RouteProgressTracker.formatDistanceKm(progress.totalDistanceKm)}",
                                color = Color(0xFF94A3B8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // 3-Column Metrics Row: Distance Traveled | ETA Remaining | Distance Remaining
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProgressMetricPill(
                            label = stringResource(R.string.route_progress_traveled),
                            value = traveledText,
                            subtext = if (progress.nextStopName != null && progress.arrivalStatus != ArrivalStatus.ARRIVED) {
                                "Next: ${progress.nextStopName.take(14)}"
                            } else {
                                "Completed"
                            },
                            accent = Color(0xFF38BDF8),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("route_progress_distance_traveled")
                        )
                        ProgressMetricPill(
                            label = stringResource(R.string.route_progress_time_left),
                            value = etaDurationText,
                            subtext = if (progress.arrivalStatus == ArrivalStatus.ARRIVED) {
                                "Destination reached"
                            } else {
                                "ETA ${progress.estimatedArrivalTimeFormatted}"
                            },
                            accent = accentColor,
                            icon = Icons.Default.Schedule,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("route_progress_eta_remaining")
                        )
                        ProgressMetricPill(
                            label = stringResource(R.string.route_progress_remaining),
                            value = remainingText,
                            subtext = "${progress.currentSpeedKmh} km/h",
                            accent = Color(0xFFCBD5E1),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("route_progress_distance_remaining")
                        )
                    }

                    // Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showOpenMapButton && onOpenMapClick != null) {
                            OutlinedButton(
                                onClick = onOpenMapClick,
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("route_progress_open_map_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = stringResource(R.string.route_progress_open_map),
                                    tint = accentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.route_progress_open_map),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (!showOpenMapButton && onFitRouteClick != null) {
                            OutlinedButton(
                                onClick = onFitRouteClick,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("route_progress_fit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CropFree,
                                    contentDescription = stringResource(R.string.route_progress_fit_route),
                                    tint = Color(0xFFCBD5E1),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.route_progress_fit_route),
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (onExportRouteClick != null) {
                            Button(
                                onClick = onExportRouteClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentColor,
                                    contentColor = Color(0xFF0F172A)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("export_gps_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = "Export GPS Route",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Export GPS",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrivalStatusBadge(
    label: String,
    accentColor: Color,
    bgColor: Color,
    icon: ImageVector
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
        modifier = Modifier.testTag("route_progress_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProgressMetricPill(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.1f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = label.uppercase(),
                    color = Color(0xFF94A3B8),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                color = accent.copy(alpha = 0.9f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
