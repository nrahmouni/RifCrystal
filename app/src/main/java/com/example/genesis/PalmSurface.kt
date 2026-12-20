package com.example.genesis

import android.graphics.Bitmap
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import kotlin.math.*

private const val N = 224
class PalmSurface(val pixels: IntArray, val folds: FloatArray, val bands: List<Int>, val detail: Float,
    val photo: Bitmap? = null, val lines: List<List<Offset>> = emptyList(),
    val focus: Offset = Offset.Zero, val span: Float = 1f, val pattern: List<Int> = emptyList())

// Sample the interior between the wrist and metacarpals in hand-relative coordinates.
internal fun palmSurface(image: Bitmap, p: List<Offset>): PalmSurface? {
    val lateral = p[17] - p[5]
    val axis = (p[5] + p[17]) * .5f - p[0]
    val corners = listOf(.13f,.99f).flatMap { t ->
        val center = p[0] + axis*t
        val halfWidth = lateral*(.29f+.20f*t)
        listOf(center-halfWidth,center+halfWidth)
    }
    val x0 = corners.minOf { it.x }.toInt().coerceAtLeast(0)
    val y0 = corners.minOf { it.y }.toInt().coerceAtLeast(0)
    val w = min(image.width, corners.maxOf { it.x }.toInt()+2) - x0
    val h = min(image.height, corners.maxOf { it.y }.toInt()+2) - y0
    if (w < 40 || h < 40) return null
    val raw = IntArray(w*h)
    image.getPixels(raw,0,w,x0,y0,w,h)
    val pixels = IntArray(N*N)
    val gray = FloatArray(N*N)
    for (y in 0 until N) {
        val t = .99f - .86f*y/(N-1)
        val center = p[0] + axis*t
        for (x in 0 until N) {
            val pos = center + lateral*((x.toFloat()/(N-1)-.5f)*(.58f+.40f*t))
            val u = pos.x.toInt()-x0
            val v = pos.y.toInt()-y0
            if (pos.x < 0 || pos.y < 0 || pos.x >= image.width || pos.y >= image.height) return null
            val c = raw[v.coerceIn(0,h-1)*w+u.coerceIn(0,w-1)]
            pixels[y*N+x] = c
            gray[y*N+x] = ((c shr 16 and 255) + 2*(c shr 8 and 255) + (c and 255))*.25f
        }
    }
    val measured = measureFolds(gray,pixels)
    val margin = lateral.getDistance()*.29f
    val left = (p.minOf { it.x }-margin).toInt().coerceAtLeast(0)
    val top = (p.minOf { it.y }-margin).toInt().coerceAtLeast(0)
    val right = min(image.width,(p.maxOf { it.x }+margin).roundToInt())
    val bottom = min(image.height,(p.maxOf { it.y }+margin).roundToInt())
    if (right<=left || bottom<=top) return null
    val ratio = min(1f,960f/max(right-left,bottom-top))
    // Own the copy: MediaPipe releases its input when the frame handler returns.
    val photo = Bitmap.createBitmap(((right-left)*ratio).roundToInt(),((bottom-top)*ratio).roundToInt(),Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(photo).drawBitmap(image,android.graphics.Rect(left,top,right,bottom),
        android.graphics.Rect(0,0,photo.width,photo.height),android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    fun map(pos:Offset) = Offset((pos.x-left)*photo.width/(right-left),(pos.y-top)*photo.height/(bottom-top))
    val traces = traceCreases(gray,N)
    val lines = traces.map { line -> line.map { pt ->
        val t = .99f-.86f*pt.y/(N-1)
        map(p[0]+axis*t+lateral*((pt.x/(N-1)-.5f)*(.58f+.40f*t)))
    } }
    val focus = map(p[0]+axis*.56f)
    val span = corners.maxOf { corner ->
        val delta = map(corner)-focus
        max(abs(delta.x),abs(delta.y))
    }*2.15f
    return PalmSurface(pixels,measured.folds,measured.bands,measured.detail,photo,lines,focus,span,crystalPattern(p,traces))
}

// A crease must be darker than BOTH banks. This rejects uniform shadows and ramps.
internal fun measureFolds(gray: FloatArray, pixels: IntArray): PalmSurface {
    val smooth = gray.copyOf()
    for (y in 1 until N-1) for (x in 1 until N-1) {
        val i = y*N+x
        smooth[i] = (gray[i]*4 + gray[i-1]+gray[i+1]+gray[i-N]+gray[i+N])*.125f
    }
    val directions = intArrayOf(1,N,N-1,N+1)
    val folds = FloatArray(gray.size)
    val density = FloatArray(4)
    for (y in 6 until N-6) for (x in 6 until N-6) {
        val i = y*N+x
        var strength = 0f
        for (d in directions) for (r in 2..6 step 2) {
            val bank = min(smooth[i-d*r],smooth[i+d*r])
            strength = max(strength,bank-smooth[i])
        }
        val value = ((strength-1.2f)/(6f+.045f*smooth[i])).coerceIn(0f,1f)
        folds[i] = value
        density[3-y*4/N] += value
    }
    val bands = density.map { (it*255f/(N*N*.025f)).roundToInt().coerceIn(0,255) }
    return PalmSurface(pixels,folds,bands,density.sum()/(N*N))
}

/** The photo and all trace vertices share one coordinate system, including on zoom. */
@Composable
fun PalmRelief(surface: PalmSurface) {
    val photo = surface.photo ?: return
    var traced by remember(surface) { mutableStateOf(true) }
    var zoom by remember(surface) { mutableStateOf(false) }
    val reveal = remember(surface) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(surface) { reveal.animateTo(1f,androidx.compose.animation.core.tween(1200)) }
    val fit = androidx.compose.animation.core.animateFloatAsState(if (zoom) 1f else 0f,label="Palma")
    var tilt by remember(surface) { mutableFloatStateOf(0f) }
    val mesh = remember { FloatArray(65*65*2) }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
    val bitmap = remember(photo) { photo.asImageBitmap() }
    Canvas(Modifier.fillMaxWidth().height(390.dp).pointerInput(surface) {
        detectHorizontalDragGestures { change, dx ->
            change.consume()
            tilt = (tilt + dx*2f/size.width).coerceIn(-.72f,.72f)
        }
    }.clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))) {
        val full = min(size.width/photo.width,size.height/photo.height)
        val focus = surface.focus
        val scale = full + (size.minDimension / surface.span - full)*fit.value
        val offset = center - androidx.compose.ui.geometry.lerp(
            Offset(photo.width*.5f,photo.height*.5f),focus,fit.value)*scale
        drawRect(Color(0xff100c18))
        // A shallow curved surface centred on the palm. Apply the same projection to every stroke.
        val ca = cos(tilt)
        val sa = sin(tilt)
        fun project(pos: Offset): Offset {
            val delta = pos-focus
            val radius = surface.span*.5f
            val z = radius*.20f*(1f-delta.getDistanceSquared()/(radius*radius)).coerceAtLeast(0f)
            return offset + (focus+Offset(delta.x*ca+z*sa,delta.y))*scale
        }
        if (tilt == 0f) {
            drawImage(bitmap,dstOffset=androidx.compose.ui.unit.IntOffset(offset.x.roundToInt(),offset.y.roundToInt()),
                dstSize=androidx.compose.ui.unit.IntSize((photo.width*scale).roundToInt(),(photo.height*scale).roundToInt()),
                filterQuality=FilterQuality.Medium)
        } else {
            var j = 0
            for (y in 0..64) for (x in 0..64) {
                val point = project(Offset(x*photo.width/64f,y*photo.height/64f))
                mesh[j++] = point.x
                mesh[j++] = point.y
            }
            drawContext.canvas.nativeCanvas.drawBitmapMesh(photo,64,64,mesh,0,null,0,paint)
        }
        if (traced) for (line in surface.lines) {
            val count = (line.size*reveal.value).roundToInt()
            if (count < 2) continue
            fun xy(i:Int) = project(line[i])
            val path = Path()
            path.moveTo(xy(0).x,xy(0).y)
            for (i in 1 until count-1) {
                val control = xy(i)
                val mid = (control+xy(i+1))*.5f
                path.quadraticBezierTo(control.x,control.y,mid.x,mid.y)
            }
            path.lineTo(xy(count-1).x,xy(count-1).y)
            fun stroke(width:Float) = androidx.compose.ui.graphics.drawscope.Stroke(
                width.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round)
            drawPath(path,Color(0xAA421E33),style=stroke(3.2f))
            drawPath(path,Color(0xFFFFDC86),style=stroke(1.55f))
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
        TextButton({tilt = 0f; traced = !traced},enabled=surface.lines.isNotEmpty()) {
            Text(if(traced) "Ver original" else "Ver trazos")
        }
        TextButton({tilt = 0f; zoom = !zoom}) { Text(if(zoom) "Mano completa" else "Ampliar palma") }
    }
    if (surface.lines.isEmpty()) Hint("No hay pliegues claros. Repite con luz lateral suave y la mano enfocada.")
    else Hint("Dorado · Pliegues detectados. Desliza para inclinar la vista.")
}
