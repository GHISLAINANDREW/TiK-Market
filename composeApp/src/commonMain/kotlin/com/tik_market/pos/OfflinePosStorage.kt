package com.tik_market.pos

/** Small persistent key/value store for the POS catalogue and offline event outbox. */
expect object OfflinePosStorage {
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun remove(key: String)
}
