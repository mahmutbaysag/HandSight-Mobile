package com.mahmutbaysag.handsightapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [User::class, ScanRecord::class],
    version = 2,
    exportSchema = false
)
abstract class HandSightDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun scanDao(): ScanDao

    companion object {
        private var instance: HandSightDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Table_Scans ADD COLUMN top3Ozeti TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE Table_Scans ADD COLUMN notMetni TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): HandSightDatabase {
            if (instance == null) {
                instance = Room.databaseBuilder(
                    context.applicationContext,
                    HandSightDatabase::class.java,
                    "HandSightDB"
                ).addMigrations(MIGRATION_1_2).build()
            }
            return instance!!
        }
    }
}
