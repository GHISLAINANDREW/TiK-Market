package com.tik_market.pos

expect fun launchPosSpeechInput()

/** Routes Android's activity result back to the currently open POS screen. */
object PosSpeechRouter {
    var callback: ((String) -> Unit)? = null

    fun deliver(text: String) {
        callback?.invoke(text)
        callback = null
    }
}
