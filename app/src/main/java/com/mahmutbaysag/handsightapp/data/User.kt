package com.mahmutbaysag.handsightapp.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Table_Users")
data class User(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val adSoyad: String,
    val email: String,
    val sifre: String,
    val yas: Int
)
