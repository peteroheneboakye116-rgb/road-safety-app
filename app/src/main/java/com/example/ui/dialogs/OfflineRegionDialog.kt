package com.example.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.OfflineRegionPresets
import com.example.ui.components.MapLayerType
import com.example.ui.components.formatByteSize
import com.example.ui.map.MapTileManager

/**
 * Dialog enabling users to select a map area (current map viewport, GPS position,
 * or preset corridor), choose radius & zoom depth, inspect tile/storage estimate,
 * and download the region into Room SQLite for offline safety navigation.
 */
@Composable
fun OfflineRegionDialog(
    initialCenterLat: Double,
    initialCenterLng: Double,
    userLocation: Pair<Double, Double>?,
    initialLayer: MapLayerType,
    onDismiss: () -> Unit,
    onConfirmDownload: (
        name: String,
        centerLat: Double,
        centerLng: Double,
        radiusKm: Double,
        minZoom: Int,
        maxZoom: Int,
        layer: MapLayerType
    ) -> Unit
) {
    var regionName by remember { mutableStateOf("Current Map Area") }
    var targetLat by remember { mutableDoubleStateOf(initialCenterLat) }
    var targetLng by remember { mutableDoubleStateOf(initialCenterLng) }
    var radiusKm by remember { mutableDoubleStateOf(10.0) }
    var maxZoom by remember { mutableIntStateOf(12) }
    var minZoom by remember { mutableIntStateOf(9) }
    var selectedLayer by remember { mutableStateOf(initialLayer) }

    val estimatedCoords = remember(targetLat, targetLng, radiusKm, minZoom, maxZoom) {
        val box = MapTileManager.boundingBoxFromCenter(targetLat, targetLng, radiusKm)
        MapTileManager.computeRegionTileCoords(
            minLat = box.minLat,
            maxLat = box.maxLat,
            minLng = box.minLng,
            maxLng = box.maxLng,
            minZoom = minZoom,
            maxZoom = maxZoom,
            maxTiles = 180
        )
    }
    val estimatedBytes = remember(estimatedCoords) {
        MapTileManager.estimateRegionBytes(estimatedCoords.size)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = stringResource(R.string.cache_map_region_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Cache Map Region Offline",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Save satellite, street, or topo map tiles to your device so you can keep navigating safely with zero internet.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = regionName,
                    onValueChange = { regionName = it },
                    label = { Text("Region Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_region_name_input")
                )

                // Area Source / Presets
                Text(
                    text = "Target Area",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = regionName == "Current Map Area",
                        onClick = {
                            regionName = "Current Map Area"
                            targetLat = initialCenterLat
                            targetLng = initialCenterLng
                        },
                        label = { Text("Map View", fontSize = 11.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    )
                    if (userLocation != null) {
                        FilterChip(
                            selected = regionName == "My Current GPS Area",
                            onClick = {
                                regionName = "My Current GPS Area"
                                targetLat = userLocation.first
                                targetLng = userLocation.second
                            },
                            label = { Text("My GPS", fontSize = 11.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        )
                    }
                    OfflineRegionPresets.PRESETS.forEach { preset ->
                        FilterChip(
                            selected = regionName == preset.name,
                            onClick = {
                                regionName = preset.name
                                targetLat = preset.centerLat
                                targetLng = preset.centerLng
                                radiusKm = preset.defaultRadiusKm
                            },
                            label = { Text(preset.name.take(18), fontSize = 11.sp) }
                        )
                    }
                }

                // Coverage Radius
                Text(
                    text = "Coverage Radius",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5.0, 10.0, 15.0, 25.0).forEach { r ->
                        FilterChip(
                            selected = radiusKm == r,
                            onClick = { radiusKm = r },
                            label = { Text("${r.toInt()} km", fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Detail Zoom Depth
                Text(
                    text = "Offline Detail Level",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = maxZoom == 11,
                        onClick = { minZoom = 9; maxZoom = 11 },
                        label = { Text("Highway (z9–11)", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = maxZoom == 13,
                        onClick = { minZoom = 10; maxZoom = 13 },
                        label = { Text("Street (z10–13)", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Layer Style
                Text(
                    text = "Map Layer to Cache",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MapLayerType.values().forEach { layer ->
                        FilterChip(
                            selected = selectedLayer == layer,
                            onClick = { selectedLayer = layer },
                            label = { Text(layer.label, fontSize = 11.sp) }
                        )
                    }
                }

                // Estimate Summary Box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Offline Package Summary",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Center: %.4f, %.4f • Radius: ${radiusKm.toInt()} km".format(targetLat, targetLng),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "${estimatedCoords.size} tiles (z$minZoom–$maxZoom) • ~${formatByteSize(estimatedBytes)}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = regionName.trim().ifBlank { "Offline Safety Region" }
                    onConfirmDownload(cleanName, targetLat, targetLng, radiusKm, minZoom, maxZoom, selectedLayer)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_cache_region_button")
            ) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cache Offline", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}
