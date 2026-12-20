package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.*
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.wav.WavExtractor
import androidx.media3.session.*
import com.example.domain.PhonolithSpecimen
import com.example.genesis.City
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.net.URL
import java.nio.*
import java.time.LocalTime
import javax.net.ssl.HttpsURLConnection

object Music {
    val mix=MutableStateFlow(Mix())
    val playing=MutableStateFlow(false)
    val title=MutableStateFlow("")
    val city=MutableStateFlow("")
    private var controller:MediaController?=null
    private var session=0
    var ambient=0
    fun choose(context:Context,c:City?) {
        val prefs=context.getSharedPreferences("ambience",0)
        prefs.edit().clear().putString("name",c?.title).putString("coords",c?.let{"latitude=${it.lat}&longitude=${it.lon}"}).apply()
        city.value=c?.title.orEmpty()
        mix.update { it.copy(weather=-1) }
    }
    fun init(context:Context) {
        city.value=context.getSharedPreferences("ambience",0).getString("name","").orEmpty()
    }
    fun stop() { session++; controller?.stop(); playing.value=false; title.value="" }
    fun toggle(ctx:Context,s:PhonolithSpecimen) {
        val current=controller
        if(current!=null && current.currentMediaItem?.mediaId==s.id &&
            current.playbackState in listOf(Player.STATE_READY,Player.STATE_BUFFERING)) {
            if(current.playWhenReady) current.pause() else current.play()
        } else play(ctx,s)
    }
    fun play(ctx:Context,s:PhonolithSpecimen) {
        val context=ctx.applicationContext
        val ticket=++session
        val root=s.fundamentalHz.let { if(it>245f) it/2 else it }
        fun start(c:MediaController) {
            if(ticket!=session) return
            val uri="genesis://score/${s.id.hashCode()}/$root/${mix.value.minutes}"
            c.setMediaItem(MediaItem.Builder().setUri(uri).setMediaId(s.id)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(s.mineralName).setArtist("Phonolith").build()).build())
            title.value=s.mineralName
            c.prepare()
            c.play()
        }
        controller?.let { start(it);return }
        val token=SessionToken(context,ComponentName(context,MusicService::class.java))
        val future=MediaController.Builder(context,token).buildAsync()
        future.addListener({
            val c=runCatching { future.get() }.getOrNull() ?: return@addListener
            if(ticket!=session){ c.release();return@addListener }
            controller=c
            c.addListener(object:Player.Listener {
                override fun onIsPlayingChanged(isPlaying:Boolean) { playing.value=isPlaying }
                override fun onPlayerError(error:PlaybackException) { stop() }
            })
            start(c)
        },ContextCompat.getMainExecutor(context))
    }
}

@UnstableApi
private class SongSource(private val ears:Ears):BaseDataSource(false) {
    private lateinit var score:Score
    private lateinit var uri:Uri
    private lateinit var header:ByteArray
    private var size=0L
    private var offset=0L
    private val block=ByteArray(4096)
    private var generated=-1L
    override fun getUri()=uri
    override fun open(dataSpec:DataSpec):Long {
        transferInitializing(dataSpec)
        uri=dataSpec.uri
        val (id,hz,duration)=uri.pathSegments
        score=Score(id.toInt(),hz.toFloat(),ears)
        generated=-1
        val bytes=RATE*4*60*(duration.toInt().takeIf { it>0 }?:180)
        size=bytes+44L
        header=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(bytes+36).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(2).putInt(RATE).putInt(RATE*4).putShort(4).putShort(16)
            .put("data".toByteArray()).putInt(bytes).array()
        offset=dataSpec.position
        transferStarted(dataSpec)
        return size-offset
    }
    override fun read(buffer:ByteArray,offset:Int,length:Int):Int {
        if(length==0) return 0
        if(this.offset>=size) return C.RESULT_END_OF_INPUT
        val head=this.offset<44
        val chunk=if(head) header else block
        val start=if(head) this.offset.toInt() else ((this.offset-44)%block.size).toInt()
        if(!head && generated!=this.offset-start) {
            generated=this.offset-start
            score.render(block,0,block.size/4,Music.mix.value,(size-generated)/4)
        }
        val n=minOf(length,chunk.size-start,(size-this.offset).toInt())
        chunk.copyInto(buffer,offset,start,start+n)
        this.offset+=n
        bytesTransferred(n)
        return n
    }
    override fun close() { transferEnded() }
}

@UnstableApi
class MusicService: MediaSessionService() {
    private lateinit var session:MediaSession
    private val jobs=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    override fun onCreate() {
        super.onCreate()
        val ears=Ears(assets.open("ears.pcm").use { it.readBytes() })
        val factory=ProgressiveMediaSource.Factory(DataSource.Factory { SongSource(ears) }, androidx.media3.extractor.ExtractorsFactory { arrayOf(WavExtractor()) })
        val player=ExoPlayer.Builder(this).setMediaSourceFactory(factory)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(300,900,160,260).build())
            .setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL).build()
        player.addListener(object:Player.Listener {
            override fun onMediaItemTransition(mediaItem:MediaItem?,reason:Int) {
                player.repeatMode=if(mediaItem?.localConfiguration?.uri?.lastPathSegment=="0") Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            }
        })
        session=MediaSession.Builder(this,player).build()
        jobs.launch {
            Music.city.collectLatest {
                while(isActive) {
                    refreshWeather()
                    delay(60000)
                }
            }
        }
    }
    private fun refreshWeather() {
        val prefs=getSharedPreferences("ambience",0)
        val query=prefs.getString("coords",null)
        val now=System.currentTimeMillis()
        if(query!=null && Music.mix.value.live && now-prefs.getLong("when",0)>3600000) {
            val result=runCatching {
                val url=URL("https://api.open-meteo.com/v1/forecast?$query&current=weather_code")
                val conn=url.openConnection() as HttpsURLConnection
                conn.connectTimeout=5000; conn.readTimeout=5000
                try { JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                    .getJSONObject("current").getInt("weather_code") } finally { conn.disconnect() }
            }.getOrNull()
            if(query==prefs.getString("coords",null) && result!=null)
                prefs.edit().putLong("when",now).putInt("weather",result).apply()
        }
        Music.mix.update { it.copy(hour=LocalTime.now().hour,weather=prefs.getInt("weather",-1)) }
    }
    override fun onGetSession(controllerInfo:MediaSession.ControllerInfo)=
        if(controllerInfo.packageName==packageName || controllerInfo.isTrusted) session else null
    override fun onDestroy() {
        jobs.cancel()
        session.player.release()
        session.release()
        super.onDestroy()
    }
}
