package com.example.gl

import com.example.domain.CrystalShard
import com.example.domain.Vec2
import kotlin.math.*

/** A snapshot of the exact last rendered model/view/projection, in touch coordinates. */
class CutScene {
    @Volatile var reduced = false
    var move: (String,Float,Float)->Unit = {_,_,_->}
    @Volatile var frame = emptyList<Projection>()
    fun hit(p: Vec2) = frame.minByOrNull { it.depth(p) }?.takeIf { it.depth(p).isFinite() }?.id
}

class Projection(val id: String, val mesh: CrystalMeshData, val m: FloatArray) {
    // The first two rows of m already include the viewport scale and Y inversion.
    private val xyzw by lazy {
        val v = mesh.vertexBuffer
        FloatArray(mesh.vertexCount * 4) {
            val j = it / 4 * 10
            val k = it % 4
            m[k]*v[j] + m[k+4]*v[j+1] + m[k+8]*v[j+2] + m[k+12]
        }
    }

    fun depth(p: Vec2): Float {
        val q = xyzw
        var near = Float.POSITIVE_INFINITY
        for (i in q.indices step 12) {
            val ax=q[i]/q[i+3]-p.x; val ay=q[i+1]/q[i+3]-p.y
            val bx=q[i+4]/q[i+7]-p.x; val by=q[i+5]/q[i+7]-p.y
            val cx=q[i+8]/q[i+11]-p.x; val cy=q[i+9]/q[i+11]-p.y
            val a=bx*cy-by*cx; val b=cx*ay-cy*ax; val c=ax*by-ay*bx
            if (a*b < 0 || a*c < 0 || b*c < 0 || abs(a+b+c)<1e-10f) continue
            near=min(near,(a*q[i+2]/q[i+3]+b*q[i+6]/q[i+7]+c*q[i+10]/q[i+11])/(a+b+c))
        }
        return near
    }

    fun split(parent: CrystalShard, a: Vec2, b: Vec2): List<CrystalShard>? {
        val length = hypot(b.x-a.x,b.y-a.y)
        if (length < 0.12f) return null
        val nx=(a.y-b.y)/length
        val ny=(b.x-a.x)/length
        // Pull the line back through the perspective transform as a plane in object space.
        val plane=FloatArray(4) { i ->
            nx*m[4*i]+ny*m[4*i+1]-(nx*a.x+ny*a.y+0.000017f)*m[4*i+3]
        }
        val halves = SolidCut.clip(mesh,plane) ?: return null
        val volumes = halves.map(SolidCut::volume)
        val total = volumes.sum()
        if (total <= 0 || volumes.min() / total < 0.045) return null
        return halves.mapIndexed { i, part ->
            val weight=parent.areaFraction*(volumes[i]/total).toFloat()
            val gap=if (i==0) 0.104f else -0.104f
            parent.copy(id=parent.id+"."+i, solid=part, areaFraction=weight,
                offsetX=parent.offsetX+gap*nx, offsetY=parent.offsetY+gap*ny,
                pitchMultiplier=weight.pow(-1f/3f).coerceAtMost(4f))
        }
    }
}

object SolidCut {
    private data class Point(val x:Float,val y:Float,val z:Float) {
        fun array() = floatArrayOf(x,y,z)
    }
    private fun FloatArray.point() = Point(this[0],this[1],this[2])

    fun volume(mesh:CrystalMeshData):Double {
        val v=mesh.vertexBuffer
        var sum=0.0
        for(i in 0 until mesh.vertexCount*10 step 30) {
            sum+=v[i].toDouble()*(v[i+11]*v[i+22]-v[i+12]*v[i+21]) +
                v[i+1].toDouble()*(v[i+12]*v[i+20]-v[i+10]*v[i+22]) +
                v[i+2].toDouble()*(v[i+10]*v[i+21]-v[i+11]*v[i+20])
        }
        return abs(sum/6)
    }

    fun clip(mesh:CrystalMeshData, plane:FloatArray):List<CrystalMeshData>? {
        return clipAt(mesh,plane,true)
    }

