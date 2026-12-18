package com.example.csv

enum class CsvDelimiter(val char: Char, val label: String, val shortLabel: String) {
    COMMA(',', "Comma (,)", "CSV (,)"),
    SEMICOLON(';', "Semicolon (;)", "CSV (;)"),
    TAB('\t', "Tab (\\t)", "TSV (Tab)")
}

enum class CsvColumn(val label: String, val headerKey: String) {
    CONTACT_NAME("Contact Name", "contact_name"),
    PHONE_NUMBER("Phone Number", "phone_number"),
    CALL_TYPE("Call Type", "call_type"),
    DATE("Date", "date"),
    TIME("Time", "time"),
    ISO_TIMESTAMP("ISO Timestamp", "iso_timestamp"),
    DURATION_SECONDS("Duration (sec)", "duration_seconds"),
    DURATION_FORMATTED("Duration (mm:ss)", "duration_formatted"),
    NOTES("Notes", "notes"),
    SOURCE("Source", "source")
}

enum class ExportScope(val label: String) {
    ALL("All Logged Calls"),
    FILTERED("Current Filter"),
    SELECTED("Selected Only")
}

data class CsvExportOptions(
    val selectedColumns: List<CsvColumn> = listOf(
        CsvColumn.CONTACT_NAME,
        CsvColumn.PHONE_NUMBER,
        CsvColumn.CALL_TYPE,
        CsvColumn.DATE,
        CsvColumn.TIME,
        CsvColumn.DURATION_SECONDS,
        CsvColumn.DURATION_FORMATTED,
        CsvColumn.NOTES
    ),
    val delimiter: CsvDelimiter = CsvDelimiter.COMMA,
    val includeHeader: Boolean = true,
    val includeUtf8Bom: Boolean = true,
    val scope: ExportScope = ExportScope.FILTERED
)
