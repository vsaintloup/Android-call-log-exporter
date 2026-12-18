package com.example.data

import kotlinx.coroutines.flow.Flow

class CallLogRepository(
    private val callLogDao: CallLogDao,
    private val exportRecordDao: ExportRecordDao
) {
    val callLogs: Flow<List<CallLogEntry>> = callLogDao.observeAll()
    val exportRecords: Flow<List<ExportRecord>> = exportRecordDao.observeAll()

    suspend fun upsertCall(entry: CallLogEntry) {
        if (entry.id == 0L) {
            callLogDao.insert(entry)
        } else {
            callLogDao.update(entry)
        }
    }

    suspend fun insertImportedCalls(entries: List<CallLogEntry>) {
        if (entries.isNotEmpty()) {
            callLogDao.insertAll(entries)
        }
    }

    suspend fun deleteCall(id: Long) = callLogDao.deleteById(id)

    suspend fun deleteCalls(ids: List<Long>) {
        if (ids.isNotEmpty()) callLogDao.deleteByIds(ids)
    }

    suspend fun clearAllCalls() = callLogDao.deleteAll()

    suspend fun addExportRecord(record: ExportRecord): Long = exportRecordDao.insert(record)

    suspend fun deleteExportRecord(id: Long) = exportRecordDao.deleteById(id)
}
