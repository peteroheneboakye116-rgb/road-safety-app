package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CachedMapRegionEntity
import com.example.ui.theme.ForestGreenPrimary

data class RegionDownloadProgress(
    val regionId: String,
    val regionName: String,
    val downloadedTiles: Int,
    val totalTiles: Int,
    val bytesSoFar: Long
) {
    val fraction: Float
        get() = if (totalTiles <= 0) 0f else (downloadedTiles.toFloat() / totalTiles.toFloat()).coerceIn(0f, 1f)
}

@Composable
fun OfflineStorageBanner(
    cachedTripsCount: Int,
    totalRouteCoordsCount: Int,
    cachedRegionsCount: Int = 0,
    cachedTileCount: Int,
    cachedTileBytes: Long,
    isOnline: Boolean = true,
    onCacheNewRegion: (() -> Unit)? = null,
    onClearTiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_storage_banner"),
        colors = CardDefaults.cardColors(
            containerColor = if (isOnline) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            } else {
                Color(0xFF064E3B).copy(alpha = 0.16f)
            }
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    Icon(
                        imageVector = if (isOnline) Icons.Default.OfflinePin else Icons.Default.CloudOff,
                        contentDescription = stringResource(R.string.offline_cache_status_cd),
                        tint = if (isOnline) ForestGreenPrimary else Color(0xFFB45309),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isOnline) {
                                stringResource(R.string.offline_room_cache_title)
                            } else {
                                "Offline Mode Active • Room Cache"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "$cachedRegionsCount regions • $cachedTripsCount routes ($totalRouteCoordsCount coords) • $cachedTileCount tiles (${formatByteSize(cachedTileBytes)})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onCacheNewRegion != null) {
                    Button(
                        onClick = onCacheNewRegion,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("banner_cache_region_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = stringResource(R.string.cache_map_region_cd),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.cache_map_region), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (cachedTileCount > 0) {
                    OutlinedButton(
                        onClick = onClearTiles,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_offline_tiles_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.clear_tile_cache_cd),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.clear_tiles), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineRegionCard(
    region: CachedMapRegionEntity,
    downloadProgress: RegionDownloadProgress?,
    onOpenOnMap: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDownloading = downloadProgress?.regionId == region.id
    val statusColor = when (region.status) {
        "READY" -> Color(0xFF047857)
        "PARTIAL" -> Color(0xFFB45309)
        "DOWNLOADING" -> Color(0xFF0284C7)
        else -> Color(0xFFB91C1C)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_region_card_${region.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        shape = RoundedCornerShape(14.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = region.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${region.radiusKm.toInt()} km radius • z${region.minZoom}–${region.maxZoom} • ${region.layerName.replace('_', ' ')}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${region.tileCount} tiles • ${formatByteSize(region.sizeBytes)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ForestGreenPrimary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isDownloading && downloadProgress != null) {
                            "${(downloadProgress.fraction * 100).toInt()}%"
                        } else {
                            region.status
                        },
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (isDownloading && downloadProgress != null) {
                LinearProgressIndicator(
                    progress = { downloadProgress.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Caching ${downloadProgress.downloadedTiles}/${downloadProgress.totalTiles} tiles (${formatByteSize(downloadProgress.bytesSoFar)})…",
                    fontSize = 11.sp,
                    color = Color(0xFF0284C7)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenOnMap,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = stringResource(R.string.open_region_on_map_cd),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open on Map", fontSize = 11.sp)
                }

                IconButton(
                    onClick = onRefresh,
                    enabled = !isDownloading,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.refresh_region_cd),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onDelete,
                    enabled = !isDownloading,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.delete_region_cd),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
fun TripOfflineBadge(
    isCached: Boolean,
    tilesCachedCount: Int,
    modifier: Modifier = Modifier
) {
    if (!isCached) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF059669).copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudDone,
                contentDescription = stringResource(R.string.offline_cached_badge_cd),
                tint = Color(0xFF047857),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = if (tilesCachedCount > 0) "OFFLINE • $tilesCachedCount tiles" else "OFFLINE READY",
                color = Color(0xFF047857),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun TripOfflineActionButton(
    tripId: String,
    isCached: Boolean,
    isDownloading: Boolean,
    onSaveOffline: () -> Unit,
    onRemoveOffline: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = {
            if (isDownloading) return@OutlinedButton
            if (isCached) onRemoveOffline() else onSaveOffline()
        },
        enabled = !isDownloading,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("cache_trip_offline_$tripId")
    ) {
        if (isDownloading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.caching_offline), fontSize = 11.sp)
        } else if (isCached) {
            Icon(
                imageVector = Icons.Default.CloudDone,
                contentDescription = stringResource(R.string.remove_offline_trip_cd),
                tint = Color(0xFF047857),
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.offline_saved), fontSize = 11.sp, color = Color(0xFF047857))
        } else {
            Icon(
                imageVector = Icons.Default.CloudDownload,
                contentDescription = stringResource(R.string.save_trip_offline_cd),
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.save_offline), fontSize = 11.sp)
        }
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format("%.2f MB", mb)
}
