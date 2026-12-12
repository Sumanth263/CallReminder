package com.callreminder.app.telephony

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

object VoiceTtsGenerator {

    suspend fun synthesizeToWavFile(
        context: Context,
        text: String,
        scheduleId: String? = null
    ): Result<File> = suspendCancellableCoroutine { continuation ->
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            continuation.resume(Result.failure(IllegalArgumentException("Voice message text cannot be empty.")))
            return@suspendCancellableCoroutine
        }

        val outDir = VoiceStorageManager.getVoiceDirectory(context)
        val prefix = scheduleId?.take(8) ?: "tts"
        val outFile = File(outDir, "tts_${prefix}_${System.currentTimeMillis()}.wav")
        val utteranceId = "utterance_${System.currentTimeMillis()}"

        var tts: TextToSpeech? = null
        fun cleanup() {
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
        }

        continuation.invokeOnCancellation {
            cleanup()
        }

        tts = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                cleanup()
                if (continuation.isActive) {
                    continuation.resume(Result.failure(IllegalStateException("Text-to-Speech engine unavailable (status=$status).")))
                }
                return@TextToSpeech
            }

            val engine = tts ?: return@TextToSpeech
            engine.language = Locale.US
            engine.setSpeechRate(0.95f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}

                override fun onDone(id: String?) {
                    cleanup()
                    if (continuation.isActive) {
                        if (outFile.exists() && outFile.length() > 0L) {
                            continuation.resume(Result.success(outFile))
                        } else {
                            continuation.resume(Result.failure(IllegalStateException("Generated WAV file is empty.")))
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    cleanup()
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(IllegalStateException("TTS synthesis failed.")))
                    }
                }

                override fun onError(id: String?, errorCode: Int) {
                    cleanup()
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(IllegalStateException("TTS synthesis failed (code=$errorCode).")))
                    }
                }
            })

            val params = Bundle()
            val result = engine.synthesizeToFile(cleanText, params, outFile, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                cleanup()
                if (continuation.isActive) {
                    continuation.resume(Result.failure(IllegalStateException("Failed to start TTS synthesis.")))
                }
            }
        }
    }
}
