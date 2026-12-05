package com.tik_market.ui.onboarding

import android.content.Context
import com.tik_market.AndroidChatContext

actual object OnboardingManager {
    private const val PREFS_NAME = "tikmarket_onboarding"
    private const val KEY_DONE = "onboarding_done"

    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun getPrefs(): android.content.SharedPreferences? {
        if (prefs == null) {
            val ctx = AndroidChatContext.currentActivity
            if (ctx != null) {
                prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
        }
        return prefs
    }

    actual fun isFirstLaunch(): Boolean {
        return getPrefs()?.getBoolean(KEY_DONE, false) != true
    }

    actual fun markOnboardingComplete() {
        getPrefs()?.edit()?.putBoolean(KEY_DONE, true)?.apply()
    }
}
