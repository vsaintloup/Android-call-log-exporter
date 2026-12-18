package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.csv.CsvFormatter
import com.example.data.CallLogEntry
import com.example.data.CallType
import com.example.ui.state.ActiveDialSession
import com.example.ui.state.CallLedgerUiState
import com.example.ui.state.DateRangeFilter
import com.example.ui.theme.LocalCallTypePalette
import com.example.ui.theme.MonoNumericStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallLogsScreen(
    uiState: CallLedgerUiState,
    onSearchChange: (String) -> Unit,
    onSelectTypeFilter: (CallType?) -> Unit,
    onSelectDateRange: (DateRangeFilter) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAllFiltered: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onExportSelected: () -> Unit,
    onOpenNewEntry: () -> Unit,
    onOpenEditEntry: (CallLogEntry) -> Unit,
    onQuickDial: (contactName: String, phoneNumber: String) -> Unit,
    onFinishQuickDial: () -> Unit,
    onCancelQuickDial: () -> Unit,
    onImportCsvClick: () -> Unit,
    onGoToExportTab: () -> Unit,
    onRequestCallLogPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshSystemCalls: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalDurationSeconds = remember(uiState.filteredCalls) {
        uiState.filteredCalls.sumOf { it.durationSeconds }
    }
    val selectionMode = uiState.selectedIds.isNotEmpty()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero") {
                LedgerHeroCard(
                    totalCalls = uiState.allCalls.size,
                    systemCalls = uiState.systemCallCount,
                    filteredCalls = uiState.filteredCalls.size,
                    totalDurationSeconds = totalDurationSeconds,
                    hasCallLogPermission = uiState.hasCallLogPermission,
                    isRefreshing = uiState.isRefreshingSystemLogs,
                    onGoToExport = onGoToExportTab,
                    onImportCsv = onImportCsvClick,
                    onRefreshSystemCalls = onRefreshSystemCalls
                )
            }

            if (!uiState.hasCallLogPermission) {
                item(key = "permission_card") {
                    CallLogPermissionCard(
                        permissionDeniedOnce = uiState.permissionDeniedOnce,
                        onGrantPermission = onRequestCallLogPermission,
                        onOpenSettings = onOpenAppSettings
                    )
                }
            }

            if (uiState.activeDialSession != null) {
                item(key = "active_dial") {
                    ActiveDialTrackerCard(
                        session = uiState.activeDialSession,
                        onFinishAndLog = onFinishQuickDial,
                        onCancel = onCancelQuickDial
                    )
                }
            }

            item(key = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search name, phone number, or notes...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_calls_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.selectedTypeFilter == null,
                            onClick = { onSelectTypeFilter(null) },
                            label = { Text("All") }
                        )
                        CallType.entries.forEach { type ->
                            FilterChip(
                                selected = uiState.selectedTypeFilter == type,
                                onClick = {
                                    onSelectTypeFilter(if (uiState.selectedTypeFilter == type) null else type)
                                },
                                label = { Text(type.label) }
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        DateRangeFilter.entries.forEach { range ->
                            FilterChip(
                                selected = uiState.dateRangeFilter == range,
                                onClick = { onSelectDateRange(range) },
                                label = { Text(range.label) }
                            )
                        }
                    }
                }
            }

            if (selectionMode) {
                item(key = "selection_bar") {
                    SelectionActionBar(
                        selectedCount = uiState.selectedIds.size,
                        onSelectAll = onSelectAllFiltered,
                        onClear = onClearSelection,
                        onExportSelected = onExportSelected,
                        onDeleteSelected = onDeleteSelected
                    )
                }
            }

            if (uiState.filteredCalls.isEmpty()) {
                item(key = "empty_state") {
                    EmptyCallLedgerState(
                        hasAnyCalls = uiState.allCalls.isNotEmpty(),
                        hasCallLogPermission = uiState.hasCallLogPermission,
                        onGrantPermission = onRequestCallLogPermission,
                        onLogCall = onOpenNewEntry,
                        onImportCsv = onImportCsvClick,
                        onClearFilters = {
                            onSearchChange("")
                            onSelectTypeFilter(null)
                            onSelectDateRange(DateRangeFilter.ALL_TIME)
                        }
                    )
                }
            } else {
                items(
                    items = uiState.filteredCalls,
                    key = { it.id }
                ) { entry ->
                    CallLogItemCard(
                        entry = entry,
                        isSelected = entry.id in uiState.selectedIds,
                        selectionMode = selectionMode,
                        onToggleSelect = { onToggleSelect(entry.id) },
                        onClick = {
                            if (selectionMode) onToggleSelect(entry.id) else onOpenEditEntry(entry)
                        },
                        onDial = { onQuickDial(entry.contactName, entry.phoneNumber) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerHeroCard(
    totalCalls: Int,
    systemCalls: Int,
    filteredCalls: Int,
    totalDurationSeconds: Long,
    hasCallLogPermission: Boolean,
    isRefreshing: Boolean,
    onGoToExport: () -> Unit,
    onImportCsv: () -> Unit,
    onRefreshSystemCalls: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.primary)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_call_ledger_hero),
            contentDescription = stringResource(id = R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            alpha = 0.34f,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE60B1D2E),
                            Color(0xBA133149),
                            Color(0x990D4B4A)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasCallLogPermission) "SYSTEM CALL LOG SYNCED" else "CALL LEDGER",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF6EE7B7)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$totalCalls Call Records",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = "$filteredCalls shown ($systemCalls system) • ${CsvFormatter.formatDuration(totalDurationSeconds)} talk time",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1)
                    )
                }

                if (hasCallLogPermission) {
                    IconButton(
                        onClick = onRefreshSystemCalls,
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("refresh_system_calls_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = Color(0xFF6EE7B7),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh system call logs",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGoToExport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color(0xFF042F2E)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }

                OutlinedButton(
                    onClick = onImportCsv,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color(0x66FFFFFF)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hero_import_csv_button")
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import CSV")
                }
            }
        }
    }
}

