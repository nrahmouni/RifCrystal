package com.example.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.opengl.GLES20
import android.opengl.GLUtils

/** A single local-space mask shared by the intact stone and all subsequent cuts. */
internal class PalmInlay {
    private val texture = IntArray(1)
    private var pattern: List<Int>? = null
    private var enabled = -1

    fun initialize(program: Int) {
        pattern = null
        enabled = GLES20.glGetUniformLocation(program, "uHasInlay")
        GLES20.glGenTextures(1,texture,0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture[0])
        for (key in listOf(GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_TEXTURE_MAG_FILTER))
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,key,GLES20.GL_LINEAR)
        for (key in listOf(GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_TEXTURE_WRAP_T))
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,key,GLES20.GL_CLAMP_TO_EDGE)
    }

    fun bind(next: List<Int>) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture[0])
        GLES20.glUniform1f(enabled,if(next.size>=19) 1f else 0f)
        if (pattern == next) return
        val size = if (next.size>=19) 512 else 1
        val bitmap = Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (line in next.drop(5).chunked(14)) {
            if (line.size!=14) continue
            fun point(i:Int) = 24f+line[i]*464f/31
            val path = Path()
            path.moveTo(point(0),point(1))
            for (i in 2..10 step 2) {
                path.quadTo(point(i),point(i+1),(point(i)+point(i+2))*.5f,(point(i+1)+point(i+3))*.5f)
            }
            path.lineTo(point(12),point(13))
            paint.color = 0x40ffffff
            paint.strokeWidth = 9f
            canvas.drawPath(path,paint)
            paint.color = -1
            paint.strokeWidth = 3.2f
            canvas.drawPath(path,paint)
            paint.style = Paint.Style.FILL
            for (i in 0..12 step 2) canvas.drawCircle(point(i),point(i+1),3.7f,paint)
            paint.style = Paint.Style.STROKE
        }
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0)
        bitmap.recycle()
        pattern = next
    }
}
