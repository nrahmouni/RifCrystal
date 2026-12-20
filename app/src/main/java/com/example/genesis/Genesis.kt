package com.example.genesis

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.*
import androidx.activity.result.PickVisualMediaRequest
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
    var captureSignal by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { granted ->
        if (granted) {
            error = ""
            captureSignal = 0
            page = 1
        } else {
            error = "Puedes elegir una foto sin dar permiso a la cámara."
        }
    }
    fun runTask(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = ""
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                android.util.Log.e("PhonolithGenesis", "Action failed on page $page", e)
                error = when (page) {
                    2 -> "Revisa la fecha (DD/MM/AAAA) y la hora (HH:MM)."
                    3 -> "Código QR o GN2 incorrecto. Prueba otra vez."
                    else -> e.message?.takeIf { it.isNotBlank() && it.length < 110 }
                        ?: "Usa una foto nítida con la palma abierta y los dedos visibles."
                }
            } finally {
                busy = false
            }
        }
    }
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri: Uri? ->
        if (uri != null) runTask {
            val img = withContext(Dispatchers.IO) { ctx.readImage(uri) }
            try {
                if (page == 3) {
                    code = withContext(Dispatchers.Default) { scan(img) }
                } else {
                    val (detected, reason) = withContext(Dispatchers.Default) {
                        handModel(ctx).use { it.analyzeWithReason(img) }
                    }
                    if (detected != null) {
                        palm = detected
                        error = ""
                        page = 2
                    } else {
                        error = reason
                    }
                }
            } finally {
                if (!img.isRecycled) img.recycle()
            }
        }
    }
    fun launchPhotoPicker() {
        pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    }
    val save=rememberLauncherForActivityResult(CreateDocument("image/png")){uri->
        if(uri!=null) runTask { withContext(Dispatchers.IO) {
            ctx.contentResolver.openOutputStream(uri)!!.use { qr(state.origin!!.code()).compress(Bitmap.CompressFormat.PNG,100,it) }
        } }
    }
    BackHandler { if (page in 1..3 || page == 5) page = if (page == 5) 4 else 0 else close() }
    val pageTitles = listOf("Tu universo interior", "Abre la palma", "Tu cielo natal", "Recupera tu cristal", state.origin?.name.orEmpty(), "Comprobar afinidad")
    var affinityScore by remember { mutableStateOf<Int?>(null) }
    Page(pageTitles.getOrElse(page) { "" }) {
        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Hint("Analizando tu mano…")
        }
        if (error.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = error,
                    color = QuartzIvory,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
        when(page) {
            0->{
                var angle by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(Unit){ while(isActive){delay(32);angle+=.014f} }
                MiniCrystalCanvas(state.specimens.first(),Modifier.size(224.dp),angle)
                Hint("De las líneas de tu mano y el cielo de tu nacimiento surge una joya que canta. Tócala, divídela o respira con ella.")
                Hint("Lectura simbólica · La foto se procesa en el móvil y no se guarda.")
                Button({permission.launch(android.Manifest.permission.CAMERA)},Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Crear con la cámara")}
                OutlinedButton({launchPhotoPicker()},Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Elegir foto de mi mano")}
                TextButton({page=3;error=""}){Text("Recuperar mi cristal")}
                TextButton(close){Text("Explorar sin foto")}
            }
            1->{
                Hint("Mantén la palma abierta frente a la luz o pulsa Capturar.")
                key(front) {
                    Scanner(
                        front = front,
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                        captureNowSignal = captureSignal,
                        onPalm = {
                            palm = it
                            error = ""
                            page = 2
                        },
                        onFailure = {
                            page = 0
                            error = "No se pudo abrir la cámara. Prueba con una foto de la galería."
                        }
                    )
                }
                Button(
                    onClick = { captureSignal++ },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Capturar ahora")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton({ front = !front }) { Text("Cambiar cámara") }
                    TextButton({ launchPhotoPicker() }) { Text("Elegir foto") }
                }
                TextButton({ page = 0; error = "" }) { Text("Volver") }
            }
            2->{
                val currentPalm = palm ?: run { page = 0; return@Page }
                val points = currentPalm.points
                Canvas(Modifier.size(180.dp)){
                    fun point(i:Int)=center+points[i]*size.width*.46f
                    points.indices.forEach { i->
                        if(i>0)drawLine(AmethystGlow,point(if(i%4==1)0 else i-1),point(i),3f)
                        drawCircle(CopperGold,5f,point(i))
                    }
                }
                Hint("21 puntos · Tus dedos dan forma a cinco torres. Los pliegues dibujan las vetas.")
                val reading = remember(palm) { palm?.reading ?: computePalmReading(palm!!.genes) }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(reading.summary, fontFamily = CormorantFontFamily, color = QuartzIvory, fontSize = 18.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Apertura ${reading.openness}%", fontSize = 11.sp, color = CopperGold)
                            Text("Simetría ${reading.symmetry}%", fontSize = 11.sp, color = CopperGold)
                            Text("Relieve ${reading.relief}%", fontSize = 11.sp, color = CopperGold)
                        }
                    }
                }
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
                TextButton({ launchPhotoPicker() }) { Text("Leer imagen QR") }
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
                OutlinedButton({ affinityScore = null; page = 5 }, Modifier.fillMaxWidth()) {
                    Text("Comprobar afinidad con mi palma")
                }
                affinityScore?.let { score ->
                    Hint("Afinidad geométrica: $score%")
                }
                androidx.compose.foundation.text.selection.SelectionContainer { Text(o.code(),fontSize=12.sp) }
                TextButton({page=0}){Text("Crear o recuperar otro · reemplaza el actual")}
                TextButton(close){Text("Volver")}
            }
            5->{
                val o = state.origin ?: return@Page
                Hint("Escanea de nuevo tu palma para comprobar la afinidad geométrica con tu cristal.")
                key(front) {
                    Scanner(
                        front = front,
                        modifier = Modifier.fillMaxWidth().height(340.dp),
                        onPalm = { scanned ->
                            affinityScore = computeAffinity(o.genes, scanned.genes)
                            page = 4
                        },
                        onFailure = {
                            page = 4
                            error = "No se pudo abrir la cámara para comprobar afinidad."
                        }
                    )
                }
                TextButton({ front = !front }) { Text("Cambiar cámara") }
                TextButton({ page = 4 }) { Text("Cancelar") }
            }
        }
    }
}

