package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CardProfileEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CardoraDatabase : RoomDatabase() {
    abstract fun cardProfileDao(): CardProfileDao

    companion object {
        @Volatile
        private var INSTANCE: CardoraDatabase? = null

        fun getInstance(context: Context): CardoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CardoraDatabase::class.java,
                    "cardora_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