@Composable
private fun CallLogPermissionCard(
    permissionDeniedOnce: Boolean,
    onGrantPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Connect Your System Call Log",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = if (permissionDeniedOnce) {
                            "Call log permission is off. Allow Call Log access so CallLedger can read your phone history and export it to CSV."
                        } else {
                            "Allow Call Log permission to automatically load your phone's incoming, outgoing, and missed calls for local CSV export."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onGrantPermission,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("grant_call_log_permission_button")
                ) {
                    Text("Allow Call Log Access")
                }
                if (permissionDeniedOnce) {
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_app_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDialTrackerCard(
    session: ActiveDialSession,
    onFinishAndLog: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tracking Dial: ${session.contactName.ifBlank { session.phoneNumber }}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Elapsed ${CsvFormatter.formatDuration(session.elapsedSeconds)}",
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Button(
                onClick = onFinishAndLog,
                modifier = Modifier.testTag("finish_quick_dial_button")
            ) {
                Text("Save Call")
            }
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Discard dial timer",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    onExportSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onSelectAll) {
                    Text("All")
                }
                TextButton(onClick = onExportSelected) {
                    Text("Export")
                }
                IconButton(onClick = onDeleteSelected) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete selected local calls",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear selection"
                    )
                }
            }
        }
    }
}

@Composable
private fun CallLogItemCard(
    entry: CallLogEntry,
    isSelected: Boolean,
    selectionMode: Boolean,
    onToggleSelect: () -> Unit,
    onClick: () -> Unit,
    onDial: () -> Unit
) {
    val palette = LocalCallTypePalette.current
    val (fgColor, bgColor, icon) = when (entry.callType) {
        CallType.INCOMING -> Triple(palette.incomingFg, palette.incomingBg, Icons.AutoMirrored.Filled.CallReceived)
        CallType.OUTGOING -> Triple(palette.outgoingFg, palette.outgoingBg, Icons.AutoMirrored.Filled.CallMade)
        CallType.MISSED -> Triple(palette.missedFg, palette.missedBg, Icons.AutoMirrored.Filled.CallMissed)
    }

    val timestampFmt = remember { SimpleDateFormat("MMM d • h:mm a", Locale.US) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("call_item_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() }
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(bgColor)
                        .clickable(onClick = onToggleSelect),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = entry.callType.label,
                        tint = fgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.contactName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = bgColor
                    ) {
                        Text(
                            text = entry.callType.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (entry.source == "System Call Log") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "System",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = entry.phoneNumber,
                    style = MonoNumericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = timestampFmt.format(Date(entry.timestampMillis)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Text(
                        text = if (entry.callType == CallType.MISSED) "00:00" else CsvFormatter.formatDuration(entry.durationSeconds),
                        style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                AnimatedVisibility(visible = entry.notes.isNotBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleSelect) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Deselect call" else "Select call",
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
                if (entry.phoneNumber.isNotBlank() &&
                    entry.phoneNumber != "No number" &&
                    entry.phoneNumber != "Unknown" &&
                    entry.phoneNumber != "Private / Unknown"
                ) {
                    IconButton(onClick = onDial) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = stringResource(id = R.string.cd_dial_call),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCallLedgerState(
    hasAnyCalls: Boolean,
    hasCallLogPermission: Boolean,
    onGrantPermission: () -> Unit,
    onLogCall: () -> Unit,
    onImportCsv: () -> Unit,
    onClearFilters: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_calls),
                contentDescription = stringResource(id = R.string.cd_empty_calls),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(144.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            )
            Text(
                text = when {
                    hasAnyCalls -> "No calls match your filter"
                    hasCallLogPermission -> "No calls found in system call log"
                    else -> stringResource(id = R.string.empty_calls_title)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = when {
                    hasAnyCalls -> "Try clearing your search query or adjusting the call type and date filters."
                    hasCallLogPermission -> "Your device's call log is currently empty. You can also log calls manually or import a CSV."
                    else -> "Grant Call Log access above to load your phone's call history, or log a call manually."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (hasAnyCalls) {
                FilledTonalButton(onClick = onClearFilters) {
                    Text("Reset Filters")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!hasCallLogPermission) {
                        Button(
                            onClick = onGrantPermission,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("empty_grant_permission_button")
                        ) {
                            Text("Read Call Log")
                        }
                    } else {
                        Button(
                            onClick = onLogCall,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("empty_log_call_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Log Call")
                        }
                    }
                    OutlinedButton(
                        onClick = onImportCsv,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("empty_import_csv_button")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import CSV")
                    }
                }
            }
        }
    }
}
