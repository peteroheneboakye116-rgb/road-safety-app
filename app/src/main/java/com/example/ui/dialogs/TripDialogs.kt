package com.example.ui.dialogs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RoadTripItinerary
import com.example.data.model.TravelPin
import com.example.data.model.Waypoint
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.CatCamp
import com.example.ui.theme.CatFood
import com.example.ui.theme.CatFuel
import com.example.ui.theme.CatHike
import com.example.ui.theme.CatHistoric
import com.example.ui.theme.CatScenic
import androidx.compose.material.icons.filled.Download
import com.example.util.GpsExportEngine
import com.example.util.GpsExportFormat
import com.example.util.RouteExportFormat
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPinDialog(
    initialLat: Double,
    initialLng: Double,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        category: String,
        description: String,
        lat: Double,
        lng: Double,
        rating: Double,
        tags: List<String>,
        shared: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Scenic View") }
    var description by remember { mutableStateOf("") }
    var rating by remember { mutableDoubleStateOf(5.0) }
    var tagsText by remember { mutableStateOf("view, roadtrip") }
    var shared by remember { mutableStateOf(true) }

    val categories = listOf("Scenic View", "Campsite", "Food & Cafe", "Hiking Trail", "Historic", "Fuel & Rest")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pin Location Spot", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Coordinates: ${String.format("%.4f", initialLat)}, ${String.format("%.4f", initialLng)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Spot Name *") },
                    placeholder = { Text("e.g. Sunset Ridge Point") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_title_input")
                )

                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Travel Notes & Recommendations") },
                    placeholder = { Text("Best time to visit, parking tips, gear needed...") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Rating: ${String.format("%.1f", rating)} ★", fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = rating.toFloat(),
                        onValueChange = { rating = it.toDouble() },
                        valueRange = 1f..5f,
                        steps = 7,
                        modifier = Modifier.width(160.dp)
                    )
                }

                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Share with Friends", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Visible in shared feeds and friend trips", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = shared,
                        onCheckedChange = { shared = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val tagsList = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onConfirm(title, category, description, initialLat, initialLng, rating, tagsList, shared)
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_pin_button")
            ) {
                Text("Save Pin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun AddItineraryDialog(
    initialPins: List<TravelPin>,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        description: String,
        startDate: String,
        endDate: String,
        waypoints: List<Waypoint>
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf("2026-07-01") }
    var endDate by remember { mutableStateOf("2026-07-07") }

    val waypoints = remember {
        mutableStateListOf<Waypoint>().apply {
            if (initialPins.isNotEmpty()) {
                addAll(
                    initialPins.take(4).mapIndexed { idx, pin ->
                        Waypoint(
                            id = UUID.randomUUID().toString(),
                            name = pin.title,
                            category = pin.category,
                            latitude = pin.latitude,
                            longitude = pin.longitude,
                            orderIndex = idx,
                            stopNotes = pin.description.take(40)
                        )
                    }
                )
            } else {
                add(Waypoint("wp1", "Start Location", 37.7749, -122.4194, 0, "Start", "Departure Point"))
                add(Waypoint("wp2", "Destination Viewpoint", 36.3714, -121.9018, 1, "Finish", "Coastal Arrival"))
            }
        }
    }

    var newWpName by remember { mutableStateOf("") }
    var newWpLat by remember { mutableStateOf("36.27") }
    var newWpLng by remember { mutableStateOf("-121.80") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Create Road Trip Itinerary", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Trip Title *") },
                    placeholder = { Text("e.g. Pacific Coast Highway Explorer") },
                    modifier = Modifier.fillMaxWidth().testTag("trip_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Trip Description") },
                    placeholder = { Text("Scenic road trip with friends...") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = { Text("Start Date") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endDate,
                        onValueChange = { endDate = it },
                        label = { Text("End Date") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Route Waypoints (${waypoints.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                waypoints.forEachIndexed { index, wp ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${index + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(wp.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("${String.format("%.3f", wp.latitude)}, ${String.format("%.3f", wp.longitude)}", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                            IconButton(onClick = { waypoints.removeAt(index) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color.Gray)
                            }
                        }
                    }
                }

                // Add waypoint form
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Add Waypoint", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        OutlinedTextField(
                            value = newWpName,
                            onValueChange = { newWpName = it },
                            label = { Text("Waypoint Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newWpLat,
                                onValueChange = { newWpLat = it },
                                label = { Text("Lat") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = newWpLng,
                                onValueChange = { newWpLng = it },
                                label = { Text("Lng") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            onClick = {
                                if (newWpName.isNotBlank()) {
                                    val lat = newWpLat.toDoubleOrNull() ?: 36.0
                                    val lng = newWpLng.toDoubleOrNull() ?: -120.0
                                    waypoints.add(
                                        Waypoint(
                                            id = UUID.randomUUID().toString(),
                                            name = newWpName,
                                            latitude = lat,
                                            longitude = lng,
                                            orderIndex = waypoints.size
                                        )
                                    )
                                    newWpName = ""
                                }
                            },
                            enabled = newWpName.isNotBlank(),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Stop")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && waypoints.isNotEmpty()) {
                        onConfirm(title, description, startDate, endDate, waypoints.toList())
                    }
                },
                enabled = title.isNotBlank() && waypoints.isNotEmpty(),
                modifier = Modifier.testTag("create_itinerary_button")
            ) {
                Text("Create Road Trip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ExportRouteDialog(
    itinerary: RoadTripItinerary,
    pins: List<TravelPin>,
    localCachedPointsCount: Int = 0,
    onExportFromLocalDb: ((RouteExportFormat, Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(GpsExportFormat.GPX) }

    val exportedContent = remember(itinerary, selectedFormat, pins) {
        when (selectedFormat) {
            GpsExportFormat.GPX -> GpsExportEngine.exportToGpx(itinerary, pins)
            GpsExportFormat.KML -> GpsExportEngine.exportToKml(itinerary, pins)
            GpsExportFormat.GEOJSON -> GpsExportEngine.exportToGeoJson(itinerary, pins)
            GpsExportFormat.CSV -> GpsExportEngine.exportToCsv(itinerary, pins)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.FileUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export to GPS Device", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select format for external GPS units (Garmin, OsmAnd, Gaia GPS, Google Earth):",
                    style = MaterialTheme.typography.bodySmall
                )

                // Format selector chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GpsExportFormat.values().forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt.name, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        )
                    }
                }

                Text(
                    text = selectedFormat.displayName,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 13.sp
                )

                // Code/File Preview Box
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    Box(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = exportedContent.take(1500) + if (exportedContent.length > 1500) "\n... [${exportedContent.length} bytes total]" else "",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                }

                if (localCachedPointsCount > 0) {
                    Text(
                        text = "Local Room DB: $localCachedPointsCount cached coordinates ready for offline export.",
                        fontSize = 11.sp,
                        color = Color(0xFF047857),
                        fontWeight = FontWeight.Medium
                    )
                }

                // Download & Copy Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedFormat != GpsExportFormat.CSV) {
                        OutlinedButton(
                            onClick = {
                                val fmt = RouteExportFormat.fromGpsFormat(selectedFormat)
                                if (onExportFromLocalDb != null) {
                                    onExportFromLocalDb(fmt, true)
                                } else {
                                    GpsExportEngine.shareRoute(
                                        context = context,
                                        content = exportedContent,
                                        format = selectedFormat,
                                        title = itinerary.title
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("download_gps_file_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save File", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("${itinerary.title}.${selectedFormat.extension}", exportedContent)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Copied ${selectedFormat.name} to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedFormat != GpsExportFormat.CSV && onExportFromLocalDb != null) {
                        onExportFromLocalDb(RouteExportFormat.fromGpsFormat(selectedFormat), false)
                    } else {
                        GpsExportEngine.shareRoute(
                            context = context,
                            content = exportedContent,
                            format = selectedFormat,
                            title = itinerary.title
                        )
                    }
                },
                modifier = Modifier.testTag("share_gps_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share File")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun JoinTripDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var shareCode by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join Shared Road Trip", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter the 6-character trip share code sent by your friend (e.g. PCH-99, TRIP-4921):", fontSize = 13.sp)
                OutlinedTextField(
                    value = shareCode,
                    onValueChange = { shareCode = it.uppercase() },
                    label = { Text("Trip Code") },
                    placeholder = { Text("e.g. TRIP-8492") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("join_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (shareCode.isNotBlank()) {
                        onJoin(shareCode.trim())
                    }
                },
                enabled = shareCode.isNotBlank(),
                modifier = Modifier.testTag("join_trip_button")
            ) {
                Text("Join Trip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ReportHazardDialog(
    initialLat: Double,
    initialLng: Double,
    onDismiss: () -> Unit,
    onConfirm: (type: com.example.data.model.RoadFurnitureType, speedLimit: Int, title: String) -> Unit
) {
    var selectedType by remember { mutableStateOf(com.example.data.model.RoadFurnitureType.SPEED_RAMP) }
    var speedLimit by remember { mutableStateOf(30) }
    var customTitle by remember { mutableStateOf("") }

    val types = listOf(
        com.example.data.model.RoadFurnitureType.SPEED_RAMP,
        com.example.data.model.RoadFurnitureType.ZEBRA_CROSSING,
        com.example.data.model.RoadFurnitureType.SPEED_LIMIT,
        com.example.data.model.RoadFurnitureType.SHARP_CURVE,
        com.example.data.model.RoadFurnitureType.SCHOOL_ZONE
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Report Road Furniture", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Location: ${String.format("%.4f", initialLat)}, ${String.format("%.4f", initialLng)}",
                    fontSize = 11.sp,
                    color = Color.Gray
                )

                Text("Hazard / Furniture Type", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)

                types.forEach { type ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedType = type },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedType == type) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (selectedType == type) MaterialTheme.colorScheme.primary else Color.Gray,
                                modifier = Modifier.size(10.dp)
                            ) {}
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = type.displayName,
                                fontWeight = if (selectedType == type) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (selectedType == com.example.data.model.RoadFurnitureType.SPEED_LIMIT || selectedType == com.example.data.model.RoadFurnitureType.SPEED_RAMP) {
                    Text("Advisory Speed: $speedLimit km/h", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(20, 30, 40, 50, 60, 80).forEach { limit ->
                            FilterChip(
                                selected = speedLimit == limit,
                                onClick = { speedLimit = limit },
                                label = { Text("$limit", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = { Text("Notes / Landmark (Optional)") },
                    placeholder = { Text("e.g. Near town school entrance") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalTitle = customTitle.ifBlank { selectedType.displayName }
                    onConfirm(selectedType, speedLimit, finalTitle)
                },
                modifier = Modifier.testTag("confirm_report_hazard_button")
            ) {
                Text("Report Hazard")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
