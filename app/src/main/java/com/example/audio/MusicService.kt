package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.wav.WavExtractor
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.example.domain.PhonolithSpecimen
import com.example.genesis.City
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalTime
import javax.net.ssl.HttpsURLConnection

object Music {
    val mix = MutableStateFlow(Mix())
    val playing = MutableStateFlow(false)
    val title = MutableStateFlow("")
    val city = MutableStateFlow("")
    val headphones = MutableStateFlow(false)
    val activeBeatHz = MutableStateFlow(8f)
    val activeDna = MutableStateFlow<StoneDna?>(null)
    val activePresetId = MutableStateFlow(1)
    val autoStart = MutableStateFlow(false)

    private var controller: MediaController? = null
    private var session = 0
    private var callbackRegistered = false
    var ambient = 0

    fun isAutoStartEnabled(context: Context): Boolean =
        context.getSharedPreferences("sound_sanctuary", 0).getBoolean("auto_start", false)

    fun setAutoStart(context: Context, enabled: Boolean) {
        context.getSharedPreferences("sound_sanctuary", 0).edit().putBoolean("auto_start", enabled).apply()
        autoStart.value = enabled
    }

    fun presetIdForStone(context: Context, s: PhonolithSpecimen, emotionOrdinal: Int = -1): Int {
        val saved = context.getSharedPreferences("sound_sanctuary", 0).getInt("preset_${s.id}", 0)
        return if (saved in 1..SoundPresets.TOTAL_COUNT) {
            saved
        } else {
            SoundPresets.forStone(s.id, s.crystalSystem.ordinal, emotionOrdinal).id
        }
    }

    fun savePresetForStone(context: Context, specimenId: String, presetId: Int) {
        val safe = presetId.coerceIn(1, SoundPresets.TOTAL_COUNT)
        context.getSharedPreferences("sound_sanctuary", 0).edit().putInt("preset_$specimenId", safe).apply()
        applyPreset(safe)
    }

    fun clearPresetForStone(context: Context, s: PhonolithSpecimen, emotionOrdinal: Int = -1): Int {
        context.getSharedPreferences("sound_sanctuary", 0).edit().remove("preset_${s.id}").apply()
        val auto = SoundPresets.forStone(s.id, s.crystalSystem.ordinal, emotionOrdinal).id
        applyPreset(auto)
        return auto
    }

    fun applyPreset(presetId: Int) {
        val p = SoundPresets.get(presetId)
        activePresetId.value = p.id
        mix.update {
            it.copy(
                presetId = p.id,
                space = p.space,
                tuning = p.tuning,
                justIntonation = p.justIntonation,
                musicLevel = p.musicLevel,
                binauralLevel = p.binauralLevel,
                natureLevel = p.natureLevel,
                motion = p.motion,
                warmth = p.warmth
            )
        }
    }

    fun notifyInteraction(energyBoost: Float, accent: Float = 0f, pitchHint: Float = 0.5f) {
        mix.update {
            it.copy(
                interactionEnergy = maxOf(it.interactionEnergy, energyBoost).coerceIn(0f, 1f),
                interactionAccent = maxOf(it.interactionAccent, accent).coerceIn(0f, 1f),
                interactionPitchHint = pitchHint.coerceIn(0f, 1f)
            )
        }
    }

    fun decayInteraction() {
        val cur = mix.value
        if (cur.interactionEnergy > 0.005f || cur.interactionAccent > 0.005f) {
            mix.value = cur.copy(
                interactionEnergy = if (cur.interactionEnergy > 0.005f) cur.interactionEnergy * 0.965f else 0f,
                interactionAccent = if (cur.interactionAccent > 0.005f) cur.interactionAccent * 0.72f else 0f
            )
        }
    }

