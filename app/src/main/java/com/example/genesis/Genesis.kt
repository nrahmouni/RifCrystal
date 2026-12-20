package com.example.genesis

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.example.ui.*
import com.example.ui.theme.*
import com.example.ui.components.MiniCrystalCanvas
import com.example.domain.*
import com.example.audio.*
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.update
import java.time.*
import kotlin.math.*

@Composable fun Page(title:String,body:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xff191126),ObsidianVoid)))
        .safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("✧    P H O N O L I T H    ✧",color=CopperGold,fontSize=12.sp)
        Text(title,fontFamily=CormorantFontFamily,color=QuartzIvory,fontSize=34.sp,lineHeight=36.sp,textAlign=TextAlign.Center)
        body()
    }
}
@Composable fun Hint(text:String)=Text(text,color=FeldsparSilver,textAlign=TextAlign.Center,style=MaterialTheme.typography.bodyMedium)
@Composable fun ChooseCity(onPick:(City?)->Unit) {
    val context=LocalContext.current
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(false) }
    var cities by remember { mutableStateOf(emptyList<City>()) }
    LaunchedEffect(search) {
        cities=emptyList()
        if(!selected && search.length>=2) {
            delay(240)
            cities=withContext(Dispatchers.IO) { context.cities(search) }
        }
    }
    OutlinedTextField(search,{search=it;selected=false;onPick(null)},label={Text("Ciudad · opcional")},singleLine=true)
    cities.take(5).forEach { city->TextButton({search=city.title;selected=true;onPick(city)}){Text(city.title)} }
}

fun qr(code:String):Bitmap {
    val m=MultiFormatWriter().encode(code,BarcodeFormat.QR_CODE,640,640)
    return Bitmap.createBitmap(IntArray(640*640){if(m[it%640,it/640]) -16777216 else -1},640,640,Bitmap.Config.ARGB_8888)
}
private fun scan(bitmap:Bitmap):String {
    val w=bitmap.width;val h=bitmap.height
    val p=IntArray(w*h)
    bitmap.getPixels(p,0,w,0,0,w,h)
    return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w,h,p)))).text
}