@Composable fun Controls(state: PhonolithUiState, vm: PhonolithViewModel) {
    val ctx = LocalContext.current
    val mix by Music.mix.collectAsState()
    val city by Music.city.collectAsState()
    val playing by Music.playing.collectAsState()
    val headphones by Music.headphones.collectAsState()
    val beatHz by Music.activeBeatHz.collectAsState()
    val dna = remember(state.activeSpecimenId, state.activeEmotion) { vm.buildStoneDna() }
    fun set(m: Mix) { Music.mix.value = m }
    Page("El sonido de tu joya") {
        val currentPreset = remember(state.activePresetId) { SoundPresets.get(state.activePresetId) }
        Button({ Music.toggle(ctx, state.activeSpecimen!!, dna) }) {
            Text(if (playing) "Pausar" else "Escuchar")
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text("Música al abrir la app", color = QuartzIvory, fontSize = 15.sp)
                Text("Arranca con el set de tu piedra activa", color = FeldsparSilver, fontSize = 11.sp)
            }
            Switch(checked = state.autoStartMusic, onCheckedChange = { vm.toggleAutoStartMusic() })
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SlateElevated,
            border = BorderStroke(1.dp, CopperGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Santuario #${currentPreset.id.toString().padStart(3, '0')} / 1000",
                    color = CopperGold,
                    fontSize = 12.sp,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = currentPreset.name,
                    fontFamily = CormorantFontFamily,
                    color = QuartzIvory,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center
                )
                Slider(
                    value = currentPreset.id.toFloat(),
                    onValueChange = { vm.selectSoundPreset(it.roundToInt()) },
                    valueRange = 1f..SoundPresets.TOTAL_COUNT.toFloat()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.randomizeSoundPreset() },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Sorpréndeme")
                    }
                    TextButton(
                        onClick = { vm.resetStoneSoundPreset() },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Set de piedra")
                    }
                }
                Hint("Atmósfera (${SoundPresets.atmospheres[currentPreset.atmosphereIdx].label})")
                Choice(SoundPresets.atmospheres.map { it.label }, currentPreset.atmosphereIdx) { aIdx ->
                    vm.selectSoundPreset(SoundPresets.idFrom(aIdx, currentPreset.scaleIdx, currentPreset.cadenceIdx))
                }
                Hint("Escala (${SoundPresets.scales[currentPreset.scaleIdx].label})")
                Choice(SoundPresets.scales.map { it.label }, currentPreset.scaleIdx) { sIdx ->
                    vm.selectSoundPreset(SoundPresets.idFrom(currentPreset.atmosphereIdx, sIdx, currentPreset.cadenceIdx))
                }
                Hint("Cadencia (${SoundPresets.cadences[currentPreset.cadenceIdx].label})")
                Choice(SoundPresets.cadences.map { it.label }, currentPreset.cadenceIdx) { cIdx ->
                    vm.selectSoundPreset(SoundPresets.idFrom(currentPreset.atmosphereIdx, currentPreset.scaleIdx, cIdx))
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SlateElevated,
            border = BorderStroke(1.dp, if (headphones) JadeTourmaline.copy(alpha = 0.5f) else CopperGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (headphones) "Auriculares detectados · Binaural estéreo" else "Altavoz · Pulso isocrónico suave",
                    color = if (headphones) JadeTourmaline else CopperGold,
                    fontSize = 13.sp
                )
                Text(
                    text = "Curva ΔHz de esta piedra: ${"%.1f".format(currentPreset.binauralStartHz)} → ${"%.1f".format(currentPreset.binauralTargetHz)} Hz  (ahora ${"%.1f".format(beatHz)} Hz)",
                    color = FeldsparSilver,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        Hint("Tocar, frotar o dividir tu piedra modula suavemente el pulso y los armónicos.")
        Choice(listOf("Original", "Viva"), if (mix.live) 1 else 0) { set(mix.copy(live = it == 1)) }
        if (state.isCleaved) {
            Hint("Toca una pieza para silenciar su voz")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                state.shards.indices.forEach { i ->
                    FilterChip(i !in mix.muted, { set(mix.copy(muted = if (i in mix.muted) mix.muted - i else mix.muted + i)) }, { Text("♪ ${i + 1}") })
                }
            }
        }
        Hint("Espacio acústico")
        Choice(Space.entries.map { it.title }, mix.space.ordinal) { set(mix.copy(space = Space.entries[it])) }
        Hint("Mezcla · Música (${(mix.musicLevel * 100).roundToInt()}%)")
        Slider(mix.musicLevel, { set(mix.copy(musicLevel = it)) })
        Hint("Mezcla · Binaural / Isocrónico (${(mix.binauralLevel * 100).roundToInt()}%)")
        Slider(mix.binauralLevel, { set(mix.copy(binauralLevel = it)) })
        Hint("Mezcla · Naturaleza orgánica (${(mix.natureLevel * 100).roundToInt()}%)")
        Slider(mix.natureLevel, { set(mix.copy(natureLevel = it)) })
        Hint("Volumen maestro")
        Slider(mix.volume, { set(mix.copy(volume = it)) })
        Hint("Movimiento espacial")
        Slider(mix.motion, { set(mix.copy(motion = it)) })
        Hint("Temporizador · fundido suave de 30 s al final")
        Minutes(mix.minutes) { set(mix.copy(minutes = it)) }
        Hint("Afinación")
        val tuningIdx = when {
            mix.justIntonation -> 2
            mix.tuning == 432 -> 1
            else -> 0
        }
        Choice(listOf("440 Hz", "432 Hz", "Justa"), tuningIdx) { idx ->
            when (idx) {
                0 -> set(mix.copy(tuning = 440, justIntonation = false))
                1 -> set(mix.copy(tuning = 432, justIntonation = false))
                else -> set(mix.copy(tuning = 432, justIntonation = true))
            }
        }
        val tones = listOf(0, 396, 528, 639, 852)
        Hint("Tono continuo opcional · Hz")
        Choice(listOf("Sin tono", "396", "528", "639", "852"), tones.indexOf(mix.tone)) { set(mix.copy(tone = tones[it])) }
        if (mix.tone > 0) {
            Hint("Diferencia entre oídos · ${mix.beat} Hz")
            Slider(mix.beat.toFloat(), { set(mix.copy(beat = it.roundToInt())) }, valueRange = 0f..12f, steps = 11)
        }
        OutlinedButton(
            onClick = { vm.exportBinauralSession(ctx, if (mix.minutes in 1..15) mix.minutes else 3) },
            enabled = !state.exportingSession,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(if (state.exportingSession) "Guardando sesión WAV…" else "Guardar sesión WAV privada")
        }
        Hint("Clima de ${city.ifEmpty { "tu elección" }} · Open-Meteo recibe las coordenadas de la ciudad, sin GPS.")
        ChooseCity { if (it != null) Music.choose(ctx, it) }
        if (city.isNotBlank()) TextButton({ Music.choose(ctx, null) }) { Text("Quitar ciudad") }
        var reduced by remember { mutableStateOf(state.scene.reduced) }
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Reducir movimiento   "); Switch(reduced, { reduced = it; vm.reduced(it) }) }
        Hint("GeoNames · Open-Meteo · MIT KEMAR, Gardner y Martin · Astronomy Engine")
        TextButton({ Music.stop() }) { Text("Detener música") }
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
