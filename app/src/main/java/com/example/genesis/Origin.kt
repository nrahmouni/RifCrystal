package com.example.genesis

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.domain.PhoneticCrystallizer
import io.github.cosinekitty.astronomy.*
import java.io.*
import java.security.KeyStore
import java.security.SecureRandom
import java.time.*
import java.util.Base64
import java.util.zip.CRC32
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.*

data class City(val title:String,val lat:Double,val lon:Double,val zone:String)
fun Context.cities(search:String):List<City> {
    val result=mutableListOf<City>()
    assets.open("cities.tsv").bufferedReader().useLines { lines ->
        lines.filter { it.substringBefore('\t').startsWith(search.trim(),true) ||
            it.substringAfter('\t').startsWith(search.trim(),true) }.take(8).forEach {
            val p=it.split('\t')
            result+=City(p[0],p[2].toDouble(),p[3].toDouble(),p[4])
        }
    }
    return result
}

data class Light(val label:String,val az:Double,val alt:Double,val mag:Double)
data class Sky(val phase:Double,val constellation:String,val planets:List<Light>,val stars:List<Light>)

data class Origin(val name:String,val date:LocalDate,val moment:Long,val exact:Boolean,
                  val latitude:Double,val longitude:Double,val genes:List<Int>,val seed:Long,val pattern:List<Int> = emptyList()) {
    val publicId get()="GN · "+date.year+" · "+seed.toULong().toString(36).takeLast(6).uppercase()
    fun sky(stars:Sequence<String>):Sky {
        val t=Time.fromMillisecondsSince1970(moment)
        val obs=Observer(latitude,longitude,0.0)
        val bodies=listOf(Body.Sun,Body.Moon,Body.Mercury,Body.Venus,Body.Mars,Body.Jupiter,Body.Saturn,Body.Uranus,Body.Neptune)
        val names=listOf("Sol","Luna","Mercurio","Venus","Marte","Júpiter","Saturno","Urano","Neptuno")
        val planets=bodies.mapIndexed { i,b ->
            val eq=equator(b,t,obs,EquatorEpoch.OfDate,Aberration.Corrected)
            val h=horizon(t,obs,eq.ra,eq.dec,Refraction.Normal)
            Light(names[i],h.azimuth,h.altitude,-2.0)
        }
        val sun=equator(Body.Sun,t,obs,EquatorEpoch.J2000,Aberration.Corrected)
        val rotation=rotationEqjHor(t,obs)
        val field=stars.map { line ->
            val (ra,dec,mag)=line.split('\t').map(String::toDouble)
            val v=rotation.rotate(Spherical(dec,ra,1.0).toVector(t)).toHorizontal(Refraction.Normal)
            Light("",v.lon,v.lat,mag)
        }.filter { it.alt>=0 }.toList()
        return Sky(moonPhase(t),constellation(sun.ra,sun.dec).name,planets,field)
    }
    fun stone() = PhoneticCrystallizer.crystallize("Orbe "+signature(), "natal_"+signature()).copy(
        mineralName=name,genes=genes,palmPattern=pattern,createdAtMs=0L
    )
    private fun signature()=java.security.MessageDigest.getInstance("SHA-256")
        .digest(("$seed/$moment/$genes" + if(pattern.isEmpty()) "" else "/$pattern").toByteArray()).take(10).joinToString("") { "%02x".format(it) }

    // Portable bearer code. CRC detects transcription errors, it is not authentication.
    fun code():String {
        val raw=ByteArrayOutputStream()
        DataOutputStream(raw).use { d ->
            d.writeUTF(name); d.writeInt(date.toEpochDay().toInt()); d.writeLong(moment); d.writeBoolean(exact)
            d.writeDouble(latitude); d.writeDouble(longitude); d.writeLong(seed)
            genes.forEach { d.writeByte(it) }
            pattern.forEach { d.writeByte(it) }
            d.writeInt(CRC32().apply { update(raw.toByteArray()) }.value.toInt())
        }
        return (if (pattern.isEmpty()) "GN2-" else "GN3-")+Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray())
    }
    companion object {
        fun create(date:LocalDate,time:LocalTime?,city:City?,hand:List<Int>,pattern:List<Int> = emptyList()):Origin {
            require(pattern.size in listOf(0,5,19,33,47) && pattern.all { it in 0..31 })
            require(!date.isAfter(LocalDate.now()) && date.year>=1800)
            val instant=date.atTime(time ?: LocalTime.NOON).atZone(ZoneId.of(city?.zone?:"UTC")).toInstant().toEpochMilli()
            val seed=SecureRandom().nextLong()
            val name=listOf("Ael","Sel","Alth","Lum","Is","Or","Ely","Nym")[hand[2]%8]+
                listOf("ýria","éon","aris","ara","ith","éa","ora","ion")[(seed and 7L).toInt()]
            val phase=moonPhase(Time.fromMillisecondsSince1970(instant))
            return Origin(name,date,instant,time!=null && city!=null,city?.lat?:0.0,city?.lon?:0.0,
                hand.take(10)+(phase/360*255).roundToInt(),seed,pattern)
        }
        fun read(code:String):Origin {
            require(code.length in 60..300 && (code.startsWith("GN2-") || code.startsWith("GN3-")))
            val bytes=Base64.getUrlDecoder().decode(code.drop(4))
            val d=DataInputStream(bytes.inputStream())
            val name=d.readUTF()
            val date=LocalDate.ofEpochDay(d.readInt().toLong())
            val time=d.readLong()
            val exact=d.readBoolean()
            val lat=d.readDouble(); val lon=d.readDouble(); val seed=d.readLong()
            val genes=List(11){d.readUnsignedByte()}
            val length = d.available()-4
            require(if (code.startsWith("GN3-")) length in listOf(5,19,33,47) else length==0)
            val pattern = List(length) { d.readUnsignedByte().also { require(it<=31) } }
            require(name.isNotBlank() && name.length<=22 && name.none { it.isISOControl() })
            require(lat in -90.0..90.0 && lon in -180.0..180.0 && date.year in 1800..LocalDate.now().year)
            require(abs(time.toDouble()-date.toEpochDay()*86400000.0)<172800000)
            require(d.available()==4 && d.readInt()==CRC32().apply{update(bytes,0,bytes.size-4)}.value.toInt())
            return Origin(name,date,time,exact,lat,lon,genes,seed,pattern)
        }
    }
}

class OriginStore(context:Context) {
    private val file=File(context.noBackupFilesDir,"genesis.bin")
    private val alias="phonolith.genesis"
    private fun key():SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(alias,null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
        }.generateKey()
    }
    fun load():Origin? {
        if(!file.exists()) return null
        val data=file.readBytes()
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data,0,12))
        return Origin.read(String(cipher.doFinal(data,12,data.size-12)))
    }
    fun save(origin:Origin) {
        val c=Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE,key())
        val temp=File(file.parentFile,"genesis.tmp")
        temp.writeBytes(c.iv+c.doFinal(origin.code().toByteArray()))
        check(temp.renameTo(file))
    }
}
