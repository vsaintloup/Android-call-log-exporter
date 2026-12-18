package com.example.csv

import com.example.data.CallLogEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvFormatter {

    fun format(entries: List<CallLogEntry>, options: CsvExportOptions): String {
        val columns = options.selectedColumns.ifEmpty { listOf(CsvColumn.CONTACT_NAME, CsvColumn.PHONE_NUMBER) }
        val delimiter = options.delimiter.char
        val sb = StringBuilder()

        if (options.includeHeader) {
            sb.append(columns.joinToString(delimiter.toString()) { escapeField(it.headerKey, delimiter) })
            sb.append("\r\n")
        }

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US)

        for (entry in entries) {
            val date = Date(entry.timestampMillis)
            val rowValues = columns.map { col ->
                val raw = when (col) {
                    CsvColumn.CONTACT_NAME -> entry.contactName
                    CsvColumn.PHONE_NUMBER -> entry.phoneNumber
                    CsvColumn.CALL_TYPE -> entry.callType.csvValue
                    CsvColumn.DATE -> dateFmt.format(date)
                    CsvColumn.TIME -> timeFmt.format(date)
                    CsvColumn.ISO_TIMESTAMP -> isoFmt.format(date)
                    CsvColumn.DURATION_SECONDS -> entry.durationSeconds.toString()
                    CsvColumn.DURATION_FORMATTED -> formatDuration(entry.durationSeconds)
                    CsvColumn.NOTES -> entry.notes
                    CsvColumn.SOURCE -> entry.source
                }
                escapeField(raw, delimiter)
            }
            sb.append(rowValues.joinToString(delimiter.toString()))
            sb.append("\r\n")
        }

        return sb.toString()
    }

    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hrs = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun suggestFileName(prefix: String = "call_logs", delimiter: CsvDelimiter): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val ext = if (delimiter == CsvDelimiter.TAB) "tsv" else "csv"
        return "${prefix}_$stamp.$ext"
    }

    internal fun escapeField(value: String, delimiter: Char): String {
        val needsQuoting = value.contains(delimiter) ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
