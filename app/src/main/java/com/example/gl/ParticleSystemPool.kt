package com.example.gl

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-allocation GPU particle pool powering:
 * - Rocket-thruster incandescent plasma sparks on crystal strike
 * - Continuous exhaust ember trails during Bow mode
 * - Molten fracture debris on Cleave
 * - Orbiting 3D Chladni resonant dust around the crystal
 * - Full detonation nova bursts
 */
class ParticleSystemPool(val maxParticles: Int = 520) {

    // Interleaved GPU layout: [px, py, pz, r, g, b, a, size] = 8 floats
    companion object {
        const val FLOATS_PER_PARTICLE = 8
        const val STRIDE_BYTES = FLOATS_PER_PARTICLE * 4
    }

    private val px = FloatArray(maxParticles)
    private val py = FloatArray(maxParticles)
    private val pz = FloatArray(maxParticles)
    private val vx = FloatArray(maxParticles)
    private val vy = FloatArray(maxParticles)
    private val vz = FloatArray(maxParticles)
    private val r = FloatArray(maxParticles)
    private val g = FloatArray(maxParticles)
    private val b = FloatArray(maxParticles)
    private val size = FloatArray(maxParticles)
    private val life = FloatArray(maxParticles)
    private val maxLife = FloatArray(maxParticles)
    private val drag = FloatArray(maxParticles)
    private val gravity = FloatArray(maxParticles)
    private val isDust = BooleanArray(maxParticles)

