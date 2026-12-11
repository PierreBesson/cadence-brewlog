package com.brewledger.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brewledger.app.meticulous.MeticulousConfigState
import com.brewledger.app.meticulous.MeticulousHistoryEntry
import com.brewledger.app.meticulous.MeticulousPourOverEntry
import com.brewledger.app.ui.theme.DialedInGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeticulousImportSheet(
    config: MeticulousConfigState,
    history: List<MeticulousHistoryEntry>,
    pourOverHistory: List<MeticulousPourOverEntry> = emptyList(),
    importedShotIds: Set<String>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onRefreshHistory: () -> Unit,
    onRefreshPourOverHistory: () -> Unit = {},
    onSyncProfiles: () -> Unit,
    onImportShotToLog: (MeticulousHistoryEntry) -> Unit,
    onImportAllShots: () -> Unit,
    onLoadShotIntoBrew: (MeticulousHistoryEntry) -> Unit,
    onImportPourOverToLog: (MeticulousPourOverEntry) -> Unit = {},
    onLoadPourOverIntoBrew: (MeticulousPourOverEntry) -> Unit = {},
    onPickShotJsonFile: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showPourOverTab by remember { mutableStateOf(false) }
    val unimportedCount = history.count { entry ->
        val key = entry.id.ifBlank { entry.dbKey?.toString().orEmpty() }
        key.isBlank() || key !in importedShotIds
    }

    LaunchedEffect(config.baseUrl) {
        if (config.baseUrl.isNotBlank()) {
            onRefreshHistory()
            onRefreshPourOverHistory()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Meticulous Logs & Profiles",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = config.machineName.ifBlank {
                            config.baseUrl.ifBlank { "Import from machine or local .shot.json" }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (config.baseUrl.isNotBlank()) {
                    IconButton(
                        onClick = {
                            onRefreshHistory()
                            onRefreshPourOverHistory()
                        },
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh history")
                    }
                }
            }

            // Quick Actions Row: Import File + Sync Profiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPickShotJsonFile,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import .json", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onSyncProfiles,
                    enabled = config.baseUrl.isNotBlank() && !isLoading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Profiles", maxLines = 1)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.weight(1f)
                ) {
                    val tabs = listOf(
                        false to "Espresso (${history.size})",
                        true to "Pour-Over (${pourOverHistory.size})"
                    )
                    tabs.forEachIndexed { idx, (isPourOver, label) ->
                        SegmentedButton(
                            selected = showPourOverTab == isPourOver,
                            onClick = { showPourOverTab = isPourOver },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
                if (!showPourOverTab && config.baseUrl.isNotBlank() && unimportedCount > 0) {
                    Button(
                        onClick = onImportAllShots,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "All ($unimportedCount)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (showPourOverTab) {
                when {
                    config.baseUrl.isBlank() -> {
                        Text(
                            text = "Configure your Meticulous Wi-Fi address in Beans & Gear to browse Dial Pour-Over sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    pourOverHistory.isEmpty() -> {
                        Text(
                            text = "No Pour-Over sessions found on Meticulous Dial. You can also record Filter curves live in Cadence using the Meticulous scale!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = pourOverHistory,
                                key = { it.id.ifBlank { (it.dbKey ?: it.time).toString() } }
                            ) { po ->
                                val poKey = po.id.takeIf { it.isNotBlank() }?.let { "pourover:$it" }
                                    ?: po.dbKey?.let { "pourover:$it" }.orEmpty()
                                val alreadyImported = poKey.isNotBlank() && poKey in importedShotIds
                                MeticulousPourOverRow(
                                    entry = po,
                                    alreadyImported = alreadyImported,
                                    isLoading = isLoading,
                                    onImportToLog = { onImportPourOverToLog(po) },
                                    onLoadIntoBrew = {
                                        onLoadPourOverIntoBrew(po)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                when {
                    config.baseUrl.isBlank() -> {
                        Text(
                            text = "Configure your Meticulous machine Wi-Fi address in Beans & Gear to browse machine history, or use “Import .json” above for local log files.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    isLoading && history.isEmpty() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Loading shots from Meticulous…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    history.isEmpty() -> {
                        Text(
                            text = "No shots returned from machine. Verify your phone and Meticulous are on the same Wi-Fi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = history,
                                key = { it.id.ifBlank { (it.dbKey ?: it.time).toString() } }
                            ) { entry ->
                                val shotKey = entry.id.ifBlank { entry.dbKey?.toString().orEmpty() }
                                val alreadyImported = shotKey.isNotBlank() && shotKey in importedShotIds
                                MeticulousHistoryRow(
                                    entry = entry,
                                    alreadyImported = alreadyImported,
                                    isLoading = isLoading,
                                    onImportToLog = { onImportShotToLog(entry) },
                                    onLoadIntoBrew = {
                                        onLoadShotIntoBrew(entry)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun MeticulousPourOverRow(
    entry: MeticulousPourOverEntry,
    alreadyImported: Boolean,
    isLoading: Boolean,
    onImportToLog: () -> Unit,
    onLoadIntoBrew: () -> Unit
) {
    val title = entry.recipe?.profileName?.takeIf { it.isNotBlank() }
        ?: entry.name.ifBlank { "Pour-Over Session" }
    val timeMillis = if (entry.time in 1.0..10_000_000_000.0) {
        (entry.time * 1000.0).toLong()
    } else {
        entry.time.toLong()
    }
    val dateLabel = if (timeMillis > 0L) {
        SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(timeMillis))
    } else {
        ""
    }
    val waterG = entry.measurements?.waterPouredG ?: entry.recipe?.targetWaterG
    val meta = buildList {
        if (dateLabel.isNotBlank()) add(dateLabel)
        waterG?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.0fg water", it)) }
        if (entry.pours.isNotEmpty()) add("${entry.pours.size} pours")
    }.joinToString(" • ")

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (alreadyImported) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DialedInGreen.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = DialedInGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Imported",
                                style = MaterialTheme.typography.labelSmall,
                                color = DialedInGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onLoadIntoBrew,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load in Filter", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onImportToLog,
                    enabled = !isLoading && !alreadyImported,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (alreadyImported) "Saved" else "Import",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun MeticulousHistoryRow(
    entry: MeticulousHistoryEntry,
    alreadyImported: Boolean,
    isLoading: Boolean,
    onImportToLog: () -> Unit,
    onLoadIntoBrew: () -> Unit
) {
    val title = entry.profile?.name?.takeIf { it.isNotBlank() }
        ?: entry.name.ifBlank { "Espresso Shot" }
    val timeMillis = if (entry.time in 1.0..10_000_000_000.0) {
        (entry.time * 1000.0).toLong()
    } else {
        entry.time.toLong()
    }
    val dateLabel = if (timeMillis > 0L) {
        SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(Date(timeMillis))
    } else {
        ""
    }
    val meta = buildList {
        if (dateLabel.isNotBlank()) add(dateLabel)
        entry.profile?.temperature?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.0f°C", it)) }
        entry.profile?.finalWeight?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.0fg target", it)) }
    }.joinToString(" • ")

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (alreadyImported) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DialedInGreen.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = DialedInGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Imported",
                                style = MaterialTheme.typography.labelSmall,
                                color = DialedInGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onLoadIntoBrew,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load in Brew", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onImportToLog,
                    enabled = !isLoading && !alreadyImported,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (alreadyImported) "Saved" else "Import",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
