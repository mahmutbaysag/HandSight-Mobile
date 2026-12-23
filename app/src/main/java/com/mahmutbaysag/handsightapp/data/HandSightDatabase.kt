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
        private var instance: HandSightDatabase? = null

        fun getInstance(context: Context): HandSightDatabase {
            if (instance == null) {
                instance = Room.databaseBuilder(
                    context.applicationContext,
                    HandSightDatabase::class.java,
                    "HandSightDB"
                ).build()
            }
            return instance!!
        }
    }
}
