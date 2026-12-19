package com.example.gl

import com.example.domain.CrystalSystem
import com.example.domain.PhonolithSpecimen
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural 3D solid crystal mesh builder generating doubly-terminated mineral habits,
 * drusa satellite crystal clusters, and hard-edged faceted triangles with barycentric edge attributes.
 * Vertex layout (interleaved, 9 floats = 36 bytes):
 *   [px, py, pz,  nx, ny, nz,  bx, by, bz]
 */
class CrystalMeshData(
    val vertexBuffer: FloatBuffer,
    val vertexCount: Int
)

object CrystalMeshBuilder {

    const val FLOATS_PER_VERTEX = 9
    const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

    fun buildSpecimenMesh(specimen: PhonolithSpecimen): CrystalMeshData {
        val verts = ArrayList<Float>(1800)

        val sides = specimen.crystalSystem.vertexCount.coerceIn(5, 9)
        val height = when (specimen.crystalSystem) {
            CrystalSystem.HEXAGONAL -> 1.38f
            CrystalSystem.TRIGONAL -> 1.26f
            CrystalSystem.CUBIC -> 1.05f
            CrystalSystem.ORTHORHOMBIC -> 1.34f
            CrystalSystem.MONOCLINIC -> 1.30f
            CrystalSystem.TRICLINIC -> 1.22f
        }
        val radius = when (specimen.crystalSystem) {
            CrystalSystem.CUBIC -> 0.78f
            CrystalSystem.HEXAGONAL -> 0.56f
            else -> 0.62f
        }
        val skew = if (specimen.crystalSystem == CrystalSystem.MONOCLINIC ||
            specimen.crystalSystem == CrystalSystem.TRICLINIC
        ) 0.16f else 0f

        // Primary hero crystal spire
        appendCrystalSpire(
            out = verts,
            sides = sides,
            radius = radius,
            halfBodyH = height * 0.44f,
            tipH = height * 0.88f,
            offsetX = 0f,
            offsetY = 0f,
            offsetZ = 0f,
            tiltX = 0.08f,
            tiltZ = skew,
            hardness = specimen.mohsHardness,
            phase = specimen.id.hashCode() * 0.17f
        )

        // Drusa satellite crystals sprouting organically around the base for rich real-mineral silhouette
        val clusterCount = if (specimen.isHybrid) 5 else (3 + (specimen.sourceText.length % 3))
        val seed = specimen.id.hashCode()
        for (i in 0 until clusterCount) {
            val angle = (i.toFloat() / clusterCount) * (2f * PI.toFloat()) + (seed % 11) * 0.19f
            val dist = radius * (0.58f + (i % 2) * 0.16f)
            val subScale = 0.36f + ((i * 7 + seed) and 0x7) * 0.045f
            val subSides = if (sides % 2 == 0) 6 else 5
            appendCrystalSpire(
                out = verts,
                sides = subSides,
                radius = radius * subScale * 0.78f,
                halfBodyH = height * subScale * 0.42f,
                tipH = height * subScale * 0.92f,
                offsetX = cos(angle) * dist,
                offsetY = -0.34f + (i % 3) * 0.14f,
                offsetZ = sin(angle) * dist,
                tiltX = sin(angle) * 0.42f,
                tiltZ = -cos(angle) * 0.42f,
                hardness = specimen.mohsHardness,
                phase = angle
            )
        }

        val floatArray = verts.toFloatArray()
        val buffer = ByteBuffer.allocateDirect(floatArray.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(floatArray)
        buffer.position(0)
        return CrystalMeshData(buffer, floatArray.size / FLOATS_PER_VERTEX)
    }

    /**
     * Generates a smaller faceted shard prism for cleaved floating fragments.
     */
    fun buildShardMesh(sides: Int = 6, scale: Float = 0.58f, seed: Int = 0): CrystalMeshData {
        val verts = ArrayList<Float>(540)
        appendCrystalSpire(
            out = verts,
            sides = sides.coerceIn(5, 7),
            radius = 0.44f * scale,
            halfBodyH = 0.32f * scale,
            tipH = 0.78f * scale,
            offsetX = 0f,
            offsetY = 0f,
            offsetZ = 0f,
            tiltX = (seed % 5 - 2) * 0.08f,
            tiltZ = (seed % 3 - 1) * 0.12f,
            hardness = 7.5f,
            phase = seed * 0.4f
        )
        val floatArray = verts.toFloatArray()
        val buffer = ByteBuffer.allocateDirect(floatArray.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(floatArray)
        buffer.position(0)
        return CrystalMeshData(buffer, floatArray.size / FLOATS_PER_VERTEX)
    }

    private fun appendCrystalSpire(
        out: MutableList<Float>,
        sides: Int,
        radius: Float,
        halfBodyH: Float,
        tipH: Float,
        offsetX: Float,
        offsetY: Float,
        offsetZ: Float,
        tiltX: Float,
        tiltZ: Float,
        hardness: Float,
        phase: Float
    ) {
        val topRing = Array(sides) { FloatArray(3) }
        val botRing = Array(sides) { FloatArray(3) }
        val taper = 0.90f + ((hardness - 3.8f) / 6.0f).coerceIn(0f, 1f) * 0.12f

        for (i in 0 until sides) {
            val theta = (i.toFloat() / sides) * (2f * PI.toFloat()) + phase
            val asymmetry = 0.88f + 0.18f * cos(theta * 2f + phase)
            val rx = cos(theta) * radius * asymmetry
            val rz = sin(theta) * radius * asymmetry

            topRing[i] = transformPoint(rx * taper, halfBodyH, rz * taper, tiltX, tiltZ, offsetX, offsetY, offsetZ)
            botRing[i] = transformPoint(rx, -halfBodyH, rz, tiltX, tiltZ, offsetX, offsetY, offsetZ)
        }

        val topApex = transformPoint(0f, tipH, 0f, tiltX, tiltZ, offsetX, offsetY, offsetZ)
        val botApex = transformPoint(0f, -tipH * 0.86f, 0f, tiltX, tiltZ, offsetX, offsetY, offsetZ)

        for (i in 0 until sides) {
            val next = (i + 1) % sides
            // Upper pyramid facet
            emitTriangle(out, topApex, topRing[next], topRing[i])
            // Prism belt quad (2 triangles)
            emitTriangle(out, topRing[i], topRing[next], botRing[next])
            emitTriangle(out, topRing[i], botRing[next], botRing[i])
            // Lower pyramid termination facet
            emitTriangle(out, botApex, botRing[i], botRing[next])
        }
    }

    private fun transformPoint(
        x: Float,
        y: Float,
        z: Float,
        tiltX: Float,
        tiltZ: Float,
        ox: Float,
        oy: Float,
        oz: Float
    ): FloatArray {
        // Rotate around X then Z
        val cx = cos(tiltX); val sx = sin(tiltX)
        val y1 = y * cx - z * sx
        val z1 = y * sx + z * cx
        val cz = cos(tiltZ); val sz = sin(tiltZ)
        val x2 = x * cz - y1 * sz
        val y2 = x * sz + y1 * cz
        return floatArrayOf(x2 + ox, y2 + oy, z1 + oz)
    }

    private fun emitTriangle(
        out: MutableList<Float>,
        a: FloatArray,
        b: FloatArray,
        c: FloatArray
    ) {
        val ux = b[0] - a[0]; val uy = b[1] - a[1]; val uz = b[2] - a[2]
        val vx = c[0] - a[0]; val vy = c[1] - a[1]; val vz = c[2] - a[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len

        // Vertex A (barycentric 1,0,0)
        out.add(a[0]); out.add(a[1]); out.add(a[2])
        out.add(nx); out.add(ny); out.add(nz)
        out.add(1f); out.add(0f); out.add(0f)

        // Vertex B (barycentric 0,1,0)
        out.add(b[0]); out.add(b[1]); out.add(b[2])
        out.add(nx); out.add(ny); out.add(nz)
        out.add(0f); out.add(1f); out.add(0f)

        // Vertex C (barycentric 0,0,1)
        out.add(c[0]); out.add(c[1]); out.add(c[2])
        out.add(nx); out.add(ny); out.add(nz)
        out.add(0f); out.add(0f); out.add(1f)
    }
}
