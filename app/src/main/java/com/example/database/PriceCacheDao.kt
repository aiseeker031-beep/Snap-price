package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PriceCacheDao {
    @Query("SELECT * FROM price_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getCachedPrice(cacheKey: String): PriceCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PriceCacheEntity)

    @Query("DELETE FROM price_cache WHERE updatedAtMillis < :expiryMillis")
    suspend fun pruneExpired(expiryMillis: Long)

    @Query("DELETE FROM price_cache")
    suspend fun clearAll()
}
