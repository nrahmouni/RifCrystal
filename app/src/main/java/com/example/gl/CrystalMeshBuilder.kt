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

    fun buildSpecimenMesh(
        specimen: PhonolithSpecimen,
        miniature: Boolean = false,
        stageOrdinal: Int = -1
    ): CrystalMeshData {
        // The same phrase and forge recipe should survive re-import under another ID.
        val random = kotlin.random.Random(
            specimen.sourceText.hashCode() xor specimen.forgePressureGpa.hashCode() xor
                specimen.forgeTempCelsius.hashCode()
        )
        val verts = ArrayList<Float>(52000)
        val title = java.text.Normalizer.normalize(specimen.sourceText.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val step = "esmeralda" in title || "zafiro" in title
        val gold = Regex("""\b(oro|dorad[oa])\b""").containsMatchIn(title)
        val tau = 2f * PI.toFloat()

        if (specimen.id.startsWith("museum_")) {
            museum(verts, specimen.id, miniature, random)
            return pack(verts)
        }

        // Preserve the five personal points even when the daily stage changes.
        if (specimen.palmPattern.size >= 5 && specimen.genes.size == 11) {
            buildDefaultCluster(verts,specimen,random,miniature,tau)
            return pack(verts)
        }

        // Explicit evolutionary stages (0..6) override the silhouette while honoring hand genes.
        if (stageOrdinal in 0..6 && !miniature) {
            when (stageOrdinal) {
                0 -> buildSeedStage(verts, specimen, random)
                2 -> buildCathedralStage(verts, specimen, random)
                3 -> buildGeodeStage(verts, specimen, random)
                4 -> {
                    gem(verts, 1.24f, 0.08f, step = true, gold = gold)
                    appendGoldRing(verts, 1.48f, 0.032f, 0.08f, tiltX = 1.15f, tiltZ = 0.35f)
                    return pack(verts)
                }
                5 -> buildLotusStage(verts, specimen, random)
                6 -> buildReliquaryStage(verts, specimen, random, gold)
                else -> buildDefaultCluster(verts, specimen, random, miniature = false, tau = tau)
            }
            if (stageOrdinal != 4) return pack(verts)
        }

        if (step || "diamante" in title || "joya" in title || "rubi" in title || gold) {
            gem(verts, 1.19f, 0.12f, step, gold)
            return pack(verts)
        }
        buildDefaultCluster(verts, specimen, random, miniature, tau)
        return pack(verts)
    }

    // Rings travel from bottom to top, then descend inside the bismuth hopper.
    // Each growth is closed independently so a single gesture can slice the entire druse.
    private fun museum(out: MutableList<Float>, id: String, small: Boolean, rng: kotlin.random.Random) {
        val tau = 2f * PI.toFloat()
        val hopper = id == "museum_bismuth"
        val cubic = id == "museum_fluorite"
        val beryl = id == "museum_beryl"
        val amber = id == "museum_citrine"
        val clear = id == "museum_quartz"
        fun grow(x: Float, y: Float, z: Float, r: Float, h: Float, tx: Float, tz: Float, phase: Float) {
            val n = if (cubic || hopper) 4 else if (small) 6 else 12
            val rings = mutableListOf<Array<FloatArray>>()
            fun point(a: Float, b: Float, c: Float) = transformPoint(a,b,c,tx,tz,x,y,z)
            fun ring(width: Float, level: Float) {
                rings += Array(n) { i ->
                    // Pairs of close vertices form narrow polished bevels along the six prism edges.
                    val facet = if (n==12) i/2 else i
                    val theta = phase + if (n==12) tau*facet/6 + (i%2-.5f)*.055f else tau*i/n
                    val scale = if (n==12) 1f + .055f*sin(phase + facet*4.1f) else 1f
                    val shoulder = if (n==12 && !beryl && level>.15f) r*.105f*cos(phase+facet*3.1f) else 0f
                    point(r * width * scale * cos(theta), level * h + shoulder, r * width * scale * sin(theta))
                }
            }
            ring(.89f, 0f)
            ring(1f, .05f)
            when {
                hopper -> {
                    ring(1f, 1f)
                    repeat(if (small) 3 else 7) { i ->
                        val step = if (small) .26f else .12f
                        ring(1f - step*(i+1), 1f - step*i*.68f)
                        ring(1f - step*(i+1), 1f - step*(i+1)*.68f)
                    }
                }
                cubic || beryl -> {
                    ring(.99f, .955f)
                    ring(if (beryl) .84f else .93f, 1f)
                }
                else -> {
                    ring(.93f, 1f - .95f*r/h)
                    ring(.78f, 1f - .69f*r/h)
                }
            }
            val base = point(0f,0f,0f)
            val cap = point(r*.14f,h,-r*.09f)
            val material = if (hopper) -4f else rng.nextFloat()*.38f
            for (i in 0 until n) {
                val k = (i+1)%n
                emitTriangle(out,base,rings.first()[i],rings.first()[k],material)
                for (j in 1 until rings.size) {
                    val a = rings[j-1]
                    val b = rings[j]
                    emitTriangle(out,b[i],b[k],a[k],material,1)
                    emitTriangle(out,b[i],a[k],a[i],material,2)
                }
                val top = rings.last()
                if (hopper || cubic || beryl) {
                    if (i in 1 until n-1) emitTriangle(out,top[0],top[k],top[i],material,if (i==1) 2 else 1)
                } else emitTriangle(out,cap,top[k],top[i],material)
            }
        }
        if (hopper || cubic) {
            val tilt = if (hopper) .92f else .30f
            grow(-.04f,-.41f,-.24f,.84f,1.22f,tilt,-.31f,.52f)
            grow(.36f,-.65f,-.27f,.61f,1.05f,.52f,-.47f,.92f)
            grow(-.46f,-.61f,-.19f,.56f,.92f,.65f,.58f,.26f)
            grow(.15f,-.72f,.24f,.54f,.66f,1.06f,-.27f,1.23f)
            grow(-.14f,.02f,-.32f,.51f,.86f,.47f,.38f,1.18f)
        } else {
            grow(-.13f,-.77f,0f,if(amber) .32f else if (clear) .34f else .42f,2.13f,.04f,if(clear) .21f else .035f,.25f)
            grow(.22f,-.71f,.12f,.31f,if(clear) 1.98f else 1.69f,.18f,-.44f,.04f)
            grow(.24f,-.74f,-.18f,.22f,1.86f,-.32f,-.23f,.58f)
            repeat(if (amber) 14 else 8) { i ->
                val a = i*tau/(if(amber) 14 else 8)
                val lean = .28f+rng.nextFloat()*.44f
                grow(.46f*cos(a),-.77f,.39f*sin(a),.12f+rng.nextFloat()*.12f,
                    .64f+rng.nextFloat()*.63f,lean*sin(a),-lean*cos(a),a)
            }
        }
        if (!small && !hopper && !cubic) {
            // Smaller intergrown points fill the seam between the matrix and the large prisms.
            repeat(17) { i ->
                val a = tau*i/17 + .13f*rng.nextFloat()
                val d = .48f + .24f*rng.nextFloat()
                val h = .32f + .4f*rng.nextFloat()
                grow(d*cos(a),-.72f,d*.86f*sin(a),h*.21f,h,.38f*sin(a),-.38f*cos(a),a)
            }
        }
        if (!small) repeat(135) {
            val a = rng.nextFloat()*tau
            val d = .42f+rng.nextFloat()*.51f
            val size = .036f+rng.nextFloat()*.086f
            appendCrystalSpire(out,5,size,size*.8f,size*1.67f,d*cos(a),-.69f+rng.nextFloat()*.19f,
                d*.83f*sin(a),rng.nextFloat(),rng.nextFloat(),6f,a,.76f)
        }
        appendBasaltPlinth(out,rng,small,tau)
    }

    private fun buildDefaultCluster(
        verts: MutableList<Float>,
        specimen: PhonolithSpecimen,
        random: kotlin.random.Random,
        miniature: Boolean,
        tau: Float
    ) {
        val title = java.text.Normalizer.normalize(specimen.sourceText.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val sides = if (specimen.palmPattern.isNotEmpty() || "cuarzo" in title) 6 else if (specimen.crystalSystem == CrystalSystem.CUBIC) 4 else specimen.crystalSystem.vertexCount
        val crown = if (specimen.palmPattern.isNotEmpty()) .21f else when (specimen.crystalSystem) {
            CrystalSystem.CUBIC -> 0.045f
            CrystalSystem.TRIGONAL -> 0.22f
            else -> 0.17f + random.nextFloat() * 0.15f
        }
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

        if (specimen.genes.size == 11) {
            gem(verts, 0.81f, -0.73f, false, false)
            for (i in 0..4) {
                val finger = specimen.genes[i] / 255f
                val spread = specimen.genes[5] / 255f
                val side = i - 2
                if (specimen.palmPattern.size >= 5) {
                    val lean = (specimen.palmPattern[i]/31f-.5f)*.96f + side*.065f
                    val height = 1.10f + finger*.91f + .27f*(1f-abs(side)*.5f)
                    val half = height*.395f
                    appendCrystalSpire(verts,6,.22f+finger*.14f,half,height-half,
                        side*.265f, -.81f+half, -.08f*abs(side),side*.068f,-lean,
                        7f,.18f+i*.41f,abs(side)*.14f)
                    continue
                }
                val angle = if (side < 0) 3.14f + side * 0.26f else side * 0.27f
                grow(
                    angle, abs(side) * 0.27f, abs(side) * (0.12f + spread * 0.18f),
                    1.10f + finger * 0.88f + 0.28f * (1f - abs(side) * 0.5f), 0.23f + finger * 0.13f
                )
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
            grow(
                random.nextFloat() * tau, 0.54f + random.nextFloat() * 0.38f,
                random.nextFloat() * 0.82f, h, h * 0.24f
            )
        }
        appendBasaltPlinth(verts, random, miniature, tau)
    }

    private fun buildSeedStage(verts: MutableList<Float>, specimen: PhonolithSpecimen, random: kotlin.random.Random) {
        val tau = 2f * PI.toFloat()
        val handBias = if (specimen.genes.size == 11) specimen.genes[2] / 255f else 0.5f
        val sides = 6
        appendCrystalSpire(
            verts, sides, 0.52f + handBias * 0.14f, 0.52f, 1.06f,
            0f, -0.10f, 0f, 0.08f, -0.06f, specimen.mohsHardness, random.nextFloat() * tau, 0.05f
        )
        // Two humble companion crystals
        appendCrystalSpire(
            verts, sides, 0.24f, 0.30f, 0.62f,
            0.38f, -0.42f, 0.18f, 0.24f, -0.28f, specimen.mohsHardness, 0.6f, 0.18f
        )
        appendCrystalSpire(
            verts, sides, 0.20f, 0.25f, 0.54f,
            -0.36f, -0.48f, -0.16f, -0.18f, 0.32f, specimen.mohsHardness, 1.9f, 0.22f
        )
        appendBasaltPlinth(verts, random, miniature = false, tau = tau)
    }

    private fun buildCathedralStage(verts: MutableList<Float>, specimen: PhonolithSpecimen, random: kotlin.random.Random) {
        val tau = 2f * PI.toFloat()
        // Tall doubly-terminated sovereign spire flanked by cathedral needles
        appendCrystalSpire(verts, 6, 0.36f, 0.88f, 1.44f, 0f, 0.04f, 0f, 0.03f, -0.02f, specimen.mohsHardness + 0.6f, 0.2f, 0.0f)
        for (i in 0 until 6) {
            val a = tau * i / 6f + 0.18f
            val g = if (specimen.genes.size == 11) specimen.genes[i % 5] / 255f else 0.55f
            val h = 0.84f + g * 0.48f
            appendCrystalSpire(
                verts, 6, 0.15f + g * 0.06f, h * 0.48f, h * 0.90f,
                cos(a) * 0.44f, -0.34f + g * 0.10f, sin(a) * 0.44f,
                sin(a) * 0.18f, -cos(a) * 0.18f, specimen.mohsHardness, a, 0.14f + i * 0.04f
            )
        }
        appendGoldRing(verts, 0.98f, 0.024f, -0.58f, tiltX = 0.04f, tiltZ = 0f)
        appendBasaltPlinth(verts, random, miniature = false, tau = tau)
    }

    private fun buildGeodeStage(verts: MutableList<Float>, specimen: PhonolithSpecimen, random: kotlin.random.Random) {
        val tau = 2f * PI.toFloat()
        // Outer crescent basalt shell opening toward the viewer
        val shellCount = 14
        for (i in 0 until shellCount) {
            val a = -0.35f + (i.toFloat() / (shellCount - 1)) * (PI.toFloat() * 1.42f)
            val rad = 0.86f
            val h = 0.62f + 0.36f * sin(i * 0.45f)
            appendCrystalSpire(
                verts, 5, 0.24f, h * 0.42f, h * 0.72f,
                cos(a) * rad, -0.18f + (i % 3) * 0.12f, sin(a) * rad * 0.75f - 0.18f,
                sin(a) * 0.22f, -cos(a) * 0.22f, 5.2f, a, -0.5f // basaltic rim
            )
        }
        // Gleaming inner cavity crystals pointing inward/upward
        repeat(22) { i ->
            val a = (i * 2.3999f)
            val r = 0.12f + (i / 22f) * 0.48f
            val h = 0.34f + random.nextFloat() * 0.46f
            appendCrystalSpire(
                verts, 6, 0.12f + random.nextFloat() * 0.08f, h * 0.40f, h * 0.85f,
                cos(a) * r, -0.40f + (1f - r) * 0.32f, sin(a) * r * 0.65f,
                -sin(a) * 0.38f, cos(a) * 0.38f, specimen.mohsHardness + 0.8f, a, 0.06f + r * 0.35f
            )
        }
        gem(verts, 0.48f, 0.02f, step = false, gold = false)
        appendBasaltPlinth(verts, random, miniature = false, tau = tau)
    }

    private fun buildLotusStage(verts: MutableList<Float>, specimen: PhonolithSpecimen, random: kotlin.random.Random) {
        val tau = 2f * PI.toFloat()
        // Golden-angle selenite lotus crown (mid-range fractal fluency D ~ 1.3-1.5)
        gem(verts, 0.56f, 0.14f, step = false, gold = false)
        val rings = listOf(8 to 0.38f, 12 to 0.62f, 16 to 0.86f)
        rings.forEachIndexed { rIdx, (count, dist) ->
            for (i in 0 until count) {
                val a = tau * i / count + rIdx * 0.39f
                val lean = 0.42f + rIdx * 0.30f
                val h = 0.78f - rIdx * 0.12f + (if (i % 2 == 0) 0.10f else 0f)
                appendCrystalSpire(
                    verts, 6, 0.13f - rIdx * 0.02f, h * 0.44f, h * 0.90f,
                    cos(a) * dist * 0.62f, -0.18f - rIdx * 0.12f, sin(a) * dist * 0.62f,
                    sin(a) * lean, -cos(a) * lean, specimen.mohsHardness + 0.5f, a, rIdx * 0.16f + (i / count.toFloat()) * 0.14f
                )
            }
        }
        appendGoldRing(verts, 1.02f, 0.020f, -0.46f, tiltX = 0.08f, tiltZ = 0f)
    }

    private fun buildReliquaryStage(
        verts: MutableList<Float>,
        specimen: PhonolithSpecimen,
        random: kotlin.random.Random,
        gold: Boolean
    ) {
        val tau = 2f * PI.toFloat()
        // Floating sovereign diamond prism surrounded by 3 brushed-gold gimbal rings + satellite shards
        gem(verts, 0.86f, 0.05f, step = true, gold = gold)
        appendCrystalSpire(verts, 6, 0.24f, 0.48f, 1.15f, 0f, 0.18f, 0f, 0f, 0f, specimen.mohsHardness + 1f, 0.1f, 0.02f)
        appendCrystalSpire(verts, 6, 0.24f, 0.44f, 1.02f, 0f, -0.18f, 0f, PI.toFloat(), 0f, specimen.mohsHardness + 1f, 0.1f, 0.02f)
        for (i in 0 until 6) {
            val a = tau * i / 6f
            appendCrystalSpire(
                verts, 6, 0.11f, 0.22f, 0.48f,
                cos(a) * 1.12f, sin(a * 2f) * 0.18f, sin(a) * 1.12f,
                sin(a) * 0.26f, -cos(a) * 0.26f, specimen.mohsHardness, a, 0.22f + i * 0.05f
            )
        }
        appendGoldRing(verts, 1.24f, 0.026f, 0.05f, tiltX = 0.55f, tiltZ = 0.35f)
        appendGoldRing(verts, 1.44f, 0.022f, 0.05f, tiltX = 1.18f, tiltZ = -0.45f)
        appendGoldRing(verts, 1.62f, 0.018f, 0.05f, tiltX = 1.52f, tiltZ = 0.12f)
        random.nextFloat() // consume deterministic seed parity
    }

    private fun appendGoldRing(
        out: MutableList<Float>,
        radius: Float,
        thickness: Float,
        centerY: Float,
        tiltX: Float,
        tiltZ: Float,
        segments: Int = 36
    ) {
        val tau = 2f * PI.toFloat()
        val sides = 6
        fun ringPt(theta: Float, phi: Float): FloatArray {
            val cr = radius + cos(phi) * thickness
            val lx = cos(theta) * cr
            val ly = sin(phi) * thickness
            val lz = sin(theta) * cr
            return transformPoint(lx, ly, lz, tiltX, tiltZ, 0f, centerY, 0f)
        }
        for (i in 0 until segments) {
            val t0 = tau * i / segments
            val t1 = tau * (i + 1) / segments
            for (j in 0 until sides) {
                val p0 = tau * j / sides
                val p1 = tau * (j + 1) / sides
                val a = ringPt(t0, p0)
                val b = ringPt(t1, p0)
                val c = ringPt(t1, p1)
                val d = ringPt(t0, p1)
                emitTriangle(out, a, b, c, -3f)
                emitTriangle(out, a, c, d, -3f)
            }
        }
    }

    private fun appendBasaltPlinth(
        verts: MutableList<Float>,
        random: kotlin.random.Random,
        miniature: Boolean,
        tau: Float
    ) {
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
            emitTriangle(verts, floatArrayOf(0f, -0.56f, 0f), rings.first()[k], rings.first()[i], -1f)
            for (j in 1 until rings.size) {
                val a = rings[j - 1]
                val b = rings[j]
                emitTriangle(verts, a[i], a[k], b[i], -1f)
                emitTriangle(verts, b[i], a[k], b[k], -1f)
            }
            emitTriangle(verts, floatArrayOf(0f, -1.18f, 0f), rings.last()[i], rings.last()[k], -1f)
        }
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
