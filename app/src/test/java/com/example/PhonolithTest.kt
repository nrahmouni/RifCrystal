package com.example

import com.example.domain.Breath
import com.example.domain.Vec2
import com.example.domain.PhoneticCrystallizer
import com.example.gl.CrystalMeshBuilder
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class PhonolithTest {
    @Test fun samePhraseGrowsSameCrystalAcrossVaultIds() {
        fun mesh(text: String, id: String) = CrystalMeshBuilder.buildSpecimenMesh(
            PhoneticCrystallizer.crystallize(text, fixedId = id)
        ).vertexBuffer
        assertEquals(mesh("Marea azul", "a"), mesh("Marea azul", "b"))
        assertNotEquals(mesh("Marea azul", "a"), mesh("Luz de invierno", "a"))
    }

    @Test fun meshHasFiniteUnitNormalsAndTwoMaterials() {
        for (stone in PhoneticCrystallizer.starterSpecimens()) {
            val mesh = CrystalMeshBuilder.buildSpecimenMesh(stone)
            val data = mesh.vertexBuffer
            assertEquals(0, mesh.vertexCount % 3)
            assertEquals(data.remaining(), mesh.vertexCount * CrystalMeshBuilder.FLOATS_PER_VERTEX)
            var basalt = 0
            repeat(mesh.vertexCount) {
                repeat(3) { assertTrue(data.get().isFinite()) }
                val x = data.get()
                val y = data.get()
                val z = data.get()
                assertEquals(1f, sqrt(x*x + y*y + z*z), 0.001f)
                repeat(3) { assertTrue(data.get() in 0f..1f) }
                if (data.get() < 0f) basalt++
            }
            assertTrue(basalt in 1 until mesh.vertexCount)
        }
    }

    @Test fun splitMeshesContainTheTransformedCutEdges() {
        val stone = PhoneticCrystallizer.starterSpecimens().first()
        val parts = requireNotNull(PhoneticCrystallizer.cleaveShard(
            PhoneticCrystallizer.createWholeShard(stone), Vec2(-1f, 0f), Vec2(1f, 0f), stone, 1
        ))
        for (piece in parts.toList()) {
            val mesh = CrystalMeshBuilder.buildShardMesh(piece)
            assertEquals(piece.polygon.size * 12, mesh.vertexCount)
            val data = mesh.vertexBuffer
            piece.polygon.forEach { point ->
                val expected = PhoneticCrystallizer.shardLocalToWorld(point, piece)
                assertTrue((0 until mesh.vertexCount).any {
                    val offset = it * CrystalMeshBuilder.FLOATS_PER_VERTEX
                    data[offset] == expected.x && data[offset + 1] == -expected.y
                })
            }
        }
    }

    @Test fun displayedFrequencyMatchesFirstMode() {
        val stone = PhoneticCrystallizer.starterSpecimens().first()
        assertEquals(stone.fundamentalHz, stone.acousticModes.first().frequencyHz, 0.01f)
    }

    @Test fun breathingHasSixSmoothCyclesAndTwelveCues() {
        val frames = (0L until Breath.DURATION step 10).map(::Breath)
        assertEquals(0f, frames.first().amplitude, 0.001f)
        assertEquals(1f, Breath(4000).amplitude, 0.001f)
        assertEquals(0f, frames.last().amplitude, 0.001f)
        assertEquals(11, frames.zipWithNext().count { (a,b) -> a.inhale != b.inhale })
        assertTrue(frames.all { it.pitch in 0.75f..2f && it.amplitude in 0f..1f })
    }
}
