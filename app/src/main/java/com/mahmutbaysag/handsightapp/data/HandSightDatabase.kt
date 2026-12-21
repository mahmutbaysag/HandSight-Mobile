package com.mahmutbaysag.handsightapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [User::class, ScanRecord::class],
    version = 1,
    exportSchema = false
)
abstract class HandSightDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun scanDao(): ScanDao

    companion object {
        @Volatile
        private var INSTANCE: HandSightDatabase? = null

        fun getInstance(context: Context): HandSightDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HandSightDatabase::class.java,
                    "HandSightDB"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
