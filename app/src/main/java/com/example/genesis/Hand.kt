package com.example.genesis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.AmethystGlow
import com.example.ui.theme.CopperGold
import com.example.ui.theme.CormorantFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.QuartzIvory
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val HAND_TAG = "PhonolithHand"

/**
 * Safely decodes any gallery/picker URI into a software ARGB_8888 Bitmap with correct EXIF rotation.
 * Reads the source once so flaky content providers never fail on multi-pass streams.
 */
fun Context.readImage(uri: Uri): Bitmap {
    val maxSide = 1400
    val raw = if (Build.VERSION.SDK_INT >= 28) {
        val source = ImageDecoder.createSource(contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val longest = max(info.size.width, info.size.height)
            if (longest > maxSide) {
                val scale = maxSide.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1)
                )
            }
        }
    } else {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("No se pudo leer la imagen seleccionada.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Formato de imagen no válido." }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            ?: error("No se pudo decodificar la imagen.")
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
            }
        }
        if (matrix.isIdentity) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    }
    return if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false)
}

/** Honest poetic-geometric descriptor derived purely from the 11 palm proportions and crease bands. */
data class PalmReading(
    val openness: Int,
    val symmetry: Int,
    val relief: Int,
    val balance: Int,
    val confidence: Int,
    val summary: String
)

data class Palm(
    val points: List<Offset>,
    val genes: List<Int>,
    val reading: PalmReading? = null,
    val surface: PalmSurface? = null
)

/** Real-time frame evaluation returned to the live scanner UI overlay. */
data class PalmFrameStatus(
    val previewPoints: List<Offset> = emptyList(), // normalized 0..1 view space
    val cue: String = "Muestra tu palma",
    val progress: Float = 0f,
    val confidence: Int = 0
)

fun computePalmReading(genes: List<Int>, confidence: Int = 88): PalmReading {
    val g = List(11) { idx -> genes.getOrElse(idx) { 128 }.coerceIn(0, 255) }
    val openness = ((g[5] / 255f) * 100f).roundToInt().coerceIn(0, 100)
    val fingerSpreadDiff = abs(g[1] - g[4]) + abs(g[2] - g[3])
    val symmetry = (100f - (fingerSpreadDiff / 510f) * 72f).roundToInt().coerceIn(24, 99)
    val relief = (((g[6] + g[7] + g[8] + g[9]) / (4f * 255f)) * 100f).roundToInt().coerceIn(0, 100)
    val upper = (g[0] + g[1] + g[2] + g[3] + g[4]) / 5f
    val lower = (g[6] + g[7] + g[8] + g[9]) / 4f
    val balance = (100f - (abs(upper - lower) / 255f) * 65f).roundToInt().coerceIn(30, 99)
    val summary = when {
        openness >= 68 && relief >= 52 -> "Palma abierta y relieve vivo · facetas luminosas y armónicos largos."
        symmetry >= 78 -> "Proporciones serenas · geometría equilibrada y resonancia estable."
        relief >= 56 -> "Pliegues profundos · vetas densas y cálida riqueza interior."
        else -> "Trazo sutil y contenido · timbre limpio y pureza mineral."
    }
    return PalmReading(
        openness = openness,
        symmetry = symmetry,
        relief = relief,
        balance = balance,
        confidence = confidence.coerceIn(0, 100),
        summary = summary
    )
}

/**
 * Compares two 11-gene palm signatures and returns an honest geometric affinity score (0–100%).
 * Useful to verify that a fresh scan corresponds to the same crystal owner without storing photos.
 */
