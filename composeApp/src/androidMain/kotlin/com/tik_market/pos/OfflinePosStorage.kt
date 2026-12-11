package com.tik_market.pos

import android.content.Context
import com.tik_market.AndroidChatContext

actual object OfflinePosStorage {
    private const val PREFS = "tik_market_pos_offline"
    private fun prefs() = AndroidChatContext.currentActivity?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    actual fun read(key: String): String? = prefs()?.getString(key, null)
    actual fun write(key: String, value: String) { prefs()?.edit()?.putString(key, value)?.apply() }
    actual fun remove(key: String) { prefs()?.edit()?.remove(key)?.apply() }
}
