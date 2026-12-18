package com.example

import com.example.csv.CsvColumn
import com.example.csv.CsvDelimiter
import com.example.csv.CsvExportOptions
import com.example.csv.CsvFormatter
import com.example.csv.CsvImporter
import com.example.data.CallLogEntry
import com.example.data.CallType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvEngineTest {

    @Test
    fun formatAndImport_roundTripPreservesQuotedFieldsAndTypes() {
        val entries = listOf(
            CallLogEntry(
                id = 1L,
                contactName = "Morgan, Alex",
                phoneNumber = "+1 555-0199",
                callType = CallType.INCOMING,
                timestampMillis = 1734480000000L,
                durationSeconds = 185L,
                notes = "Discussed \"Q4\" invoice",
                source = "Manual"
            ),
            CallLogEntry(
                id = 2L,
                contactName = "Jordan Lee",
                phoneNumber = "+1 555-0142",
                callType = CallType.MISSED,
                timestampMillis = 1734483600000L,
                durationSeconds = 0L,
                notes = "",
                source = "Manual"
            )
        )

        val options = CsvExportOptions(
            selectedColumns = listOf(
                CsvColumn.CONTACT_NAME,
                CsvColumn.PHONE_NUMBER,
                CsvColumn.CALL_TYPE,
                CsvColumn.ISO_TIMESTAMP,
                CsvColumn.DURATION_FORMATTED,
                CsvColumn.NOTES
            ),
            delimiter = CsvDelimiter.COMMA,
            includeHeader = true
        )

        val csv = CsvFormatter.format(entries, options)
        assertTrue(csv.contains("\"Morgan, Alex\""))
        assertTrue(csv.contains("\"Discussed \"\"Q4\"\" invoice\""))

        val imported = CsvImporter.parse(csv)
        assertEquals(0, imported.skippedRows)
        assertEquals(2, imported.entries.size)
        assertEquals("Morgan, Alex", imported.entries[0].contactName)
        assertEquals("+1 555-0199", imported.entries[0].phoneNumber)
        assertEquals(CallType.INCOMING, imported.entries[0].callType)
        assertEquals(185L, imported.entries[0].durationSeconds)
        assertEquals("Discussed \"Q4\" invoice", imported.entries[0].notes)
        assertEquals(CallType.MISSED, imported.entries[1].callType)
    }

    @Test
    fun parseDurationSeconds_handlesFormattedAndPlainValues() {
        assertEquals(95L, CsvImporter.parseDurationSeconds("01:35"))
        assertEquals(3661L, CsvImporter.parseDurationSeconds("1:01:01"))
        assertEquals(42L, CsvImporter.parseDurationSeconds("42s"))
        assertEquals(120L, CsvImporter.parseDurationSeconds("120"))
    }
}
