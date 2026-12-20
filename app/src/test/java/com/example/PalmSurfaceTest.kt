package com.example

import androidx.compose.ui.geometry.Offset
import com.example.genesis.*
import org.junit.Assert.*
import org.junit.Test

class PalmSurfaceTest {
    @Test fun waitForBothTimeAndEnoughStableSamples() {
        val window = ScanWindow()
        val points = List(21) { Offset(.5f,.5f) }
        for (i in 0..8) assertEquals(i==0, window.restartNeeded(i*400L,points))
        assertTrue(window.progress(3199,20)<1f)
        assertTrue(window.progress(3200,6)<1f)
        assertEquals(1f,window.progress(3200,9),0f)
        assertTrue(window.restartNeeded(3300,List(21) { Offset(.8f,.5f) }))
        assertEquals(0f,window.progress(3300,1),0f)
        assertTrue(window.restartNeeded(4500,points))
        window.reset()
        assertEquals(0f,window.progress(9000,20),0f)
    }

    @Test fun distinguishFoldsFromGradualLighting() {
        val ramp = FloatArray(224*224) { 40f + it%224*.5f }
        val pixels = IntArray(ramp.size)
        assertEquals(0f,measureFolds(ramp,pixels).detail,0f)
        for (i in 12..211) {
            ramp[40*224+i] -= 28
            ramp[i*224+i] -= 20
        }
        val map = measureFolds(ramp,pixels)
        assertTrue(map.folds[40*224+50]>.5f)
        assertTrue(map.folds[120*224+120]>.5f)
        assertTrue(map.bands.last()>map.bands.first())
    }
}
