package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class CallTypeConverters {
    @TypeConverter
    fun fromCallType(type: CallType): String = type.name

    @TypeConverter
    fun toCallType(value: String): CallType = runCatching { CallType.valueOf(value) }.getOrDefault(CallType.OUTGOING)
}

@Database(
    entities = [CallLogEntry::class, ExportRecord::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(CallTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun callLogDao(): CallLogDao
    abstract fun exportRecordDao(): ExportRecordDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "call_ledger.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