@Composable fun Genesis(vm:PhonolithViewModel,state:PhonolithUiState,close:()->Unit) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var page by remember { mutableIntStateOf(if(state.origin==null) 0 else 4) }
    var palm by remember { mutableStateOf<Palm?>(null) }
    var front by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(state.origin?.name.orEmpty()) }
    var date by remember { mutableStateOf("") }
    var hour by remember { mutableStateOf("") }
    var city by remember { mutableStateOf<City?>(null) }
    var busy by remember { mutableStateOf(false) }
    val permission=rememberLauncherForActivityResult(RequestPermission()){ if(it) page=1 else error="Puedes elegir una foto sin dar permiso a la cámara." }
    fun runTask(action:suspend ()->Unit){
        if(busy)return
        busy=true; error=""
        scope.launch {
            try { action() } catch(e:Exception) {
                if(e is CancellationException) throw e
                error=when(page){2->"Revisa la fecha y la hora.";3->"Código incorrecto. Prueba otra vez.";else->"Usa una foto nítida con la palma abierta y los cinco dedos visibles."}
            } finally {busy=false}
        }
    }
    val pick=rememberLauncherForActivityResult(GetContent()){ uri:Uri?-> if(uri!=null)runTask {
        val img=withContext(Dispatchers.IO){ctx.readImage(uri)}
        if(page==3) code=withContext(Dispatchers.Default){scan(img)}
        else {
            palm=withContext(Dispatchers.Default) { handModel(ctx).use { requireNotNull(it.analyze(img)) } }
            page=2
        }
    }}
    val save=rememberLauncherForActivityResult(CreateDocument("image/png")){uri->
        if(uri!=null) runTask { withContext(Dispatchers.IO) {
            ctx.contentResolver.openOutputStream(uri)!!.use { qr(state.origin!!.code()).compress(Bitmap.CompressFormat.PNG,100,it) }
        } }
    }
    BackHandler { if(page in 1..3) page=0 else close() }
    Page(listOf("Tu universo interior","Abre la palma","Tu cielo natal","Recupera tu cristal",state.origin?.name.orEmpty())[page]) {
        if(busy) LinearProgressIndicator()
        if(error.isNotBlank()) Hint(error)
        when(page) {
            0->{
                var angle by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(Unit){ while(isActive){delay(32);angle+=.014f} }
                MiniCrystalCanvas(state.specimens.first(),Modifier.size(224.dp),angle)
                Hint("De las líneas de tu mano y el cielo de tu nacimiento surge una joya que canta. Tócala, divídela o respira con ella.")
                Hint("Lectura simbólica · La foto se procesa en el móvil y no se guarda.")
                Button({permission.launch(android.Manifest.permission.CAMERA)},Modifier.fillMaxWidth()){Text("Crear con la cámara")}
                OutlinedButton({pick.launch("image/*")},Modifier.fillMaxWidth()){Text("Elegir foto de mi mano")}
                TextButton({page=3;error=""}){Text("Recuperar mi cristal")}
                TextButton(close){Text("Explorar sin foto")}
            }
            1->{
                Hint("Mantén la mano quieta y bien iluminada durante un instante.")
                key(front){Scanner(front,Modifier.fillMaxWidth().height(360.dp),{palm=it;page=2;error=""},{page=0;error="Prueba con una foto de la galería."})}
                TextButton({front=!front}){Text("Cambiar cámara")}
                TextButton({page=0}){Text("Volver")}
            }
            2->{
                val points=palm!!.points
                Canvas(Modifier.size(180.dp)){
                    fun point(i:Int)=center+points[i]*size.width*.46f
                    points.indices.forEach { i->
                        if(i>0)drawLine(AmethystGlow,point(if(i%4==1)0 else i-1),point(i),3f)
                        drawCircle(CopperGold,5f,point(i))
                    }
                }
                Hint("21 puntos · Tus dedos dan forma a cinco torres. Los pliegues dibujan las vetas.")
                OutlinedTextField(date,{date=it},label={Text("Nacimiento · DD/MM/AAAA")},singleLine=true)
                OutlinedTextField(hour,{hour=it},label={Text("Hora · HH:MM (opcional)")},singleLine=true)
                ChooseCity {city=it}
                Hint("Sin ciudad se usa UTC y el meridiano cero en el ecuador. Sin hora se toma el mediodía.")
                Button({runTask{
                    val parts=date.trim().split("/").map{it.toInt()}
                    val birth=LocalDate.of(parts[2],parts[1],parts[0])
                    val o=Origin.create(birth,hour.takeIf{it.isNotBlank()}?.let{LocalTime.parse(it.trim())},city,palm!!.genes)
                    vm.install(o); close()
                }}){Text("Dar vida a mi cristal")}
            }
            3->{
                Hint("Introduce el código privado GN2 o elige la imagen de tu QR.")
                OutlinedTextField(code,{code=it.trim()},label={Text("Código de recuperación")})
                TextButton({pick.launch("image/*")}){Text("Leer imagen QR")}
                Button({runTask{vm.install(Origin.read(code));close()}}){Text("Restaurar")}
            }
            4->{
                val o=state.origin ?:return@Page
                Hint(o.publicId+"  ·  "+o.date)
                Hint("Sol en "+state.sky?.constellation+" · "+if(o.exact)"Cielo local" else "Cielo aproximado")
                OutlinedTextField(name,{name=it.take(22)},singleLine=true,label={Text("Nombre")})
                TextButton({runTask { vm.install(o.copy(name=name.trim().ifBlank{o.name}));close() }}){Text("Guardar nombre")}
                Hint("Guarda el QR en privado. Quien tenga el código podrá reconstruir tu cristal y leer los datos natales. No incluye el resto de la bóveda.")
                Image(remember(o){qr(o.code()).asImageBitmap()},"QR de recuperación",Modifier.size(195.dp))
                Button({save.launch("Phonolith-privado.png")}){Text("Guardar QR privado")}
                androidx.compose.foundation.text.selection.SelectionContainer { Text(o.code(),fontSize=12.sp) }
                TextButton({page=0}){Text("Crear o recuperar otro · reemplaza el actual")}
                TextButton(close){Text("Volver")}
            }
        }
    }
}

