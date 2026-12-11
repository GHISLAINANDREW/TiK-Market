package com.tik_market.pos

import kotlinx.browser.localStorage

actual object OfflinePosStorage {
    actual fun read(key: String): String? = localStorage.getItem("tik_market_pos_$key")
    actual fun write(key: String, value: String) { localStorage.setItem("tik_market_pos_$key", value) }
    actual fun remove(key: String) { localStorage.removeItem("tik_market_pos_$key") }
}
