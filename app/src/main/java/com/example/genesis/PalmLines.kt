package com.example.genesis

import androidx.compose.ui.geometry.Offset
import kotlin.math.*

/** Follow valleys in the hand-relative sampling grid. No anatomical template is used. */
internal fun traceCreases(gray: FloatArray, n: Int): List<List<Offset>> {
    val blurred = gray.copyOf()
    val tmp = gray.copyOf()
    // Two separable passes reduce the fine, repetitive ridges of the skin.
    repeat(2) {
        for (y in 0 until n) for (x in 2 until n-2) {
            val i = y*n+x
            tmp[i] = (blurred[i-2]+4*blurred[i-1]+6*blurred[i]+4*blurred[i+1]+blurred[i+2])/16
        }
        for (i in 2*n until gray.size-2*n) {
            blurred[i] = (tmp[i-2*n]+4*tmp[i-n]+6*tmp[i]+4*tmp[i+n]+tmp[i+2*n])/16
        }
    }
    // Evaluate complete paths in both scan directions instead of greedily extending
    // individual dark pixels. Each state remembers the local slope of the crease.
    val paths = mutableListOf<Pair<Float,List<Offset>>>()
    val stride = 4
    val slopes = 5
    val states = n*slopes
    val parents = IntArray((n/stride+1)*states)
    val scores = FloatArray(states)
    val next = FloatArray(states)
    for (vertical in listOf(false,true)) {
        fun index(x:Int,y:Int) = if (vertical) x*n+y else y*n+x
        val mask = BooleanArray(n*n)
        val evidence = FloatArray(parents.size)
        val cols = (n-25)/stride
        for (col in 0..cols) for (y in 12 until n-12) {
            val x = 12+col*stride
            val i = index(x,y)
            for (s in 0 until slopes) {
                val dy = (s-2)*2
                val side = index(-dy,stride)
                val along = index(stride,dy)
                // Average along the tangent before comparing both banks.
                fun local(j:Int) = (blurred[j]*2+blurred[j+along]+blurred[j-along])*.25f
                val center = local(i)
                val valley = max(min(local(i+side),local(i-side)),min(local(i+side*2),local(i-side*2)))-center
                val bend = abs(blurred[i+along]+blurred[i-along]-2*blurred[i])
                val contrast = valley - .14f*bend
                evidence[col*states+y*slopes+s] = (contrast*.80f-2.45f).coerceIn(-6f,6f)
            }
        }
        scores.fill(0f)
        for (pass in 0..3) {
            var end = -1
            var peak = 0f
            scores.fill(0f)
            for (col in 0..cols) {
                next.fill(0f)
                for (y in 12 until n-12) {
                    if (mask[index(12+col*stride,y)]) continue
                    for (s in 0 until slopes) {
                        val j = y*slopes+s
                        val k = col*states+j
                        val previous = (y-(s-2)*2)*slopes
                        var best = 0f
                        var parent = -1
                        for (t in max(0,s-1)..min(4,s+1)) {
                            val value = scores[previous+t] - if (s==t) 0f else 3.4f
                            if (value>best) {
                                best = value
                                parent = (col-1)*states+previous+t
                            }
                        }
                        next[j] = max(0f,best+evidence[k])
                        parents[k] = parent
                        if (next[j]>peak) {
                            peak = next[j]
                            end = k
                        }
                    }
                }
                next.copyInto(scores)
            }
            if (peak<22f) break
            val chain = mutableListOf<Offset>()
            var supported = 0
            while (end>=0) {
                val x = 12+end/states*stride
                val y = end%states/slopes
                chain.add(if (vertical) Offset(y.toFloat(),x.toFloat()) else Offset(x.toFloat(),y.toFloat()))
                if (evidence[end]>0) supported++
                for (a in -9..9) for (b in -9..9) mask[index(x+a,y+b)] = true
                end = parents[end]
            }
            if (chain.size>=18 && supported>=chain.size*.73f) {
                val smooth = chain.reversed().mapIndexed { i,p ->
                    if (i==0 || i==chain.lastIndex) p else {
                        val a = chain[chain.lastIndex-i-1]
                        val b = chain[chain.lastIndex-i+1]
                        Offset((a.x+2*p.x+b.x)*.25f,(a.y+2*p.y+b.y)*.25f)
                    }
                }
                paths += peak to smooth
            }
        }
    }
    val lines = mutableListOf<List<Offset>>()
    for ((_,path) in paths.sortedByDescending { it.first }) {
        if (lines.any { old -> path.count { p -> old.any { (it-p).getDistance()<13f } }>path.size*.17f }) continue
        lines.add(path)
        if (lines.size==3) break
    }
    return lines
}
// Five directions, followed by up to three stylised seven-point polylines.
// Quantise to a 32 x 32 grid; neither the photograph nor a dense palm map is exported.
internal fun crystalPattern(points: List<Offset>, paths: List<List<Offset>>): List<Int> {
    val up = points[9]-points[0]
    val across = points[17]-points[5]
    val side = if (up.x*across.y-up.y*across.x<0) -1f else 1f
    fun quantize(t:Float) = (t*31).roundToInt().coerceIn(0,31)
    val result = mutableListOf<Int>()
    for (i in listOf(4,8,12,16,20)) {
        val finger = points[i]-points[0]
        val angle = atan2(side*(up.x*finger.y-up.y*finger.x),up.x*finger.x+up.y*finger.y)
        result += quantize(.5f+angle/2.6f)
    }
    return result + encodeCurves(paths)
}

internal fun encodeCurves(paths:List<List<Offset>>):List<Int> {
    val result = mutableListOf<Int>()
    fun quantize(t:Float) = (t*31).roundToInt().coerceIn(0,31)
    for (path in paths.filter { it.size>=2 }.take(3)) {
        for (i in 0..6) {
            val p = path[(i*(path.size-1)/6f).roundToInt()]
            result += quantize(p.x/223f)
            result += quantize(p.y/223f)
        }
    }
    return result
}
