package com.example.gl

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.ChamberBackdrop
import com.example.domain.CrystalShard
import com.example.domain.PhonolithSpecimen
import com.example.domain.StudioTool
import com.example.domain.TiltVector
import com.example.domain.Vec2
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Full-screen Hardware-Accelerated OpenGL ES 2.0 Celestial Observatory & 3D Crystal Engine.
 * Renders volumetric nebula/starfield skybox, solid 3D faceted drusa crystals with Fresnel,
 * softbox reflections, stratified inclusions, Chladni wave displacement, harmonic orbital rings,
 * rocket-plasma spark bursts, lightning arcs between shards, and live PNG capture.
 */
class CelestialCrystalView(
    context: Context,
    private val onStrike: (Vec2) -> Unit,
    private val onDoubleTapDetonate: () -> Unit,
    private val onBowMove: (Vec2, Float) -> Unit,
    private val onBowEnd: () -> Unit,
    private val onCleaveStart: (Vec2) -> Unit,
    private val onCleaveMove: (Vec2) -> Unit,
    private val onCleaveEnd: () -> Unit,
    private val onFpsUpdate: (Int) -> Unit
) : GLSurfaceView(context) {

    val renderer = CelestialRenderer(onFpsUpdate)

    private var dragged: String? = null
    private var activeTool: StudioTool = StudioTool.STRIKE
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var lastDownTime = 0L
    private var lastTapUpTime = 0L
    private var accumulatedMove = 0f
    private var pinchStartDist = 0f
    private var startZoom = 4.6f
    private var primaryColorRgb = floatArrayOf(0.17f, 0.90f, 0.77f)
    private var palette: Pair<Long, Long>? = null
    private var secondaryColorRgb = floatArrayOf(0.96f, 0.69f, 0.25f)

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun updateSceneState(
        specimen: PhonolithSpecimen,
        shards: List<CrystalShard>,
        tool: StudioTool,
        backdrop: ChamberBackdrop,
        tomography: Boolean,
        modeEnergies: List<Float>,
        tilt: TiltVector,
        annealFlash: Float,
        heatGlow: Float = 0f
    ) {
        activeTool = tool
        if (palette?.first != specimen.primaryAccentArgb || palette?.second != specimen.secondaryAccentArgb) {
            palette = specimen.primaryAccentArgb to specimen.secondaryAccentArgb
            primaryColorRgb = argbToRgb(specimen.primaryAccentArgb)
            secondaryColorRgb = argbToRgb(specimen.secondaryAccentArgb)
        }
        renderer.pushState(
            specimen = specimen,
            shards = shards,
            backdropMode = backdrop.shaderIndex.toFloat(),
            tomography = tomography,
            energy = (modeEnergies.sum() / 3.2f).coerceIn(0f, 1.4f),
            tilt = tilt,
            annealFlash = annealFlash,
            heatGlow = heatGlow,
            primary = primaryColorRgb,
            secondary = secondaryColorRgb
        )
    }

    fun triggerDetonationBurst() {
        renderer.queueBurst(0f, 0f, 0f, primaryColorRgb, secondaryColorRgb, count = 135, speed = 4.4f, size = 0.48f)
        renderer.triggerFlash(1.0f)
        renderer.triggerHitStop(32L)
    }

    fun triggerFractureBurst(midPoint: Vec2) {
        renderer.queueBurst(midPoint.x * 1.1f, -midPoint.y * 1.1f, 0.2f, secondaryColorRgb, floatArrayOf(1f, 0.65f, 0.2f), count = 95, speed = 3.6f, size = 0.40f)
        renderer.triggerFlash(0.75f)
        renderer.triggerHitStop(36L)
    }

    fun requestSnapshot(onReady: (Bitmap?) -> Unit) {
        renderer.requestSnapshot(onReady)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.coerceAtLeast(1).toFloat()
        val h = height.coerceAtLeast(1).toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f
        val radius = minOf(w, h) * 0.42f

        fun toNorm(x: Float, y: Float): Vec2 = Vec2(
            x = ((x - cx) / radius).coerceIn(-1.4f, 1.4f),
            y = ((y - cy) / radius).coerceIn(-1.4f, 1.4f)
        )

        // Two-finger pinch zoom always works in any mode
        if (event.pointerCount >= 2) {
            renderer.clearCleaveLine()
            dragged = null
            val dx = event.getX(0) - event.getX(1)
            val dy = event.getY(0) - event.getY(1)
            val dist = hypot(dx, dy)
            if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN || pinchStartDist <= 1f) {
                pinchStartDist = dist
                startZoom = renderer.cameraDistance
            } else {
                val scale = (pinchStartDist / dist.coerceAtLeast(1f))
                renderer.cameraDistance = (startZoom * scale).coerceIn(2.6f, 7.2f)
            }
            return true
        }

        if (pinchStartDist > 0f && event.actionMasked == MotionEvent.ACTION_MOVE) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                pinchStartDist = 0f
                lastTouchX = event.x
                lastTouchY = event.y
                lastDownTime = event.eventTime
                accumulatedMove = 0f

                val norm = toNorm(event.x, event.y)
                dragged = if (activeTool == StudioTool.STRIKE && renderer.scene.frame.size>1)
                    renderer.scene.hit(norm) else null
                when (activeTool) {
                    StudioTool.STRIKE -> {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapUpTime < 280L) {
                            onDoubleTapDetonate()
                            triggerDetonationBurst()
                            lastTapUpTime = 0L
                        } else {
                            onStrike(norm)
                            renderer.queueBurst(norm.x * 0.9f, -norm.y * 0.9f, 0.35f, primaryColorRgb, secondaryColorRgb, count = 42, speed = 2.8f, size = 0.36f)
                        }
                    }
                    StudioTool.BOW -> {
                        onBowMove(norm, 0.45f)
                        renderer.queueTrail(norm.x * 0.9f, -norm.y * 0.9f, 0.3f, primaryColorRgb)
                    }
                    StudioTool.CLEAVE -> {
                        onCleaveStart(norm)
                        renderer.setCleaveLine(norm, norm)
                    }
                    StudioTool.ORBIT -> Unit
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                dragged?.let {
                    renderer.scene.move(it, dx/radius, dy/radius)
                    lastTouchX = event.x
                    lastTouchY = event.y
                    return true
                }
                val step = hypot(dx, dy)
                accumulatedMove += step
                val norm = toNorm(event.x, event.y)

                when (activeTool) {
                    StudioTool.ORBIT -> {
                        queueEvent { renderer.addOrbitImpulse(dx * 1.8f, dy * 1.5f) }
                    }
                    StudioTool.STRIKE -> {
                        // Gentle drag orbits crystal slightly while glissando striking
                        queueEvent { renderer.addOrbitImpulse(dx, dy * 0.75f) }
                        if (accumulatedMove > radius * 0.32f) {
                            accumulatedMove = 0f
                            onStrike(norm)
                            renderer.queueBurst(norm.x * 0.9f, -norm.y * 0.9f, 0.35f, primaryColorRgb, secondaryColorRgb, count = 24, speed = 2.1f, size = 0.28f)
                        }
                    }
                    StudioTool.BOW -> {
                        val speed = (step / 28f).coerceIn(0.22f, 1.0f)
                        onBowMove(norm, speed)
                        renderer.queueTrail(norm.x * 0.95f, -norm.y * 0.95f, 0.32f, secondaryColorRgb)
                    }
                    StudioTool.CLEAVE -> {
                        onCleaveMove(norm)
                        renderer.updateCleaveEnd(norm)
                        renderer.queueTrail(norm.x * 1.0f, -norm.y * 1.0f, 0.45f, floatArrayOf(1f, 0.85f, 0.45f))
                    }
                }
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (pinchStartDist == 0f && activeTool == StudioTool.STRIKE && event.eventTime - lastDownTime < 220L) {
                    lastTapUpTime = SystemClock.uptimeMillis()
                }
                if (activeTool == StudioTool.BOW) onBowEnd()
                if (activeTool == StudioTool.CLEAVE) {
                    if (event.actionMasked == MotionEvent.ACTION_UP && pinchStartDist == 0f && renderer.getCleaveMidpoint()!=null) {
                        onCleaveMove(toNorm(event.x,event.y))
                        onCleaveEnd()
                    }
                    renderer.clearCleaveLine()

                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun argbToRgb(argb: Long): FloatArray = floatArrayOf(
        ((argb ushr 16) and 0xFF).toFloat() / 255f,
        ((argb ushr 8) and 0xFF).toFloat() / 255f,
        (argb and 0xFF).toFloat() / 255f
    )
}

class CelestialRenderer(
    private val onFpsUpdate: (Int) -> Unit
) : GLSurfaceView.Renderer {

    private var nebulaProg = 0
    private var crystalProg = 0
    private var particleProg = 0
    private var lineProg = 0

    private lateinit var quadBuffer: FloatBuffer
    private lateinit var ringBuffer: FloatBuffer
    private var ringVertexCount = 0
    private lateinit var dynamicLineBuffer: FloatBuffer

    private val particlePool = ParticleSystemPool(540)
    private var birthTime = 0f
    private var currentSpecimenId = ""
    @Volatile private var pendingSpecimen: PhonolithSpecimen? = null
    private var crystalMesh: CrystalMeshData? = null
    @Volatile private var pendingShards = emptyList<CrystalShard>()
    @Volatile var scene = CutScene()
    private var fragments = emptyList<CrystalShard>()
    private val displacement = mutableMapOf<String, Vec2>()
    private val touchProjection = FloatArray(16)

    // Camera & matrices (reused every frame for zero GC allocation)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)

    @Volatile var cameraDistance = 3.85f
    private var yaw = 0f
    private var pitch = 9f
    @Volatile var breath = 0f
    private var yawVel = 5f
    private var pitchVel = 0f

    // Scene state pushed from Compose
    @Volatile private var backdropMode = 0f
    @Volatile private var tomography = 1f
    @Volatile private var audioEnergy = 0f
    @Volatile private var tiltX = 0.25f
    @Volatile private var tiltY = -0.35f
    @Volatile private var tiltZ = 0.85f
    @Volatile private var annealFlash = 0f
    @Volatile private var heatGlow = 0f
    @Volatile private var mohsHardness = 7f
    @Volatile private var chladniM = 2f
    @Volatile private var chladniN = 3f
    private val primaryColor = floatArrayOf(0.17f, 0.90f, 0.77f)
    private val secondaryColor = floatArrayOf(0.96f, 0.69f, 0.25f)

    // Queued GPU bursts & events
    private data class BurstCmd(
        val x: Float, val y: Float, val z: Float,
        val r: Float, val g: Float, val b: Float,
        val count: Int, val speed: Float, val size: Float, val isTrail: Boolean
    )
    private val burstQueue = ConcurrentLinkedQueue<BurstCmd>()
    @Volatile private var flashEnergy = 0f
    @Volatile private var hitStopUntilMs = 0L

    // Cleave laser preview
    @Volatile private var cleaveStart: Vec2? = null
    @Volatile private var cleaveEnd: Vec2? = null

    // Snapshot callback
    @Volatile private var snapshotCallback: ((Bitmap?) -> Unit)? = null

    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var pixelRatio = 2f
    private var startTimeMs = SystemClock.uptimeMillis()
    private var lastFrameMs = startTimeMs
    private var fpsAccumFrames = 0
    private var fpsLastReportMs = startTimeMs
    private var simTimeSec = 0f

    fun pushState(
        specimen: PhonolithSpecimen,
        shards: List<CrystalShard>,
        backdropMode: Float,
        tomography: Boolean,
        energy: Float,
        tilt: TiltVector,
        annealFlash: Float,
        heatGlow: Float,
        primary: FloatArray,
        secondary: FloatArray
    ) {
        pendingSpecimen = specimen
        pendingShards = shards
        this.backdropMode = backdropMode
        this.tomography = if (tomography) 1f else 0f
        this.audioEnergy = energy
        this.tiltX = tilt.x
        this.tiltY = tilt.y
        this.tiltZ = tilt.z
        this.annealFlash = annealFlash
        this.heatGlow = heatGlow
        this.mohsHardness = specimen.mohsHardness
        val mode = specimen.acousticModes.firstOrNull()
        this.chladniM = (mode?.chladniM ?: 2).toFloat()
        this.chladniN = (mode?.chladniN ?: 3).toFloat()
        primaryColor[0] = primary[0]; primaryColor[1] = primary[1]; primaryColor[2] = primary[2]
        secondaryColor[0] = secondary[0]; secondaryColor[1] = secondary[1]; secondaryColor[2] = secondary[2]
    }

    fun addOrbitImpulse(dx: Float, dy: Float) {
        yawVel = (yawVel * 0.35f + dx * 2.4f).coerceIn(-220f, 220f)
        pitchVel = (pitchVel * 0.35f + dy * 1.6f).coerceIn(-120f, 120f)
    }

    fun queueBurst(
        x: Float, y: Float, z: Float,
        c1: FloatArray, c2: FloatArray,
        count: Int, speed: Float, size: Float
    ) {
        burstQueue.add(BurstCmd(x, y, z, c1[0], c1[1], c1[2], count / 2, speed, size, false))
        burstQueue.add(BurstCmd(x, y, z, c2[0], c2[1], c2[2], count / 2, speed * 0.85f, size * 0.85f, false))
    }

    fun queueTrail(x: Float, y: Float, z: Float, c: FloatArray) {
        burstQueue.add(BurstCmd(x, y, z, c[0], c[1], c[2], 7, 1.2f, 0.28f, true))
    }

    fun triggerFlash(level: Float) {
        flashEnergy = level.coerceIn(0f, 1.4f)
    }

    fun triggerHitStop(durationMs: Long) {
        hitStopUntilMs = SystemClock.uptimeMillis() + durationMs
    }

    fun setCleaveLine(start: Vec2, end: Vec2) {
        cleaveStart = start
        cleaveEnd = end
    }

    fun updateCleaveEnd(end: Vec2) {
        cleaveEnd = end
    }

    fun getCleaveMidpoint(): Vec2? {
        val s = cleaveStart ?: return null
        val e = cleaveEnd ?: return null
        return Vec2((s.x + e.x) * 0.5f, (s.y + e.y) * 0.5f)
    }

    fun clearCleaveLine() {
        cleaveStart = null
        cleaveEnd = null
    }

    fun requestSnapshot(onReady: (Bitmap?) -> Unit) {
        snapshotCallback = onReady
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.01f, 0.015f, 0.03f, 1f)
        nebulaProg = CelestialShaders.buildProgram(CelestialShaders.NEBULA_VERT, CelestialShaders.NEBULA_FRAG)
        crystalProg = CelestialShaders.buildProgram(CelestialShaders.CRYSTAL_VERT, CelestialShaders.CRYSTAL_FRAG)
        particleProg = CelestialShaders.buildProgram(CelestialShaders.PARTICLE_VERT, CelestialShaders.PARTICLE_FRAG)
        lineProg = CelestialShaders.buildProgram(CelestialShaders.LINE_VERT, CelestialShaders.LINE_FRAG)

        val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        quadBuffer = ByteBuffer.allocateDirect(quad.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(quad)
        quadBuffer.position(0)

        // Build 3-axis harmonic orbital ring geometry (84 segments per ring)
        val segs = 72
        val ringVerts = ArrayList<Float>((segs + 1) * 3)
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * (2f * PI.toFloat())
            ringVerts.add(cos(a))
            ringVerts.add(0f)
            ringVerts.add(sin(a))
        }
        ringVertexCount = segs + 1
        val rf = ringVerts.toFloatArray()
        ringBuffer = ByteBuffer.allocateDirect(rf.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(rf)
        ringBuffer.position(0)

        dynamicLineBuffer = ByteBuffer.allocateDirect(64 * 7 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        startTimeMs = SystemClock.uptimeMillis()
        lastFrameMs = startTimeMs
        fpsLastReportMs = startTimeMs
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        pixelRatio = (surfaceWidth / 420f).coerceIn(1.2f, 3.5f)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
        val extent = 0.2122f / minOf(1f, aspect)
        // The finger and sliced polygons share a screen-space radius of 42% of the short side.
        val ry = 0.5f / (0.42f * minOf(aspect, 1f))
        Matrix.orthoM(touchProjection, 0, -ry * aspect, ry * aspect, -ry, ry, -4f, 4f)
        Matrix.frustumM(projMatrix, 0, -extent * aspect, extent * aspect, -extent, extent, 0.5f, 40f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.uptimeMillis()
        val rawDt = ((now - lastFrameMs) / 1000f).coerceIn(0.004f, 0.05f)
        lastFrameMs = now
        val dt = if (now < hitStopUntilMs) rawDt * 0.14f else rawDt
        simTimeSec += dt

        // Report FPS every ~500ms
        fpsAccumFrames++
        if (now - fpsLastReportMs >= 500L) {
            val fps = ((fpsAccumFrames * 1000f) / (now - fpsLastReportMs)).toInt().coerceIn(1, 120)
            fpsAccumFrames = 0
            fpsLastReportMs = now
            onFpsUpdate(fps)
        }

        // Swap in new crystal mesh if specimen changed
        val nextSpec = pendingSpecimen
        if (nextSpec != null && nextSpec.id != currentSpecimenId) {
            birthTime = simTimeSec
            currentSpecimenId = nextSpec.id
            crystalMesh = CrystalMeshBuilder.buildSpecimenMesh(nextSpec)
            particlePool.emitBurst(0f, 0f, 0f, primaryColor[0], primaryColor[1], primaryColor[2], 70, 3.2f, 0.36f)
        }

        val pieces = pendingShards
        if (pieces.size > fragments.size && fragments.isNotEmpty()) {
            particlePool.emitBurst(0f,0f,0f,primaryColor[0],primaryColor[1],primaryColor[2],80,2.4f,0.36f)
        }
        if (pieces.size <= 1) displacement.clear()
        fragments = pieces

        // Drain queued rocket/impact particle bursts
        var cmd = burstQueue.poll()
        while (cmd != null) {
            if (cmd.isTrail) {
                particlePool.emitRocketTrail(cmd.x, cmd.y, cmd.z, cmd.r, cmd.g, cmd.b, cmd.count)
            } else {
                particlePool.emitBurst(cmd.x, cmd.y, cmd.z, cmd.r, cmd.g, cmd.b, cmd.count, cmd.speed, cmd.size)
            }
            cmd = burstQueue.poll()
        }

        // Orbit physics with gentle auto-drift
        if (cleaveStart == null && fragments.size <= 1 && !scene.reduced) yaw += yawVel * dt
        pitch = (pitch + pitchVel * dt).coerceIn(-45f, 45f)
        yawVel = yawVel * 0.94f + 4f * 0.06f
        pitchVel *= 0.90f
        flashEnergy = if (flashEnergy > 0.01f) flashEnergy * 0.89f else 0f

        particlePool.update(dt, audioEnergy, simTimeSec)

        // Camera & VP matrix
        val camY = sin(simTimeSec * 0.35f) * 0.12f - tiltY * 0.45f
        val camX = tiltX * 0.55f
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, cameraDistance, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Deep-Space Celestial Nebula + Parallax Starfield + Meteors
        drawNebulaBackground()

        // 2. Orbital Harmonic Rings (additive glowing paths)
        drawHarmonicRings()

        // 3. Solid 3D Photorealistic Crystal or Cleaved Shards
        drawCrystals(camX, camY, cameraDistance)

        // 4. Lightning Arcs connecting cleaved shards + Cleave Laser Blade
        drawDynamicLines()

        // 5. Rocket Plasma Sparks, Trails & Orbiting 3D Chladni Dust
        drawParticles()

        // PNG snapshot at the viewport resolution
        val cb = snapshotCallback
        if (cb != null) {
            snapshotCallback = null
            cb(captureFrameBitmap())
        }
    }

    private fun drawNebulaBackground() {
        if (nebulaProg == 0) return
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(nebulaProg)

        val posLoc = GLES20.glGetAttribLocation(nebulaProg, "aPosition")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, quadBuffer)

        GLES20.glUniform1f(GLES20.glGetUniformLocation(nebulaProg, "uTime"), simTimeSec)
        GLES20.glUniform2f(GLES20.glGetUniformLocation(nebulaProg, "uResolution"), surfaceWidth.toFloat(), surfaceHeight.toFloat())
        GLES20.glUniform2f(GLES20.glGetUniformLocation(nebulaProg, "uTilt"), tiltX, tiltY)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(nebulaProg, "uPrimaryColor"), 1, primaryColor, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(nebulaProg, "uSecondaryColor"), 1, secondaryColor, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(nebulaProg, "uEnergy"), audioEnergy + breath * 0.3f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(nebulaProg, "uBackdropMode"), backdropMode)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(nebulaProg, "uFlash"), maxOf(flashEnergy, annealFlash))

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
    }

    private fun drawCrystals(camX: Float, camY: Float, camZ: Float) {
        if (crystalProg == 0) return
        val heroMesh = crystalMesh ?: return

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(crystalProg)

        val posLoc = GLES20.glGetAttribLocation(crystalProg, "aPosition")
        val normLoc = GLES20.glGetAttribLocation(crystalProg, "aNormal")
        val baryLoc = GLES20.glGetAttribLocation(crystalProg, "aBarycentric")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(normLoc)
        GLES20.glEnableVertexAttribArray(baryLoc)

        GLES20.glUniform3f(GLES20.glGetUniformLocation(crystalProg, "uCameraPos"), camX, camY, camZ)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(crystalProg, "uLightDir"), tiltX * 1.4f + 0.35f, -tiltY * 1.2f + 0.65f, tiltZ)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(crystalProg, "uPrimaryColor"), 1, primaryColor, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(crystalProg, "uSecondaryColor"), 1, secondaryColor, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uTime"), simTimeSec)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uEnergy"), audioEnergy + breath * 0.3f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uMohs"), mohsHardness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uOpacity"), 0.97f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uTomography"), tomography)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uHeatGlow"), heatGlow + breath * 0.34f + annealFlash * 0.5f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uChladniM"), chladniM)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uChladniN"), chladniN)

        GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg, "uBirth"), simTimeSec - birthTime)
        val growth = GLES20.glGetAttribLocation(crystalProg, "aGrowth")
        GLES20.glEnableVertexAttribArray(growth)
        val g=pendingSpecimen?.genes
        if(g!=null && g.size==11) {
            GLES20.glUniform4f(GLES20.glGetUniformLocation(crystalProg,"uPalm"),g[6]/255f,g[7]/255f,g[8]/255f,g[9]/255f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(crystalProg,"uOpacity"),0.84f+0.14f*sin(g[10]*PI/255).toFloat())
        } else GLES20.glUniform4f(GLES20.glGetUniformLocation(crystalProg,"uPalm"),0f,0f,0f,0f)
        val bobY = sin(simTimeSec * 1.6f) * 0.035f
        val frame = ArrayList<Projection>(fragments.size)
        val rx = 0.84f * minOf(surfaceHeight,surfaceWidth) / surfaceWidth
        val ry = 0.84f * minOf(surfaceHeight,surfaceWidth) / surfaceHeight
        for (piece in fragments) {
            val mesh = piece.solid ?: heroMesh
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, if (scene.reduced) 0f else bobY, 0f)
            Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            val pulseScale = 1f + audioEnergy * 0.032f + breath * 0.075f
            Matrix.scaleM(modelMatrix, 0, pulseScale, pulseScale, pulseScale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            if (piece.solid != null) {
                val last=displacement[piece.id] ?: displacement[piece.id.substringBeforeLast('.')] ?: Vec2(0f,0f)
                val k=if (scene.reduced) 1f else 0.16f
                val at=Vec2(last.x+(piece.offsetX-last.x)*k,last.y+(piece.offsetY-last.y)*k)
                displacement[piece.id]=at
                for(i in 0..12 step 4) {
                    mvpMatrix[i]+=at.x*rx*mvpMatrix[i+3]
                    mvpMatrix[i+1]-=at.y*ry*mvpMatrix[i+3]
                }
            }
            drawSingleMesh(mesh, posLoc, normLoc, baryLoc)
            val touch=mvpMatrix.copyOf()
            for(i in 0..12 step 4) {
                touch[i]/=rx
                touch[i+1]/=-ry
            }
            frame.add(Projection(piece.id,mesh,touch))
        }
        scene.frame=frame

        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(normLoc)
        GLES20.glDisableVertexAttribArray(growth)
        GLES20.glDisableVertexAttribArray(baryLoc)
    }

    private fun drawSingleMesh(mesh: CrystalMeshData, posLoc: Int, normLoc: Int, baryLoc: Int) {
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(crystalProg, "uModelMatrix"), 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(crystalProg, "uMvpMatrix"), 1, false, mvpMatrix, 0)

        mesh.vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, CrystalMeshBuilder.STRIDE_BYTES, mesh.vertexBuffer)
        mesh.vertexBuffer.position(3)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, CrystalMeshBuilder.STRIDE_BYTES, mesh.vertexBuffer)
        mesh.vertexBuffer.position(6)
        GLES20.glVertexAttribPointer(baryLoc, 3, GLES20.GL_FLOAT, false, CrystalMeshBuilder.STRIDE_BYTES, mesh.vertexBuffer)

        mesh.vertexBuffer.position(9)
        GLES20.glVertexAttribPointer(GLES20.glGetAttribLocation(crystalProg, "aGrowth"), 1,
            GLES20.GL_FLOAT, false, CrystalMeshBuilder.STRIDE_BYTES, mesh.vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
    }

    private fun drawHarmonicRings() {
        if (lineProg == 0 || tomography < 0.5f) return
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUseProgram(lineProg)

        val posLoc = GLES20.glGetAttribLocation(lineProg, "aPosition")
        val colLoc = GLES20.glGetAttribLocation(lineProg, "aColor")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(colLoc)

        for (i in 0..2) {
            val scale = 1.18f + i * 0.28f + audioEnergy * 0.14f * (i + 1)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.rotateM(modelMatrix, 0, 26f * i + simTimeSec * (14f + i * 10f), 1f, 0.4f, 0.2f)
            Matrix.rotateM(modelMatrix, 0, yaw * 0.35f + i * 60f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(lineProg, "uMvpMatrix"), 1, false, mvpMatrix, 0)
            val tint = if (i % 2 == 0) primaryColor else secondaryColor
            val alpha = (0.20f + audioEnergy * 0.45f).coerceIn(0.15f, 0.72f)
            GLES20.glVertexAttrib4f(colLoc, tint[0], tint[1], tint[2], alpha)
            GLES20.glLineWidth(2.0f + audioEnergy * 2.5f)
            ringBuffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, ringBuffer)
            GLES20.glDrawArrays(GLES20.GL_LINE_STRIP, 0, ringVertexCount)
        }
        GLES20.glDisableVertexAttribArray(posLoc)
    }

    private val lineData = FloatArray(64 * 7)

    private fun drawDynamicLines() {
        if (lineProg == 0) return
        var verts = 0

        if (fragments.size > 1 && audioEnergy > 0.03f) {
            for (i in 1 until fragments.size) {
                for (j in i-1..i) {
                    val shard = fragments[j]
                    putLineVert(lineData, verts++, shard.centroid.x + shard.offsetX,
                        -shard.centroid.y - shard.offsetY, 0.8f, primaryColor[0],
                        primaryColor[1], primaryColor[2], audioEnergy.coerceAtMost(0.7f))
                }
            }
        }

        // Laser cleavage blade drawn along finger path
        val cs = cleaveStart
        val ce = cleaveEnd
        if (cs != null && ce != null && verts + 2 <= 64) {
            putLineVert(lineData, verts++, cs.x, -cs.y, 1.35f, 1f, 0.92f, 0.55f, 0.95f)
            putLineVert(lineData, verts++, ce.x, -ce.y, 1.35f, 1f, 0.35f, 0.25f, 0.95f)
        }

        if (verts == 0) return
        dynamicLineBuffer.position(0)
        dynamicLineBuffer.put(lineData, 0, verts * 7)
        dynamicLineBuffer.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUseProgram(lineProg)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(lineProg, "uMvpMatrix"), 1, false, touchProjection, 0)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glLineWidth(4.0f)

        val posLoc = GLES20.glGetAttribLocation(lineProg, "aPosition")
        val colLoc = GLES20.glGetAttribLocation(lineProg, "aColor")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(colLoc)

        dynamicLineBuffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 28, dynamicLineBuffer)
        dynamicLineBuffer.position(3)
        GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, 28, dynamicLineBuffer)

        GLES20.glDrawArrays(GLES20.GL_LINES, 0, verts)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(colLoc)
    }

    private fun putLineVert(arr: FloatArray, idx: Int, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        val base = idx * 7
        arr[base] = x; arr[base + 1] = y; arr[base + 2] = z
        arr[base + 3] = r; arr[base + 4] = g; arr[base + 5] = b; arr[base + 6] = a
    }

    private fun drawParticles() {
        if (particleProg == 0 || particlePool.activeCount == 0) return
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUseProgram(particleProg)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(particleProg, "uMvpMatrix"), 1, false, vpMatrix, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(particleProg, "uPixelRatio"), pixelRatio)

        val posLoc = GLES20.glGetAttribLocation(particleProg, "aPosition")
        val colLoc = GLES20.glGetAttribLocation(particleProg, "aColor")
        val sizeLoc = GLES20.glGetAttribLocation(particleProg, "aSize")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(colLoc)
        GLES20.glEnableVertexAttribArray(sizeLoc)

        particlePool.vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, ParticleSystemPool.STRIDE_BYTES, particlePool.vertexBuffer)
        particlePool.vertexBuffer.position(3)
        GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, ParticleSystemPool.STRIDE_BYTES, particlePool.vertexBuffer)
        particlePool.vertexBuffer.position(7)
        GLES20.glVertexAttribPointer(sizeLoc, 1, GLES20.GL_FLOAT, false, ParticleSystemPool.STRIDE_BYTES, particlePool.vertexBuffer)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particlePool.activeCount)

        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(colLoc)
        GLES20.glDisableVertexAttribArray(sizeLoc)
    }

    private fun captureFrameBitmap(): Bitmap? {
        return try {
            val buf = IntBuffer.allocate(surfaceWidth * surfaceHeight)
            GLES20.glReadPixels(0, 0, surfaceWidth, surfaceHeight, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
            val raw = buf.array()
            val flipped = IntArray(raw.size)
            for (y in 0 until surfaceHeight) {
                val srcRow = y * surfaceWidth
                val dstRow = (surfaceHeight - 1 - y) * surfaceWidth
                for (x in 0 until surfaceWidth) {
                    val p = raw[srcRow + x]
                    // Convert GL RGBA to Android ARGB
                    val r = p and 0xFF
                    val g = (p ushr 8) and 0xFF
                    val b = (p ushr 16) and 0xFF
                    val a = (p ushr 24) and 0xFF
                    flipped[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            Bitmap.createBitmap(flipped, surfaceWidth, surfaceHeight, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) {
            null
        }
    }
}

@Composable
fun CelestialCrystalViewport(
    scene: CutScene,
    specimen: PhonolithSpecimen,
    shards: List<CrystalShard>,
    activeTool: StudioTool,
    backdrop: ChamberBackdrop,
    tomographyEnabled: Boolean,
    modeEnergies: List<Float>,
    tilt: TiltVector,
    annealFlash: Float,
    breath: Float,
    keepAwake: Boolean,
    snapshotRequestId: Long,
    onSnapshotCaptured: (Bitmap?) -> Unit,
    onStrike: (Vec2) -> Unit,
    onDoubleTapDetonate: () -> Unit,
    onBowMove: (Vec2, Float) -> Unit,
    onBowEnd: () -> Unit,
    onCleaveStart: (Vec2) -> Unit,
    onCleaveMove: (Vec2) -> Unit,
    onCleaveEnd: () -> Unit,
    onFpsUpdate: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember {
        CelestialCrystalView(
            context = context,
            onStrike = onStrike,
            onDoubleTapDetonate = onDoubleTapDetonate,
            onBowMove = onBowMove,
            onBowEnd = onBowEnd,
            onCleaveStart = onCleaveStart,
            onCleaveMove = onCleaveMove,
            onCleaveEnd = onCleaveEnd,
            onFpsUpdate = onFpsUpdate
        )
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    LaunchedEffect(snapshotRequestId) {
        if (snapshotRequestId > 0L) {
            glView.requestSnapshot { frame -> glView.post { onSnapshotCaptured(frame) } }
        }
    }

    AndroidView(
        factory = { glView },
        update = { view ->
            view.renderer.scene = scene
            view.keepScreenOn = keepAwake
            view.renderer.breath = breath
            view.updateSceneState(
                specimen = specimen,
                shards = shards,
                tool = activeTool,
                backdrop = backdrop,
                tomography = tomographyEnabled,
                modeEnergies = modeEnergies,
                tilt = tilt,
                annealFlash = annealFlash
            )
        },
        modifier = modifier
    )
}
