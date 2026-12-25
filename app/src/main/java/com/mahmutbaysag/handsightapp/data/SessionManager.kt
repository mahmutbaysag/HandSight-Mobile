package com.mahmutbaysag.handsightapp.data

import android.content.Context
import java.util.Locale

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
        val raw = prefs.getString("ad_soyad", "")?.trim().orEmpty()
        if (raw.isEmpty()) return "Kullanıcı"
        val tr = Locale.forLanguageTag("tr-TR")
        val formattedWords = mutableListOf<String>()
        for (word in raw.split(Regex("\\s+"))) {
            if (word.isEmpty()) continue
            val lower = word.lowercase(tr)
            val capitalized = lower.substring(0, 1).uppercase(tr) + lower.substring(1)
            formattedWords.add(capitalized)
        }
        return formattedWords.joinToString(" ").ifEmpty { "Kullanıcı" }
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
