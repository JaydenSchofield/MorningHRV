package com.jayden.hrvmorning.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [HRVReading::class],
    version = 1,
    exportSchema = true
)
abstract class HRVDatabase : RoomDatabase() {

    abstract fun hrvReadingDao(): HRVReadingDao

    companion object {
        @Volatile
        private var INSTANCE: HRVDatabase? = null

        fun getDatabase(context: Context): HRVDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HRVDatabase::class.java,
                    "hrv_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
