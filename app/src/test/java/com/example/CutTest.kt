package com.example
import com.example.domain.*
import com.example.gl.*
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*

class CutTest {
    @Test fun rotatedCutsKeepAllExteriorAndClosedVolume() {
        for(stone in PhoneticCrystallizer.starterSpecimens() + Museum.collection) {
            val mesh=CrystalMeshBuilder.buildSpecimenMesh(stone)
            val v=SolidCut.volume(mesh)
            for(i in 0..5) {
                val n=i*0.49f
                val parts=requireNotNull(SolidCut.clip(mesh,floatArrayOf(cos(n),sin(n),0.17f,-0.032f)))
                assertEquals(v,parts.sumOf(SolidCut::volume),0.0001)
                for(part in parts) closed(part)
                val half=parts.first()
                // At this angle the original stroke passes through air between two quartz points.
                val gap = stone.id == "museum_quartz" && i == 3
                if (gap) assertNull(SolidCut.clip(half,floatArrayOf(-sin(n),cos(n),0f,0.091f)))
                val offset = if (gap) .41f else .091f
                val smaller=requireNotNull(SolidCut.clip(half,floatArrayOf(-sin(n),cos(n),0f,offset)))
                smaller.forEach(::closed)
            }
            assertNull(SolidCut.clip(mesh,floatArrayOf(1f,0f,0f,5f)))
        }
    }

    private fun closed(mesh: CrystalMeshData) {
        val edges=mutableMapOf<Pair<Vec3,Vec3>,Int>()
        val v=mesh.vertexBuffer
        fun p(i:Int)=Vec3(v[i],v[i+1],v[i+2])
        for(i in 0 until mesh.vertexCount*10 step 30) for(j in 0..2) {
            val edge=p(i+j*10) to p(i+((j+1)%3)*10)
            edges[edge]=1+(edges[edge]?:0)
        }
        for((edge,n) in edges) assertEquals(edge.toString(),n,edges[edge.second to edge.first])
    }
}
