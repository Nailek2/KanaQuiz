package fr.enssat.kanaquiz.khamard.sgourmel.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Pronounces Japanese text with Android's Text to Speech API.
 *
 * Like Google Translate, saying the same text again alternates the speed:
 * 1st time normal, 2nd time slow, 3rd time normal… Another text starts again at normal speed.
 *
 * [status], [isNextSlow] read Compose state, so the UI recomposes when they change.
 * Call [shutdown] once the speaker is no longer needed.
 */
class JapaneseSpeaker(context: Context) {

    enum class Status { INITIALIZING, READY, LANGUAGE_MISSING, ERROR }

    var status by mutableStateOf(Status.INITIALIZING)
        private set

    private var lastText by mutableStateOf<String?>(null)
    private var slowNext by mutableStateOf(false)

    /**
     * Connecting to the TTS service is asynchronous: the listener is called later on the
     * main thread. Until it reports SUCCESS, calls to the API have no effect.
     */
    private val tts = TextToSpeech(context.applicationContext) { initStatus ->
        status = if (initStatus == TextToSpeech.SUCCESS) {
            Log.d(TAG, "TTS initialized")
            selectJapanese()
        } else {
            Log.e(TAG, "TTS initialization failed: $initStatus")
            Status.ERROR
        }
    }

    /** Asks the engine for Japanese. Fails if the voice data is not installed on the phone. */
    private fun selectJapanese(): Status {
        val result = tts.setLanguage(Locale.JAPANESE)
        return if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.e(TAG, "Language not supported: $result")
            Status.LANGUAGE_MISSING
        } else {
            Status.READY
        }
    }

    /** True if the next [speak] of [text] will be slow (to label the button). */
    fun isNextSlow(text: String): Boolean = text == lastText && slowNext

    fun speak(text: String) {
        // The user may have installed the Japanese voice since the last attempt.
        if (status == Status.LANGUAGE_MISSING) status = selectJapanese()
        if (status != Status.READY) return

        if (text != lastText) {
            lastText = text
            slowNext = false
        }
        tts.setSpeechRate(if (slowNext) SLOW_RATE else NORMAL_RATE)
        val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        Log.d(TAG, "speak \"$text\" (slow = $slowNext), result: $result")
        slowNext = !slowNext
    }

    /** Stops any ongoing speech and releases the TTS service. */
    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    private companion object {
        const val TAG = "TtS"
        const val NORMAL_RATE = 1.0f
        const val SLOW_RATE = 0.5f
        const val UTTERANCE_ID = "kanaquiz"
    }
}