    private fun clipAt(mesh:CrystalMeshData, plane:FloatArray, retry:Boolean):List<CrystalMeshData>? {
        // If a plane grazes an existing cap vertex, float rounding can merge two
        // intersections. Retry once less than a screen pixel away, only for broken loops.
        fun grazing():List<CrystalMeshData>? {
            if (!retry) return null
            val adjusted = plane.copyOf()
            adjusted[3] += .00004f * sqrt(plane[0]*plane[0]+plane[1]*plane[1]+plane[2]*plane[2])
            return clipAt(mesh,adjusted,false)
        }
        val sides=Array(2){ArrayList<Float>()}
        val links=mutableMapOf<Point,Point>()
        val v=mesh.vertexBuffer
        fun distance(p:FloatArray)=p[0]*plane[0]+p[1]*plane[1]+p[2]*plane[2]+plane[3]
        for(i in 0 until mesh.vertexCount*10 step 30) {
            val tri=Array(3){ j -> FloatArray(10){ k -> v[i+j*10+k] } }
            val polygons=Array(2){ArrayList<FloatArray>(4)}
            var enter:Point?=null
            var leave:Point?=null
            for(j in 0..2) {
                val a=tri[j]; val b=tri[(j+1)%3]
                val da=distance(a); val db=distance(b)
                val positive=da>=0
                polygons[if(positive) 0 else 1].add(a)
                if(positive == (db>=0)) continue
                // Canonical endpoint order makes shared intersection coordinates bit-identical.
                val hi=if(positive) a else b
                val lo=if(positive) b else a
                val t=distance(hi)/(distance(hi)-distance(lo))
                val cut=FloatArray(10){k -> hi[k]+(lo[k]-hi[k])*t}
                if(positive) leave=cut.point() else enter=cut.point()
                polygons.forEach { it.add(cut) }
            }
            if(enter!=null && leave!=null && enter!=leave) links[enter]=leave
            for(j in 0..1) {
                val poly=polygons[j]
                for(k in 2 until poly.size) {
                    for(vertex in listOf(poly[0],poly[k-1],poly[k])) {
                        for(f in vertex) sides[j].add(f)
                    }
                }
            }
        }
        if(links.isEmpty()) return null
        // Each closed prism and the basalt shell can have separate cross sections.
        while(links.isNotEmpty()) {
            val first=links.keys.first()
            val loop=mutableListOf<Point>()
            var current=first
            do {
                loop.add(current)
                current=links.remove(current) ?: return grazing()
            } while(current!=first)
            if(!cap(loop,sides)) return grazing()
        }
        return sides.map(CrystalMeshBuilder::pack)
    }

    // Ear clipping in the dominant 2D projection, preserving the original edge winding.
    private fun cap(loop:MutableList<Point>, sides:Array<ArrayList<Float>>):Boolean {
        fun cross(a:Point,b:Point,c:Point,axis:Int):Double {
            fun Point.u()=when(axis){0->y;1->z;else->x}.toDouble()
            fun Point.v()=when(axis){0->z;1->x;else->y}.toDouble()
            return (b.u()-a.u())*(c.v()-a.v())-(c.u()-a.u())*(b.v()-a.v())
        }
        val areas=(0..2).map { axis -> (2 until loop.size).sumOf { cross(loop[0],loop[it-1],loop[it],axis) } }
        val axis=areas.indices.maxBy { abs(areas[it]) }
        fun side(a:Point,b:Point,c:Point)=cross(a,b,c,axis)*sign(areas[axis])
        while(loop.size>=3) {
            // Re-cutting a cap can produce adjacent points a few float ULPs apart.
            // Close these slivers first, retaining both original boundary edges.
            val index=loop.indices.firstOrNull { i ->
                val a=loop[i]; val b=loop[(i+1)%loop.size]
                maxOf(abs(a.x-b.x),abs(a.y-b.y),abs(a.z-b.z)) < 0.000001f
            } ?: loop.indices.filter { i ->
                val a=loop[i]; val b=loop[(i+1)%loop.size]; val c=loop[(i+2)%loop.size]
                (loop.size == 3 || side(a,b,c)>0) && loop.none { p -> p!=a && p!=b && p!=c &&
                    side(a,b,p)>=0 && side(b,c,p)>=0 && side(c,a,p)>=0 }
            }.maxByOrNull { i ->
                // Prefer a broad ear so a subsequent cut does not intersect needle-thin triangles.
                side(loop[i],loop[(i+1)%loop.size],loop[(i+2)%loop.size])
            } ?: loop.indices.minBy { i ->
                // Roundoff can invert a collinear run in the projected cap.
                abs(side(loop[i], loop[(i+1)%loop.size], loop[(i+2)%loop.size]))
            }.takeIf { i -> abs(side(loop[i],loop[(i+1)%loop.size],loop[(i+2)%loop.size])) < 1e-7 } ?: return false
            val a=loop[index].array(); val b=loop[(index+1)%loop.size].array()
            val c=loop[(index+2)%loop.size].array()
            CrystalMeshBuilder.emitTriangle(sides[0],a,b,c,-2f)
            CrystalMeshBuilder.emitTriangle(sides[1],a,c,b,-2f)
            loop.removeAt((index+1)%loop.size)
        }
        return true
    }
}