fun computeAffinity(genesA: List<Int>, genesB: List<Int>): Int {
    if (genesA.isEmpty() || genesB.isEmpty()) return 0
    val count = min(genesA.size, genesB.size)
    var weightedDiff = 0f
    var totalWeight = 0f
    for (i in 0 until count) {
        val weight = if (i <= 5) 1.5f else 0.7f
        weightedDiff += abs(genesA[i] - genesB[i]) / 255f * weight
        totalWeight += weight
    }
    val meanDiff = if (totalWeight > 0f) weightedDiff / totalWeight else 1f
    return ((1f - meanDiff * 1.45f) * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Collects multiple clean palm captures and fuses them using trimmed-median aggregation
 * so micro-shadows or slight motion jitter cancel out cleanly.
 */
class PalmAccumulator(private val targetFrames: Int = 2) {
    private val samples = mutableListOf<Palm>()
    private var bestSurface: PalmSurface? = null
    private var lastFramePoints: List<Offset>? = null

    val count: Int get() = samples.size
    val progress: Float get() = (samples.size.toFloat() / targetFrames.toFloat()).coerceIn(0f, 1f)

    fun reset() {
        samples.clear()
        bestSurface = null
        lastFramePoints = null
    }

    /** Adds a candidate palm frame; returns true if accepted as stable, false if rejected as jitter. */
    fun add(palm: Palm): Boolean {
        val prev = lastFramePoints
        lastFramePoints = palm.points
        if (prev != null && prev.size == palm.points.size) {
            val maxShift = palm.points.indices.maxOf { (palm.points[it] - prev[it]).getDistance() }
            if (maxShift > 0.28f) { reset(); return false }
        }
        val candidate = palm.surface
        if (candidate != null && candidate.lines.sumOf { it.size } >=
            (bestSurface?.lines?.sumOf { it.size } ?: 0)) bestSurface = candidate
        samples.add(palm.copy(surface = null))
        return true
    }

    fun isReady(): Boolean = samples.size >= targetFrames

    fun fuse(): Palm? {
        if (samples.isEmpty()) return null
        val n = samples.size
        val geneCount = samples.first().genes.size
        val fusedGenes = List(geneCount) { idx ->
            val sorted = samples.map { it.genes.getOrElse(idx) { 128 } }.sorted()
            val trimmed = if (n >= 5) sorted.subList(1, n - 1) else sorted
            trimmed[trimmed.size / 2]
        }
        val ptCount = samples.first().points.size
        val fusedPoints = List(ptCount) { idx ->
            val xs = samples.map { it.points[idx].x }.sorted()
            val ys = samples.map { it.points[idx].y }.sorted()
            Offset(xs[n / 2], ys[n / 2])
        }
        val avgSpread = (0 until min(6, geneCount)).map { idx ->
            val vals = samples.map { it.genes.getOrElse(idx) { 128 } }
            (vals.maxOrNull() ?: 0) - (vals.minOrNull() ?: 0)
        }.average().toFloat()
        val confidence = (100f - avgSpread * 1.15f).roundToInt().coerceIn(58, 99)
        return Palm(fusedPoints, fusedGenes, computePalmReading(fusedGenes, confidence),
            bestSurface)
    }
}

/**
 * Creates MediaPipe HandLandmarker from the uncompressed asset, with a reliable
 * DirectByteBuffer fallback that works across split APKs and strict AssetManager OEMs.
 */
fun handModel(context: Context): HandLandmarker {
    fun build(base: BaseOptions): HandLandmarker = HandLandmarker.createFromOptions(
        context,
        HandLandmarker.HandLandmarkerOptions.builder()
            .setBaseOptions(base)
            .setRunningMode(RunningMode.IMAGE)
            .setNumHands(1)
            .setMinHandDetectionConfidence(0.35f)
            .setMinHandPresenceConfidence(0.35f)
            .setMinTrackingConfidence(0.35f)
            .build()
    )
    return try {
        build(
            BaseOptions.builder()
                .setDelegate(Delegate.CPU)
                .setModelAssetPath("hand_landmarker.task")
                .build()
        )
    } catch (e: Throwable) {
        Log.w(HAND_TAG, "Asset path load failed, trying DirectByteBuffer fallback: ${e.message}")
        val bytes = context.assets.open("hand_landmarker.task").use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buffer.put(bytes)
        buffer.rewind()
        build(
            BaseOptions.builder()
                .setDelegate(Delegate.CPU)
                .setModelAssetBuffer(buffer)
                .build()
        )
    }
}

/**
 * Evaluates framing, finger openness, and illumination-normalized creases directly on the palm region.
 * Tolerates dark backgrounds, slight edge cropping, close-ups, and soft phone focus.
 */
fun HandLandmarker.analyzeWithReason(image: Bitmap): Pair<Palm?, String> {
    val (palm, status) = analyzeDetailed(image)
    return palm to status.cue
}

private fun HandLandmarker.analyzeDetailed(image: Bitmap): Pair<Palm?, PalmFrameStatus> {
    val safeBitmap = if (image.config == Bitmap.Config.ARGB_8888) {
        image
    } else {
        image.copy(Bitmap.Config.ARGB_8888, false)
    }
    // MPImage.close recycles its backing bitmap. Keep it alive through pixel sampling.
    val input = BitmapImageBuilder(safeBitmap).build()
    val w = safeBitmap.width
    val h = safeBitmap.height

    val result = try {
        detect(input)
    } catch (e: Throwable) {
        Log.e(HAND_TAG, "MediaPipe detect failed", e)
        input.close()
        return null to PalmFrameStatus(cue = "Error al leer la imagen")
    }

    try {
        val marks = result.landmarks().firstOrNull()
            ?: return null to PalmFrameStatus(cue = "No se detectó la mano · prueba con más luz")

        val viewPts = marks.map { Offset(it.x().coerceIn(0f, 1f), it.y().coerceIn(0f, 1f)) }
        val p = marks.map { Offset(it.x() * w, it.y() * h) }

        if (p.any { it.x < 0 || it.y < 0 || it.x >= w || it.y >= h })
            return null to PalmFrameStatus(viewPts, "Incluye los dedos y la muñeca en el encuadre")
        fun length(i: Int, j: Int) = (p[i] - p[j]).getDistance()
        val width = length(5, 17)
        val minDim = min(w, h).toFloat().coerceAtLeast(1f)
        if (width < minDim * 0.07f) return null to PalmFrameStatus(viewPts, "Acerca la mano")
        if (width > minDim * 0.94f) return null to PalmFrameStatus(viewPts, "Aleja un poco la mano")
        if (length(0, 9) < width * 0.40f) return null to PalmFrameStatus(viewPts, "Endereza la palma")

        val tips = listOf(4, 8, 12, 16, 20)
        if (tips.drop(1).count { length(0, it) > length(0, it - 2) } < 2) {
            return null to PalmFrameStatus(viewPts, "Abre los dedos")
        }

        // Measure average brightness inside the palm itself (never fail on dark rooms/backgrounds)
        fun gray(pos: Offset): Float {
            val c = safeBitmap.getPixel(pos.x.toInt().coerceIn(0, w - 1), pos.y.toInt().coerceIn(0, h - 1))
            return ((c shr 16 and 255) + 2 * (c shr 8 and 255) + (c and 255)) / 4f
        }

        val across = p[17] - p[5]
        val up = p[9] - p[0]
        var palmLumSum = 0f
        var palmLumCount = 0
        repeat(8) { x ->
            repeat(8) { y ->
                val pos = p[0] + up * (0.28f + y * 0.08f) + across * ((x - 4) * 0.10f)
                palmLumSum += gray(pos)
                palmLumCount++
            }
        }
        val palmLum = if (palmLumCount > 0) palmLumSum / palmLumCount else 128f
        if (palmLum < 10f) return null to PalmFrameStatus(viewPts, "Más luz sobre la palma")

        fun quant(f: Float) = (255f * f).roundToInt().coerceIn(0, 255)
        val genes = tips.map { tip ->
            quant((length(tip, tip - 1) + length(tip - 1, tip - 2) + length(tip - 2, tip - 3)) / (width * 1.55f))
        }.toMutableList()
        genes += quant(length(4, 20) / (width * 3f))

        if (width < 90f) return null to PalmFrameStatus(viewPts, "Acerca la palma para ver los pliegues")
        val surface = palmSurface(safeBitmap,p)
            ?: return null to PalmFrameStatus(viewPts,"Incluye la muñeca y toda la palma")
        genes += surface.bands

        val mid = (p[0] + p[9]) * 0.5f
        val span = p.maxOf { (it - mid).getDistance() }.coerceAtLeast(1f)
        val relPoints = p.map { (it - mid) / span }
        val conf = (surface.detail * 2200).roundToInt().coerceIn(0, 100)
        val reading = computePalmReading(genes, conf)
        return Palm(relPoints, genes, reading, surface) to PalmFrameStatus(viewPts, "Palma detectada", 0f, reading.confidence)
    } finally {
        input.close()
    }
}

/** Public single-image analyzer kept backward-compatible for gallery imports. */
fun HandLandmarker.analyze(image: Bitmap): Palm? = analyzeDetailed(image).first

private fun ImageProxy.toRotatedBitmap(mirrorX: Boolean): Bitmap? = runCatching {
    val raw = toBitmap()
    val rot = imageInfo.rotationDegrees.toFloat()
    if (rot == 0f && !mirrorX) {
        return if (raw.config == Bitmap.Config.ARGB_8888) raw else raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
    }
    val m = Matrix().apply {
        postRotate(rot)
        if (mirrorX) postScale(-1f, 1f)
    }
    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    if (rotated !== raw) raw.recycle()
    if (rotated.config == Bitmap.Config.ARGB_8888) rotated else rotated.copy(Bitmap.Config.ARGB_8888, false).also { rotated.recycle() }
}.onFailure {
    Log.w(HAND_TAG, "ImageProxy bitmap conversion failed: ${it.message}")
}.getOrNull()

internal class ScanWindow {
    private var start = -1L
    private var last = -1L
    private var anchor = Offset.Zero
    fun reset() { start = -1L }
    fun restartNeeded(now: Long, points: List<Offset>): Boolean {
        val center = (points[0]+points[9])*.5f
        val restart = start < 0 || now-last > 900L || (center-anchor).getDistance() > .105f
        if (restart) {
            start = now
            anchor = center
        }
        last = now
        return restart
    }
    fun progress(now: Long, samples: Int): Float = if (start < 0) 0f else
        minOf(1f, (now-start)/3200f, samples/7f)
}

@Composable
fun Scanner(
    front: Boolean,
    modifier: Modifier,
    onPalm: (Palm) -> Unit,
    onFailure: (String) -> Unit,
    onCue: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val preview = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var status by remember(front) { mutableStateOf(PalmFrameStatus(cue = "Preparando cámara…")) }
    var progress by remember(front) { mutableFloatStateOf(0f) }
    var confidence by remember(front) { mutableIntStateOf(0) }

    DisposableEffect(front, owner) {
        val accumulator = PalmAccumulator(targetFrames = 7)
        val window = ScanWindow()
        val completedRef = java.util.concurrent.atomic.AtomicBoolean(false)
        var lastSample = -1000L
        val executor = Executors.newSingleThreadExecutor()
        val providerFuture = ProcessCameraProvider.getInstance(ctx)
        var active = true
        var modelRef: HandLandmarker? = null

        val stream = Preview.Builder().build().apply { surfaceProvider = preview.surfaceProvider }
        // Default YUV_420_888 works reliably on all Android OEMs; CameraX 1.5 toBitmap() converts cleanly.
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(ResolutionSelector.Builder()
                .setResolutionStrategy(ResolutionStrategy(android.util.Size(1280,960),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build())
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        // Load MediaPipe off the main thread so the UI never freezes or throws prematurely
        executor.execute {
            if (!active) return@execute
            val result = runCatching { handModel(ctx) }
            val loaded = result.getOrNull()
            if (loaded == null) {
                val err = result.exceptionOrNull()
                Log.e(HAND_TAG, "Failed to initialize HandLandmarker", err)
                ContextCompat.getMainExecutor(ctx).execute {
                    if (active) {
                        onFailure("No se pudo iniciar el lector de mano en este dispositivo. Puedes elegir una foto de la galería.")
                    }
                }
                return@execute
            }
            modelRef = loaded
            ContextCompat.getMainExecutor(ctx).execute {
                if (active && status.cue == "Preparando cámara…") {
                    status = status.copy(cue = "Muestra tu palma")
                }
            }
        }

        analysis.setAnalyzer(executor) { proxy ->
            if (!active || completedRef.get()) {
                proxy.close()
                return@setAnalyzer
            }
            val model = modelRef
            if (model == null) {
                proxy.close()
                return@setAnalyzer
            }
            val now = android.os.SystemClock.elapsedRealtime()
            if (now-lastSample < 165L) {
                proxy.close()
                return@setAnalyzer
            }
            lastSample = now
            val bitmap = proxy.toRotatedBitmap(mirrorX = front)
            proxy.close()
            if (bitmap == null) return@setAnalyzer
            try {
                val (palm, frameStatus) = model.analyzeDetailed(bitmap)
                val nextCue: String
                if (palm != null) {
                    if (window.restartNeeded(now, frameStatus.previewPoints)) accumulator.reset()
                    if (!accumulator.add(palm)) {
                        window.reset()
                    }
                    val percent = (100*window.progress(now,accumulator.count)).toInt()
                    nextCue = when {
                        percent < 25 -> "Mantén la mano quieta · $percent%"
                        percent < 80 -> "Leyendo pliegues · $percent%"
                        else -> "Combinando lecturas · $percent%"
                    }
                    if (accumulator.isReady() && percent >= 100) {
                        val fused = accumulator.fuse()
                        if (fused != null && completedRef.compareAndSet(false, true)) {
                            ContextCompat.getMainExecutor(ctx).execute {
                                if (active) onPalm(fused)
                            }
                            return@setAnalyzer
                        }
                    }
                } else {
                    window.reset()
                    accumulator.reset()
                    nextCue = frameStatus.cue
                }
                val prog = window.progress(now,accumulator.count)
                val conf = palm?.reading?.confidence ?: frameStatus.confidence
                ContextCompat.getMainExecutor(ctx).execute {
                    if (active) {
                        status = frameStatus.copy(cue = nextCue, progress = prog, confidence = conf)
                        progress = prog
                        confidence = conf
                        onCue(nextCue)
                    }
                }
            } catch (e: Throwable) {
                Log.w(HAND_TAG, "Frame analysis error: ${e.message}")
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }

        providerFuture.addListener({
            if (active) {
                runCatching {
                    val provider = providerFuture.get()
                    provider.unbindAll()
                    val preferred = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    val fallback = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                    val selector = when {
                        provider.hasCamera(preferred) -> preferred
                        provider.hasCamera(fallback) -> fallback
                        else -> error("Este dispositivo no tiene una cámara disponible.")
                    }
                    provider.bindToLifecycle(owner, selector, stream, analysis)
                }.onFailure { err ->
                    Log.e(HAND_TAG, "Camera bind failed", err)
                    val msg = if (err is SecurityException) {
                        "Permiso de cámara denegado. Actívalo en Ajustes o elige una foto."
                    } else {
                        "No se pudo abrir la cámara. Prueba con una foto de la galería."
                    }
                    onFailure(msg)
                }
            }
        }, ContextCompat.getMainExecutor(ctx))

        onDispose {
            active = false
            analysis.clearAnalyzer()
            if (providerFuture.isDone) {
                runCatching { providerFuture.get().unbind(stream, analysis) }
            }
            executor.execute {
                runCatching { modelRef?.close() }
                modelRef = null
            }
            // Drain the queued close before terminating this camera's worker.
            executor.shutdown()
        }
    }

    Box(modifier = modifier) {
        AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())

        // Progress halo and scan line
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ringDiameter = size.minDimension * 0.68f
            val ringTopLeft = Offset((size.width - ringDiameter) * 0.5f, (size.height - ringDiameter) * 0.5f)
            drawArc(
                color = CopperGold.copy(alpha = 0.22f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = ringTopLeft,
                size = Size(ringDiameter, ringDiameter),
                style = Stroke(width = 2.dp.toPx())
            )
            if (progress > 0f) {
                drawArc(
                    color = CopperGold,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = ringTopLeft,
                    size = Size(ringDiameter, ringDiameter),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Keep the skin visible while the ring fills.
            if (progress > 0f) {
                val y = ringTopLeft.y + progress * ringDiameter
                val dx = ringDiameter * kotlin.math.sqrt(progress * (1f - progress))
                drawLine(CopperGold.copy(alpha=.65f),Offset(center.x-dx,y),
                    Offset(center.x+dx,y),1.dp.toPx())
            }
        }

        // Subtle coaching pill at bottom of scanner viewport
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
                .background(ObsidianVoid.copy(alpha = 0.78f), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = status.cue,
                fontFamily = CormorantFontFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 18.sp,
                color = QuartzIvory
            )
            if (confidence > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Contraste de pliegues $confidence%",
                    fontSize = 11.sp,
                    color = CopperGold
                )
            }
        }
    }
}
