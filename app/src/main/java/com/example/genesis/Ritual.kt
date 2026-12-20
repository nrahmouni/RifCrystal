package com.example.genesis

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import com.example.domain.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.*

@Composable fun Ritual(b:Breath,rite:Rite,thought:String,note:(Int)->Unit) {
    val t=b.elapsedMs/1000f
    var path by remember { mutableStateOf(listOf<Offset>()) }
    var gap by remember { mutableFloatStateOf(1f) }
    if(rite==Rite.RAIN) LaunchedEffect(Unit){var i=0;while(true){delay(970);note((i++*5)%6)}}
    if(rite==Rite.RIVER && t<8) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
        Text(thought,color=Color.White.copy(alpha=(1-t/8).coerceIn(0f,1f)),
            modifier=Modifier.offset(y=(t*15).dp).background(ObsidianVoid.copy(alpha=.45f)))
    }
    val gestures=when(rite){
        Rite.STARS->Modifier.pointerInput(Unit){detectTapGestures { path=(path+it).takeLast(10);note(path.size) }}
        Rite.GOLD->Modifier.pointerInput(Unit){ detectDragGestures { change,_ ->
            val last=gap
            gap=((change.position-Offset(size.width/2f,size.height/2f)).getDistance()/size.width*3).coerceIn(0f,1f)
            if(last>.14f && gap<=.14f) note(4)
        } }
        else->Modifier
    }
    Canvas(Modifier.fillMaxSize().then(gestures)) {
        val r=size.minDimension*.42f
        fun pos(a:Float,dist:Float)=center+Offset(cos(a),sin(a))*dist
        when(rite){
            Rite.GARDEN,Rite.BLOOM->repeat(16){i->
                val angle=i*22.5f+t*2
                val growth=if(rite==Rite.GARDEN) min(1f,(b.cycle+1)/6f) else b.amplitude
                rotate(angle){
                    val end=center-Offset(0f,r*(.56f+.5f*growth))
                    val petal=Path().apply {
                        moveTo(center.x,center.y)
                        quadraticTo(center.x-r*.3f,end.y+r*.2f,end.x,end.y)
                        quadraticTo(center.x+r*.3f,end.y+r*.2f,center.x,center.y)
                    }
                    drawPath(petal,if(rite==Rite.GARDEN) JadeTourmaline else AmethystSoft,alpha=.55f,style=Stroke(2f))
                    drawCircle(CopperGold,3f,end)
                }
            }
            Rite.ORBIT,Rite.BREATH->{
                val radius=r*(.69f+b.amplitude*.32f)
                drawCircle(CopperGold.copy(alpha=.55f),radius,style=Stroke(2f))
                drawCircle(CopperGold,9.dp.toPx(),pos(t*.56f,radius))
            }
            Rite.STARS->{
                path.zipWithNext().forEach {drawLine(CopperGold,it.first,it.second,3f)}
                path.forEach {drawCircle(QuartzIvory,9f,it)}
            }
            Rite.GOLD->for(sign in listOf(-1,1)){
                val p=Path()
                for(i in 0..16){
                    val x=center.x+sign*r*gap*.62f+sin(i*4f)*r*.05f
                    val y=center.y-r+i*r/8
                    if(i==0)p.moveTo(x,y) else p.lineTo(x,y)
                }
                drawPath(p,CopperGold,style=Stroke(if(gap<.15f)9f else 3f))
            }
            Rite.NIGHT->drawRect(Color.Black.copy(alpha=min(.95f,t/50)))
            Rite.RIVER,Rite.RAIN->repeat(52){i->
                val p=Offset(size.width*((i*.618f)%1),size.height*((t*.43f+i*.197f)%1))
                drawLine(AmethystSoft.copy(alpha=.6f),p,p+Offset(2f,19f),2f)
            }
        }
    }
}
