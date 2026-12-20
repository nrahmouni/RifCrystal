package com.example

import com.example.domain.*
import com.example.genesis.*
import com.example.audio.*
import com.example.gl.*
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import java.io.File

class GenesisTest {
    @Test fun recoverWithoutPhotoOrServer() {
        val o=Origin.create(LocalDate.of(1999,8,2),LocalTime.NOON,City("Madrid",40.42,-3.7,"Europe/Madrid"),List(10){it*22})
        val copy=Origin.read(o.code())
        assertEquals(o,copy)
        assertEquals(o.stone().acousticModes,copy.stone().acousticModes)
        assertEquals(o.sky(emptySequence()),copy.sky(emptySequence()))
        assertEquals(9,copy.sky(emptySequence()).planets.size)
        assertTrue(runCatching { Origin.read(o.code().dropLast(2)) }.isFailure)
        assertEquals(CrystalMeshBuilder.buildSpecimenMesh(o.stone()).vertexBuffer,CrystalMeshBuilder.buildSpecimenMesh(copy.stone()).vertexBuffer)
    }
    @Test fun personalCurvesAndPointsSurviveRecovery() {
        val pattern = List(47) { (it*7)%32 }
        val o = Origin.create(LocalDate.of(1999,8,2),null,null,List(10){120},pattern)
        assertTrue(o.code().startsWith("GN3-"))
        val restored = Origin.read(o.code())
        assertEquals(o,restored)
        assertEquals(pattern,restored.stone().palmPattern)
        val mesh = CrystalMeshBuilder.buildSpecimenMesh(restored.stone(),stageOrdinal=0)
        assertEquals(mesh.vertexBuffer,CrystalMeshBuilder.buildSpecimenMesh(o.stone()).vertexBuffer)
        val altered = restored.stone().copy(palmPattern=listOf(31)+pattern.drop(1))
        assertNotEquals(mesh.vertexBuffer,CrystalMeshBuilder.buildSpecimenMesh(altered).vertexBuffer)
        assertNotNull(SolidCut.clip(mesh,floatArrayOf(1f,0f,0f,.038f)))
    }

    @Test fun jewelryCanBeSplit() {
        for(name in listOf("Diamante","Esmeralda","Oro","Cuarzo","Rubí")) {
            val m=CrystalMeshBuilder.buildSpecimenMesh(PhoneticCrystallizer.crystallize(name))
            val parts=requireNotNull(SolidCut.clip(m,floatArrayOf(.2f,.7f,-.2f,.037f)))
            assertEquals(SolidCut.volume(m),parts.sumOf(SolidCut::volume),.0001)
        }
    }
    @Test fun originalMelodyIsStableAndSpatial() {
        val ears=Ears(File("src/main/assets/ears.pcm").readBytes())
        fun take(hour:Int)=ByteArray(4096*8).also {Score(567,146f,ears).render(it,0,it.size/4,Mix(live=false,hour=hour)) }
        val a=take(7)
        assertArrayEquals(a,take(19))
        assertTrue((a.indices step 4).any{a[it]!=a[it+2]})
    }
}
