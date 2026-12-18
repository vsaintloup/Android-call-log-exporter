package com.example.csv

import com.example.data.CallLogEntry
import com.example.data.CallType
import java.text.SimpleDateFormat
import java.util.Locale

data class CsvImportResult(
    val entries: List<CallLogEntry>,
    val skippedRows: Int
)

object CsvImporter {

    fun parse(rawContent: String): CsvImportResult {
        val cleaned = rawContent.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return CsvImportResult(emptyList(), 0)

        val delimiter = detectDelimiter(cleaned)
        val rows = parseRows(cleaned, delimiter)
        if (rows.isEmpty()) return CsvImportResult(emptyList(), 0)

        val firstRow = rows.first().map { it.trim().lowercase(Locale.US) }
        val hasHeader = firstRow.any { cell ->
            cell.contains("name") || cell.contains("contact") || cell.contains("number") ||
                cell.contains("phone") || cell.contains("type") || cell.contains("date") ||
                cell.contains("duration") || cell.contains("call")
        }

        val headerMap = if (hasHeader) buildHeaderMap(firstRow) else defaultColumnMap()
        val dataRows = if (hasHeader) rows.drop(1) else rows

        val imported = mutableListOf<CallLogEntry>()
        var skipped = 0

        for (row in dataRows) {
            if (row.all { it.isBlank() }) continue
            val name = headerMap["name"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val number = headerMap["number"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            if (name.isEmpty() && number.isEmpty()) {
                skipped++
                continue
            }

            val rawType = headerMap["type"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val callType = if (rawType.isNotEmpty()) CallType.fromRaw(rawType) else CallType.OUTGOING

            val rawIso = headerMap["iso"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawDate = headerMap["date"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val rawTime = headerMap["time"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val timestamp = parseTimestamp(rawIso, rawDate, rawTime)

            val rawDur = headerMap["duration"]?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val durationSeconds = parseDurationSeconds(rawDur)

            val notes = headerMap["notes"]?.let { row.getOrNull(it)?.trim() }.orEmpty()

            imported.add(
                CallLogEntry(
                    contactName = name.ifEmpty { number },
                    phoneNumber = number.ifEmpty { "Unknown" },
                    callType = callType,
                    timestampMillis = timestamp,
                    durationSeconds = durationSeconds,
                    notes = notes,
                    source = "CSV Import"
                )
            )
        }

        return CsvImportResult(imported, skipped)
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val commas = firstLine.count { it == ',' }
        val semicolons = firstLine.count { it == ';' }
        val tabs = firstLine.count { it == '\t' }
        return when {
            tabs >= commas && tabs >= semicolons && tabs > 0 -> '\t'
            semicolons > commas -> ';'
            else -> ','
        }
    }

    private fun buildHeaderMap(headers: List<String>): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        headers.forEachIndexed { idx, h ->
            when {
                h.contains("name") || h.contains("contact") || h.contains("caller") ->
                    map.putIfAbsent("name", idx)
                h.contains("phone") || h.contains("number") || h.contains("tel") || h.contains("mobile") ->
                    map.putIfAbsent("number", idx)
                h.contains("type") || h.contains("direction") || h.contains("status") ->
                    map.putIfAbsent("type", idx)
                h.contains("iso") || h.contains("timestamp") || h.contains("datetime") ->
                    map.putIfAbsent("iso", idx)
                h == "date" || h.contains("call_date") ->
                    map.putIfAbsent("date", idx)
                h == "time" || h.contains("call_time") ->
                    map.putIfAbsent("time", idx)
                h.contains("duration_sec") || h == "seconds" || h.contains("duration") || h.contains("length") ->
                    map.putIfAbsent("duration", idx)
                h.contains("note") || h.contains("memo") || h.contains("comment") || h.contains("tag") ->
                    map.putIfAbsent("notes", idx)
            }
        }
        if ("date" !in map && "iso" !in map) {
            headers.forEachIndexed { idx, h ->
                if (h.contains("date")) map.putIfAbsent("date", idx)
            }
        }
        return map
    }

    private fun defaultColumnMap(): Map<String, Int> = mapOf(
        "name" to 0,
        "number" to 1,
        "type" to 2,
        "date" to 3,
        "time" to 4,
        "duration" to 5,
        "notes" to 6
    )

    internal fun parseDurationSeconds(raw: String): Long {
        if (raw.isBlank()) return 0L
        val cleaned = raw.trim().lowercase(Locale.US).removeSuffix("s").removeSuffix("sec").trim()
        cleaned.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        val parts = cleaned.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60) + parts[1]
            3 -> (parts[0] * 3600) + (parts[1] * 60) + parts[2]
            else -> 0L
        }.coerceAtLeast(0L)
    }

    private fun parseTimestamp(iso: String, date: String, time: String): Long {
        val candidates = buildList {
            if (iso.isNotBlank()) add(iso)
            if (date.isNotBlank() && time.isNotBlank()) add("$date $time")
            if (date.isNotBlank()) add(date)
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "MM/dd/yyyy HH:mm:ss",
            "MM/dd/yyyy HH:mm",
            "dd/MM/yyyy HH:mm:ss",
            "yyyy-MM-dd",
            "MM/dd/yyyy"
        )
        for (candidate in candidates) {
            candidate.toLongOrNull()?.let { epoch ->
                return if (epoch < 10_000_000_000L) epoch * 1000L else epoch
            }
            for (pattern in patterns) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale.US).apply { isLenient = true }
                    val parsed = fmt.parse(candidate)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                }
            }
        }
        return System.currentTimeMillis()
    }

    internal fun parseRows(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        field.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                        field.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
