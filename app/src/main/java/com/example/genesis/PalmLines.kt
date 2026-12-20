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
    val score = FloatArray(gray.size)
    val tangent = IntArray(gray.size)
    val dx = IntArray(16) { (cos(it*PI/8)*4).roundToInt() }
    val dy = IntArray(16) { (sin(it*PI/8)*4).roundToInt() }
    val candidates = ArrayList<Int>()
    for (y in 10 until n-10) for (x in 10 until n-10) {
        val i = y*n+x
        for (k in 0..7) {
            val normal = dx[k]*n-dy[k]
            val along = dx[k]+dy[k]*n
            val center = blurred[i]
            val valley = max(min(blurred[i+normal],blurred[i-normal]),
                min(blurred[i+2*normal],blurred[i-2*normal]))-center
            val strength = valley - .32f*abs(blurred[i+along]+blurred[i-along]-2*center)
            if (strength>score[i]) {
                score[i] = strength
                tangent[i] = k
            }
        }
        if (score[i] > 4f) candidates.add(i)
    }
    val used = BooleanArray(gray.size)
    val lines = mutableListOf<List<Offset>>()
    for (seed in candidates.sortedByDescending { score[it] }.take(1600)) {
        if (used[seed]) continue
        val visited = hashSetOf(seed)
        fun follow(initial: Int): List<Int> {
            var dir = initial
            var i = seed
            val chain = mutableListOf<Int>()
            for (step in 0..70) {
                var best = -1
                var nextDir = dir
                var highest = 0f
                for (turn in -2..2) {
                    val k = (dir+turn+16)%16
                    val j = i + dx[k]+dy[k]*n
                    if (used[j] || j in visited || score[j]<1.65f) continue
                    val delta = abs(tangent[j]-k%8)
                    val bend = min(delta,8-delta)
                    if (bend>2) continue
                    val weight = min(score[j],16f)/(1f+.27f*turn*turn+.22f*bend*bend)
                    if (weight>highest) {
                        highest = weight
                        best = j
                        nextDir = k
                    }
                }
                if (best<0) break
                chain.add(best)
                visited.add(best)
                i = best
                dir = nextDir
            }
            return chain
        }
        val ids = follow(tangent[seed]).asReversed()+seed+follow(tangent[seed]+8)
        if (ids.size<10) continue
        val path = ids.map { Offset((it%n).toFloat(),(it/n).toFloat()) }
        if ((path.first()-path.last()).getDistance()<34f) continue
        lines.add(path)
        for (i in ids) for (y in -7..7) for (x in -7..7) used[i+x+y*n] = true
        if (lines.size==8) break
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
    for (path in paths.sortedByDescending { it.size }.take(3)) {
        for (i in 0..6) {
            val p = path[(i*(path.size-1)/6f).roundToInt()]
            result += quantize(p.x/223f)
            result += quantize(p.y/223f)
        }
    }
    return result
}
