package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "call_logs")
data class CallLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactName: String,
    val phoneNumber: String,
    val callType: CallType,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val notes: String = "",
    val source: String = "Manual",
    val createdAtMillis: Long = System.currentTimeMillis()
)
