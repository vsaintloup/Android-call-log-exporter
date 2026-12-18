package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.csv.CsvColumn
import com.example.csv.CsvDelimiter
import com.example.csv.CsvExportOptions
import com.example.csv.CsvFormatter
import com.example.csv.CsvImporter
import com.example.csv.ExportScope
import com.example.csv.LocalCsvStorage
import com.example.data.CallLogEntry
import com.example.data.CallLogRepository
import com.example.data.CallType
import com.example.data.ExportRecord
import com.example.data.SystemCallLogReader
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class DateRangeFilter(val label: String) {
    ALL_TIME("All Time"),
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days")
}

data class ActiveDialSession(
    val contactName: String,
    val phoneNumber: String,
    val startedAtMillis: Long,
    val elapsedSeconds: Long = 0L
)

data class CallEntryDraft(
    val existingId: Long = 0L,
    val isSystemEntry: Boolean = false,
    val contactName: String = "",
    val phoneNumber: String = "",
    val callType: CallType = CallType.OUTGOING,
    val timestampMillis: Long = System.currentTimeMillis(),
    val durationSeconds: Long = 0L,
    val notes: String = "",
    val source: String = "Manual"
)

data class CsvPreviewContent(
    val title: String,
    val csvText: String,
    val rowCount: Int
)

data class CallLedgerUiState(
    val allCalls: List<CallLogEntry> = emptyList(),
    val filteredCalls: List<CallLogEntry> = emptyList(),
    val systemCallCount: Int = 0,
    val hasCallLogPermission: Boolean = false,
    val permissionDeniedOnce: Boolean = false,
    val isRefreshingSystemLogs: Boolean = false,
    val searchQuery: String = "",
    val selectedTypeFilter: CallType? = null,
    val dateRangeFilter: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val selectedIds: Set<Long> = emptySet(),
    val exportOptions: CsvExportOptions = CsvExportOptions(),
    val exportTargetCalls: List<CallLogEntry> = emptyList(),
    val csvPreviewText: String = "",
    val exportRecords: List<ExportRecord> = emptyList(),
    val activeDialSession: ActiveDialSession? = null,
    val entryDraft: CallEntryDraft? = null,
    val csvPreviewDialog: CsvPreviewContent? = null,
    val isBusy: Boolean = false
)

private data class FilterState(
    val searchQuery: String = "",
    val selectedType: CallType? = null,
    val dateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val selectedIds: Set<Long> = emptySet(),
    val exportOptions: CsvExportOptions = CsvExportOptions(),
    val isBusy: Boolean = false
)

private data class SystemSyncState(
    val hasPermission: Boolean = false,
    val permissionDeniedOnce: Boolean = false,
    val isRefreshing: Boolean = false,
    val systemCalls: List<CallLogEntry> = emptyList()
)

