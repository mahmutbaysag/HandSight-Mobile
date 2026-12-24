package com.mahmutbaysag.handsightapp.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Table_Scans")
data class ScanRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val userId: Int,
    val tarih: String,
    val bulguId: String,
    val bulguAdi: String,
    val guven: Float,
    val onem: String,
    val bolum: String,
    val aciklama: String,
    val goruntuYolu: String,
    val top3Ozeti: String = "",
    val notMetni: String = ""
)
