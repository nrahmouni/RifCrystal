package com.example.genesis

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CopperGold
import kotlin.math.*

private const val N = 224
class PalmSurface(val pixels: IntArray, val folds: FloatArray, val bands: List<Int>, val detail: Float)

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
    return measureFolds(gray,pixels)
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

private fun PalmSurface.texture(highlight: Boolean): Bitmap {
    val colors = IntArray(pixels.size)
    for (i in colors.indices) {
        val f = folds[i]
        val c = pixels[i]
        val x = i%N
        val y = i/N
        val u = x*2f/N-1
        val v = y*2f/N-1
        val edge = (1f-u*u*u*u-v*v*v*v)
        val alpha = (edge*10).coerceIn(0f,1f)
        val light = 1.09f-.24f*u-.16f*v-.16f*(u*u+v*v) +
            if (x>0 && x<N-1) .48f*(folds[i+1]-folds[i-1]) else 0f
        fun channel(shift:Int, gold:Int):Int {
            val skin = (c shr shift and 255)*light
            return (if (highlight) skin*.46f*(1-f)+gold*f else skin*(1-.48f*f)).toInt().coerceIn(0,255)
        }
        colors[i] = android.graphics.Color.argb((alpha*255).toInt(),channel(16,255),channel(8,203),channel(0,106))
    }
    return Bitmap.createBitmap(colors,N,N,Bitmap.Config.ARGB_8888)
}

@Composable
fun PalmRelief(surface: PalmSurface) {
    var angle by remember(surface) { mutableFloatStateOf(-.24f) }
    var lines by remember(surface) { mutableStateOf(false) }
    val texture = remember(surface,lines) { surface.texture(lines) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val steps = 112
    val verts = remember { FloatArray((steps+1)*(steps+1)*2) }
    val reveal = remember(surface) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(surface) { reveal.animateTo(1f,androidx.compose.animation.core.tween(1600)) }
    Canvas(Modifier.fillMaxWidth().height(302.dp).pointerInput(surface) {
        detectHorizontalDragGestures { change, dx ->
            change.consume()
            angle = (angle+dx*3f/size.width).coerceIn(-.94f,.94f)
        }
    }) {
        drawCircle(Brush.radialGradient(listOf(Color(0x664A245C),Color.Transparent)),size.minDimension*.55f)
        val scale = size.minDimension*.44f
        val a = angle + .42f*(1f-reveal.value)
        val ca = cos(a)
        val sa = sin(a)
        var k = 0
        for (row in 0..steps) for (col in 0..steps) {
            val u = col*2f/steps-1
            val v = row*2f/steps-1
            val crease = surface.folds[min(row*2,N-1)*N+min(col*2,N-1)]
            val z = .17f*(1-u*u)+.09f*(1-v*v)-.025f*crease
            val x = u*(.86f-.12f*v)
            val perspective = scale/(1f+.14f*(x*sa-z*ca))
            verts[k++] = center.x+(x*ca+z*sa)*perspective
            verts[k++] = center.y+v*perspective
        }
        drawContext.canvas.nativeCanvas.drawBitmapMesh(texture,steps,steps,verts,0,null,0,paint)
        if (reveal.value<1f) {
            val y = center.y+scale*(2*reveal.value-1)
            drawLine(CopperGold,Offset(center.x-scale,y),Offset(center.x+scale,y),2.dp.toPx())
        }
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center) {
        TextButton({lines = !lines}) { Text(if(lines) "Ver piel" else "Resaltar pliegues") }
        TextButton({angle=0f}) { Text("Centrar") }
    }
    Hint("Desliza para girar · Relieve estimado a partir del contraste de tu palma.")
}
