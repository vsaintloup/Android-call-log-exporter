package com.example.data

enum class CallType(val label: String, val csvValue: String) {
    INCOMING("Incoming", "INCOMING"),
    OUTGOING("Outgoing", "OUTGOING"),
    MISSED("Missed", "MISSED");

    companion object {
        fun fromRaw(raw: String): CallType {
            val normalized = raw.trim().uppercase()
            return when {
                normalized.contains("IN") || normalized == "1" || normalized == "RECEIVED" -> INCOMING
                normalized.contains("OUT") || normalized == "2" || normalized == "DIALED" || normalized == "PLACED" -> OUTGOING
                normalized.contains("MISS") || normalized.contains("REJ") || normalized == "3" || normalized == "5" -> MISSED
                else -> OUTGOING
            }
        }
    }
}
