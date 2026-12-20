package com.example.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

enum class Space(val title:String,val orbit:Float,val echo:Float) {
    ORBIT("Órbita 8D",0.48f,0.28f), GEM("Interior",0.22f,0.43f),
    TEMPLE("Templo",0.13f,0.62f), WOODS("Bosque",0.19f,0.24f),
    OCEAN("Océano",0.09f,0.38f), SLEEP("Sueño",0.038f,0.28f), STEREO("Estéreo",0f,0.2f)
}

data class Mix(val live:Boolean=true,val space:Space=Space.ORBIT,val tuning:Int=440,
    val tone:Int=0,val beat:Int=0,val volume:Float=.68f,val motion:Float=.65f,
    val weather:Int=-1,val hour:Int=12,val world:Int=0,val pieces:List<Float> = emptyList(),
    val muted:Set<Int> = emptySet(),val minutes:Int=0)

const val RATE=44100
/** Compact KEMAR HRIRs (Gardner & Martin, MIT, 1994). Two elevations, 5° spacing. */
class Ears(bytes:ByteArray) {
    private val data=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().run {
        FloatArray(remaining()){get()/32768f}
    }
    fun impulse(angle:Double,height:Float,target:FloatArray) {
        val wrapped=atan2(sin(angle),cos(angle))
        val step=(abs(wrapped)*36/PI).coerceIn(0.0,36.0)
        val index=min(35,step.toInt())
        val alpha=(step-index).toFloat()
        for(i in 0..255) {
            val j=index*256+(if(wrapped<0) i xor 1 else i)
            val h=j+37*256
            val v=data[j]+(data[j+256]-data[j])*alpha
            target[i]=v+(data[h]+(data[h+256]-data[h])*alpha-v)*height
        }
    }
}

private class Source {
    private val response=FloatArray(256)
    private val line=FloatArray(256)
    private var cursor=0
    var l=0f
    var r=0f
    var pan=0f
    fun aim(ears:Ears,direction:Double,up:Float) {
        ears.impulse(direction,up,response)
        pan=sin(direction).toFloat()
    }
    fun feed(x:Float,stereo:Boolean) {
        if(stereo) { l=x*(.72f-.34f*pan); r=x*(.72f+.34f*pan); return }
        cursor=(cursor-1) and 127
        line[cursor]=x
        line[cursor+128]=x
        var left=0f
        var right=0f
        for(k in 0..127) {
            val sample=line[cursor+k]
            left+=sample*response[2*k]
            right+=sample*response[2*k+1]
        }
        l=left; r=right
    }
}

