package com.mahmutbaysag.handsightapp.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface UserDao {

    @Insert
    suspend fun kullaniciEkle(user: User): Long

    @Update
    suspend fun kullaniciGuncelle(user: User)

    @Query("SELECT * FROM Table_Users WHERE email = :email AND sifre = :sifre LIMIT 1")
    suspend fun girisKontrol(email: String, sifre: String): User?

    @Query("SELECT * FROM Table_Users WHERE email = :email LIMIT 1")
    suspend fun emailKontrol(email: String): User?

    @Query("SELECT * FROM Table_Users WHERE id = :userId LIMIT 1")
    suspend fun kullaniciGetir(userId: Int): User?

    @Delete
    suspend fun kullaniciSil(user: User)
}
