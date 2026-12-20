package com.example.genesis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import kotlinx.coroutines.*
import kotlin.math.*

fun Context.readImage(uri:Uri):Bitmap {
    val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
    contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,opts) }
    require(opts.outWidth>0 && opts.outHeight>0)
    while(max(opts.outWidth,opts.outHeight)/opts.inSampleSize.coerceAtLeast(1)>1550)
        opts.inSampleSize=opts.inSampleSize.coerceAtLeast(1)*2
    opts.inJustDecodeBounds=false
    val bmp=contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it,null,opts)!! }
    val orientation=runCatching { contentResolver.openInputStream(uri)!!.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)
    } }.getOrDefault(1)
    val m=Matrix().apply {
        postRotate(when(orientation){3,4->180f;5,6->90f;7,8->270f;else->0f})
        if(orientation in listOf(2,4,5,7)) postScale(-1f,1f)
    }
    return Bitmap.createBitmap(bmp,0,0,bmp.width,bmp.height,m,true)
}

data class Palm(val points:List<Offset>,val genes:List<Int>)
fun handModel(context:Context):HandLandmarker {
    val base=BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build()
    return HandLandmarker.createFromOptions(context, HandLandmarker.HandLandmarkerOptions.builder()
        .setBaseOptions(base).setNumHands(2).setMinHandDetectionConfidence(0.65f).build())
}

fun HandLandmarker.analyze(image:Bitmap):Palm? {
    val input=BitmapImageBuilder(image).build()
    val result=try { detect(input) } finally { input.close() }
    val marks=result.landmarks().singleOrNull() ?: return null
    val w=image.width; val h=image.height
    val p=marks.map { Offset(it.x()*w,it.y()*h) }
    if(p.any { it.x !in 0f..w.toFloat() || it.y !in 0f..h.toFloat() }) return null
    fun length(i:Int,j:Int)=(p[i]-p[j]).getDistance()
    val width=length(5,17)
    if(width<min(w,h)*0.14f || length(0,9)<width*0.52f) return null
    val tips=listOf(4,8,12,16,20)
    if(tips.drop(1).count { length(0,it)>length(0,it-2) }<3) return null
    fun quant(f:Float)=(255*f).roundToInt().coerceIn(0,255)
    val genes=tips.map { tip ->
        quant((length(tip,tip-1)+length(tip-1,tip-2)+length(tip-2,tip-3))/(width*1.55f))
    }.toMutableList()
    genes+=quant(length(4,20)/(width*3f))

    // Sample in the palm's own basis. Four bands measure the contrast of visible folds.
    val across=p[17]-p[5]
    val up=p[9]-p[0]
    fun gray(pos:Offset):Int {
        val c=image.getPixel(pos.x.toInt().coerceIn(0,w-1),pos.y.toInt().coerceIn(0,h-1))
        return ((c shr 16 and 255)+2*(c shr 8 and 255)+(c and 255))/4
    }
    var sharp=0
    repeat(4) { band ->
        var folds=0
        repeat(30) { x ->
            repeat(10) { y ->
                val pos=p[0]+up*(0.32f+band*0.13f+y*0.013f)+across*((x-15)*0.018f)
                val center=gray(pos)
                val delta=gray(pos+up*0.025f)+gray(pos-up*0.025f)-2*center
                folds+=max(0,delta)
                sharp+=abs(delta)
            }
        }
        genes+=quant(folds/6500f)
    }
    if(sharp<1700) return null
    val mid=(p[0]+p[9])*0.5f
    val span=p.maxOf { (it-mid).getDistance() }.coerceAtLeast(1f)
    return Palm(p.map { (it-mid)/span },genes)
}

@Composable
fun Scanner(front:Boolean, modifier:Modifier, onPalm:(Palm)->Unit, onFailure:()->Unit) {
    val ctx=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val preview=remember { PreviewView(ctx).apply { implementationMode=PreviewView.ImplementationMode.COMPATIBLE } }
    AndroidView(factory={preview},modifier=modifier)
    DisposableEffect(front,owner) {
        val provider=ProcessCameraProvider.getInstance(ctx)
        var active=true
        val stream=Preview.Builder().build().apply { surfaceProvider=preview.surfaceProvider }
        provider.addListener({
            if(active) runCatching {
                provider.get().bindToLifecycle(owner,if(front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,stream)
            }.onFailure { onFailure() }
        },ContextCompat.getMainExecutor(ctx))
        onDispose { active=false; if(provider.isDone) runCatching { provider.get().unbind(stream) } }
    }
    LaunchedEffect(front) {
        try {
            val model=withContext(Dispatchers.Default) { handModel(ctx) }
            try {
                var last:Palm?=null
                while(isActive) {
                    delay(550)
                    val bitmap=preview.bitmap ?: continue
                    val palm=withContext(Dispatchers.Default){ model.analyze(bitmap) }
                    val prev=last
                    if(palm!=null && prev!=null && palm.points.indices.all { (palm.points[it]-prev.points[it]).getDistance()<0.16f }) {
                        onPalm(palm)
                        break
                    }
                    last=palm
                }
            } finally { model.close() }
        } catch(e:CancellationException) { throw e } catch(e:Exception) { onFailure() }
    }
}
