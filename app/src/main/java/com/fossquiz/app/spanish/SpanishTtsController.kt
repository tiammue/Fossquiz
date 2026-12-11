package com.fossquiz.app.spanish

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Lifecycle-aware Spanish Text-to-Speech controller for pronouncing Spanish nouns
 * (always with their article) and full example sentences.
 */
class SpanishTtsController(context: Context) {
    private var tts: TextToSpeech? = null
    private var pendingText: String? = null

    var isReady by mutableStateOf(false)
        private set

    var isAvailable by mutableStateOf(true)
        private set

    init {
        val appContext = context.applicationContext
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts
                if (engine != null) {
                    val locales = listOf(
                        Locale("es", "ES"),
                        Locale("es", "MX"),
                        Locale("es"),
                    )
                    var matched = false
                    for (locale in locales) {
                        val res = engine.setLanguage(locale)
                        if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                            matched = true
                            break
                        }
                    }
                    engine.setSpeechRate(0.95f)
                    isAvailable = matched
                    isReady = true
                    val queued = pendingText
                    pendingText = null
                    if (matched && !queued.isNullOrBlank()) {
                        engine.speak(queued, TextToSpeech.QUEUE_FLUSH, null, "spanish-srs")
                    }
                }
            } else {
                isAvailable = false
                isReady = false
            }
        }
    }

    fun speak(text: String) {
        if (text.isBlank()) return
        val engine = tts ?: return
        if (!isReady) {
            pendingText = text
            return
        }
        if (!isAvailable) return
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "spanish-srs-${System.nanoTime()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

@Composable
fun rememberSpanishTts(): SpanishTtsController {
    val context = LocalContext.current
    val controller = remember(context) { SpanishTtsController(context) }
    DisposableEffect(controller) {
        onDispose {
            controller.shutdown()
        }
    }
    return controller
}
