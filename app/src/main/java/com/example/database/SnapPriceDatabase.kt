package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ScanHistoryEntity::class, PriceCacheEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SnapPriceDatabase : RoomDatabase() {
    abstract fun scanHistoryDao(): ScanHistoryDao
    abstract fun priceCacheDao(): PriceCacheDao

    companion object {
        @Volatile
        private var INSTANCE: SnapPriceDatabase? = null

        fun getInstance(context: Context): SnapPriceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SnapPriceDatabase::class.java,
                    "snapprice_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
