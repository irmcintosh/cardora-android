package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CardProfileDao {
    @Query("SELECT * FROM business_card_profiles ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<CardProfileEntity>>

    @Query("SELECT * FROM business_card_profiles ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<CardProfileEntity>

    @Query("SELECT * FROM business_card_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CardProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CardProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CardProfileEntity>)

    @Query("DELETE FROM business_card_profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM business_card_profiles")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAllAtomic(entities: List<CardProfileEntity>) {
        deleteAll()
        upsertAll(entities)
    }
}
