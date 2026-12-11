package com.tik_market.pos

import android.content.Intent
import android.speech.RecognizerIntent
import com.tik_market.AndroidChatContext

actual fun launchPosSpeechInput() {
    val activity = AndroidChatContext.currentActivity ?: return
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fr-FR")
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Décrivez la vente à enregistrer")
    }
    runCatching { activity.startActivityForResult(intent, 301) }
}
