package com.example.gl

import com.example.domain.CrystalSystem
import com.example.domain.PhoneticCrystallizer
import com.example.domain.CrystalShard
import com.example.domain.PhonolithSpecimen
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural 3D solid crystal mesh builder generating doubly-terminated mineral habits,
 * drusa satellite crystal clusters, and hard-edged faceted triangles with barycentric edge attributes.
 * Vertex layout (interleaved, 10 floats = 40 bytes):
 *   [px, py, pz,  nx, ny, nz,  bx, by, bz, growthIndex]
 */
class CrystalMeshData(
    val vertexBuffer: FloatBuffer,
    val vertexCount: Int
)

object CrystalMeshBuilder {

    const val FLOATS_PER_VERTEX = 10
    const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

    fun buildSpecimenMesh(specimen: PhonolithSpecimen, miniature: Boolean = false): CrystalMeshData {
        // The same phrase and forge recipe should survive re-import under another ID.
        val random = kotlin.random.Random(
            specimen.sourceText.hashCode() xor specimen.forgePressureGpa.hashCode() xor
                specimen.forgeTempCelsius.hashCode()
        )
        val verts = ArrayList<Float>(45000)
        val title = java.text.Normalizer.normalize(specimen.sourceText.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val step="esmeralda" in title || "zafiro" in title
        val gold=Regex("""\b(oro|dorad[oa])\b""").containsMatchIn(title)
        if(step || "diamante" in title || "joya" in title || "rubi" in title || gold) {
            gem(verts,1.19f,0.12f,step,gold)
            return pack(verts)
        }
        val sides = if ("cuarzo" in title) 6 else if (specimen.crystalSystem == CrystalSystem.CUBIC) 4 else specimen.crystalSystem.vertexCount
        val crown = when (specimen.crystalSystem) {
            CrystalSystem.CUBIC -> 0.045f
            CrystalSystem.TRIGONAL -> 0.22f
            else -> 0.17f + random.nextFloat() * 0.15f
        }
        val tau = 2f * PI.toFloat()
        fun grow(angle: Float, distance: Float, lean: Float, height: Float, radius: Float) {
            val x = cos(angle)
            val z = sin(angle)
            val half = height * (1f - crown) / 2f
            appendCrystalSpire(
                verts, sides, radius, half, height - half,
                x * distance, -0.81f + half, z * distance,
                z * lean, -x * lean, specimen.mohsHardness, random.nextFloat() * tau,
                distance + 0.1f * random.nextFloat()
            )
        }

        // A broad central prism, an asymmetric fan, and two generations of small druzy tips.
        if (specimen.genes.size==11) {
            gem(verts,0.81f,-0.73f,false,false)
            for(i in 0..4) {
                val finger=specimen.genes[i]/255f
                val spread=specimen.genes[5]/255f
                val side=i-2
                val angle=if(side<0) 3.14f+side*0.26f else side*0.27f
                grow(angle, abs(side)*0.27f, abs(side)*(0.12f+spread*0.18f),
                    1.10f+finger*0.88f+0.28f*(1f-abs(side)*0.5f),0.23f+finger*0.13f)
            }
        } else {
        grow(3.35f, 0.11f, 0.12f, 2.19f, 0.39f + random.nextFloat() * 0.08f)
        for (i in 0..6) {
            val angle = tau * i / 7f + random.nextFloat() * 0.32f
            val h = 1.03f + random.nextFloat() * 0.63f - sin(angle) * 0.24f
            grow(angle, 0.49f, 0.24f + random.nextFloat() * 0.39f, h, h * 0.19f)
        }
        }
        repeat(if (miniature) 0 else 39) {
            val h = 0.22f + random.nextFloat() * 0.55f
            grow(random.nextFloat() * tau, 0.54f + random.nextFloat() * 0.38f,
                random.nextFloat() * 0.82f, h, h * 0.24f)
        }

        // Closed, irregular basalt plinth. Negative growth index selects volcanic glass.
        val n = if (miniature) 8 else 39
        val radii = floatArrayOf(0.5f, 0.84f, 1.03f, 1.07f, 0.88f, 0.6f)
        val levels = floatArrayOf(-0.60f, -0.68f, -0.79f, -0.93f, -1.11f, -1.16f)
        val rings = Array(radii.size) { j ->
            Array(n) { i ->
                val angle = (i + random.nextFloat() * 0.6f) * tau / n
                val r = radii[j] * (0.91f + random.nextFloat() * 0.17f + 0.055f * sin(angle * 5f))
                floatArrayOf(cos(angle) * r, levels[j] + random.nextFloat() * 0.095f, sin(angle) * r * 0.87f)
            }
        }
        for (i in 0 until n) {
            val k = (i + 1) % n
            emitTriangle(verts, floatArrayOf(0f,-0.56f,0f), rings.first()[k], rings.first()[i], -1f)
            for (j in 1 until rings.size) {
                val a = rings[j - 1]
                val b = rings[j]
                emitTriangle(verts, a[i], a[k], b[i], -1f)
                emitTriangle(verts, b[i], a[k], b[k], -1f)
            }
            emitTriangle(verts, floatArrayOf(0f,-1.18f,0f), rings.last()[i], rings.last()[k], -1f)
        }

        return pack(verts)
    }

    // Crown, girdle and pavilion. Adjacent rings share their true 3D seam vertices.
    private fun gem(out:MutableList<Float>, radius:Float, centerY:Float, step:Boolean,
                    gold:Boolean, n:Int=if(step) 8 else 16) {
        val levels=if(step) listOf(0.65f to .49f, .52f to .69f, .36f to .84f, .19f to 1f,
            .13f to 1f,-.21f to .74f,-.55f to .42f) else listOf(
            .56f to .52f,.42f to .78f,.15f to 1f,.09f to 1f,-.36f to .57f)
        val rings=levels.mapIndexed { level,(y,r) ->
            Array(n) { i ->
                val angle=(i+if(!step && level in listOf(1,4)) .5f else 0f)*2f*PI.toFloat()/n
                val x=if(step) listOf(.92f,.65f,-.65f,-.92f,-.92f,-.65f,.65f,.92f)[i] else cos(angle)
                val z=if(step) listOf(.46f,.68f,.68f,.46f,-.46f,-.68f,-.68f,-.46f)[i] else sin(angle)
                val h=y+if(!step && level==1 && i%2==0) .06f else 0f
                floatArrayOf(x*r*radius,centerY+h*radius,z*r*radius)
            }
        }
        val table=floatArrayOf(0f,centerY+levels.first().first*radius,0f)
        val tip=floatArrayOf(0f,centerY-.91f*radius,0f)
        val material=if(gold) -3f else 0.1f
        for(i in 0 until n) {
            val j=(i+1)%n
            emitTriangle(out,table,rings.first()[j],rings.first()[i],material)
            for(k in 1 until rings.size) {
                val a=rings[k-1]; val b=rings[k]
                val mat=if(k==rings.size-2 && step || k==3 && !step) -3f else material
                emitTriangle(out,a[i],a[j],b[i],mat)
                emitTriangle(out,b[i],a[j],b[j],mat)
            }
            emitTriangle(out,tip,rings.last()[i],rings.last()[j],material)
        }
    }

    internal fun pack(verts: List<Float>): CrystalMeshData {
        val floatArray = verts.toFloatArray()
        val buffer = ByteBuffer.allocateDirect(floatArray.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(floatArray)
        buffer.position(0)
        return CrystalMeshData(buffer, floatArray.size / FLOATS_PER_VERTEX)
    }

    /** Turn the same footprint used for hit testing into a faceted solid with a raised crown. */
    fun buildShardMesh(shard: CrystalShard): CrystalMeshData {
        val verts = ArrayList<Float>()
        val outline = shard.polygon.map { PhoneticCrystallizer.shardLocalToWorld(it, shard) }
        val center = PhoneticCrystallizer.shardLocalToWorld(shard.centroid, shard)
        val depth = sqrt(shard.areaFraction) * 0.44f
        val crown = floatArrayOf(center.x, -center.y, depth)
        val base = floatArrayOf(center.x, -center.y, -depth)
        val rim = outline.map { floatArrayOf(it.x, -it.y, 0f) }
        val table = outline.map {
            floatArrayOf(0.74f * it.x + 0.26f * center.x,
                -0.74f * it.y - 0.26f * center.y, depth * 0.78f)
        }
        for (i in rim.indices) {
            val j = (i + 1) % rim.size
            emitTriangle(verts, crown, table[j], table[i], 0f)
            emitTriangle(verts, table[i], table[j], rim[i], 0f)
            emitTriangle(verts, rim[i], table[j], rim[j], 0f)
            emitTriangle(verts, base, rim[i], rim[j], 0f)
        }
        return pack(verts)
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
        phase: Float,
        growth: Float = 0f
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
            emitTriangle(out, topApex, topRing[next], topRing[i], growth)
            // Prism belt quad (2 triangles)
            emitTriangle(out, topRing[i], topRing[next], botRing[next], growth, 1)
            emitTriangle(out, topRing[i], botRing[next], botRing[i], growth, 2)
            // Lower pyramid termination facet
            emitTriangle(out, botApex, botRing[i], botRing[next], growth)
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

    internal fun emitTriangle(
        out: MutableList<Float>,
        a: FloatArray,
        b: FloatArray,
        c: FloatArray,
        growth: Float,
        hideEdge: Int = -1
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
        out.add(1f)
        out.add(if (hideEdge == 1) 1f else 0f)
        out.add(if (hideEdge == 2) 1f else 0f)
        out.add(growth)

        // Vertex B (barycentric 0,1,0)
        out.add(b[0]); out.add(b[1]); out.add(b[2])
        out.add(nx); out.add(ny); out.add(nz)
        out.add(if (hideEdge == 0) 1f else 0f)
        out.add(1f)
        out.add(if (hideEdge == 2) 1f else 0f)
        out.add(growth)

        // Vertex C (barycentric 0,0,1)
        out.add(c[0]); out.add(c[1]); out.add(c[2])
        out.add(nx); out.add(ny); out.add(nz)
        out.add(if (hideEdge == 0) 1f else 0f)
        out.add(if (hideEdge == 1) 1f else 0f)
        out.add(1f)
        out.add(growth)
    }
}
