package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "export_records")
data class ExportRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val localFilePath: String?,
    val externalUriString: String?,
    val rowCount: Int,
    val fileSizeBytes: Long,
    val delimiterLabel: String,
    val exportedAtMillis: Long = System.currentTimeMillis()
)
