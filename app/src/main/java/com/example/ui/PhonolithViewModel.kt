package com.example.ui
import com.example.domain.Museum

import android.app.Application
import com.example.genesis.*
import com.example.audio.Music
import com.example.domain.Rite
import android.os.SystemClock
import com.example.domain.Breath
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LithophoneAudioEngine
import com.example.audio.StoneDna
import com.example.audio.WavExporter
import com.example.data.MirrorSnapshot
import com.example.data.MirrorVault
import com.example.data.PhonolithDatabase
import com.example.data.SpecimenRepository
import com.example.domain.ChamberBackdrop
import com.example.domain.CrystalShard
import com.example.domain.CuratedLine
import com.example.domain.CuratedLines
import com.example.domain.EmotionalState
import com.example.domain.MirrorEntry
import com.example.domain.MirrorEvolution
import com.example.domain.MirrorProfile
import com.example.domain.PhoneticCrystallizer
import com.example.domain.PhonolithSpecimen
import com.example.domain.ShockwaveEvent
import com.example.domain.StudioTool
import com.example.domain.TiltVector
import com.example.domain.VaultViewMode
import com.example.domain.Vec2
import com.example.sensor.HapticResonator
import com.example.sensor.SeismicTiltSensor
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot

import com.example.audio.LoopQuantizer
import com.example.domain.CircadianMoment
import com.example.domain.CrystalLoop
import com.example.domain.EvolutionEngine
import com.example.domain.EvolutionState
import com.example.domain.FocusSessionState
import com.example.domain.JournalGem
import com.example.domain.LoopEvent
import com.example.domain.LoopLayer
import com.example.domain.NatureSoundMode
import com.example.domain.NobleSpecies
import com.example.domain.SanctuarySchedule
import com.example.domain.StoneCareState
import com.example.domain.StoneStage
import com.example.notify.SanctuaryReminders

enum class AppDestination {
    HOY,
    STUDIO,
    GARDEN,
    WORLDS,
    RITUALS,
    FORGE,
    VAULT
}

@Immutable
data class PhonolithUiState(
    val ready:Boolean=false,
    val intro:Boolean=false,
    val origin:Origin?=null,
    val sky:Sky?=null,
    val rite:Rite=Rite.BREATH,
    val thought:String="",
    val scene: com.example.gl.CutScene = com.example.gl.CutScene(),
    val destination: AppDestination = AppDestination.STUDIO,
    val specimens: List<PhonolithSpecimen> = emptyList(),
    val activeSpecimenId: String = "",
    val shards: List<CrystalShard> = emptyList(),
    val activeTool: StudioTool = StudioTool.STRIKE,
    val backdrop: ChamberBackdrop = ChamberBackdrop.DEEP_NEBULA,
    val tomographyEnabled: Boolean = false,
    val breath: Breath? = null,
    val showFps: Boolean = false,
    val currentFps: Int = 60,
    val muted: Boolean = false,
    val isRecordingAudio: Boolean = false,
    val snapshotRequestId: Long = 0L,
    val shockwaves: List<ShockwaveEvent> = emptyList(),
    val modeEnergies: List<Float> = List(8) { 0f },
    val waveform: List<Float> = List(64) { 0f },
    val rmsEnergy: Float = 0f,
    val lastStruckFrequencyHz: Float? = null,
    val bowPoint: Vec2? = null,
    val cleaveLineStart: Vec2? = null,
    val cleaveLineEnd: Vec2? = null,
    val showCrystallizeSheet: Boolean = false,
    val crystallizeDraft: String = "",
    val draftPreviewSpecimen: PhonolithSpecimen? = null,
    val forgeAlphaId: String = "",
    val forgeBetaId: String = "",
    val forgePressureGpa: Float = 5.4f,
    val forgeTempCelsius: Int = 820,
    val isForging: Boolean = false,
    val forgeProgress: Float = 0f,
    val annealFlash: Float = 0f,
    val vaultViewMode: VaultViewMode = VaultViewMode.LIST,
    val introProgress: Float = 0f,
    val statusBanner: String? = null,
    // Emotional Mirror & private sanctuary state
    val mirrorProfile: MirrorProfile = MirrorProfile(),
    val mirrorEntries: List<MirrorEntry> = emptyList(),
    val favoriteLines: List<String> = emptyList(),
    val activeEmotion: EmotionalState? = null,
    val activeLine: CuratedLine? = null,
    val showArrival: Boolean = false,
    val showLightCapsuleSheet: Boolean = false,
    val showMirrorSheet: Boolean = false,
    val onlyLightMode: Boolean = false,
    val showLightEcho: Boolean = true,
    val lastVisitEpochDay: Long? = null,
    val exportingSession: Boolean = false,
    val activePresetId: Int = 1,
    val autoStartMusic: Boolean = false,
    // Daily Sanctuary ("Un Día con tu Piedra")
    val activeMoment: CircadianMoment = CircadianMoment.forHour(LocalTime.now().hour),
    val dailyIntention: String = "",
    val focusSession: FocusSessionState? = null,
    val evolution: EvolutionState = EvolutionState(),
    val loopPlaying: Boolean = false,
    val loopRecording: Boolean = false,
    val loopStep: Int = 0,
    val loopEvents: List<LoopEvent> = emptyList(),
    val loopMutedLayers: Set<LoopLayer> = emptySet(),
    val savedLoops: List<CrystalLoop> = emptyList(),
    val journalGems: List<JournalGem> = emptyList(),
    val schedule: SanctuarySchedule = SanctuarySchedule(),
    val stoneCare: StoneCareState = StoneCareState(),
    val showWorldCreator: Boolean = false
) {
    val activeSpecimen: PhonolithSpecimen?
        get() = specimens.firstOrNull { it.id == activeSpecimenId } ?: specimens.firstOrNull()

    /** Specimen decorated with the active noble species colors (including Alexandrite day/night shift). */
    val displaySpecimen: PhonolithSpecimen?
        get() {
            val base = activeSpecimen ?: return null
            val sp = evolution.displaySpecies
            if (sp == NobleSpecies.NATURAL) return base
            val hour = LocalTime.now().hour
            return base.copy(
                primaryAccentArgb = sp.primaryForHour(hour),
                secondaryAccentArgb = sp.secondaryForHour(hour),
                mohsHardness = sp.mohsOverride
            )
        }

    val isCleaved: Boolean
        get() = shards.size > 1
}

class PhonolithViewModel(application: Application) : AndroidViewModel(application) {