    fun detectHeadphones(context: Context): Boolean {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return outputs.any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_USB_HEADSET -> true
                else -> Build.VERSION.SDK_INT >= 31 && (
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    )
            }
        }
    }

    fun choose(context: Context, c: City?) {
        val prefs = context.getSharedPreferences("ambience", 0)
        prefs.edit().clear()
            .putString("name", c?.title)
            .putString("coords", c?.let { "latitude=${it.lat}&longitude=${it.lon}" })
            .apply()
        city.value = c?.title.orEmpty()
        mix.update { it.copy(weather = -1) }
    }

    fun init(context: Context) {
        val app = context.applicationContext
        city.value = app.getSharedPreferences("ambience", 0).getString("name", "").orEmpty()
        autoStart.value = isAutoStartEnabled(app)
        val connected = detectHeadphones(app)
        headphones.value = connected
        mix.update { it.copy(headphonesConnected = connected) }
        if (!callbackRegistered) {
            callbackRegistered = true
            val manager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            manager?.registerAudioDeviceCallback(
                object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
                    private fun refresh() {
                        val isConnected = detectHeadphones(app)
                        headphones.value = isConnected
                        mix.update { it.copy(headphonesConnected = isConnected) }
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }
    }

    fun stop() {
        session++
        controller?.stop()
        playing.value = false
        title.value = ""
    }

    fun toggle(ctx: Context, s: PhonolithSpecimen, dna: StoneDna? = activeDna.value) {
        val current = controller
        if (current != null && current.currentMediaItem?.mediaId == s.id &&
            current.playbackState in listOf(Player.STATE_READY, Player.STATE_BUFFERING)
        ) {
            if (current.playWhenReady) current.pause() else current.play()
        } else {
            play(ctx, s, dna)
        }
    }

    fun play(ctx: Context, s: PhonolithSpecimen, dna: StoneDna? = activeDna.value) {
        val context = ctx.applicationContext
        val ticket = ++session
        val root = s.fundamentalHz.let { if (it > 245f) it / 2 else it }
        val connected = detectHeadphones(context)
        headphones.value = connected
        mix.update { it.copy(headphonesConnected = connected) }

        val resolvedDna = dna ?: StoneDna(
            systemOrdinal = s.crystalSystem.ordinal,
            mohs = s.mohsHardness,
            genes = s.genes.orEmpty(),
            sessionMinutes = mix.value.minutes
        )
        val resolvedPresetId = presetIdForStone(context, s, resolvedDna.emotionOrdinal)
        applyPreset(resolvedPresetId)
        activeDna.value = resolvedDna
        activeBeatHz.value = SoundPresets.get(resolvedPresetId).binauralStartHz

        fun start(c: MediaController) {
            if (ticket != session) return
            val uri = Uri.Builder()
                .scheme("genesis")
                .authority("score")
                .appendPath(s.id.hashCode().toString())
                .appendPath(root.toString())
                .appendPath(mix.value.minutes.toString())
                .appendQueryParameter("sys", resolvedDna.systemOrdinal.toString())
                .appendQueryParameter("mohs", resolvedDna.mohs.toString())
                .appendQueryParameter("kin", resolvedDna.kintsugi.toString())
                .appendQueryParameter("emo", resolvedDna.emotionOrdinal.toString())
                .appendQueryParameter("bs", resolvedDna.binauralStartHz.toString())
                .appendQueryParameter("bt", resolvedDna.binauralTargetHz.toString())
                .appendQueryParameter("sm", mix.value.minutes.toString())
                .build()
                .toString()
            c.setMediaItem(
                MediaItem.Builder().setUri(uri).setMediaId(s.id)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(s.mineralName)
                            .setArtist("Phonolith")
                            .build()
                    ).build()
            )
            title.value = s.mineralName
            c.prepare()
            c.play()
        }

        controller?.let {
            start(it)
            return
        }
        val token = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                val c = runCatching { future.get() }.getOrNull() ?: return@addListener
                if (ticket != session) {
                    c.release()
                    return@addListener
                }
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        playing.value = isPlaying
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        stop()
                    }
                })
                start(c)
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    /**
     * Offline renderer generating a private 16-bit stereo WAV file for the active stone.
     * Saved under cacheDir/exports so nothing leaves the device unless explicitly shared.
     */
    suspend fun exportSession(
        context: Context,
        specimen: PhonolithSpecimen,
        dna: StoneDna,
        mixConfig: Mix,
        minutes: Int
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val safeMinutes = minutes.coerceIn(1, 15)
            val earsBytes = context.assets.open("ears.pcm").use { it.readBytes() }
            val ears = Ears(earsBytes)
            val root = specimen.fundamentalHz.let { if (it > 245f) it / 2 else it }
            val score = Score(
                seed = specimen.id.hashCode(),
                root = root,
                ears = ears,
                dna = dna.copy(sessionMinutes = safeMinutes)
            )
            val totalFrames = RATE.toLong() * 60L * safeMinutes.toLong()
            val dataBytes = totalFrames * 4L
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val cleanName = specimen.mineralName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            val out = File(dir, "phonolith_${cleanName}_${safeMinutes}m.wav")
            val blockFrames = 4096
            val block = ByteArray(blockFrames * 4)
            FileOutputStream(out).use { fos ->
                val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                    .put("RIFF".toByteArray()).putInt((dataBytes + 36L).toInt())
                    .put("WAVEfmt ".toByteArray()).putInt(16)
                    .putShort(1).putShort(2).putInt(RATE).putInt(RATE * 4)
                    .putShort(4).putShort(16)
                    .put("data".toByteArray()).putInt(dataBytes.toInt())
                    .array()
                fos.write(header)
                var done = 0L
                val renderMix = mixConfig.copy(minutes = safeMinutes, headphonesConnected = true)
                while (done < totalFrames) {
                    val chunkFrames = minOf(blockFrames.toLong(), totalFrames - done).toInt()
                    score.render(block, 0, chunkFrames, renderMix, totalFrames - done)
                    fos.write(block, 0, chunkFrames * 4)
                    done += chunkFrames
                }
            }
            out
        }.getOrNull()
    }
}