/** Infinite deterministic score. The four-bar motif survives orchestration and weather changes. */
class Score(private val seed:Int,private val root:Float,private val ears:Ears) {
    private val rng=kotlin.random.Random(seed)
    private val scale=intArrayOf(0,2,4,7,9,12,14,16,19)
    private val motif=IntArray(16){ if(it==0 || it==15) 0 else scale[rng.nextInt(7)] }
    private val buses=Array(3){Source()}
    private val notes=DoubleArray(8)
    private val level=FloatArray(8)
    private val phase=DoubleArray(8)
    private val assign=IntArray(8)
    private val delayL=FloatArray(13891)
    private val delayR=FloatArray(18049)
    private var counter=0L
    private var until=0
    private var step=0
    private var light=.48
    private var weatherLevel=0f
    private var volume=0f
    private var noise=0f
    private var low=0f
    private var beatPhase=0.0
    private var tonePhase=0.0
    private val tau=PI*2
    private fun play(slot:Int,semi:Int,gain:Float,part:Int,m:Mix) {
        assign[slot]=part
        notes[slot]=tau/RATE*root*(m.tuning/440.0)*2.0.pow(semi/12.0)
        phase[slot]=0.0
        level[slot]=gain
    }
    private fun next(m:Mix) {
        val n=step%16
        val count=m.pieces.size.coerceAtLeast(1)
        play(step%4,motif[n],.19f,step%count,m)
        if(n%4==0) play(4,-12+intArrayOf(0,5,7,0)[n/4],.15f,1%count,m)
        if(n%2==1) play(5,motif[n-1]+7,.075f,2%count,m)
        if(n%4==2 || light>.67) play(6,motif[(n+8)%16]+12,.087f,3%count,m)
        if(m.live && m.weather in 51..99) play(7,12+motif[15-n],.05f,step%count,m)
        step++
        until=(RATE*60.0/(48+light*40)).toInt()
    }
    // Write signed 16-bit interleaved stereo directly into Media3's WAV input.
    fun render(out:ByteArray,offset:Int,frames:Int,m:Mix,remaining:Long=Long.MAX_VALUE) {
        val bright=if(m.live) (.5-.48*cos(m.hour*PI/12)).coerceIn(.05,.95) else .48
        val air=if(!m.live) 0f else when(m.weather) {
            in 95..99 -> .18f
            in 71..79 -> .02f
            in 51..94 -> .12f
            in 45..48 -> .055f
            else -> if(m.space==Space.OCEAN || m.space==Space.WOODS) .06f else .008f
        }
        var pos=offset
        repeat(frames) { frame ->
            val t=counter.toDouble()/RATE
            if(counter%512L==0L) {
                for(b in buses.indices) {
                    val direction=if(m.pieces.isEmpty()) b*2.094+t*m.space.orbit*m.motion+(if(m.live) m.world*.44 else 0.0) else
                        m.pieces[b%m.pieces.size]*1.65 + b*.24
                    buses[b].aim(ears,direction,(.5+.48*sin(t*.4+b)).toFloat())
                }
            }
            light+=(bright-light)*.000012
            weatherLevel+=(air-weatherLevel)*.00001f
            if(until--<=0) next(m)
            var one=0f; var two=0f; var three=0f
            for(i in 0..7) {
                if(level[i]<.00005f) continue
                phase[i]+=notes[i]
                val p=phase[i]
                val wave=sin(p)+(.12+light*.22)*sin(p*2.002)+.085*sin(p*3.018)
                val x=(wave*level[i]*min(1.0,p*.045)).toFloat()
                level[i]*=when(i){4->.999987f;7->.99981f;else->.999959f}
                if(m.muted.contains(assign[i])) continue
                when(if(m.pieces.isEmpty()) i%3 else assign[i]%3) {
                    0->one+=x
                    1->two+=x
                    else->three+=x
                }
            }
            val white=rng.nextFloat()-.5f
            noise+=.14f*(white-noise)
            low+=.005f*(noise-low)
            three+=(if(m.weather>=95) low*6f else noise)*weatherLevel*(.65+.35*sin(t*.58)).toFloat()
            val stereo=m.space==Space.STEREO
            buses[0].feed(one,stereo); buses[1].feed(two,stereo); buses[2].feed(three,stereo)
            val a=(counter%delayL.size).toInt()
            val b=(counter%delayR.size).toInt()
            var l=delayR[b]*m.space.echo
            var r=delayL[a]*m.space.echo
            for(bus in buses){ l+=bus.l; r+=bus.r }
            delayL[a]=l; delayR[b]=r
            if(m.tone!=0) {
                tonePhase+=tau*m.tone/RATE
                beatPhase+=tau*(m.tone+m.beat)/RATE
                l+=.026f*sin(tonePhase).toFloat()
                r+=.026f*sin(beatPhase).toFloat()
            }
            volume+=(m.volume-volume)*.0004f
            val gain=volume*min(1f,(remaining-frame).coerceAtLeast(0)/(RATE*4f))
            val left=(tanh(l*gain*1.6f)*30700).toInt()
            val right=(tanh(r*gain*1.6f)*30700).toInt()
            out[pos++]=left.toByte(); out[pos++]=(left shr 8).toByte()
            out[pos++]=right.toByte(); out[pos++]=(right shr 8).toByte()
            counter++
        }
    }
}
