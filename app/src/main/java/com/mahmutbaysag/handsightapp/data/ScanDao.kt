package com.mahmutbaysag.handsightapp.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ScanDao {

    @Insert
    suspend fun taramaEkle(scan: ScanRecord)

    @Query("SELECT * FROM Table_Scans WHERE userId = :userId ORDER BY id DESC")
    suspend fun taramalariGetir(userId: Int): List<ScanRecord>

    @Query("SELECT * FROM Table_Scans WHERE id = :scanId LIMIT 1")
    suspend fun taramaGetir(scanId: Int): ScanRecord?

    @Delete
    suspend fun taramaSil(scan: ScanRecord)

    @Query("DELETE FROM Table_Scans WHERE userId = :userId")
    suspend fun kullaniciTaramalariniSil(userId: Int)
}
