package com.mahmutbaysag.handsightapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface UserDao {

    @Insert
    suspend fun kullaniciEkle(user: User): Long

    @Query("SELECT * FROM Table_Users WHERE email = :email AND sifre = :sifre LIMIT 1")
    suspend fun girisKontrol(email: String, sifre: String): User?

    @Query("SELECT * FROM Table_Users WHERE email = :email LIMIT 1")
    suspend fun emailKontrol(email: String): User?

    @Query("SELECT * FROM Table_Users WHERE id = :userId LIMIT 1")
    suspend fun kullaniciGetir(userId: Int): User?
}
