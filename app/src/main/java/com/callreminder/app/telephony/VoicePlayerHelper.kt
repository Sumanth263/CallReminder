package com.callreminder.app.telephony

import android.media.MediaPlayer
import android.util.Log
import java.io.File

class VoicePlayerHelper {

    private var mediaPlayer: MediaPlayer? = null
    var currentlyPlayingPath: String? = null
        private set

    val isPlaying: Boolean
        get() = mediaPlayer?.isPlaying == true

    fun play(
        filePath: String,
        onProgress: ((currentMs: Int, totalMs: Int) -> Unit)? = null,
        onCompletion: () -> Unit
    ): Boolean {
        stop()

        val file = File(filePath)
        if (!file.exists()) {
            Log.e(TAG, "Audio file not found: $filePath")
            return false
        }

        return try {
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    currentlyPlayingPath = null
                    onCompletion()
                }
                start()
            }
            mediaPlayer = player
            currentlyPlayingPath = filePath
            Log.d(TAG, "Playback started for $filePath")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error playing audio file $filePath", e)
            stop()
            false
        }
    }

    fun pause() {
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error pausing MediaPlayer", e)
        }
    }

    fun resume() {
        try {
            mediaPlayer?.start()
        } catch (e: Exception) {
            Log.w(TAG, "Error resuming MediaPlayer", e)
        }
    }

    fun stop() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error releasing MediaPlayer", e)
        } finally {
            mediaPlayer = null
            currentlyPlayingPath = null
        }
    }

    companion object {
        private const val TAG = "VoicePlayerHelper"
    }
}
