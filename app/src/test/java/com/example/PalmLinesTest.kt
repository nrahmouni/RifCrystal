package com.example

import com.example.genesis.traceCreases
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class PalmLinesTest {
    private val n = 224

    @Test fun rejectFineRidgesAndShortMarks() {
        val skin = FloatArray(n*n) { i -> 145f + 12f*sin((i%n)*2.1f) }
        for (x in 80..94) skin[70*n+x] -= 40
        assertTrue(traceCreases(skin,n).isEmpty())
    }

    @Test fun curvedFoldIsFollowedInPhotoCoordinates() {
        fun center(x: Int) = 72f + .0025f*(x-90)*(x-90)
        val photo = FloatArray(n*n) { i ->
            val x = i%n
            val distance = i/n-center(x)
            170f + .1f*x - 28f*exp(-distance*distance/10f)
        }
        val longest = traceCreases(photo,n).maxBy { it.size }
        assertTrue(longest.maxOf { it.x }-longest.minOf { it.x }>140f)
        assertTrue(longest.all { abs(it.y-center(it.x.toInt()))<4f })
    }
}