@UnstableApi
private class SongSource(private val ears: Ears) : BaseDataSource(false) {
    private lateinit var score: Score
    private lateinit var uri: Uri
    private lateinit var header: ByteArray
    private var size = 0L
    private var offset = 0L
    private val block = ByteArray(4096)
    private var generated = -1L

    override fun getUri() = uri

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        val segs = uri.pathSegments
        val id = segs.getOrNull(0)?.toIntOrNull() ?: 0
        val hz = segs.getOrNull(1)?.toFloatOrNull() ?: 146f
        val duration = segs.getOrNull(2)?.toLongOrNull() ?: 0L
        val dna = StoneDna(
            systemOrdinal = uri.getQueryParameter("sys")?.toIntOrNull() ?: 0,
            mohs = uri.getQueryParameter("mohs")?.toFloatOrNull() ?: 7f,
            kintsugi = uri.getQueryParameter("kin")?.toFloatOrNull() ?: 0f,
            emotionOrdinal = uri.getQueryParameter("emo")?.toIntOrNull() ?: -1,
            binauralStartHz = uri.getQueryParameter("bs")?.toFloatOrNull() ?: 8f,
            binauralTargetHz = uri.getQueryParameter("bt")?.toFloatOrNull() ?: 8f,
            sessionMinutes = uri.getQueryParameter("sm")?.toIntOrNull() ?: duration.toInt()
        )
        score = Score(id, hz, ears, dna)
        generated = -1
        val minutes = (duration.takeIf { it > 0L } ?: 180L).coerceAtMost(180L)
        val bytes = RATE.toLong() * 4L * 60L * minutes
        size = bytes + 44L
        header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt((bytes + 36L).toInt()).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(RATE).putInt(RATE * 4).putShort(4).putShort(16)
            .put("data".toByteArray()).putInt(bytes.toInt()).array()
        offset = dataSpec.position
        transferStarted(dataSpec)
        return size - offset
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (this.offset >= size) return C.RESULT_END_OF_INPUT
        val head = this.offset < 44
        val chunk = if (head) header else block
        val start = if (head) this.offset.toInt() else ((this.offset - 44) % block.size).toInt()
        if (!head && generated != this.offset - start) {
            generated = this.offset - start
            score.render(block, 0, block.size / 4, Music.mix.value, (size - generated) / 4)
            Music.activeBeatHz.value = score.activeBeatHz()
        }
        val n = minOf(length, chunk.size - start, (size - this.offset).toInt())
        chunk.copyInto(buffer, offset, start, start + n)
        this.offset += n
        bytesTransferred(n)
        return n
    }

    override fun close() {
        transferEnded()
    }
}

@UnstableApi
class MusicService : MediaSessionService() {
    private lateinit var session: MediaSession
    private val jobs = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val ears = Ears(assets.open("ears.pcm").use { it.readBytes() })
        val factory = ProgressiveMediaSource.Factory(
            DataSource.Factory { SongSource(ears) },
            ExtractorsFactory { arrayOf(WavExtractor()) }
        )
        val player = ExoPlayer.Builder(this).setMediaSourceFactory(factory)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(300, 900, 160, 260).build())
            .setAudioAttributes(AudioAttributes.DEFAULT, true).setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL).build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                player.repeatMode = if (mediaItem?.localConfiguration?.uri?.lastPathSegment == "0") {
                    Player.REPEAT_MODE_ONE
                } else {
                    Player.REPEAT_MODE_OFF
                }
            }
        })
        session = MediaSession.Builder(this, player).build()
        jobs.launch {
            Music.city.collectLatest {
                while (isActive) {
                    refreshWeather()
                    delay(60000)
                }
            }
        }
    }

    private fun refreshWeather() {
        val prefs = getSharedPreferences("ambience", 0)
        val query = prefs.getString("coords", null)
        val now = System.currentTimeMillis()
        if (query != null && Music.mix.value.live && now - prefs.getLong("when", 0) > 3600000) {
            val result = runCatching {
                val url = URL("https://api.open-meteo.com/v1/forecast?$query&current=weather_code")
                val conn = url.openConnection() as HttpsURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                try {
                    JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        .getJSONObject("current").getInt("weather_code")
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (query == prefs.getString("coords", null) && result != null) {
                prefs.edit().putLong("when", now).putInt("weather", result).apply()
            }
        }
        Music.mix.update { it.copy(hour = LocalTime.now().hour, weather = prefs.getInt("weather", -1)) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) =
        if (controllerInfo.packageName == packageName || controllerInfo.isTrusted) session else null

    override fun onDestroy() {
        jobs.cancel()
        session.player.release()
        session.release()
        super.onDestroy()
    }
}
