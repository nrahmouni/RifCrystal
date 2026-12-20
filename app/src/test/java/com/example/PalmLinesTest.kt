package com.example

import com.example.genesis.traceCreases
import com.example.genesis.encodeCurves
import androidx.compose.ui.geometry.Offset
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class PalmLinesTest {
    private val n = 224

    @Test fun onlyChosenPathsEnterRecipe() {
        val a = listOf(Offset(20f,20f),Offset(180f,120f))
        val b = listOf(Offset(10f,40f),Offset(170f,190f))
        assertEquals(encodeCurves(listOf(b)),encodeCurves(listOf(a,b)).drop(14))
        assertEquals(0,encodeCurves(emptyList()).size)
    }

    @Test fun shortDisconnectedStrokesDoNotBecomeVeins() {
        val photo = FloatArray(n*n) { 145f }
        for (y in 14..192 step 36) for (x in 40..78) photo[y*n+x] -= 50
        assertTrue(traceCreases(photo,n).isEmpty())
    }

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
