package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.domain.CrystalLoop
import com.example.domain.EmotionalState
import com.example.domain.JournalGem
import com.example.domain.LoopEvent
import com.example.domain.LoopLayer
import com.example.domain.MirrorEntry
import com.example.domain.NatureSoundMode
import com.example.domain.SanctuarySchedule
import com.example.domain.StoneCareState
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
    val showLightEcho: Boolean = true,
    val dailyIntention: String = "",
    val dailyIntentionDay: Long? = null,
    val calmMinutesTotal: Int = 0,
    val selectedStageOrdinal: Int? = null,
    val selectedSpeciesOrdinal: Int? = null,
    val savedLoops: List<CrystalLoop> = emptyList(),
    val journalGems: List<JournalGem> = emptyList(),
    val schedule: SanctuarySchedule = SanctuarySchedule(),
    val stoneCare: StoneCareState = StoneCareState()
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
            favoriteLines = snapshot.favoriteLines.takeLast(120),
            savedLoops = snapshot.savedLoops.takeLast(48),
            journalGems = snapshot.journalGems.takeLast(365)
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
        if (s.dailyIntention.isNotBlank()) root.put("intention", s.dailyIntention)
        s.dailyIntentionDay?.let { root.put("intentionDay", it) }
        root.put("calmMins", s.calmMinutesTotal)
        s.selectedStageOrdinal?.let { root.put("stageOrd", it) }
        s.selectedSpeciesOrdinal?.let { root.put("speciesOrd", it) }

        val loopsJson = JSONArray()
        s.savedLoops.forEach { loop ->
            loopsJson.put(
                JSONObject().apply {
                    put("id", loop.id)
                    put("name", loop.name)
                    put("preset", loop.presetId)
                    put("at", loop.createdAtMs)
                    put("muted", JSONArray(loop.mutedLayers.map { it.name }))
                    val evs = JSONArray()
                    loop.events.forEach { ev ->
                        evs.put(
                            JSONObject().apply {
                                put("s", ev.step)
                                put("l", ev.layer.name)
                                put("p", ev.pitchMult.toDouble())
                                put("v", ev.velocity.toDouble())
                            }
                        )
                    }
                    put("events", evs)
                }
            )
        }
        root.put("loops", loopsJson)

        val gemsJson = JSONArray()
        s.journalGems.forEach { gem ->
            gemsJson.put(
                JSONObject().apply {
                    put("id", gem.id)
                    put("d", gem.epochDay)
                    put("t", gem.createdAtMs)
                    put("e", gem.emotion.name)
                    put("x", gem.text)
                    if (gem.specimenId.isNotBlank()) put("sp", gem.specimenId)
                    put("rel", gem.isRelease)
                }
            )
        }
        root.put("gems", gemsJson)

        root.put(
            "sched",
            JSONObject().apply {
                put("de", s.schedule.dawnEnabled)
                put("dh", s.schedule.dawnHour)
                put("dm", s.schedule.dawnMinute)
                put("ne", s.schedule.nightEnabled)
                put("nh", s.schedule.nightHour)
                put("nm", s.schedule.nightMinute)
            }
        )
        root.put(
            "care",
            JSONObject().apply {
                put("c", s.stoneCare.cleanPct)
                put("p", s.stoneCare.polishPct)
                put("t", s.stoneCare.transformPct)
                put("b", s.stoneCare.blossomCount)
                put("n", s.stoneCare.natureMode.name)
            }
        )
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
        val intentionDay = if (root.has("intentionDay")) root.optLong("intentionDay") else null
        val stageOrd = if (root.has("stageOrd")) root.optInt("stageOrd") else null
        val speciesOrd = if (root.has("speciesOrd")) root.optInt("speciesOrd") else null

        val loopsJson = root.optJSONArray("loops") ?: JSONArray()
        val loops = ArrayList<CrystalLoop>(loopsJson.length())
        for (i in 0 until loopsJson.length()) {
            val obj = loopsJson.optJSONObject(i) ?: continue
            val mutedJson = obj.optJSONArray("muted") ?: JSONArray()
            val muted = (0 until mutedJson.length()).mapNotNull { idx ->
                runCatching { LoopLayer.valueOf(mutedJson.optString(idx)) }.getOrNull()
            }.toSet()
            val evsJson = obj.optJSONArray("events") ?: JSONArray()
            val events = ArrayList<LoopEvent>(evsJson.length())
            for (j in 0 until evsJson.length()) {
                val e = evsJson.optJSONObject(j) ?: continue
                val layer = runCatching { LoopLayer.valueOf(e.optString("l")) }.getOrNull() ?: continue
                events.add(
                    LoopEvent(
                        step = e.optInt("s").coerceIn(0, 15),
                        layer = layer,
                        pitchMult = e.optDouble("p", 1.0).toFloat().coerceIn(0.5f, 3.0f),
                        velocity = e.optDouble("v", 0.65).toFloat().coerceIn(0.1f, 1.0f)
                    )
                )
            }
            loops.add(
                CrystalLoop(
                    id = obj.optString("id"),
                    name = obj.optString("name", "Pieza cristalina"),
                    presetId = obj.optInt("preset", 1).coerceIn(1, 1000),
                    events = events,
                    mutedLayers = muted,
                    createdAtMs = obj.optLong("at", 0L)
                )
            )
        }

        val gemsJson = root.optJSONArray("gems") ?: JSONArray()
        val gems = ArrayList<JournalGem>(gemsJson.length())
        for (i in 0 until gemsJson.length()) {
            val obj = gemsJson.optJSONObject(i) ?: continue
            val emotion = EmotionalState.fromNameOrNull(obj.optString("e")) ?: EmotionalState.CALMA
            gems.add(
                JournalGem(
                    id = obj.optString("id"),
                    epochDay = obj.optLong("d"),
                    createdAtMs = obj.optLong("t"),
                    emotion = emotion,
                    text = obj.optString("x"),
                    specimenId = obj.optString("sp"),
                    isRelease = obj.optBoolean("rel", false)
                )
            )
        }

        val schedObj = root.optJSONObject("sched")
        val schedule = if (schedObj != null) {
            SanctuarySchedule(
                dawnEnabled = schedObj.optBoolean("de", false),
                dawnHour = schedObj.optInt("dh", 8).coerceIn(0, 23),
                dawnMinute = schedObj.optInt("dm", 0).coerceIn(0, 59),
                nightEnabled = schedObj.optBoolean("ne", false),
                nightHour = schedObj.optInt("nh", 22).coerceIn(0, 23),
                nightMinute = schedObj.optInt("nm", 0).coerceIn(0, 59)
            )
        } else {
            SanctuarySchedule()
        }

        val careObj = root.optJSONObject("care")
        val stoneCare = if (careObj != null) {
            StoneCareState(
                cleanPct = careObj.optInt("c", 0).coerceIn(0, 100),
                polishPct = careObj.optInt("p", 0).coerceIn(0, 100),
                transformPct = careObj.optInt("t", 0).coerceIn(0, 100),
                blossomCount = careObj.optInt("b", 0).coerceAtLeast(0),
                natureMode = runCatching { NatureSoundMode.valueOf(careObj.optString("n", "ALL")) }.getOrDefault(NatureSoundMode.ALL)
            )
        } else {
            StoneCareState()
        }

        return MirrorSnapshot(
            entries = entries,
            recentLineIds = recent,
            favoriteLines = favorites,
            onlyLightMode = root.optBoolean("onlyLight", false),
            lastVisitEpochDay = lastDay,
            showLightEcho = root.optBoolean("showEcho", true),
            dailyIntention = root.optString("intention", ""),
            dailyIntentionDay = intentionDay,
            calmMinutesTotal = root.optInt("calmMins", 0).coerceAtLeast(0),
            selectedStageOrdinal = stageOrd,
            selectedSpeciesOrdinal = speciesOrd,
            savedLoops = loops,
            journalGems = gems,
            schedule = schedule,
            stoneCare = stoneCare
        )
    }

    companion object {
        private const val KEY_ALIAS = "phonolith_mirror_key_v1"
    }
}
