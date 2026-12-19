package com.example.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Utility to encode captured 16-bit PCM mono 44.1kHz samples into a valid RIFF WAV file
 * inside the app cache and expose it via Android share sheet.
 */
object WavExporter {
    fun writeWavFile(
        context: Context,
        pcmSamples: ShortArray,
        sampleRate: Int = 44100
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "phonolith_${System.currentTimeMillis()}.wav")
        val dataBytes = pcmSamples.size * 2
        val totalDataLen = 36 + dataBytes

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat PCM
            putShort(1) // Channels Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // ByteRate
            putShort(2) // BlockAlign
            putShort(16) // BitsPerSample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        val pcmBuffer = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcmSamples) pcmBuffer.putShort(s)

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBuffer.array())
        }
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    class SampleBuffer(private val maxSamples: Int = 44100 * 12) {
        private val stream = ByteArrayOutputStream(65536)
        private var count = 0

        @Synchronized
        fun append(block: ShortArray) {
            if (count >= maxSamples) return
            val toWrite = minOf(block.size, maxSamples - count)
            for (i in 0 until toWrite) {
                val s = block[i].toInt()
                stream.write(s and 0xFF)
                stream.write((s ushr 8) and 0xFF)
            }
            count += toWrite
        }

        @Synchronized
        fun reset() {
            stream.reset()
            count = 0
        }

        @Synchronized
        fun toShortArray(): ShortArray {
            val bytes = stream.toByteArray()
            val out = ShortArray(bytes.size / 2)
            var i = 0
            while (i < out.size) {
                val lo = bytes[i * 2].toInt() and 0xFF
                val hi = bytes[i * 2 + 1].toInt()
                out[i] = ((hi shl 8) or lo).toShort()
                i++
            }
            return out
        }
    }
}