    private var cursor = 0
    private val gpuArray = FloatArray(maxParticles * FLOATS_PER_PARTICLE)
    val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(gpuArray.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    var activeCount = 0
        private set

    init {
        // Seed permanent orbiting 3D cosmic dust + Chladni glitter
        for (i in 0 until 90) {
            val angle = Random.nextFloat() * 2f * PI.toFloat()
            val rad = 0.85f + Random.nextFloat() * 1.95f
            val h = (Random.nextFloat() - 0.5f) * 2.8f
            px[i] = cos(angle) * rad
            py[i] = h
            pz[i] = sin(angle) * rad
            vx[i] = -sin(angle) * (0.12f + Random.nextFloat() * 0.14f)
            vy[i] = (Random.nextFloat() - 0.5f) * 0.08f
            vz[i] = cos(angle) * (0.12f + Random.nextFloat() * 0.14f)
            r[i] = if (i % 3 == 0) 0.98f else 0.35f
            g[i] = if (i % 3 == 0) 0.78f else 0.92f
            b[i] = 1.0f
            size[i] = 0.12f + Random.nextFloat() * 0.16f
            life[i] = 999f
            maxLife[i] = 999f
            isDust[i] = true
        }
        cursor = 90
    }

    fun emitBurst(
        ox: Float,
        oy: Float,
        oz: Float,
        cr: Float,
        cg: Float,
        cb: Float,
        count: Int,
        speed: Float = 2.6f,
        particleSize: Float = 0.34f,
        lifeSec: Float = 0.85f,
        gravityVal: Float = -1.2f
    ) {
        for (n in 0 until count) {
            val i = nextSlot()
            val theta = Random.nextFloat() * 2f * PI.toFloat()
            val phi = (Random.nextFloat() - 0.5f) * PI.toFloat()
            val spd = speed * (0.35f + Random.nextFloat() * 0.95f)
            px[i] = ox
            py[i] = oy
            pz[i] = oz
            vx[i] = cos(theta) * cos(phi) * spd
            vy[i] = sin(phi) * spd
            vz[i] = sin(theta) * cos(phi) * spd
            val hotMix = Random.nextFloat() * 0.45f
            r[i] = (cr + (1f - cr) * hotMix).coerceIn(0f, 1f)
            g[i] = (cg + (1f - cg) * hotMix).coerceIn(0f, 1f)
            b[i] = (cb + (1f - cb) * hotMix).coerceIn(0f, 1f)
            size[i] = particleSize * (0.65f + Random.nextFloat() * 0.85f)
            life[i] = lifeSec * (0.55f + Random.nextFloat() * 0.7f)
            maxLife[i] = life[i]
            drag[i] = 0.955f
            gravity[i] = gravityVal
            isDust[i] = false
        }
    }

    fun emitRocketTrail(
        ox: Float,
        oy: Float,
        oz: Float,
        cr: Float,
        cg: Float,
        cb: Float,
        count: Int = 8
    ) {
        for (n in 0 until count) {
            val i = nextSlot()
            px[i] = ox + (Random.nextFloat() - 0.5f) * 0.14f
            py[i] = oy + (Random.nextFloat() - 0.5f) * 0.14f
            pz[i] = oz + (Random.nextFloat() - 0.5f) * 0.14f
            vx[i] = (Random.nextFloat() - 0.5f) * 0.85f
            vy[i] = (Random.nextFloat() - 0.25f) * 1.15f
            vz[i] = (Random.nextFloat() - 0.5f) * 0.85f
            r[i] = (cr * 0.7f + 0.3f).coerceIn(0f, 1f)
            g[i] = (cg * 0.65f + 0.25f).coerceIn(0f, 1f)
            b[i] = (cb * 0.65f + 0.25f).coerceIn(0f, 1f)
            size[i] = 0.26f + Random.nextFloat() * 0.28f
            life[i] = 0.42f + Random.nextFloat() * 0.32f
            maxLife[i] = life[i]
            drag[i] = 0.93f
            gravity[i] = 0.45f
            isDust[i] = false
        }
    }

    fun update(dt: Float, audioEnergy: Float, timeSec: Float) {
        var outIdx = 0
        for (i in 0 until maxParticles) {
            if (isDust[i]) {
                // Orbit ambient dust gently, accelerating with audio resonance
                val angleStep = dt * (0.25f + audioEnergy * 1.6f)
                val c = cos(angleStep); val s = sin(angleStep)
                val nx = px[i] * c - pz[i] * s
                val nz = px[i] * s + pz[i] * c
                px[i] = nx
                pz[i] = nz
                py[i] += sin(timeSec * 0.8f + i) * dt * (0.08f + audioEnergy * 0.2f)

                val alpha = (0.28f + audioEnergy * 0.52f).coerceIn(0.2f, 0.85f)
                val base = outIdx * FLOATS_PER_PARTICLE
                gpuArray[base] = px[i]
                gpuArray[base + 1] = py[i]
                gpuArray[base + 2] = pz[i]
                gpuArray[base + 3] = r[i]
                gpuArray[base + 4] = g[i]
                gpuArray[base + 5] = b[i]
                gpuArray[base + 6] = alpha
                gpuArray[base + 7] = size[i] * (1f + audioEnergy * 0.65f)
                outIdx++
                continue
            }

            if (life[i] <= 0f) continue
            life[i] -= dt
            if (life[i] <= 0f) continue

            vx[i] *= drag[i]
            vy[i] = vy[i] * drag[i] + gravity[i] * dt
            vz[i] *= drag[i]
            px[i] += vx[i] * dt
            py[i] += vy[i] * dt
            pz[i] += vz[i] * dt

            val norm = (life[i] / maxLife[i]).coerceIn(0f, 1f)
            val base = outIdx * FLOATS_PER_PARTICLE
            gpuArray[base] = px[i]
            gpuArray[base + 1] = py[i]
            gpuArray[base + 2] = pz[i]
            gpuArray[base + 3] = r[i]
            gpuArray[base + 4] = g[i]
            gpuArray[base + 5] = b[i]
            gpuArray[base + 6] = norm * norm
            gpuArray[base + 7] = size[i] * (0.4f + norm * 0.9f)
            outIdx++
        }

        activeCount = outIdx
        vertexBuffer.position(0)
        vertexBuffer.put(gpuArray, 0, activeCount * FLOATS_PER_PARTICLE)
        vertexBuffer.position(0)
    }

    private fun nextSlot(): Int {
        val idx = cursor
        cursor++
        if (cursor >= maxParticles) cursor = 90 // preserve ambient dust slots 0..89
        return idx
    }
}