    private val audioEngine = LithophoneAudioEngine()
    private val tiltSensor = SeismicTiltSensor(application)
    private val haptics = HapticResonator(application)
    private val repository = SpecimenRepository(PhonolithDatabase.getInstance(application).specimenDao())
    private val mirrorVault = MirrorVault(application)
    private var mirrorSnapshot = MirrorSnapshot()
    private val prefs = application.getSharedPreferences("phonolith_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<PhonolithUiState> = _uiState.asStateFlow()

    val tiltState: StateFlow<TiltVector> = tiltSensor.tilt

    private var telemetryJob: Job? = null
    private var forgeJob: Job? = null
    private var bannerJob: Job? = null
    private var focusJob: Job? = null
    private var loopJob: Job? = null
    private var nextShockwaveId = 1L
    private var nextSnapshotId = 1L
    private val history = ArrayDeque<List<CrystalShard>>()
    private var cutting = false
    private var lastBowLoopRecordMs = 0L
    private var lastBirdTrillMs = 0L
    private var lastPolishSaveMs = 0L
    fun undo() {
        val old = history.removeLastOrNull() ?: return
        if (old.firstOrNull()?.id?.startsWith("${_uiState.value.activeSpecimenId}_whole") == true) {
            _uiState.update { it.copy(shards = old) }
        }
    }


    init {
        _uiState.value.scene.move = { id, dx, dy ->
            _uiState.update { st -> st.copy(shards=st.shards.map {
                if(it.id != id) it else it.copy(offsetX=(it.offsetX+dx).coerceIn(-0.88f,0.88f),
                    offsetY=(it.offsetY+dy).coerceIn(-0.88f,0.88f))
            }) }
        }
        observePersistentVault()
        startTelemetryLoop()
        Music.init(application)
        _uiState.value.scene.reduced=prefs.getBoolean("reduced",false)
        viewModelScope.launch {
            val origin = withContext(Dispatchers.IO) { runCatching { OriginStore(application).load() }.getOrNull() }
            val loadedMirror = withContext(Dispatchers.IO) { mirrorVault.load() }
            mirrorSnapshot = loadedMirror
            val today = LocalDate.now().toEpochDay()
            val profile = MirrorEvolution.compute(loadedMirror.entries, today)
            val evolution = computeEvolutionFromSnapshot(loadedMirror, profile)
            val activeIntention = if (loadedMirror.dailyIntentionDay == today) loadedMirror.dailyIntention else ""
            if (origin != null) install(origin, false)
            val showIntro = origin == null && !prefs.getBoolean("guest", false)
            val activeSpec = _uiState.value.activeSpecimen
            val initialPreset = if (activeSpec != null) {
                Music.presetIdForStone(application, activeSpec)
            } else {
                1
            }
            Music.applyPreset(initialPreset)
            val autoEnabled = Music.isAutoStartEnabled(application)
            SanctuaryReminders.sync(application, loadedMirror.schedule)
            _uiState.update {
                it.copy(
                    ready = true,
                    intro = showIntro,
                    showArrival = !showIntro,
                    mirrorProfile = profile,
                    mirrorEntries = loadedMirror.entries,
                    favoriteLines = loadedMirror.favoriteLines,
                    onlyLightMode = loadedMirror.onlyLightMode,
                    showLightEcho = loadedMirror.showLightEcho,
                    lastVisitEpochDay = loadedMirror.lastVisitEpochDay,
                    activePresetId = initialPreset,
                    autoStartMusic = autoEnabled,
                    dailyIntention = activeIntention,
                    evolution = evolution,
                    savedLoops = loadedMirror.savedLoops,
                    journalGems = loadedMirror.journalGems,
                    schedule = loadedMirror.schedule,
                    stoneCare = loadedMirror.stoneCare,
                    loopEvents = loadedMirror.savedLoops.lastOrNull()?.events ?: LoopQuantizer.seedGentleLoop(initialPreset).events
                )
            }
            syncActiveDna()
            if (!showIntro && autoEnabled && !_uiState.value.muted && activeSpec != null) {
                runCatching { Music.play(application, activeSpec, buildStoneDna(activeSpec)) }
            }
        }
    }

    private fun createInitialState(): PhonolithUiState {
        val starters = Museum.collection + PhoneticCrystallizer.starterSpecimens()
        val first = starters.first()
        val second = starters.getOrElse(1) { first }
        val savedBackdropIdx = prefs.getInt("backdrop_idx", 0)
        val backdrop = ChamberBackdrop.entries.getOrElse(savedBackdropIdx) { ChamberBackdrop.DEEP_NEBULA }
        val moment = CircadianMoment.forHour(LocalTime.now().hour)
        return PhonolithUiState(
            destination = AppDestination.HOY,
            activeMoment = moment,
            specimens = starters,
            activeSpecimenId = first.id,
            shards = listOf(PhoneticCrystallizer.createWholeShard(first)),
            backdrop = backdrop,
            forgeAlphaId = first.id,
            forgeBetaId = second.id,
            draftPreviewSpecimen = PhoneticCrystallizer.crystallize("Nebulosa de cristal")
        )
    }

    private fun observePersistentVault() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.seedStartersIfEmpty()
            }
            repository.allSpecimens.collect { records ->
                _uiState.update { current ->
                    val savedList=listOfNotNull(current.origin?.stone())+Museum.collection+records
                    if(savedList.isEmpty()) return@update current
                    val resolvedActive = savedList.firstOrNull { it.id == current.activeSpecimenId }
                        ?: savedList.first()
                    val resolvedAlpha = savedList.firstOrNull { it.id == current.forgeAlphaId }?.id
                        ?: savedList.first().id
                    val resolvedBeta = savedList.firstOrNull { it.id == current.forgeBetaId }?.id
                        ?: savedList.last().id
                    current.copy(
                        specimens = savedList,
                        activeSpecimenId = resolvedActive.id,
                        shards = if (current.activeSpecimenId != resolvedActive.id || current.shards.isEmpty()) {
                            listOf(PhoneticCrystallizer.createWholeShard(resolvedActive))
                        } else current.shards,
                        forgeAlphaId = resolvedAlpha,
                        forgeBetaId = resolvedBeta
                    )
                }
            }
        }
    }

    fun guest() {
        prefs.edit().putBoolean("guest", true).apply()
        _uiState.update { it.copy(intro = false, showArrival = true) }
        val activeSpec = _uiState.value.activeSpecimen
        if (_uiState.value.autoStartMusic && !_uiState.value.muted && activeSpec != null && !Music.playing.value) {
            runCatching { Music.play(getApplication<Application>(), activeSpec, buildStoneDna(activeSpec)) }
        }
    }

    // ---- 1,000 Peaceful Sound Sanctuary Presets ----

    fun selectSoundPreset(presetId: Int) {
        val specimen = _uiState.value.activeSpecimen ?: return
        val safe = presetId.coerceIn(1, com.example.audio.SoundPresets.TOTAL_COUNT)
        Music.savePresetForStone(getApplication<Application>(), specimen.id, safe)
        _uiState.update { it.copy(activePresetId = safe) }
    }

    fun randomizeSoundPreset() {
        val specimen = _uiState.value.activeSpecimen ?: return
        val next = com.example.audio.SoundPresets.randomPeaceful((System.nanoTime() and 0x7FFFFFFFL).toInt()).id
        Music.savePresetForStone(getApplication<Application>(), specimen.id, next)
        _uiState.update { it.copy(activePresetId = next) }
        showTransientBanner("Santuario #$next · ${com.example.audio.SoundPresets.get(next).name.substringBefore(" · ")}")
    }

    fun resetStoneSoundPreset() {
        val specimen = _uiState.value.activeSpecimen ?: return
        val autoId = Music.clearPresetForStone(
            getApplication<Application>(),
            specimen,
            _uiState.value.activeEmotion?.scaleModeIndex ?: -1
        )
        _uiState.update { it.copy(activePresetId = autoId) }
        showTransientBanner("Set original de ${specimen.mineralName}")
    }

    fun toggleAutoStartMusic() {
        val next = !_uiState.value.autoStartMusic
        Music.setAutoStart(getApplication<Application>(), next)
        _uiState.update { it.copy(autoStartMusic = next) }
    }

    // ---- Emotional Mirror & Personalized Binaural DNA ----

    fun buildStoneDna(specimen: PhonolithSpecimen? = _uiState.value.activeSpecimen): StoneDna {
        val state = _uiState.value
        val emotion = state.activeEmotion
        val s = specimen ?: PhoneticCrystallizer.starterSpecimens().first()
        return StoneDna(
            systemOrdinal = s.crystalSystem.ordinal,
            mohs = s.mohsHardness,
            genes = s.genes.orEmpty(),
            kintsugi = state.mirrorProfile.kintsugiLevel,
            emotionOrdinal = emotion?.scaleModeIndex ?: -1,
            binauralStartHz = emotion?.binauralStartHz ?: 8.5f,
            binauralTargetHz = emotion?.binauralTargetHz ?: 7.5f,
            sessionMinutes = Music.mix.value.minutes
        )
    }

    private fun syncActiveDna() {
        Music.activeDna.value = buildStoneDna()
    }

    private fun computeEvolutionFromSnapshot(snap: MirrorSnapshot, profile: MirrorProfile): EvolutionState {
        return EvolutionEngine.compute(
            calmMinutes = snap.calmMinutesTotal,
            journalGems = snap.journalGems.size,
            savedLoops = snap.savedLoops.size,
            distinctDays = profile.totalDays,
            heavyToCalmTransitions = profile.heavyToCalmTransitions,
            selectedStageOrdinal = snap.selectedStageOrdinal,
            selectedSpeciesOrdinal = snap.selectedSpeciesOrdinal
        )
    }

    private fun persistMirror(updated: MirrorSnapshot) {
        mirrorSnapshot = updated
        val today = LocalDate.now().toEpochDay()
        val profile = MirrorEvolution.compute(updated.entries, today)
        val evolution = computeEvolutionFromSnapshot(updated, profile)
        _uiState.update {
            it.copy(
                mirrorProfile = profile,
                mirrorEntries = updated.entries,
                favoriteLines = updated.favoriteLines,
                onlyLightMode = updated.onlyLightMode,
                showLightEcho = updated.showLightEcho,
                lastVisitEpochDay = updated.lastVisitEpochDay,
                dailyIntention = if (updated.dailyIntentionDay == today) updated.dailyIntention else "",
                evolution = evolution,
                savedLoops = updated.savedLoops,
                journalGems = updated.journalGems,
                schedule = updated.schedule,
                stoneCare = updated.stoneCare
            )
        }
        syncActiveDna()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { mirrorVault.save(updated) }
        }
    }

    // ---- Daily Sanctuary: Circadian Rituals, Focus Blocks, Loops, Journal & Evolution ----

    fun selectCircadianMoment(moment: CircadianMoment) {
        _uiState.update { it.copy(activeMoment = moment) }
        selectBackdrop(moment.suggestedWorld)
    }

    fun saveDailyIntention(text: String) {
        val clean = text.trim().take(80)
        val today = LocalDate.now().toEpochDay()
        persistMirror(mirrorSnapshot.copy(dailyIntention = clean, dailyIntentionDay = today, lastVisitEpochDay = today))
        if (clean.isNotEmpty()) {
            _uiState.update { it.copy(annealFlash = 0.55f) }
            showTransientBanner("Intención grabada en tu piedra")
        }
    }

    fun startFocusSession(moment: CircadianMoment, minutes: Int) {
        stopBreathing()
        focusJob?.cancel()
        val safeMinutes = minutes.coerceIn(1, 90)
        val warmUp = if (moment == CircadianMoment.FOCO && safeMinutes >= 15) moment.warmUpSeconds else 0
        selectBackdrop(moment.suggestedWorld)
        val activeSpec = _uiState.value.activeSpecimen
        if (!_uiState.value.muted && activeSpec != null) {
            val presetTarget = when (moment) {
                CircadianMoment.NOCHE -> 590 // Santuario del sueño · Descanso delta · Susurro lento
                CircadianMoment.FOCO -> 903  // Garden/calm focus tone
                CircadianMoment.ALBA -> 200
                else -> _uiState.value.activePresetId
            }.coerceIn(1, 1000)
            Music.mix.update { it.copy(minutes = safeMinutes, space = if (moment == CircadianMoment.NOCHE) com.example.audio.Space.SLEEP else it.space) }
            if (moment == CircadianMoment.NOCHE) {
                Music.applyPreset(presetTarget)
            }
            runCatching { Music.play(getApplication<Application>(), activeSpec, buildStoneDna(activeSpec)) }
        }
        val initial = FocusSessionState(moment = moment, totalMinutes = safeMinutes, warmUpSeconds = warmUp)
        _uiState.update { it.copy(focusSession = initial, destination = AppDestination.HOY) }
        launchFocusTicker()
    }

    private fun launchFocusTicker() {
        focusJob?.cancel()
        focusJob = viewModelScope.launch {
            var accruedMinutes = 0
            while (isActive) {
                delay(1000L)
                val current = _uiState.value.focusSession ?: break
                if (current.isPaused) continue
                val nextElapsed = current.elapsedSeconds + 1
                if (nextElapsed >= current.totalSeconds) {
                    val deltaMin = (current.totalSeconds / 60).coerceAtLeast(1) - accruedMinutes
                    if (deltaMin > 0) addCalmMinutes(deltaMin)
                    _uiState.update { it.copy(focusSession = null, annealFlash = 0.85f) }
                    _uiState.value.activeSpecimen?.let { s ->
                        audioEngine.triggerCrystallizeChime(s.acousticModes)
                    }
                    haptics.pulseForgeComplete()
                    showTransientBanner("Sesión completada · tu piedra guarda esta calma")
                    break
                } else {
                    val fullMinNow = nextElapsed / 60
                    if (fullMinNow > accruedMinutes) {
                        addCalmMinutes(fullMinNow - accruedMinutes)
                        accruedMinutes = fullMinNow
                    }
                    _uiState.update { it.copy(focusSession = current.copy(elapsedSeconds = nextElapsed)) }
                }
            }
        }
    }

    private fun addCalmMinutes(minutes: Int) {
        if (minutes <= 0) return
        persistMirror(
            mirrorSnapshot.copy(
                calmMinutesTotal = mirrorSnapshot.calmMinutesTotal + minutes,
                lastVisitEpochDay = LocalDate.now().toEpochDay()
            )
        )
    }

    fun togglePauseFocusSession() {
        _uiState.update { st ->
            st.copy(focusSession = st.focusSession?.let { it.copy(isPaused = !it.isPaused) })
        }
    }

    fun stopFocusSession() {
        focusJob?.cancel()
        focusJob = null
        val active = _uiState.value.focusSession
        if (active != null && active.elapsedSeconds >= 60) {
            // Credit partial minute only once if not yet counted by ticker; keep safe no-op otherwise.
            showTransientBanner("Pausa guardada con calma")
        }
        _uiState.update { it.copy(focusSession = null) }
    }

    fun startCyclicSigh(minutes: Int = 5) {
        startRite(Rite.SIGH, minutes, thought = _uiState.value.dailyIntention, rise = 4, fall = 6)
    }

    // ---- 4-Layer Quantized Crystal Loop Composer ----

    fun toggleLoopPlay() {
        val next = !_uiState.value.loopPlaying
        if (next) {
            if (_uiState.value.loopEvents.isEmpty()) {
                val seeded = LoopQuantizer.seedGentleLoop(_uiState.value.activePresetId)
                _uiState.update { it.copy(loopEvents = seeded.events, loopPlaying = true) }
            } else {
                _uiState.update { it.copy(loopPlaying = true) }
            }
            startLoopTicker()
        } else {
            loopJob?.cancel()
            loopJob = null
            _uiState.update { it.copy(loopPlaying = false, loopRecording = false) }
        }
    }

    fun toggleLoopRecord() {
        val st = _uiState.value
        val nextRec = !st.loopRecording
        _uiState.update { it.copy(loopRecording = nextRec, loopPlaying = if (nextRec) true else it.loopPlaying) }
        if (nextRec && loopJob?.isActive != true) {
            startLoopTicker()
        }
    }

    private fun startLoopTicker() {
        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            while (isActive && _uiState.value.loopPlaying) {
                val st = _uiState.value
                val step = st.loopStep
                val spec = st.activeSpecimen
                if (spec != null && !st.muted) {
                    val activeEvents = LoopQuantizer.eventsAtStep(st.loopEvents, st.loopMutedLayers, step)
                    activeEvents.forEach { ev ->
                        when (ev.layer) {
                            LoopLayer.STRIKE -> audioEngine.strikeCrystal(spec.acousticModes, ev.pitchMult, spec.mohsHardness, 0.25f, ev.velocity)
                            LoopLayer.BOW -> audioEngine.strikeCrystal(spec.acousticModes, ev.pitchMult, (spec.mohsHardness - 1f).coerceAtLeast(4f), 0.12f, ev.velocity * 0.72f)
                            LoopLayer.SHARD -> audioEngine.strikeCrystal(spec.acousticModes, (ev.pitchMult * 1.25f).coerceAtMost(2.5f), 9.0f, 0.6f, ev.velocity * 0.65f)
                            LoopLayer.DROP -> audioEngine.strikeCrystal(spec.acousticModes, ev.pitchMult, 5.5f, 0.45f, ev.velocity * 0.58f)
                        }
                    }
                    if (activeEvents.isNotEmpty()) {
                        Music.notifyInteraction(energyBoost = 0.28f, accent = 0.35f, pitchHint = 0.5f)
                    }
                }
                delay(LoopQuantizer.stepIntervalMs(_uiState.value.activePresetId))
                _uiState.update { cur -> cur.copy(loopStep = (cur.loopStep + 1) % LoopQuantizer.STEP_COUNT) }
            }
        }
    }

    fun toggleLoopLayerMute(layer: LoopLayer) {
        _uiState.update { st ->
            val next = if (layer in st.loopMutedLayers) st.loopMutedLayers - layer else st.loopMutedLayers + layer
            st.copy(loopMutedLayers = next)
        }
    }

    fun addDropToLoop() {
        val st = _uiState.value
        val spec = st.activeSpecimen ?: return
        val pitch = floatArrayOf(1.25f, 1.5f, 1.667f, 2.0f)[st.loopStep % 4]
        audioEngine.strikeCrystal(spec.acousticModes, pitch, 5.5f, 0.4f, 0.55f)
        val updated = LoopQuantizer.addOrReplace(st.loopEvents, st.loopStep, LoopLayer.DROP, pitch, 0.55f)
        _uiState.update { it.copy(loopEvents = updated, annealFlash = 0.18f) }
    }

    fun clearLoopLayer(layer: LoopLayer) {
        _uiState.update { it.copy(loopEvents = LoopQuantizer.clearLayer(it.loopEvents, layer)) }
    }

    fun clearAllLoopEvents() {
        _uiState.update { it.copy(loopEvents = emptyList(), loopRecording = false) }
    }

    fun saveCurrentLoop(name: String) {
        val st = _uiState.value
        if (st.loopEvents.isEmpty()) {
            showTransientBanner("Toca o graba una capa antes de guardar")
            return
        }
        val cleanName = name.trim().ifBlank { "Pieza #${st.savedLoops.size + 1}" }.take(32)
        val loop = CrystalLoop(
            id = "loop_${System.currentTimeMillis()}",
            name = cleanName,
            presetId = st.activePresetId,
            events = st.loopEvents,
            mutedLayers = st.loopMutedLayers
        )
        persistMirror(mirrorSnapshot.copy(savedLoops = mirrorSnapshot.savedLoops + loop))
        _uiState.update { it.copy(loopRecording = false, annealFlash = 0.55f) }
        showTransientBanner("Bucle «$cleanName» guardado en tu jardín")
    }

    fun loadSavedLoop(loop: CrystalLoop) {
        selectSoundPreset(loop.presetId)
        _uiState.update {
            it.copy(
                loopEvents = loop.events,
                loopMutedLayers = loop.mutedLayers,
                loopStep = 0,
                loopPlaying = true
            )
        }
        startLoopTicker()
        showTransientBanner("Sonando «${loop.name}»")
    }

    fun deleteSavedLoop(loopId: String) {
        persistMirror(mirrorSnapshot.copy(savedLoops = mirrorSnapshot.savedLoops.filterNot { it.id == loopId }))
    }

    private fun maybeRecordLoopEvent(layer: LoopLayer, pitchMult: Float, velocity: Float) {
        val st = _uiState.value
        if (!st.loopRecording) return
        val updated = LoopQuantizer.addOrReplace(st.loopEvents, st.loopStep, layer, pitchMult, velocity)
        _uiState.update { it.copy(loopEvents = updated) }
    }

    // ---- Journal Gems (Reflect & Crystallize / Release to River) ----

    fun crystallizeJournalGem(text: String, emotion: EmotionalState, isRelease: Boolean) {
        val clean = text.trim().take(180)
        if (clean.isEmpty()) return
        val today = LocalDate.now().toEpochDay()
        var specId = ""
        if (!isRelease) {
            val spec = PhoneticCrystallizer.crystallize(clean.take(48))
            specId = spec.id
            viewModelScope.launch(Dispatchers.IO) { repository.save(spec) }
            audioEngine.triggerCrystallizeChime(spec.acousticModes)
            haptics.pulseForgeComplete()
        } else {
            _uiState.value.activeSpecimen?.let { s ->
                audioEngine.strikeCrystal(s.acousticModes, 0.75f, 5.0f, 0.3f, 0.45f)
            }
        }
        val gem = JournalGem(
            id = "gem_${System.currentTimeMillis()}",
            epochDay = today,
            createdAtMs = System.currentTimeMillis(),
            emotion = emotion,
            text = clean,
            specimenId = specId,
            isRelease = isRelease
        )
        persistMirror(
            mirrorSnapshot.copy(
                journalGems = mirrorSnapshot.journalGems + gem,
                lastVisitEpochDay = today
            )
        )
        _uiState.update { it.copy(annealFlash = 0.65f) }
        showTransientBanner(if (isRelease) "Soltado al agua en calma" else "Nueva gema plantada en tu jardín")
    }

    // ---- Evolution Gallery Selection ----

    fun selectEvolutionStage(stage: StoneStage) {
        val st = _uiState.value
        if (stage.requiredEssence > st.evolution.essence) {
            showTransientBanner("Se revela al alcanzar ${stage.requiredEssence} de esencia serena")
            return
        }
        persistMirror(mirrorSnapshot.copy(selectedStageOrdinal = stage.ordinal))
        _uiState.update { it.copy(annealFlash = 0.75f) }
        st.activeSpecimen?.let { audioEngine.triggerCrystallizeChime(it.acousticModes) }
    }

    fun selectNobleSpecies(species: NobleSpecies) {
        val st = _uiState.value
        if (species.requiredEssence > st.evolution.essence) {
            showTransientBanner("Se revela al alcanzar ${species.requiredEssence} de esencia serena")
            return
        }
        persistMirror(mirrorSnapshot.copy(selectedSpeciesOrdinal = species.ordinal))
        _uiState.update { it.copy(annealFlash = 0.68f) }
        st.activeSpecimen?.let { audioEngine.triggerCrystallizeChime(it.acousticModes) }
    }

    // ---- Gentle Dawn / Night Reminders ----

    fun updateSchedule(schedule: SanctuarySchedule) {
        persistMirror(mirrorSnapshot.copy(schedule = schedule))
        SanctuaryReminders.sync(getApplication<Application>(), schedule)
    }

    // ---- Stone Care (Limpiar / Pulir / Transformar) & Nature Voices ----

    fun openWorldCreator() {
        _uiState.update { it.copy(showWorldCreator = true) }
    }

    fun closeWorldCreator() {
        _uiState.update { it.copy(showWorldCreator = false) }
    }

    fun setNatureSoundMode(mode: NatureSoundMode) {
        persistMirror(mirrorSnapshot.copy(stoneCare = mirrorSnapshot.stoneCare.copy(natureMode = mode)))
    }

    fun createCustomWorldStone(
        name: String,
        stage: StoneStage,
        species: NobleSpecies,
        backdrop: ChamberBackdrop,
        natureMode: NatureSoundMode
    ) {
        val cleanName = name.trim().ifBlank { "Mi piedra viva" }.take(36)
        val base = PhoneticCrystallizer.crystallize(cleanName)
        val hour = LocalTime.now().hour
        val custom = base.copy(
            mineralName = cleanName,
            primaryAccentArgb = species.primaryForHour(hour),
            secondaryAccentArgb = species.secondaryForHour(hour),
            mohsHardness = species.mohsOverride
        )
        viewModelScope.launch(Dispatchers.IO) { repository.save(custom) }
        selectBackdrop(backdrop)
        val updatedCare = mirrorSnapshot.stoneCare.copy(natureMode = natureMode)
        persistMirror(
            mirrorSnapshot.copy(
                selectedStageOrdinal = stage.ordinal,
                selectedSpeciesOrdinal = species.ordinal,
                stoneCare = updatedCare,
                calmMinutesTotal = mirrorSnapshot.calmMinutesTotal + 5
            )
        )
        history.clear()
        _uiState.update {
            it.copy(
                activeSpecimenId = custom.id,
                shards = listOf(PhoneticCrystallizer.createWholeShard(custom)),
                showWorldCreator = false,
                destination = AppDestination.STUDIO,
                annealFlash = 1.0f,
                lastStruckFrequencyHz = custom.fundamentalHz
            )
        }
        audioEngine.triggerTransformChime(custom.acousticModes)
        if (natureMode == NatureSoundMode.ALL || natureMode == NatureSoundMode.BIRDS) {
            audioEngine.triggerBirdTrill(0.65f)
        }
        haptics.pulseForgeComplete()
        showTransientBanner("Tu mundo «$cleanName» ha cobrado vida")
    }

    private fun advanceStoneCare(next: StoneCareState, saveNow: Boolean = true) {
        val completed = next.isComplete
        val finalCare = if (completed) next.blossomNext() else next
        val nextCalm = if (completed) mirrorSnapshot.calmMinutesTotal + 15 else mirrorSnapshot.calmMinutesTotal
        val snap = mirrorSnapshot.copy(stoneCare = finalCare, calmMinutesTotal = nextCalm)
        if (saveNow || completed) {
            persistMirror(snap)
        } else {
            mirrorSnapshot = snap
            _uiState.update { it.copy(stoneCare = finalCare) }
        }
        if (completed) {
            _uiState.value.activeSpecimen?.let { s ->
                audioEngine.triggerTransformChime(s.acousticModes)
            }
            audioEngine.triggerBirdTrill(0.75f)
            haptics.pulseForgeComplete()
            _uiState.update { it.copy(annealFlash = 1.0f) }
            showTransientBanner("Florecimiento completo · +15 esencia para tu piedra")
        }
    }

    fun selectEmotion(state: EmotionalState, intensity: Float = 0.68f, customWord: String = "") {
        val now = LocalDate.now()
        val time = LocalTime.now()
        val entry = MirrorEntry(
            epochDay = now.toEpochDay(),
            epochMs = System.currentTimeMillis(),
            state = state,
            intensity = intensity.coerceIn(0.25f, 1f),
            customWord = customWord.take(20)
        )
        val line = if (_uiState.value.onlyLightMode) {
            null
        } else {
            val capsules = mirrorSnapshot.entries.filter { it.lightNote.isNotBlank() }
            if (state.isHeavy && mirrorSnapshot.showLightEcho && capsules.isNotEmpty() && (mirrorSnapshot.entries.size % 3 == 0)) {
                val echoed = capsules.last()
                CuratedLine("echo_${echoed.epochMs}", "«${echoed.lightNote}»", setOf(state))
            } else {
                CuratedLines.pick(state, time.hour, now.monthValue, mirrorSnapshot.recentLineIds)
            }
        }
        val nextRecent = if (line != null && !line.id.startsWith("echo_")) {
            (mirrorSnapshot.recentLineIds + line.id).takeLast(18)
        } else {
            mirrorSnapshot.recentLineIds
        }
        val nextSnapshot = mirrorSnapshot.copy(
            entries = mirrorSnapshot.entries + entry,
            recentLineIds = nextRecent,
            lastVisitEpochDay = now.toEpochDay()
        )
        persistMirror(nextSnapshot)
        selectBackdrop(state.suggestedWorld)
        _uiState.update {
            it.copy(
                activeEmotion = state,
                activeLine = line,
                showArrival = false,
                annealFlash = 0.48f
            )
        }
        syncActiveDna()
    }

    fun dismissArrival() {
        val today = LocalDate.now().toEpochDay()
        if (mirrorSnapshot.lastVisitEpochDay != today) {
            persistMirror(mirrorSnapshot.copy(lastVisitEpochDay = today))
        }
        _uiState.update { it.copy(showArrival = false) }
    }

    fun reopenArrival() {
        _uiState.update { it.copy(showArrival = true) }
    }

    fun openLightCapsule() {
        _uiState.update { it.copy(showLightCapsuleSheet = true) }
    }

    fun closeLightCapsule() {
        _uiState.update { it.copy(showLightCapsuleSheet = false) }
    }

    fun saveLightCapsule(note: String) {
        val clean = note.trim().take(96)
        if (clean.isEmpty()) return
        val today = LocalDate.now().toEpochDay()
        val entry = MirrorEntry(
            epochDay = today,
            epochMs = System.currentTimeMillis(),
            state = _uiState.value.activeEmotion ?: EmotionalState.GRATITUD,
            intensity = 0.90f,
            lightNote = clean
        )
        persistMirror(
            mirrorSnapshot.copy(
                entries = mirrorSnapshot.entries + entry,
                lastVisitEpochDay = today
            )
        )
        _uiState.update { it.copy(showLightCapsuleSheet = false, annealFlash = 0.55f) }
        showTransientBanner("Luz guardada en tu espejo")
    }

    fun openMirrorSheet() {
        _uiState.update { it.copy(showMirrorSheet = true) }
    }

    fun closeMirrorSheet() {
        _uiState.update { it.copy(showMirrorSheet = false) }
    }

    fun toggleFavoriteLine(text: String) {
        val current = mirrorSnapshot.favoriteLines
        val updated = if (text in current) current - text else current + text
        persistMirror(mirrorSnapshot.copy(favoriteLines = updated))
        showTransientBanner(if (text in updated) "Verso guardado" else "Verso retirado")
    }

    fun toggleOnlyLightMode() {
        val next = !mirrorSnapshot.onlyLightMode
        persistMirror(mirrorSnapshot.copy(onlyLightMode = next))
        if (next) _uiState.update { it.copy(activeLine = null) }
    }

    fun toggleLightEcho() {
        persistMirror(mirrorSnapshot.copy(showLightEcho = !mirrorSnapshot.showLightEcho))
    }

    fun clearMirror() {
        viewModelScope.launch(Dispatchers.IO) { mirrorVault.clear() }
        mirrorSnapshot = MirrorSnapshot()
        _uiState.update {
            it.copy(
                mirrorProfile = MirrorProfile(),
                mirrorEntries = emptyList(),
                favoriteLines = emptyList(),
                activeEmotion = null,
                activeLine = null,
                onlyLightMode = false,
                showLightEcho = true,
                lastVisitEpochDay = null
            )
        }
        syncActiveDna()
        showTransientBanner("Espejo reiniciado")
    }

    fun exportBinauralSession(context: Context, minutes: Int) {
        val specimen = _uiState.value.activeSpecimen ?: return
        if (_uiState.value.exportingSession) return
        val safeMinutes = if (minutes <= 0) 5 else minutes.coerceAtMost(15)
        _uiState.update { it.copy(exportingSession = true) }
        showTransientBanner("Tejiendo sesión de $safeMinutes min…")
        viewModelScope.launch {
            val file = Music.exportSession(context, specimen, buildStoneDna(specimen), Music.mix.value, safeMinutes)
            _uiState.update { it.copy(exportingSession = false) }
            if (file != null) {
                WavExporter.shareFile(context, file, "audio/wav", "Sesión binaural · ${specimen.mineralName}")
            } else {
                showTransientBanner("No se pudo exportar la sesión")
            }
        }
    }
    fun reduced(value:Boolean) {
        prefs.edit().putBoolean("reduced",value).apply()
        _uiState.value.scene.reduced=value
    }
    suspend fun install(origin:Origin,save:Boolean=true) {
        val ctx=getApplication<Application>()
        val sky=withContext(Dispatchers.IO) {
            val result=ctx.assets.open("stars.tsv").bufferedReader().useLines { origin.sky(it) }
            if(save) OriginStore(ctx).save(origin)
            result
        }
        val s=origin.stone()
        history.clear()
        _uiState.update { it.copy(origin=origin,sky=sky,activeSpecimenId=s.id,
            specimens=listOf(s)+it.specimens.filterNot { old -> old.id.startsWith("natal_") },
            shards=listOf(PhoneticCrystallizer.createWholeShard(s)),intro=false,
            lastStruckFrequencyHz=s.fundamentalHz,destination=AppDestination.STUDIO,
            backdrop=if(save) ChamberBackdrop.NATIVUS else it.backdrop) }
        if(save) {
            selectBackdrop(ChamberBackdrop.NATIVUS)
            audioEngine.triggerCrystallizeChime(s.acousticModes)
        }
    }

    fun ritualNote(n:Int) {
        val stone=_uiState.value.activeSpecimen ?: return
        audioEngine.strikeCrystal(stone.acousticModes,floatArrayOf(1f,1.125f,1.25f,1.5f,1.67f,2f)[n%6],7f,0.2f,0.29f)
    }

    fun onHostResume() {
        audioEngine.setMuted(_uiState.value.muted)
        audioEngine.start()
        tiltSensor.start()
        val st = _uiState.value
        val activeSpec = st.activeSpecimen
        if (st.ready && !st.intro && st.autoStartMusic && !st.muted && activeSpec != null && !Music.playing.value) {
            runCatching { Music.play(getApplication<Application>(), activeSpec, buildStoneDna(activeSpec)) }
        }
    }

    fun onHostPause() {
        stopBreathing()
        audioEngine.setMuted(true)
        audioEngine.stopBow()
        audioEngine.setForgeDrone(0f, 0f)
        tiltSensor.stop()
    }

    fun selectDestination(dest: AppDestination) {
        stopBreathing()
        if (dest != AppDestination.FORGE && _uiState.value.isForging) {
            forgeJob?.cancel()
            audioEngine.setForgeDrone(0f, 0f)
            _uiState.update { it.copy(isForging = false, forgeProgress = 0f) }
        }
        if (dest != AppDestination.STUDIO) {
            audioEngine.stopBow()
        }
        _uiState.update {
            it.copy(
                destination = dest,
                breath = null,
                bowPoint = null,
                cleaveLineStart = null,
                cleaveLineEnd = null
            )
        }
    }

    fun selectTool(tool: StudioTool) {
        audioEngine.stopBow()
        _uiState.update {
            it.copy(
                activeTool = tool,
                bowPoint = null,
                cleaveLineStart = null,
                cleaveLineEnd = null
            )
        }
    }

    fun selectBackdrop(backdrop: ChamberBackdrop) {
        prefs.edit().putInt("backdrop_idx", backdrop.ordinal).apply()
        Music.mix.update { it.copy(world=backdrop.shaderIndex) }
        _uiState.update { it.copy(backdrop = backdrop) }
    }

    private var breathingJob: Job? = null

    private fun stopBreathing() {
        breathingJob?.cancel()
        breathingJob = null
        Music.mix.update { it.copy(breathPhase = 0f) }
        _uiState.update { it.copy(breath = null, thought = "") }
    }

    fun toggleBreathing() {
        if (_uiState.value.breath != null) return stopBreathing()
        startRite(Rite.BREATH,1)
    }
    fun startRite(rite:Rite,minutes:Int,thought:String="",rise:Int=4,fall:Int=6) {
        stopBreathing()
        val specimen=_uiState.value.activeSpecimen ?: return
        val duration=if(minutes==0) Long.MAX_VALUE else minutes*60000L
        audioEngine.stopBow()
        _uiState.update { it.copy(rite=rite,thought=thought,destination=AppDestination.STUDIO) }
        if(rite==Rite.NIGHT || rite==Rite.ORBIT) {
            Music.mix.update { it.copy(minutes=minutes,space=if(rite==Rite.NIGHT) com.example.audio.Space.SLEEP else com.example.audio.Space.ORBIT) }
            if(!_uiState.value.muted) Music.play(getApplication<Application>(),specimen)
        }
        breathingJob = viewModelScope.launch {
            val start = SystemClock.elapsedRealtime()
            var lastInhale: Boolean? = null
            var lastSip = false
            val isSigh = rite == Rite.SIGH
            while (isActive) {
                val elapsed = SystemClock.elapsedRealtime() - start
                if (elapsed >= duration) break
                val breath = Breath(elapsed, duration, rise * 1000, fall * 1000, twoStageInhale = isSigh)
                Music.mix.update { it.copy(breathPhase = breath.amplitude) }
                if (rite in listOf(Rite.BREATH, Rite.BLOOM, Rite.GARDEN, Rite.LANTERN, Rite.SIGH) && lastInhale != breath.inhale) {
                    audioEngine.strikeCrystal(
                        specimen.acousticModes, breath.pitch,
                        specimen.mohsHardness, 0.1f, 0.32f
                    )
                    lastInhale = breath.inhale
                    lastSip = false
                }
                if (isSigh && breath.secondSip && !lastSip) {
                    audioEngine.strikeCrystal(
                        specimen.acousticModes, (breath.pitch * 1.125f).coerceAtMost(2.2f),
                        specimen.mohsHardness, 0.22f, 0.20f
                    )
                    lastSip = true
                }
                _uiState.update { it.copy(breath = breath) }
                delay(32)
            }
            if (duration in 60_000L..3_600_000L) {
                addCalmMinutes((duration / 60_000L).toInt().coerceAtLeast(1))
            }
            Music.mix.update { it.copy(breathPhase = 0f) }
            _uiState.update { it.copy(breath = null, thought = "") }
        }
    }

    fun toggleTomography() {
        _uiState.update { it.copy(tomographyEnabled = !it.tomographyEnabled) }
    }

    fun toggleFps() {
        _uiState.update { it.copy(showFps = !it.showFps) }
    }

    fun onFpsSample(fps: Int) {
        if (_uiState.value.currentFps != fps) {
            _uiState.update { it.copy(currentFps = fps) }
        }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.muted
        if(nextMuted) Music.stop()
        audioEngine.setMuted(nextMuted)
        _uiState.update { it.copy(muted = nextMuted) }
    }

    fun setVaultViewMode(mode: VaultViewMode) {
        _uiState.update { it.copy(vaultViewMode = mode) }
    }

    fun requestSnapshotCapture() {
        _uiState.update { it.copy(snapshotRequestId = nextSnapshotId++) }
    }

    fun handleCapturedSnapshot(context: Context, bitmap: Bitmap?) {
        _uiState.update { it.copy(snapshotRequestId = 0L) }
        if (bitmap == null) {
            showTransientBanner("No se pudo capturar la imagen")
            return
        }
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                try {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val out = File(dir, "phonolith_crystal_${System.currentTimeMillis()}.png")
                    FileOutputStream(out).use { fos ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    }
                    out
                } catch (_: Throwable) {
                    null
                }
            }
            if (file != null) {
                WavExporter.shareFile(context, file, "image/png", context.getString(com.example.R.string.share_snapshot_title))
            } else {
                showTransientBanner("Error al guardar captura")
            }
        }
    }

    fun toggleAudioRecording(context: Context) {
        val state = _uiState.value
        if (!state.isRecordingAudio) {
            audioEngine.startRecording()
            _uiState.update { it.copy(isRecordingAudio = true) }
            showTransientBanner(context.getString(com.example.R.string.toast_recording))
        } else {
            _uiState.update { it.copy(isRecordingAudio = false) }
            viewModelScope.launch {
                val samples = withContext(Dispatchers.Default) { audioEngine.stopRecording() }
                if (samples.size < 4000) {
                    showTransientBanner("Toca el cristal para grabar sonido primero")
                    return@launch
                }
                val file = withContext(Dispatchers.IO) {
                    try {
                        WavExporter.writeWavFile(context, samples)
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (file != null) {
                    WavExporter.shareFile(context, file, "audio/wav", context.getString(com.example.R.string.share_audio_title))
                }
            }
        }
    }

    private fun showTransientBanner(message: String) {
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            _uiState.update { it.copy(statusBanner = message) }
            delay(2600L)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    fun selectSpecimen(specimenId: String, navigateToStudio: Boolean = true) {
        val specimen = _uiState.value.specimens.firstOrNull { it.id == specimenId } ?: return
        audioEngine.stopBow()
        history.clear()
        _uiState.update {
            it.copy(
                activeSpecimenId = specimen.id,
                shards = listOf(PhoneticCrystallizer.createWholeShard(specimen)),
                lastStruckFrequencyHz = specimen.fundamentalHz,
                shockwaves = emptyList(),
                destination = if (navigateToStudio) AppDestination.STUDIO else it.destination,
                annealFlash = 0.85f
            )
        }
        audioEngine.triggerCrystallizeChime(specimen.acousticModes)
        haptics.pulseStrike(specimen.mohsHardness, 0.55f)
        val presetId = Music.presetIdForStone(getApplication<Application>(), specimen, _uiState.value.activeEmotion?.scaleModeIndex ?: -1)
        Music.applyPreset(presetId)
        _uiState.update { it.copy(activePresetId = presetId) }
        syncActiveDna()
        if ((Music.playing.value || _uiState.value.autoStartMusic) && !_uiState.value.muted) {
            runCatching { Music.play(getApplication<Application>(), specimen, buildStoneDna(specimen)) }
        }
    }

    fun deleteSpecimen(specimenId: String) {
        val current = _uiState.value
        if (specimenId.startsWith("museum_") || specimenId.startsWith("natal_") || current.specimens.size <= 1) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteById(specimenId)
        }
    }

    fun onCrystalStrike(normalizedPoint: Vec2) {
        val state = _uiState.value
        val specimen = state.activeSpecimen ?: return

        val hitId=if(state.isCleaved) state.scene.hit(normalizedPoint) else null
        val hitShard=state.shards.firstOrNull { !state.isCleaved || it.id==hitId } ?: return
        val worldCenter = PhoneticCrystallizer.shardLocalToWorld(hitShard.centroid, hitShard)
        val distFromCenter = hypot(normalizedPoint.x - worldCenter.x, normalizedPoint.y - worldCenter.y)
        val veinBandShift = 1f + ((-normalizedPoint.y).coerceIn(-0.45f, 0.45f) * 0.24f)
        val finalPitchMult = hitShard.pitchMultiplier * veinBandShift
        val veinColor = specimen.veins[hitShard.veinIndex % specimen.veins.size].argbColor

        audioEngine.strikeCrystal(
            modes = specimen.acousticModes,
            pitchMultiplier = finalPitchMult,
            hardnessMohs = specimen.mohsHardness,
            strikeOffsetFromCenter = distFromCenter.coerceIn(0f, 1f),
            velocity = 0.72f
        )
        val pitchHint = ((-normalizedPoint.y + 1f) * 0.5f).coerceIn(0f, 1f)
        when (_uiState.value.stoneCare.natureMode) {
            NatureSoundMode.ALL, NatureSoundMode.DROPS -> audioEngine.triggerCleanDrop(specimen.acousticModes, pitchHint)
            NatureSoundMode.BIRDS -> audioEngine.triggerBirdTrill(pitchHint)
            NatureSoundMode.BREEZE -> audioEngine.triggerTransformChime(specimen.acousticModes)
        }
        Music.notifyInteraction(
            energyBoost = 0.55f,
            accent = 0.75f,
            pitchHint = pitchHint
        )
        maybeRecordLoopEvent(LoopLayer.DROP, finalPitchMult, 0.65f)
        haptics.pulseStrike(specimen.mohsHardness, 0.52f)
        advanceStoneCare(_uiState.value.stoneCare.withClean(12))

        val now = System.currentTimeMillis()
        val wave = ShockwaveEvent(
            id = nextShockwaveId++,
            normalizedX = normalizedPoint.x,
            normalizedY = normalizedPoint.y,
            colorArgb = veinColor,
            createdAtMs = now,
            intensity = 1f
        )

        _uiState.update { current ->
            current.copy(
                shards = current.shards.map { s ->
                    if (s.id == hitShard.id) s.copy(energy = 1f) else s
                },
                shockwaves = (current.shockwaves.filter { now - it.createdAtMs < 1300L } + wave).takeLast(10),
                lastStruckFrequencyHz = specimen.fundamentalHz * finalPitchMult
            )
        }
    }

    fun onDoubleTapDetonate() {
        val specimen = _uiState.value.activeSpecimen ?: return
        audioEngine.triggerTransformChime(specimen.acousticModes)
        if (_uiState.value.stoneCare.natureMode != NatureSoundMode.DROPS) {
            audioEngine.triggerBirdTrill(0.55f)
        }
        Music.notifyInteraction(energyBoost = 0.9f, accent = 0.95f, pitchHint = 0.72f)
        haptics.pulseForgeComplete()
        advanceStoneCare(_uiState.value.stoneCare.withClean(18).withPolish(12))
        val now = System.currentTimeMillis()
        val wave1 = ShockwaveEvent(nextShockwaveId++, 0f, 0f, specimen.primaryAccentArgb, now, 1.8f)
        val wave2 = ShockwaveEvent(nextShockwaveId++, 0f, 0f, specimen.secondaryAccentArgb, now + 90L, 1.4f)
        _uiState.update { current ->
            current.copy(
                shockwaves = (current.shockwaves + wave1 + wave2).takeLast(12),
                annealFlash = 1.0f,
                lastStruckFrequencyHz = specimen.fundamentalHz
            )
        }
    }

    fun onBowMove(normalizedPoint: Vec2, normalizedSpeed: Float) {
        val state = _uiState.value
        val specimen = state.activeSpecimen ?: return

        val hitId=if(state.isCleaved) state.scene.hit(normalizedPoint) else null
        val hoveredShard=state.shards.firstOrNull { !state.isCleaved || it.id==hitId } ?: return audioEngine.stopBow()

        val brightness = ((normalizedPoint.x + 1f) * 0.5f).coerceIn(0.15f, 1f)
        val pitchShift = hoveredShard.pitchMultiplier * (1f + (-normalizedPoint.y * 0.16f))

        audioEngine.updateBow(
            modes = specimen.acousticModes,
            pitchMultiplier = pitchShift,
            speedNormalized = normalizedSpeed.coerceIn(0.15f, 1f),
            positionBrightness = brightness
        )
        Music.notifyInteraction(
            energyBoost = (0.35f + normalizedSpeed * 0.55f).coerceIn(0.35f, 0.9f),
            accent = 0f,
            pitchHint = brightness
        )
        val nowBow = SystemClock.elapsedRealtime()
        if (nowBow - lastBirdTrillMs > 680L) {
            lastBirdTrillMs = nowBow
            when (_uiState.value.stoneCare.natureMode) {
                NatureSoundMode.ALL, NatureSoundMode.BIRDS -> audioEngine.triggerBirdTrill(brightness)
                NatureSoundMode.DROPS -> audioEngine.triggerCleanDrop(specimen.acousticModes, brightness)
                NatureSoundMode.BREEZE -> audioEngine.triggerTransformChime(specimen.acousticModes)
            }
        }
        if (nowBow - lastPolishSaveMs > 260L) {
            lastPolishSaveMs = nowBow
            advanceStoneCare(_uiState.value.stoneCare.withPolish(5), saveNow = false)
        }
        if (nowBow - lastBowLoopRecordMs > 380L) {
            lastBowLoopRecordMs = nowBow
            maybeRecordLoopEvent(LoopLayer.BOW, pitchShift, 0.54f)
        }

        _uiState.update { current ->
            current.copy(
                bowPoint = normalizedPoint,
                lastStruckFrequencyHz = specimen.fundamentalHz * pitchShift,
                shards = current.shards.map { s ->
                    if (s.id == hoveredShard.id) s.copy(energy = (s.energy + 0.18f).coerceAtMost(1f)) else s
                }
            )
        }
    }

    fun onBowEnd() {
        audioEngine.stopBow()
        _uiState.update { it.copy(bowPoint = null) }
    }

    fun onCleaveDragStart(point: Vec2) {
        _uiState.update { it.copy(cleaveLineStart = point, cleaveLineEnd = point) }
    }

    fun onCleaveDragMove(point: Vec2) {
        _uiState.update { it.copy(cleaveLineEnd = point) }
    }

    fun onCleaveDragEnd() {
        val state = _uiState.value
        val start = state.cleaveLineStart
        val end = state.cleaveLineEnd
        val specimen = state.activeSpecimen

        _uiState.update { it.copy(cleaveLineStart = null, cleaveLineEnd = null) }
        if (start == null || end == null || specimen == null) return
        if (cutting) return
        if (state.shards.size >= 8) return showTransientBanner("Ocho piezas · Recócelas para seguir")
        val frame=state.scene.frame
        cutting=true
        viewModelScope.launch {
            try {
                val result=withContext(Dispatchers.Default) {
                    val targets=(0..32).mapNotNull { i ->
                        val p=Vec2(start.x+(end.x-start.x)*i/32f,start.y+(end.y-start.y)*i/32f)
                        frame.minByOrNull { it.depth(p) }?.takeIf { it.depth(p).isFinite() }
                    }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
                    targets.firstNotNullOfOrNull { (view,_) ->
                        state.shards.find { it.id==view.id }?.let { piece ->
                            view.split(piece,start,end)?.let { piece.id to it }
                        }
                    }
                }
                val now=_uiState.value
                if(now.activeSpecimenId!=specimen.id || now.destination!=AppDestination.STUDIO ||
                    now.shards.map{it.id}!=state.shards.map{it.id}) return@launch
                if(result==null) return@launch showTransientBanner("Traza una línea que atraviese el cristal")
                val (id,parts)=result
                history.addLast(state.shards)
                val updated=state.shards.flatMap { if(it.id==id) parts else listOf(it) }
                _uiState.update { it.copy(shards=updated,annealFlash=0.36f,
                    lastStruckFrequencyHz=specimen.fundamentalHz*parts.first().pitchMultiplier) }
                audioEngine.triggerTransformChime(specimen.acousticModes)
                if (_uiState.value.stoneCare.natureMode == NatureSoundMode.ALL || _uiState.value.stoneCare.natureMode == NatureSoundMode.BIRDS) {
                    audioEngine.triggerBirdTrill(0.45f)
                }
                Music.notifyInteraction(energyBoost = 0.80f, accent = 0.85f, pitchHint = 0.80f)
                maybeRecordLoopEvent(LoopLayer.SHARD, parts[0].pitchMultiplier, 0.62f)
                haptics.pulseFracture()
                advanceStoneCare(_uiState.value.stoneCare.withTransform(34))
            } finally { cutting=false }
        }
    }

    fun annealShards() {
        val specimen = _uiState.value.activeSpecimen ?: return
        history.clear()
        audioEngine.triggerTransformChime(specimen.acousticModes)
        audioEngine.triggerBirdTrill(0.6f)
        Music.notifyInteraction(energyBoost = 0.52f, accent = 0.65f, pitchHint = 0.28f)
        haptics.pulseForgeComplete()
        advanceStoneCare(_uiState.value.stoneCare.withTransform(20))
        _uiState.update {
            it.copy(
                shards = listOf(PhoneticCrystallizer.createWholeShard(specimen)),
                annealFlash = 1f,
                lastStruckFrequencyHz = specimen.fundamentalHz
            )
        }
    }

    fun openCrystallizeSheet() {
        _uiState.update {
            val draft = it.crystallizeDraft
            val preview = PhoneticCrystallizer.crystallize(draft.ifBlank { "Nebulosa de cristal" })
            it.copy(showCrystallizeSheet = true, draftPreviewSpecimen = preview)
        }
    }

    fun closeCrystallizeSheet() {
        _uiState.update { it.copy(showCrystallizeSheet = false) }
    }

    fun updateCrystallizeDraft(text: String) {
        val limited = text.take(64)
        val preview = PhoneticCrystallizer.crystallize(limited.ifBlank { "Nebulosa de cristal" })
        _uiState.update {
            it.copy(
                crystallizeDraft = limited,
                draftPreviewSpecimen = preview
            )
        }
    }

    fun confirmCrystallize() {
        val draft = _uiState.value.crystallizeDraft.trim()
        if (draft.isBlank()) return
        val newSpecimen = PhoneticCrystallizer.crystallize(draft)
        history.clear()
        viewModelScope.launch(Dispatchers.IO) {
            repository.save(newSpecimen)
        }
        _uiState.update { current ->
            current.copy(
                activeSpecimenId = newSpecimen.id,
                shards = listOf(PhoneticCrystallizer.createWholeShard(newSpecimen)),
                showCrystallizeSheet = false,
                crystallizeDraft = "",
                destination = AppDestination.STUDIO,
                lastStruckFrequencyHz = newSpecimen.fundamentalHz,
                annealFlash = 1f
            )
        }
        audioEngine.triggerCrystallizeChime(newSpecimen.acousticModes)
        haptics.pulseForgeComplete()
    }

    fun selectForgeAlpha(specimenId: String) {
        _uiState.update { it.copy(forgeAlphaId = specimenId) }
    }

    fun selectForgeBeta(specimenId: String) {
        _uiState.update { it.copy(forgeBetaId = specimenId) }
    }

    fun updateForgePressure(gpa: Float) {
        _uiState.update { it.copy(forgePressureGpa = gpa.coerceIn(0.5f, 12.0f)) }
    }

    fun updateForgeTemperature(celsius: Int) {
        _uiState.update { it.copy(forgeTempCelsius = celsius.coerceIn(200, 1400)) }
    }

    fun startMetamorphicForge() {
        val state = _uiState.value
        if (state.isForging) return
        val alpha = state.specimens.firstOrNull { it.id == state.forgeAlphaId } ?: return
        val beta = state.specimens.firstOrNull { it.id == state.forgeBetaId } ?: return
        if (alpha.id == beta.id) return

        forgeJob?.cancel()
        forgeJob = viewModelScope.launch {
            _uiState.update { it.copy(isForging = true, forgeProgress = 0f) }
            val steps = 38
            for (i in 1..steps) {
                val p = i / steps.toFloat()
                val shakeBoost = tiltState.value.shakeMagnitude * 0.35f
                audioEngine.setForgeDrone(level = (0.35f + p * 0.65f + shakeBoost).coerceAtMost(1f), progress = p)
                _uiState.update { it.copy(forgeProgress = p) }
                if (i % 8 == 0) {
                    haptics.pulseStrike(6.5f + p * 3f, 0.38f + p * 0.45f)
                }
                delay(if (shakeBoost > 0.25f) 26L else 40L)
            }
            audioEngine.setForgeDrone(0f, 0f)

            val latest = _uiState.value
            val hybrid = PhoneticCrystallizer.alloySpecimens(
                alpha = alpha,
                beta = beta,
                pressureGpa = latest.forgePressureGpa,
                tempCelsius = latest.forgeTempCelsius
            )
            withContext(Dispatchers.IO) {
                repository.save(hybrid)
            }
            history.clear()
            _uiState.update { current ->
                current.copy(
                    activeSpecimenId = hybrid.id,
                    shards = listOf(PhoneticCrystallizer.createWholeShard(hybrid)),
                    isForging = false,
                    forgeProgress = 0f,
                    destination = AppDestination.STUDIO,
                    lastStruckFrequencyHz = hybrid.fundamentalHz,
                    annealFlash = 1.2f
                )
            }
            audioEngine.triggerResonanceDetonation(hybrid.acousticModes)
            haptics.pulseForgeComplete()
        }
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            while (isActive) {
                val energies = audioEngine.readModeEnergies().toList()
                val wave = audioEngine.readWaveform().toList()
                val rms = audioEngine.readRms()
                val now = System.currentTimeMillis()
                Music.decayInteraction()
                _uiState.update { current ->
                    val decayedShards = current.shards.map { shard ->
                        if (shard.energy > 0.01f) shard.copy(energy = shard.energy * 0.90f) else shard.copy(energy = 0f)
                    }
                    val activeWaves = current.shockwaves.filter { now - it.createdAtMs < 1300L }
                    val nextFlash = if (current.annealFlash > 0.01f) current.annealFlash * 0.88f else 0f
                    current.copy(
                        modeEnergies = energies,
                        waveform = wave,
                        rmsEnergy = rms,
                        shards = decayedShards,
                        shockwaves = activeWaves,
                        annealFlash = nextFlash
                    )
                }
                delay(33L)
            }
        }
    }

    override fun onCleared() {
        telemetryJob?.cancel()
        forgeJob?.cancel()
        bannerJob?.cancel()
        focusJob?.cancel()
        loopJob?.cancel()
        tiltSensor.stop()
        audioEngine.release()
        super.onCleared()
    }
}
