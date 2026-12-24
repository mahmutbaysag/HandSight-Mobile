package com.mahmutbaysag.handsightapp.data

import android.content.Context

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

    fun getThemeMode(): String = settingsPrefs.getString("theme_mode", ThemeHelper.MODE_SYSTEM) ?: ThemeHelper.MODE_SYSTEM

    fun setThemeMode(mode: String) {
        settingsPrefs.edit().putString("theme_mode", mode).apply()
    }

    fun hasAcceptedDisclaimer(): Boolean = settingsPrefs.getBoolean("disclaimer_accepted", false)

    fun setAcceptedDisclaimer(accepted: Boolean) {
        settingsPrefs.edit().putBoolean("disclaimer_accepted", accepted).apply()
    }
}
