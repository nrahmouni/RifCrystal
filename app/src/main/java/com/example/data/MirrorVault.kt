package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.domain.EmotionalState
import com.example.domain.MirrorEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class MirrorSnapshot(
    val entries: List<MirrorEntry> = emptyList(),
    val recentLineIds: List<String> = emptyList(),
    val favoriteLines: List<String> = emptyList(),
    val onlyLightMode: Boolean = false,
    val lastVisitEpochDay: Long? = null,
    val showLightEcho: Boolean = true
)

/**
 * Hardware-backed encrypted local vault (Android Keystore AES/GCM/NoPadding).
 * Stores daily Mirror check-ins, light capsules, and poetic anti-repetition history
 * strictly on-device with zero cloud transmission or accounts.
 */
class MirrorVault(context: Context) {
    private val file = File(context.noBackupFilesDir, "mirror.bin")
    private val temp = File(context.noBackupFilesDir, "mirror.tmp")

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    }

    fun load(): MirrorSnapshot {
        if (!file.exists()) return MirrorSnapshot()
        return runCatching {
            val bytes = file.readBytes()
            if (bytes.size <= 13) return MirrorSnapshot()
            val iv = bytes.copyOfRange(0, 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            }
            val json = String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
            decode(json)
        }.getOrDefault(MirrorSnapshot())
    }

    fun save(snapshot: MirrorSnapshot) {
        val trimmed = snapshot.copy(
            entries = snapshot.entries.takeLast(730),
            recentLineIds = snapshot.recentLineIds.takeLast(18),
            favoriteLines = snapshot.favoriteLines.takeLast(120)
        )
        val payload = encode(trimmed).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key())
        }
        val iv = cipher.iv
        val encrypted = cipher.doFinal(payload)
        temp.outputStream().use { out ->
            out.write(iv)
            out.write(encrypted)
        }
        if (!temp.renameTo(file)) {
            file.writeBytes(iv + encrypted)
            temp.delete()
        }
    }

    fun clear() {
        runCatching { file.delete() }
        runCatching { temp.delete() }
    }

    private fun encode(s: MirrorSnapshot): String {
        val root = JSONObject()
        root.put("onlyLight", s.onlyLightMode)
        root.put("showEcho", s.showLightEcho)
        s.lastVisitEpochDay?.let { root.put("lastDay", it) }

        val entries = JSONArray()
        s.entries.forEach { e ->
            entries.put(
                JSONObject().apply {
                    put("d", e.epochDay)
                    put("t", e.epochMs)
                    put("s", e.state.name)
                    put("i", e.intensity.toDouble())
                    if (e.customWord.isNotBlank()) put("w", e.customWord)
                    if (e.lightNote.isNotBlank()) put("n", e.lightNote)
                    if (e.completedRite.isNotBlank()) put("r", e.completedRite)
                }
            )
        }
        root.put("entries", entries)
        root.put("recentLines", JSONArray(s.recentLineIds))
        root.put("favorites", JSONArray(s.favoriteLines))
        return root.toString()
    }

    private fun decode(raw: String): MirrorSnapshot {
        val root = JSONObject(raw)
        val entriesJson = root.optJSONArray("entries") ?: JSONArray()
        val entries = ArrayList<MirrorEntry>(entriesJson.length())
        for (i in 0 until entriesJson.length()) {
            val obj = entriesJson.optJSONObject(i) ?: continue
            val state = EmotionalState.fromNameOrNull(obj.optString("s")) ?: continue
            entries.add(
                MirrorEntry(
                    epochDay = obj.optLong("d"),
                    epochMs = obj.optLong("t"),
                    state = state,
                    intensity = obj.optDouble("i", 0.65).toFloat().coerceIn(0.2f, 1f),
                    customWord = obj.optString("w", ""),
                    lightNote = obj.optString("n", ""),
                    completedRite = obj.optString("r", "")
                )
            )
        }
        val recentJson = root.optJSONArray("recentLines") ?: JSONArray()
        val recent = List(recentJson.length()) { recentJson.optString(it) }.filter { it.isNotBlank() }
        val favJson = root.optJSONArray("favorites") ?: JSONArray()
        val favorites = List(favJson.length()) { favJson.optString(it) }.filter { it.isNotBlank() }
        val lastDay = if (root.has("lastDay")) root.optLong("lastDay") else null
        return MirrorSnapshot(
            entries = entries,
            recentLineIds = recent,
            favoriteLines = favorites,
            onlyLightMode = root.optBoolean("onlyLight", false),
            lastVisitEpochDay = lastDay,
            showLightEcho = root.optBoolean("showEcho", true)
        )
    }

    companion object {
        private const val KEY_ALIAS = "phonolith_mirror_key_v1"
    }
}
