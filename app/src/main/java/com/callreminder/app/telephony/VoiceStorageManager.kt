package com.callreminder.app.telephony

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

object VoiceStorageManager {

    private const val TAG = "VoiceStorageManager"
    private const val VOICE_DIR_NAME = "voice_recordings"

    fun getVoiceDirectory(context: Context): File {
        val dir = File(context.filesDir, VOICE_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createNewRecordingFile(context: Context, scheduleId: String? = null): File {
        val dir = getVoiceDirectory(context)
        val prefix = scheduleId?.take(8) ?: "rec"
        val timestamp = System.currentTimeMillis()
        return File(dir, "voice_${prefix}_${timestamp}.m4a")
    }

    /**
     * Imports an existing audio file selected via file picker (MP3, M4A, AAC, WAV).
     * Copies the content to app storage and returns the local File.
     */
    fun importAudioFile(context: Context, sourceUri: Uri): File? {
        return try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(sourceUri) ?: "audio/mp4"

            val extension = when {
                mimeType.contains("wav") -> "wav"
                mimeType.contains("mpeg") || mimeType.contains("mp3") -> "mp3"
                mimeType.contains("aac") -> "aac"
                else -> "m4a"
            }

            val dir = getVoiceDirectory(context)
            val targetFile = File(dir, "voice_import_${System.currentTimeMillis()}.${extension}")

            val inputStream: InputStream? = contentResolver.openInputStream(sourceUri)
            val outputStream = FileOutputStream(targetFile)

            if (inputStream == null) return null

            inputStream.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }

            Log.i(TAG, "Imported audio to ${targetFile.absolutePath} (${targetFile.length()} bytes)")
            targetFile
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import audio file from $sourceUri", e)
            null
        }
    }

    /**
     * Extracts duration in seconds from an audio file using MediaMetadataRetriever.
     */
    fun getAudioDurationSeconds(context: Context, filePath: String): Int {
        val file = File(filePath)
        if (!file.exists()) return 0

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull() ?: 0L
            (durationMs / 1000).toInt()
        } catch (e: Exception) {
            Log.w(TAG, "Could not extract audio duration from $filePath", e)
            0
        } finally {
            try { retriever.release() } catch (ignored: Exception) {}
        }
    }

    /**
     * Resolves appropriate MIME type for audio file.
     */
    fun getMimeTypeForFile(file: File): String {
        return when (file.extension.lowercase()) {
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            "amr" -> "audio/amr"
            "m4a", "mp4" -> "audio/mp4"
            else -> "audio/mp4"
        }
    }

    fun deleteFile(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        try {
            val f = File(filePath)
            if (f.exists()) {
                f.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete voice file: $filePath", e)
        }
    }
}
