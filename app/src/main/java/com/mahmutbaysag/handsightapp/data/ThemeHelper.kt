package com.mahmutbaysag.handsightapp.data

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import com.mahmutbaysag.handsightapp.R

object ThemeHelper {

    const val MODE_SYSTEM = "system"
    const val MODE_LIGHT = "light"
    const val MODE_DARK = "dark"

    fun applyTheme(activity: Activity) {
        val isDark = when (SessionManager(activity).getThemeMode()) {
            MODE_DARK -> true
            MODE_LIGHT -> false
            else -> (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val styleRes = if (isDark) {
            R.style.Theme_HandSight_CharcoalIndigo
        } else {
            R.style.Theme_HandSight_OceanIce
        }
        activity.setTheme(styleRes)
    }

    fun resolveColor(context: Context, attrRes: Int): Int {
        val typedValue = TypedValue()
        context.theme.resolveAttribute(attrRes, typedValue, true)
        return typedValue.data
    }
}