class CallLedgerViewModel(
    private val repository: CallLogRepository,
    private val storage: LocalCsvStorage,
    private val systemCallLogReader: SystemCallLogReader
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())
    private val systemSyncState = MutableStateFlow(
        SystemSyncState(hasPermission = systemCallLogReader.hasReadCallLogPermission())
    )
    private val activeDialSession = MutableStateFlow<ActiveDialSession?>(null)
    private val entryDraft = MutableStateFlow<CallEntryDraft?>(null)
    private val csvPreviewDialog = MutableStateFlow<CsvPreviewContent?>(null)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var dialTickerJob: Job? = null

    init {
        if (systemCallLogReader.hasReadCallLogPermission()) {
            refreshSystemCallLogs(showFeedback = false)
        }
    }

    val uiState: StateFlow<CallLedgerUiState> = combine(
        repository.callLogs,
        repository.exportRecords,
        filterState,
        systemSyncState,
        activeDialSession,
        entryDraft,
        csvPreviewDialog
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val localCalls = values[0] as List<CallLogEntry>
        @Suppress("UNCHECKED_CAST")
        val exportRecords = values[1] as List<ExportRecord>
        val filters = values[2] as FilterState
        val sysState = values[3] as SystemSyncState
        val dialSession = values[4] as ActiveDialSession?
        val draft = values[5] as CallEntryDraft?
        val previewDialog = values[6] as CsvPreviewContent?

        val allCalls = (sysState.systemCalls + localCalls)
            .sortedByDescending { it.timestampMillis }

        val filtered = applyFilters(
            calls = allCalls,
            query = filters.searchQuery,
            typeFilter = filters.selectedType,
            dateRange = filters.dateRange
        )

        val validSelectedIds = filters.selectedIds.intersect(allCalls.map { it.id }.toSet())
        val effectiveScope = if (filters.exportOptions.scope == ExportScope.SELECTED && validSelectedIds.isEmpty()) {
            ExportScope.FILTERED
        } else {
            filters.exportOptions.scope
        }
        val effectiveOptions = filters.exportOptions.copy(scope = effectiveScope)

        val targetCalls = when (effectiveOptions.scope) {
            ExportScope.ALL -> allCalls
            ExportScope.FILTERED -> filtered
            ExportScope.SELECTED -> allCalls.filter { it.id in validSelectedIds }
        }

        val previewRows = targetCalls.take(8)
        val previewText = if (targetCalls.isEmpty()) {
            ""
        } else {
            CsvFormatter.format(previewRows, effectiveOptions)
        }

        CallLedgerUiState(
            allCalls = allCalls,
            filteredCalls = filtered,
            systemCallCount = sysState.systemCalls.size,
            hasCallLogPermission = sysState.hasPermission,
            permissionDeniedOnce = sysState.permissionDeniedOnce,
            isRefreshingSystemLogs = sysState.isRefreshing,
            searchQuery = filters.searchQuery,
            selectedTypeFilter = filters.selectedType,
            dateRangeFilter = filters.dateRange,
            selectedIds = validSelectedIds,
            exportOptions = effectiveOptions,
            exportTargetCalls = targetCalls,
            csvPreviewText = previewText,
            exportRecords = exportRecords,
            activeDialSession = dialSession,
            entryDraft = draft,
            csvPreviewDialog = previewDialog,
            isBusy = filters.isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CallLedgerUiState(hasCallLogPermission = systemCallLogReader.hasReadCallLogPermission())
    )

    fun onCallLogPermissionResult(granted: Boolean) {
        systemSyncState.update {
            it.copy(
                hasPermission = granted,
                permissionDeniedOnce = !granted
            )
        }
        if (granted) {
            refreshSystemCallLogs(showFeedback = true)
        } else {
            _snackbarMessages.tryEmit("Call log permission denied. You can still log calls or import CSVs.")
        }
    }

    fun syncPermissionStateOnResume() {
        val granted = systemCallLogReader.hasReadCallLogPermission()
        val previouslyGranted = systemSyncState.value.hasPermission
        if (granted != previouslyGranted) {
            systemSyncState.update { it.copy(hasPermission = granted) }
        }
        if (granted) {
            refreshSystemCallLogs(showFeedback = false)
        }
    }

    fun refreshSystemCallLogs(showFeedback: Boolean = true) {
        if (!systemCallLogReader.hasReadCallLogPermission()) {
            systemSyncState.update { it.copy(hasPermission = false, systemCalls = emptyList()) }
            return
        }
        viewModelScope.launch {
            systemSyncState.update { it.copy(hasPermission = true, isRefreshing = true) }
            try {
                val logs = systemCallLogReader.fetchCallLogs()
                systemSyncState.update { it.copy(systemCalls = logs, isRefreshing = false) }
                if (showFeedback) {
                    _snackbarMessages.tryEmit("Loaded ${logs.size} calls from system call log.")
                }
            } catch (e: Exception) {
                systemSyncState.update { it.copy(isRefreshing = false) }
                _snackbarMessages.tryEmit("Unable to read system call log: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun selectTypeFilter(type: CallType?) {
        filterState.update { it.copy(selectedType = type) }
    }

    fun selectDateRangeFilter(range: DateRangeFilter) {
        filterState.update { it.copy(dateRange = range) }
    }

    fun toggleCallSelection(id: Long) {
        filterState.update { state ->
            val updated = if (id in state.selectedIds) {
                state.selectedIds - id
            } else {
                state.selectedIds + id
            }
            state.copy(selectedIds = updated)
        }
    }

    fun selectAllFiltered() {
        val ids = uiState.value.filteredCalls.map { it.id }.toSet()
        filterState.update { it.copy(selectedIds = ids) }
    }

    fun clearSelection() {
        filterState.update { it.copy(selectedIds = emptySet()) }
    }

    fun prepareExportForSelected() {
        filterState.update {
            it.copy(exportOptions = it.exportOptions.copy(scope = ExportScope.SELECTED))
        }
    }

    fun openNewEntrySheet(
        contactName: String = "",
        phoneNumber: String = "",
        callType: CallType = CallType.OUTGOING
    ) {
        entryDraft.value = CallEntryDraft(
            contactName = contactName,
            phoneNumber = phoneNumber,
            callType = callType
        )
    }

    fun openEditEntrySheet(entry: CallLogEntry) {
        val isSystem = entry.id < 0L
        entryDraft.value = CallEntryDraft(
            existingId = if (isSystem) 0L else entry.id,
            isSystemEntry = isSystem,
            contactName = entry.contactName,
            phoneNumber = entry.phoneNumber,
            callType = entry.callType,
            timestampMillis = entry.timestampMillis,
            durationSeconds = entry.durationSeconds,
            notes = entry.notes,
            source = if (isSystem) "Annotated Copy" else entry.source
        )
    }

    fun closeEntrySheet() {
        entryDraft.value = null
    }

    fun saveEntry(draft: CallEntryDraft) {
        val cleanNumber = draft.phoneNumber.trim()
        val cleanName = draft.contactName.trim().ifEmpty { cleanNumber.ifEmpty { "Unknown Caller" } }
        if (cleanNumber.isEmpty() && draft.contactName.trim().isEmpty()) {
            _snackbarMessages.tryEmit("Enter a contact name or phone number.")
            return
        }
        viewModelScope.launch {
            repository.upsertCall(
                CallLogEntry(
                    id = draft.existingId,
                    contactName = cleanName,
                    phoneNumber = cleanNumber.ifEmpty { "No number" },
                    callType = draft.callType,
                    timestampMillis = draft.timestampMillis,
                    durationSeconds = draft.durationSeconds.coerceAtLeast(0L),
                    notes = draft.notes.trim(),
                    source = draft.source
                )
            )
            entryDraft.value = null
            _snackbarMessages.tryEmit(
                when {
                    draft.isSystemEntry -> "Saved annotated copy to local ledger."
                    draft.existingId == 0L -> "Call logged locally."
                    else -> "Call entry updated."
                }
            )
        }
    }

    fun deleteCall(id: Long) {
        if (id < 0L) return
        viewModelScope.launch {
            repository.deleteCall(id)
            filterState.update { it.copy(selectedIds = it.selectedIds - id) }
            entryDraft.value = null
            _snackbarMessages.tryEmit("Call entry deleted.")
        }
    }

    fun deleteSelectedCalls() {
        val localIds = uiState.value.selectedIds.filter { it > 0L }
        if (localIds.isEmpty()) {
            _snackbarMessages.tryEmit("System call logs are read-only and cannot be deleted here.")
            return
        }
        viewModelScope.launch {
            repository.deleteCalls(localIds)
            filterState.update { it.copy(selectedIds = it.selectedIds - localIds.toSet()) }
            _snackbarMessages.tryEmit("Deleted ${localIds.size} local call entries.")
        }
    }

    fun startQuickDialTimer(contactName: String, phoneNumber: String) {
        dialTickerJob?.cancel()
        val session = ActiveDialSession(
            contactName = contactName.trim(),
            phoneNumber = phoneNumber.trim(),
            startedAtMillis = System.currentTimeMillis(),
            elapsedSeconds = 0L
        )
        activeDialSession.value = session
        dialTickerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                activeDialSession.update { current ->
                    current?.copy(
                        elapsedSeconds = ((System.currentTimeMillis() - current.startedAtMillis) / 1_000L)
                            .coerceAtLeast(0L)
                    )
                }
            }
        }
    }

    fun finishQuickDialAndOpenLog() {
        val session = activeDialSession.value ?: return
        dialTickerJob?.cancel()
        activeDialSession.value = null
        entryDraft.value = CallEntryDraft(
            contactName = session.contactName,
            phoneNumber = session.phoneNumber,
            callType = CallType.OUTGOING,
            timestampMillis = session.startedAtMillis,
            durationSeconds = session.elapsedSeconds,
            source = "Quick Dial"
        )
    }

    fun cancelQuickDialTimer() {
        dialTickerJob?.cancel()
        activeDialSession.value = null
    }

    fun toggleExportColumn(column: CsvColumn) {
        filterState.update { state ->
            val current = state.exportOptions.selectedColumns
            val updated = if (column in current) {
                if (current.size > 1) current - column else current
            } else {
                CsvColumn.entries.filter { it in current || it == column }
            }
            state.copy(exportOptions = state.exportOptions.copy(selectedColumns = updated))
        }
    }

    fun setExportDelimiter(delimiter: CsvDelimiter) {
        filterState.update {
            it.copy(exportOptions = it.exportOptions.copy(delimiter = delimiter))
        }
    }

    fun setIncludeHeader(include: Boolean) {
        filterState.update {
            it.copy(exportOptions = it.exportOptions.copy(includeHeader = include))
        }
    }

    fun setIncludeUtf8Bom(include: Boolean) {
        filterState.update {
            it.copy(exportOptions = it.exportOptions.copy(includeUtf8Bom = include))
        }
    }

    fun setExportScope(scope: ExportScope) {
        filterState.update {
            it.copy(exportOptions = it.exportOptions.copy(scope = scope))
        }
    }

    fun suggestExportFileName(): String {
        return CsvFormatter.suggestFileName(delimiter = uiState.value.exportOptions.delimiter)
    }

    fun openFullCsvPreview() {
        val state = uiState.value
        if (state.exportTargetCalls.isEmpty()) {
            _snackbarMessages.tryEmit("No call logs match the current export scope.")
            return
        }
        val fullCsv = CsvFormatter.format(state.exportTargetCalls, state.exportOptions)
        csvPreviewDialog.value = CsvPreviewContent(
            title = "CSV Preview (${state.exportTargetCalls.size} rows)",
            csvText = fullCsv,
            rowCount = state.exportTargetCalls.size
        )
    }

    fun closeCsvPreviewDialog() {
        csvPreviewDialog.value = null
    }

    fun saveExportToLocalVault() {
        val state = uiState.value
        val targets = state.exportTargetCalls
        if (targets.isEmpty()) {
            _snackbarMessages.tryEmit("No call logs available to export.")
            return
        }
        viewModelScope.launch {
            filterState.update { it.copy(isBusy = true) }
            try {
                val fileName = CsvFormatter.suggestFileName(delimiter = state.exportOptions.delimiter)
                val csvContent = CsvFormatter.format(targets, state.exportOptions)
                val saved = storage.saveToLocalVault(
                    fileName = fileName,
                    csvContent = csvContent,
                    includeUtf8Bom = state.exportOptions.includeUtf8Bom
                )
                repository.addExportRecord(
                    ExportRecord(
                        fileName = saved.fileName,
                        localFilePath = saved.absolutePath,
                        externalUriString = null,
                        rowCount = targets.size,
                        fileSizeBytes = saved.byteSize,
                        delimiterLabel = state.exportOptions.delimiter.shortLabel
                    )
                )
                _snackbarMessages.tryEmit("Saved ${saved.fileName} (${targets.size} calls) to Local Vault.")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit("Export failed: ${e.message ?: "Unknown error"}")
            } finally {
                filterState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun saveExportToDeviceUri(uri: Uri, suggestedName: String) {
        val state = uiState.value
        val targets = state.exportTargetCalls
        if (targets.isEmpty()) {
            _snackbarMessages.tryEmit("No call logs available to export.")
            return
        }
        viewModelScope.launch {
            filterState.update { it.copy(isBusy = true) }
            try {
                val csvContent = CsvFormatter.format(targets, state.exportOptions)
                val bytesWritten = storage.writeToUri(
                    uri = uri,
                    csvContent = csvContent,
                    includeUtf8Bom = state.exportOptions.includeUtf8Bom
                )
                val vaultCopy = storage.saveToLocalVault(
                    fileName = suggestedName,
                    csvContent = csvContent,
                    includeUtf8Bom = state.exportOptions.includeUtf8Bom
                )
                repository.addExportRecord(
                    ExportRecord(
                        fileName = suggestedName,
                        localFilePath = vaultCopy.absolutePath,
                        externalUriString = uri.toString(),
                        rowCount = targets.size,
                        fileSizeBytes = bytesWritten,
                        delimiterLabel = state.exportOptions.delimiter.shortLabel
                    )
                )
                _snackbarMessages.tryEmit("Exported ${targets.size} calls to $suggestedName.")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit("Save failed: ${e.message ?: "Unknown error"}")
            } finally {
                filterState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun copyExportRecordToUri(record: ExportRecord, destinationUri: Uri) {
        val localPath = record.localFilePath
        if (localPath.isNullOrBlank()) {
            _snackbarMessages.tryEmit("Local copy unavailable for this export.")
            return
        }
        viewModelScope.launch {
            filterState.update { it.copy(isBusy = true) }
            try {
                storage.copyLocalFileToUri(localPath, destinationUri)
                _snackbarMessages.tryEmit("Saved copy of ${record.fileName} to device storage.")
            } catch (e: Exception) {
                _snackbarMessages.tryEmit("Copy failed: ${e.message ?: "Unknown error"}")
            } finally {
                filterState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun inspectSavedExport(record: ExportRecord) {
        val path = record.localFilePath
        if (path.isNullOrBlank()) {
            _snackbarMessages.tryEmit("File preview unavailable.")
            return
        }
        viewModelScope.launch {
            val content = storage.readLocalFileText(path)
            if (content.isBlank()) {
                _snackbarMessages.tryEmit("Saved CSV file could not be read.")
            } else {
                csvPreviewDialog.value = CsvPreviewContent(
                    title = record.fileName,
                    csvText = content,
                    rowCount = record.rowCount
                )
            }
        }
    }

    fun deleteExportRecord(record: ExportRecord) {
        viewModelScope.launch {
            storage.deleteLocalFile(record.localFilePath)
            repository.deleteExportRecord(record.id)
            _snackbarMessages.tryEmit("Removed ${record.fileName}.")
        }
    }

    fun importCsvFromUri(uri: Uri) {
        viewModelScope.launch {
            filterState.update { it.copy(isBusy = true) }
            try {
                val raw = storage.readUriText(uri)
                val result = CsvImporter.parse(raw)
                if (result.entries.isEmpty()) {
                    _snackbarMessages.tryEmit("No valid call rows found in selected CSV.")
                } else {
                    repository.insertImportedCalls(result.entries)
                    val skippedNote = if (result.skippedRows > 0) " (${result.skippedRows} skipped)" else ""
                    _snackbarMessages.tryEmit("Imported ${result.entries.size} call logs$skippedNote.")
                }
            } catch (e: Exception) {
                _snackbarMessages.tryEmit("Import failed: ${e.message ?: "Invalid CSV"}")
            } finally {
                filterState.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun applyFilters(
        calls: List<CallLogEntry>,
        query: String,
        typeFilter: CallType?,
        dateRange: DateRangeFilter
    ): List<CallLogEntry> {
        val trimmedQuery = query.trim()
        val cutoffMillis = computeCutoffMillis(dateRange)

        return calls.filter { entry ->
            val matchesType = typeFilter == null || entry.callType == typeFilter
            val matchesDate = cutoffMillis == null || entry.timestampMillis >= cutoffMillis
            val matchesQuery = trimmedQuery.isEmpty() ||
                entry.contactName.contains(trimmedQuery, ignoreCase = true) ||
                entry.phoneNumber.contains(trimmedQuery, ignoreCase = true) ||
                entry.notes.contains(trimmedQuery, ignoreCase = true)
            matchesType && matchesDate && matchesQuery
        }
    }

    private fun computeCutoffMillis(range: DateRangeFilter): Long? {
        if (range == DateRangeFilter.ALL_TIME) return null
        val cal = Calendar.getInstance()
        return when (range) {
            DateRangeFilter.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            DateRangeFilter.LAST_7_DAYS -> System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
            DateRangeFilter.LAST_30_DAYS -> System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L
            DateRangeFilter.ALL_TIME -> null
        }
    }

    class Factory(
        private val repository: CallLogRepository,
        private val storage: LocalCsvStorage,
        private val systemCallLogReader: SystemCallLogReader
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CallLedgerViewModel(repository, storage, systemCallLogReader) as T
        }
    }
}