@Composable fun Controls(state:PhonolithUiState,vm:PhonolithViewModel) {
    val ctx=LocalContext.current
    val mix by Music.mix.collectAsState()
    val city by Music.city.collectAsState()
    val playing by Music.playing.collectAsState()
    fun set(m:Mix){Music.mix.value=m}
    Page("El sonido de tu joya") {
        Button({Music.toggle(ctx,state.activeSpecimen!!)}){Text(if(playing)"Pausar" else "Escuchar")}
        Choice(listOf("Original","Viva"),if(mix.live)1 else 0){set(mix.copy(live=it==1))}
        if(state.isCleaved) {
            Hint("Toca una pieza para silenciar su voz")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                state.shards.indices.forEach { i ->
                    FilterChip(i !in mix.muted,{set(mix.copy(muted=if(i in mix.muted) mix.muted-i else mix.muted+i))},{Text("♪ ${i+1}")})
                }
            }
        }
        Hint("Espacio · usa auriculares")
        Choice(Space.entries.map{it.title},mix.space.ordinal){set(mix.copy(space=Space.entries[it]))}
        Hint("Volumen")
        Slider(mix.volume,{set(mix.copy(volume=it))})
        Hint("Movimiento espacial")
        Slider(mix.motion,{set(mix.copy(motion=it))})
        Hint("Temporizador · minutos desde la próxima reproducción")
        Minutes(mix.minutes){set(mix.copy(minutes=it))}
        Hint("Afinación")
        Choice(listOf("440 Hz","432 Hz"),if(mix.tuning==440)0 else 1){set(mix.copy(tuning=if(it==0)440 else 432))}
        val tones=listOf(0,396,528,639,852)
        Hint("Tono continuo opcional · Hz")
        Choice(listOf("Sin tono","396","528","639","852"),tones.indexOf(mix.tone)){set(mix.copy(tone=tones[it]))}
        if(mix.tone>0){ Hint("Diferencia entre oídos · ${mix.beat} Hz");Slider(mix.beat.toFloat(),{set(mix.copy(beat=it.roundToInt()))},valueRange=0f..12f,steps=11) }
        Hint("Clima de ${city.ifEmpty{"tu elección"}} · Open-Meteo recibe las coordenadas de la ciudad, sin GPS.")
        ChooseCity { if(it!=null)Music.choose(ctx,it) }
        if(city.isNotBlank()) TextButton({Music.choose(ctx,null)}){Text("Quitar ciudad")}
        var reduced by remember{mutableStateOf(state.scene.reduced)}
        Row(verticalAlignment=Alignment.CenterVertically){Text("Reducir movimiento   ");Switch(reduced,{reduced=it;vm.reduced(it)})}
        Hint("GeoNames · Open-Meteo · MIT KEMAR, Gardner y Martin · Astronomy Engine")
        TextButton({Music.stop()}){Text("Detener música")}
    }
}
@Composable fun Choice(names:List<String>,selected:Int,action:(Int)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        names.forEachIndexed { i,name->FilterChip(i==selected,{action(i)},{Text(name)}) }
    }
}
@Composable fun Minutes(current:Int,action:(Int)->Unit) {
    val options=listOf(1,3,5,10,15,30,60,0)
    Choice(options.map{if(it==0)"Libre" else "$it"},options.indexOf(current)){ action(options[it]) }
}

@Composable fun Worlds(s:PhonolithUiState,vm:PhonolithViewModel) {
    Page("Universos") {
        ChamberBackdrop.entries.forEach { sky ->
            val tints=listOf(0xff563184,0xff963c19,0xff414b85,0xff196d73,0xff246047,0xff185581,0xff886328,0xff763865)
            Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(tints[sky.ordinal]),SlateElevated)),RoundedCornerShape(22.dp)).clickable {
                vm.selectBackdrop(sky);vm.selectDestination(AppDestination.STUDIO)
            }.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(sky.label,Modifier.weight(1f),fontFamily=CormorantFontFamily,fontSize=26.sp)
                Text(if(s.backdrop==sky)"✦" else "→",color=QuartzIvory)
            }
        }
        s.sky?.let { sky->
            Hint("Tu cielo natal · Sol en "+sky.constellation)
            Canvas(Modifier.size(295.dp)){
                fun at(l:Light):Offset {
                    val a=l.az*PI/180
                    val radius=(90-l.alt)/90*size.width*.46
                    return center+Offset((sin(a)*radius).toFloat(),(-cos(a)*radius).toFloat())
                }
                drawCircle(SlateElevated)
                sky.stars.forEach {drawCircle(QuartzIvory,(3.4-it.mag*.45).toFloat(),at(it))}
                sky.planets.filter{it.alt>0}.forEach {drawCircle(CopperGold,8f,at(it))}
            }
            sky.planets.forEach { Hint("${it.label}  ·  ${it.alt.roundToInt()}° de altura  ·  ${it.az.roundToInt()}° de azimut") }
        }
    }
}

@Composable fun Rituals(vm:PhonolithViewModel) {
    var minutes by remember { mutableIntStateOf(1) }
    var selected by remember { mutableStateOf(Rite.BREATH) }
    var thought by remember { mutableStateOf("") }
    var rise by remember { mutableIntStateOf(4) }
    var fall by remember { mutableIntStateOf(6) }
    Page("Rituales") {
        Hint("Duración en minutos")
        Minutes(minutes){minutes=it}
        if(selected==Rite.RIVER) OutlinedTextField(thought,{thought=it.take(60)},label={Text("Deja ir…")})
        if(selected==Rite.BREATH){
            Hint("Inspira $rise s · Espira $fall s")
            Choice(listOf("3 / 4","4 / 6","5 / 5"),rise-3){ rise=it+3;fall=listOf(4,6,5)[it] }
        }
        Button({vm.startRite(selected,minutes,thought,rise,fall)}){Text("Comenzar · "+selected.label)}
        Rite.entries.forEach { r->
            Column(Modifier.fillMaxWidth().background(if(r==selected) AmethystContainer else SlateElevated,RoundedCornerShape(18.dp))
                .clickable { selected=r }.padding(14.dp)) {
                Text(r.label,fontFamily=CormorantFontFamily,fontSize=23.sp,color=QuartzIvory)
                Text(r.hint,style=MaterialTheme.typography.bodySmall,color=FeldsparSilver)
            }
        }
    }
}
