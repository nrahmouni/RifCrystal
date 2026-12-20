package com.example.domain

import kotlin.math.PI
import kotlin.math.cos

/** Six cycles with a four-second rise and a six-second release. */
enum class Rite(val label:String,val hint:String,val world:ChamberBackdrop) {
    BREATH("Respira","Sigue la expansión de la luz.",ChamberBackdrop.DEEP_NEBULA),
    BLOOM("Flor de luz","Abre los pétalos al inspirar.",ChamberBackdrop.LUNAR_BASALT),
    GARDEN("Jardín interior","Haz crecer un helecho con cada ciclo.",ChamberBackdrop.EDEN),
    RIVER("Río de pensamientos","Escribe algo que quieras soltar y observa cómo se aleja.",ChamberBackdrop.AQUALIS),
    ORBIT("Órbita de calma","Sigue la esfera dorada con la mirada.",ChamberBackdrop.ABYSSAL_VOID),
    GOLD("Kintsugi celestial","Desliza las piezas hacia el centro para unirlas.",ChamberBackdrop.AUREA),
    STARS("Constelación del silencio","Toca las estrellas para tejer un acorde.",ChamberBackdrop.NATIVUS),
    RAIN("Lluvia de amatista","Escucha las gotas que encienden tu cristal.",ChamberBackdrop.AQUALIS),
    NIGHT("Santuario del sueño","Deja que la escena se oscurezca con la música.",ChamberBackdrop.LUNAR_BASALT),
    ANCHOR("Anclaje 5·4·3·2·1","Cinco puntos de luz al compás del aire.",ChamberBackdrop.ABYSSAL_VOID),
    LANTERN("Farol de calma","Una sola luz tibia en la quietud.",ChamberBackdrop.LUNAR_BASALT)
}

data class Breath(val elapsedMs: Long,val duration:Long=DURATION,val rise:Int=4000,val fall:Int=6000) {
    val cycle = (elapsedMs / (rise+fall)).toInt()
    private val phase = elapsedMs % (rise+fall)
    val inhale = phase < rise
    val remaining = duration / 1000 - elapsedMs / 1000
    val amplitude: Float
        get() {
            val t = if (inhale) phase / rise.toDouble() else (rise+fall-phase) / fall.toDouble()
            return (0.5 - 0.5 * cos(PI * t)).toFloat()
        }

    // Just intervals over the specimen's fundamental, returning home on the final release.
    val pitch: Float
        get() = if (inhale) rising[cycle%6] else falling[cycle%6]

    companion object {
        const val DURATION = 60000L
        private val rising = floatArrayOf(1f, 1.25f, 1.5f, 2f, 1.5f, 1.25f)
        private val falling = floatArrayOf(0.75f, 1f, 1.25f, 1.5f, 1f, 1f)
    }
}
