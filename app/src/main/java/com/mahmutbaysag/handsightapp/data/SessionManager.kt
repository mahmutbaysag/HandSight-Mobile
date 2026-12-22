package com.mahmutbaysag.handsightapp.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

class SessionManager(context: Context) {

    private val prefs = context.getSharedPreferences("handsight_session", Context.MODE_PRIVATE)
    private val settingsPrefs = context.getSharedPreferences("handsight_settings", Context.MODE_PRIVATE)

    fun saveUser(userId: Int, adSoyad: String, yas: Int, email: String) {
        prefs.edit()
            .putInt("user_id", userId)
            .putString("ad_soyad", adSoyad)
            .putInt("yas", yas)
            .putString("email", email)
            .apply()
    }

    fun isLoggedIn(): Boolean = prefs.getInt("user_id", -1) != -1

    fun getUserId(): Int = prefs.getInt("user_id", -1)

    fun getDisplayLabel(): String {
        val name = prefs.getString("ad_soyad", "Misafir") ?: "Misafir"
        val firstName = name.trim().split(" ").firstOrNull().orEmpty().ifEmpty { "Kullanıcı" }
        val yas = prefs.getInt("yas", 0)
        return if (yas > 0) "$firstName, $yas" else firstName
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun isDarkMode(): Boolean = settingsPrefs.getBoolean("dark_mode", false)

    fun setDarkMode(enabled: Boolean) {
        settingsPrefs.edit().putBoolean("dark_mode", enabled).apply()
        applyThemeMode()
    }

    fun applyThemeMode() {
        val mode = if (isDarkMode()) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
