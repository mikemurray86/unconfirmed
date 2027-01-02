package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.unconfirmed.game.BuildConfig
import app.unconfirmed.game.ClueFind
import app.unconfirmed.game.GameState
import app.unconfirmed.game.LocalSound
import app.unconfirmed.game.Tip
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CAM_DEVELOP_METERS
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.CasePhase
import app.unconfirmed.shared.Clue
import app.unconfirmed.shared.ClueSpot
import app.unconfirmed.shared.ClueType
import app.unconfirmed.shared.FAR_CALL_MIN_HEAT
import app.unconfirmed.shared.FieldCue
import app.unconfirmed.shared.HEARTBEAT_HEAT
import app.unconfirmed.shared.Landmark
import app.unconfirmed.shared.Lure
import app.unconfirmed.shared.MAX_HEAT
import app.unconfirmed.shared.MAX_PAUSED_CASES
import app.unconfirmed.shared.RECORDER_REST_METERS
import app.unconfirmed.shared.SIGHTING_SECONDS
import app.unconfirmed.shared.SeededRandom
import app.unconfirmed.shared.SignFinding
import app.unconfirmed.shared.SuspectMark
import app.unconfirmed.shared.TapeCatch
import app.unconfirmed.shared.TimeOfDay
import app.unconfirmed.shared.Weather
import app.unconfirmed.shared.WitnessFigure
import app.unconfirmed.shared.camMetersLeft
import app.unconfirmed.shared.canPause
import app.unconfirmed.shared.clueFound
import app.unconfirmed.shared.clueNear
import app.unconfirmed.shared.compassPoint
import app.unconfirmed.shared.familiarCallKind
import app.unconfirmed.shared.familiarCallText
import app.unconfirmed.shared.farCallKind
import app.unconfirmed.shared.farCallLevel
import app.unconfirmed.shared.farCallSeconds
import app.unconfirmed.shared.foundClues
import app.unconfirmed.shared.guessesLeft
import app.unconfirmed.shared.heatOf
import app.unconfirmed.shared.nextClueSpot
import app.unconfirmed.shared.nextHint
import app.unconfirmed.shared.recorderMetersLeft
import app.unconfirmed.shared.trailPrints
import app.unconfirmed.shared.traitOf
import app.unconfirmed.shared.walkingTension
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val FEET_PER_METER = 3.28084
private const val METERS_PER_MILE = 1609.344

/** A distance in feet, to the nearest ten, up to a tenth of a mile, then in miles. */
fun formatDistance(meters: Double): String = if (meters < METERS_PER_MILE / 10) {
    "${(meters * FEET_PER_METER / 10).toInt() * 10} ft"
} else {
    "%.1f mi".format(Locale.US, meters / METERS_PER_MILE)
}

@Composable
fun InvestigationScreen(
    state: GameState,
    case: ActiveCase,
    definition: CaseDefinition,
    onStart: () -> Unit,
    onReturn: () -> Unit,
    onPause: () -> Unit,
    onFindShown: () -> Unit,
    onDeduce: () -> Unit,
    onDebugWalk: () -> Unit,
    onDebugSighting: () -> Unit,
    onEngage: () -> Unit,
    onMissSighting: () -> Unit,
    onPickUpBait: () -> Unit,
    onBaitGone: () -> Unit,
    onUseBait: (Lure) -> Unit,
    onDebugBait: () -> Unit,
    onScoutingChange: (Boolean) -> Unit,
    onScout: (Double) -> Unit,
    onFollowSign: () -> Unit,
    onSignGone: () -> Unit,
    onDebugSign: () -> Unit,
    onLookAt: (Landmark, Double) -> Boolean,
    onDebugClue: () -> Unit,
    onLearn: (Tip) -> Unit,
    onScareOver: () -> Unit,
    onDebugScare: () -> Unit,
    onPresenceSaid: () -> Unit,
    onSetCam: () -> Unit,
    onCamSeen: () -> Unit,
    onFamiliarHeard: () -> Unit,
    onDebugCam: () -> Unit,
    onStartRecording: () -> Unit,
    onFinishRecording: () -> Unit,
    onTapeHeard: () -> Unit,
    onMark: (String, SuspectMark?) -> Unit,
    onNotes: (String) -> Unit,
) {
    // The number (from 1) of the clue on show, if any.
    var openClue by rememberSaveable { mutableStateOf<Int?>(null) }
    var justFound by rememberSaveable { mutableStateOf(false) }
    var confirmingDrop by rememberSaveable { mutableStateOf(false) }
    var choosingBait by rememberSaveable { mutableStateOf(false) }
    var caseFileOpen by rememberSaveable { mutableStateOf(false) }
    var notesOpen by rememberSaveable { mutableStateOf(false) }
    // A short line over the scene after picking up or setting out bait. It says what the player
    // did, never whether it worked.
    var notice by remember { mutableStateOf<String?>(null) }
    // Bait just set out, shown being used over the scene, with a count so using the same kind
    // again starts it afresh.
    var setOut by remember { mutableStateOf<Pair<Lure, Int>?>(null) }
    // A clue that's just turned up lies on the ground ahead for the player to find and tap: its
    // number, where it lies, and how far they'd walked when it turned up.
    var waitingClue by rememberSaveable(case.caseId) { mutableStateOf<Int?>(null) }
    var waitingBearing by rememberSaveable(case.caseId) { mutableDoubleStateOf(0.0) }
    var waitingSince by rememberSaveable(case.caseId) { mutableDoubleStateOf(0.0) }
    // One found in a bush lies where the bush was, just long enough to be seen before it's opened.
    var inBush by rememberSaveable(case.caseId) { mutableStateOf(false) }
    // The ground everything lies on, which the scene moves on as the player walks; and that bush's spot on it.
    val ground = remember { SceneGround() }
    var bushSpot by remember { mutableStateOf<GroundSpot?>(null) }
    // Where the clue on show was found, such as "in the bushes", or null if it just turned up.
    var foundWhere by rememberSaveable(case.caseId) { mutableStateOf<String?>(null) }
    val openWaitingClue = {
        openClue = waitingClue
        justFound = true
        waitingClue = null
        inBush = false
    }
    // The number of the house whose door the player is at, if any, and how far they'd walked when they
    // got there; the clue whoever answered has for them; and the last house where someone did.
    var doorstep by rememberSaveable(case.caseId) { mutableStateOf<Int?>(null) }
    var doorstepSince by rememberSaveable(case.caseId) { mutableDoubleStateOf(0.0) }
    var doorClue by rememberSaveable(case.caseId) { mutableStateOf<Int?>(null) }
    var calledAt by rememberSaveable(case.caseId) { mutableStateOf<Int?>(null) }
    // The number of a clue handed over by a witness who's out in the scene: waiting to be tapped,
    // talking while the clue is open, then walking off. Null once they've gone.
    var witnessClue by rememberSaveable(case.caseId) { mutableStateOf<Int?>(null) }

    // Debug builds can step through every time of day and weather from the readout.
    var debugTime by rememberSaveable { mutableStateOf<TimeOfDay?>(null) }
    var debugWeather by rememberSaveable { mutableStateOf<Weather?>(null) }
    val sky = rememberSky(state.skyPointFor(case), debugTime, debugWeather)
    val compass = rememberHeading(fallbackDegrees = state.fix?.bearingDegrees)
    val scouting = state.scouting
    // While scouting the stick turns the player, starting from wherever the compass last pointed.
    var scoutHeading by rememberSaveable { mutableStateOf<Double?>(null) }
    var stick by remember { mutableStateOf(Offset.Zero) }
    val heading = if (scouting) scoutHeading ?: compass ?: 0.0 else compass
    // How far the player has gone while scouting, for the scene to follow smoothly. The case is
    // only told every couple of metres, so it isn't saved on every frame.
    var scoutedMeters by remember(scouting) { mutableDoubleStateOf(case.walkedMeters) }
    // Backing up still counts as ground covered, but the scene goes the other way. This is how far
    // behind the distance covered the scene has fallen, so it carries on from the same spot when
    // the player goes back on foot.
    var backedUp by rememberSaveable { mutableDoubleStateOf(0.0) }
    val hint = if (case.phase == CasePhase.INVESTIGATING) nextHint(case) else null
    val haptics = LocalHapticFeedback.current
    val sound = LocalSound.current

    val investigating = case.phase == CasePhase.INVESTIGATING
    val latestHeading by rememberUpdatedState(heading ?: 0.0)
    val latestStick by rememberUpdatedState(stick)
    val latestScout by rememberUpdatedState(onScout)
    // The scene, the weather over it and the scouting stick all move on one clock, so the screen
    // is redrawn about 30 times a second at most, and not woken between.
    val clock = rememberSceneClock()
    if (scouting && investigating) {
        val unsent = remember { DoubleArray(1) }
        OnSceneTick(clock) { seconds ->
            val (turn, walk) = stickMotion(latestStick)
            if (turn != 0.0) scoutHeading = ((scoutHeading ?: latestHeading) + turn * seconds + 360.0) % 360.0
            if (walk != 0.0) {
                val meters = abs(walk) * seconds
                scoutedMeters += meters
                unsent[0] += meters
                if (walk < 0.0) backedUp += 2 * meters
            }
            if (unsent[0] >= SCOUT_REPORT_METERS || (unsent[0] > 0.0 && latestStick == Offset.Zero)) {
                latestScout(unsent[0])
                unsent[0] = 0.0
            }
        }
        DisposableEffect(Unit) {
            onDispose { if (unsent[0] > 0.0) latestScout(unsent[0]) }
        }
    }

    // The creature showing itself: where it stands, and how far through its few seconds it is.
    // It waits while a clue or the field notes are open, so it's never hidden behind them.
    val glimpse = rememberSighting(
        showing = state.sighting &&
            investigating &&
            openClue == null &&
            waitingClue == null &&
            witnessClue == null &&
            doorstep == null &&
            !notesOpen,
        heading = heading ?: 0.0,
        call = definition.answer.traits[ClueType.AUDIO] ?: "silent",
        creatureId = definition.answerId,
        // Until the player has caught one, it waits a little longer, so the tip can be read.
        seconds = if (Tip.SIGHTING in state.knownTips) SIGHTING_SECONDS else FIRST_SIGHTING_SECONDS,
        onMissed = onMissSighting,
    )
    // Now and then an ordinary animal of these parts goes by in the background, keeping out of the
    // way of anything that matters: never while the creature, a sign or a clue is showing.
    val wildlife = rememberWildlife(
        state = case.state,
        scene = definition.scene,
        time = sky.timeOfDay,
        heading = heading ?: 0.0,
        active = investigating,
        quiet = glimpse != null ||
            state.sighting ||
            state.scare ||
            openClue != null ||
            waitingClue != null ||
            witnessClue != null ||
            doorstep != null ||
            state.foundClueNumber != null,
    )
    val witnessWaiting = waitingClue != null && waitingClue == witnessClue
    val hit = remember { CreatureHit() }
    val witnessInScene = rememberWitness(
        figure = witnessClue?.let { foundClues(case, definition).getOrNull(it - 1)?.witness?.figure },
        bearing = waitingBearing,
        distance = WITNESS_DISTANCE,
        staying = witnessWaiting || (openClue != null && openClue == witnessClue),
        heading = heading ?: 0.0,
        hit = hit,
        onMet = {
            if (waitingClue != null && waitingClue == witnessClue) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                openWaitingClue()
            }
        },
        onGone = { witnessClue = null },
    )
    // The scene and what lies on it step along together as the player walks.
    val headBob = remember { HeadBob() }
    // The creature's frames, loaded ahead of its one fright so nothing holds up the lunge.
    val scareFrames = creatureFrames(definition.answerId).map { painterResource(it) }
    // Bait turns up a little to one side of the way the player is facing, a few steps ahead.
    val groundBait = state.groundBait.takeIf { investigating }
    val baitBearing = remember(groundBait) {
        (heading ?: 0.0) + besideTheWay(if (kotlin.random.Random.nextBoolean()) 1 else -1)
    }
    val tapReach = with(LocalDensity.current) { SIGHTING_TAP_SLOP.toPx() }
    // Tapping what's out in the scene: the creature if it's showing, or else a witness waiting to talk.
    val latestEngage by rememberUpdatedState(
        if (glimpse == null && witnessInScene != null) {
            {
                if (witnessWaiting) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onLearn(Tip.CLUE)
                    openWaitingClue()
                }
            }
        } else {
            onEngage
        },
    )

    // Something catching the player's eye. It's kept here as well as in the game, so what it turns
    // out to be can finish showing after the game has moved on.
    var shownSign by remember { mutableStateOf<ShownSign?>(null) }
    var signs by remember { mutableIntStateOf(0) }

    // The chime and buzz say something's turned up, so the player knows to look for it.
    LaunchedEffect(state.foundClueNumber) {
        val found = state.foundClueNumber ?: return@LaunchedEffect
        if (state.foundBy == ClueFind.DOOR) {
            // Kept back until the door's opened.
            doorClue = found
            calledAt = doorstep
            onFindShown()
            return@LaunchedEffect
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        sound?.chime()
        if (state.foundBy == ClueFind.LANDMARK) {
            openClue = found
            justFound = true
            onFindShown()
            return@LaunchedEffect
        }
        val bush = shownSign
        if (state.foundBy == ClueFind.BUSH && bush != null) {
            foundWhere = "in the bushes"
            bushSpot = bush.spot
            waitingBearing = bush.spot.seenFrom(ground).first
            waitingSince = case.walkedMeters
            waitingClue = found
            inBush = true
            onFindShown()
            return@LaunchedEffect
        }
        foundWhere = null
        if (bush?.sign?.finding == SignFinding.CLUE) shownSign = null
        // On the other side from any bait lying there, so the two never overlap.
        val baitSide = state.groundBait?.let { turnDegrees(heading ?: 0.0, baitBearing) }
        val side = when {
            baitSide != null -> if (baitSide > 0) -1 else 1
            kotlin.random.Random.nextBoolean() -> 1
            else -> -1
        }
        // Just off the player's way, so it's still in view when the player gets to it.
        waitingBearing = (heading ?: 0.0) + besideTheWay(side)
        waitingSince = case.walkedMeters
        waitingClue = found
        witnessClue = found.takeIf { foundClues(case, definition).getOrNull(it - 1)?.witness != null }
        onFindShown()
    }
    // However they've wandered, the player still gets it before long. See also [rememberLaid].
    LaunchedEffect(waitingClue, case.walkedMeters) {
        if (waitingClue != null && case.walkedMeters - waitingSince >= CLUE_WAITS_METERS) openWaitingClue()
    }
    LaunchedEffect(waitingClue, inBush) {
        if (waitingClue != null && inBush) {
            delay(BUSH_CLUE_MILLIS)
            openWaitingClue()
        }
    }
    // Walking on leaves the doorstep behind, unless someone's come to the door.
    LaunchedEffect(doorstep, case.walkedMeters) {
        if (doorstep != null && doorClue == null && case.walkedMeters - doorstepSince >= DOORSTEP_METERS) {
            doorstep = null
        }
    }

    LaunchedEffect(state.sign) {
        val sign = state.sign ?: return@LaunchedEffect
        if (shownSign?.sign === sign) return@LaunchedEffect
        shownSign = ShownSign(sign, signSpot(sign.kind, ground, heading ?: 0.0), ++signs)
    }

    // A notice gives way to what's only there a moment: the creature, or a sign a new player is being
    // told about. It's said once that's over, for as long as ever.
    val noticeWaits = glimpse != null || (shownSign != null && Tip.SIGN !in state.knownTips)
    LaunchedEffect(notice, noticeWaits) {
        if (notice != null && !noticeWaits) {
            delay(NOTICE_MILLIS)
            notice = null
        }
    }

    // How close the creature feels, heard in the music and seen in the scene closing in.
    val felt = case.feltHeat
    val dread = ((felt - FAR_CALL_MIN_HEAT) / (MAX_HEAT - FAR_CALL_MIN_HEAT)).coerceIn(0.0, 1.0).toFloat()
    SideEffect {
        sound?.tension = if (investigating) walkingTension(felt) else 0f
        sound?.hiss = state.recording && investigating
    }
    DisposableEffect(sound) {
        onDispose {
            sound?.tension = 0f
            sound?.hiss = false
        }
    }
    LaunchedEffect(state.presenceNotice) {
        val stage = state.presenceNotice ?: return@LaunchedEffect
        notice = stage.text
        onPresenceSaid()
    }
    // Now and then, once the case has warmed up, the creature calls from far off: more often and
    // nearer the closer it feels. Close enough, and the phone gives a heartbeat with it.
    // Too faint to place until the audio clue has turned up, so it never says more than the clues.
    val callKind = farCallKind(case, definition)
    val latestFelt by rememberUpdatedState(felt)
    val busy by rememberUpdatedState(state.sighting || state.recording || shownSign != null || state.scare)
    LaunchedEffect(investigating) {
        if (!investigating) return@LaunchedEffect
        while (isActive) {
            val mean = farCallSeconds(latestFelt)
            if (mean == null) {
                delay(FAR_CALL_CHECK_MILLIS)
                continue
            }
            val wait = (-ln(1 - kotlin.random.Random.nextDouble()) * mean).coerceIn(FAR_CALL_MIN_SECONDS, mean * 3)
            delay((wait * 1000).toLong())
            if (busy || farCallSeconds(latestFelt) == null) continue
            sound?.farCall(callKind, farCallLevel(latestFelt))
            if (latestFelt >= HEARTBEAT_HEAT) {
                delay(HEARTBEAT_DELAY_MILLIS)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                delay(HEARTBEAT_GAP_MILLIS)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    // A creature the player knows well, calling from far off. It's nothing to do with the case, so it
    // waits for a quiet moment, and comes with no heartbeat.
    LaunchedEffect(state.familiarCall) {
        val familiar = state.familiarCall ?: return@LaunchedEffect
        while (busy || notice != null || openClue != null || waitingClue != null || doorstep != null || notesOpen) {
            delay(FAMILIAR_CHECK_MILLIS)
        }
        sound?.farCall(familiarCallKind(familiar), FAMILIAR_LEVEL)
        notice = familiarCallText(familiar)
        onFamiliarHeard()
    }

    // The trail cam's picture waits behind a badge on the cam in the kit until the player opens it.
    var showingCam by remember { mutableStateOf(false) }
    LaunchedEffect(state.camPicture) {
        if (state.camPicture != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    // What the recorder picked up, played back as it's said.
    LaunchedEffect(state.tapeResult) {
        val result = state.tapeResult ?: return@LaunchedEffect
        notice = result.text
        when (result) {
            TapeCatch.CALL -> {
                delay(TAPE_PLAYBACK_DELAY_MILLIS)
                sound?.farCall(callKind, TAPE_LEVEL)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            TapeCatch.OWL -> sound?.cue(FieldCue.HOOT)
            TapeCatch.WIND -> Unit
        }
        onTapeHeard()
    }

    // Landmarks along the walk. The same case passes the same ones in the same order.
    val landmarkSeed = (case.startedAtMillis ?: 0L) xor definition.id.hashCode().toLong()
    var landmarkIndex by rememberSaveable(case.caseId) { mutableIntStateOf(0) }
    val landmarkHit = remember { LandmarkHit() }
    val latestLandmarkTap by rememberUpdatedState {
        landmarkHit.shown?.let { (mark, index) ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onLearn(Tip.LANDMARK)
            when {
                mark != Landmark.HOUSE -> if (onLookAt(mark, landmarkRoll(landmarkSeed, index))) {
                    foundWhere = mark.where
                } else {
                    notice = noteAt(mark, landmarkSeed, index)
                }
                index == calledAt -> notice = "You've already called here. They told you all they know."
                else -> {
                    doorstep = index
                    doorstepSince = case.walkedMeters
                }
            }
        }
    }

    // Only whether there's one in view, since where it is changes with every step.
    val landmarkInView by remember { derivedStateOf { landmarkHit.bounds != null } }
    val tip = tipToShow(
        known = state.knownTips,
        sighting = glimpse != null,
        sign = shownSign != null,
        notice = notice != null,
        clue = waitingClue != null,
        bait = groundBait != null,
        landmark = landmarkInView,
        toolbar = investigating,
    )

    // The case file and field kit sit in a strip along the bottom, or a column down the side of a
    // wide screen, so the scene keeps most of the screen. The case file itself opens over it.
    val side = sideBySide()
    val found = foundClues(case, definition)
    val tools = fieldTools(
        state = state,
        case = case,
        foundAny = found.isNotEmpty(),
        allFound = case.allCluesFound(definition),
        onCaseFile = { caseFileOpen = true },
        onNotes = { notesOpen = true },
        onDeduce = onDeduce,
        onSetCam = {
            onSetCam()
            notice = "You strap the trail cam to a tree and move on. It'll send what it catches."
        },
        onRecord = onStartRecording,
        onBait = { choosingBait = true },
        onOpenCam = { showingCam = true },
        onExplain = { notice = it },
    ).map { tool ->
        // Any tool used once, and the player knows where the kit is.
        // The tip about the kit names the case file, so that's the one that glows with it.
        val glows = tool.glows || (tip == Tip.TOOLBAR && tool.icon == ToolIcon.CaseFile)
        FieldTool(tool.label, tool.description, tool.icon, tool.ready, tool.progress, tool.badge, glows) {
            onLearn(Tip.TOOLBAR)
            tool.onClick()
        }
    }
    val layout: @Composable (@Composable (Modifier) -> Unit) -> Unit = { scene ->
        if (side) {
            Row(Modifier.fillMaxSize()) {
                scene(Modifier.weight(1f).fillMaxHeight())
                FieldToolRail(tools, Modifier.fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                scene(Modifier.weight(1f).fillMaxWidth())
                FieldToolbar(status = {
                    StatusLine(state, case, compact = true)
                }, tools = tools, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    layout { sceneModifier ->
        Box(sceneModifier.clipToBounds()) {
            FirstPersonScene(
                scene = definition.scene,
                region = case.region ?: definition.region,
                sky = sky,
                headingDegrees = heading,
                // Read only by the scene's clock, so scouting doesn't recompose the screen every tick.
                walkedMeters = { (if (scouting) scoutedMeters else case.walkedMeters) - backedUp },
                trail = hint?.let {
                    SceneTrail(
                        bearing = it,
                        // Smudged until the footprints clue turns up, so the trail gives nothing away.
                        prints = trailPrints(case, definition),
                        smudged = !clueFound(case, definition, ClueType.FOOTPRINTS),
                        freshness = (heatOf(case, definition) / MAX_HEAT).toFloat(),
                        seed = (definition.id.hashCode().toLong() shl 8) + case.cluesFound,
                    )
                },
                steadyStride = scouting,
                creature = glimpse?.let {
                    sceneCreature(
                        definition.answerId,
                        bearing = it.bearing,
                        distance = it.distance,
                        visibility = it.visibility,
                        movingRight = it.movingRight,
                        stride = it.stride,
                        glow = 1f,
                    )
                } ?: witnessInScene,
                hit = hit,
                clock = clock,
                headBob = headBob,
                wildlife = wildlife,
                steadyShore = true,
                ground = ground,
                landmarks = if (investigating) {
                    // With a witness to call on, there are houses along the way.
                    val calling = nextClueSpot(case, definition) == ClueSpot.DOOR
                    SceneLandmarks(
                        landmarkSeed,
                        landmarkIndex,
                        landmarkHit,
                        houses = calling,
                        soon = calling && clueNear(case, definition),
                    ) { landmarkIndex++ }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxSize()
                    .headBob(headBob)
                    .pointerInput(Unit) {
                        // The creature first, if it's showing: it matters more than any landmark.
                        detectTapGestures { tap ->
                            when {
                                hit.bounds?.inflate(tapReach)?.contains(tap) == true -> latestEngage()
                                landmarkHit.bounds?.inflate(tapReach)?.contains(tap) == true -> latestLandmarkTap()
                            }
                        }
                    },
            )
            AtmosphereOverlay(
                biome = definition.scene.biome,
                sky = sky,
                dread = dread,
                modifier = Modifier.fillMaxSize(),
                clock = clock,
            )
            shownSign?.let { shown ->
                key(shown.id) {
                    SignInScene(
                        shown = shown,
                        ground = ground,
                        heading = heading ?: 0.0,
                        tip = tip == Tip.SIGN,
                        onLook = { onFollowSign() },
                        onMissed = onSignGone,
                        // Said only once it's out of sight, so the words never hide the animal going.
                        onDone = { finding ->
                            shownSign = null
                            // A clue speaks for itself.
                            finding?.takeIf { it != SignFinding.CLUE }?.let { notice = shown.sign.text }
                        },
                        modifier = Modifier.fillMaxSize().headBob(headBob),
                    )
                }
            }
            // Not until the scene has drawn them, or the arrow would flash up for someone in plain view.
            if (witnessWaiting && glimpse == null && hit.placed != null) {
                // Read each frame: while a witness waits, the screen is redrawn with them.
                WitnessGuide(
                    heading = heading ?: 0.0,
                    bearing = hit.placed?.first ?: waitingBearing,
                    drawn = hit.bounds,
                    tip = tip == Tip.CLUE,
                    modifier = Modifier.fillMaxSize().headBob(headBob),
                )
            }
            waitingClue?.let { number ->
                foundClues(case, definition).getOrNull(number - 1)?.takeIf { it.witness == null }?.let { clue ->
                    OnGround(
                        heading = heading ?: 0.0,
                        ground = ground,
                        spot = bushSpot?.takeIf { inBush }
                            // Walked past, it's picked up anyway, so a clue is never lost.
                            ?: rememberLaid(ground, waitingBearing, CLUE_DISTANCE, onPassed = openWaitingClue),
                        description = "${clue.type.title} lying on the ground. Tap to take a closer look.",
                        tip = "Something turned up! Tap it to take a closer look.".takeIf {
                            tip == Tip.CLUE && !inBush
                        },
                        onTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLearn(Tip.CLUE)
                            openWaitingClue()
                        },
                        glint = Amber,
                        modifier = Modifier.fillMaxSize().headBob(headBob),
                    ) { ClueMark(clue.type, definition.traitOf(clue)) }
                }
            }
            groundBait?.let { lure ->
                BaitOnGround(
                    lure = lure,
                    ground = ground,
                    heading = heading ?: 0.0,
                    bearing = baitBearing,
                    tip = tip == Tip.BAIT,
                    onPassed = onBaitGone,
                    onPickUp = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPickUpBait()
                        notice = "You pick up the ${lure.title.lowercase()}."
                    },
                    modifier = Modifier.fillMaxSize().headBob(headBob),
                )
            }
            setOut?.let { (lure, count) ->
                key(count) {
                    BaitUsed(lure, onDone = { setOut = null }, modifier = Modifier.fillMaxSize())
                }
            }
            if (tip == Tip.SIGHTING) {
                // The creature moves every frame, so this is read afresh each time it does.
                SceneTip(
                    hit.bounds,
                    "Something's out there! Tap it to raise your camera.",
                    Modifier.fillMaxSize().headBob(headBob),
                )
            } else if (tip == Tip.LANDMARK) {
                SceneTip(
                    landmarkHit.bounds,
                    landmarkHit.shown?.let { (mark, _) ->
                        "There's ${mark.inWords} up ahead. Tap it to take a look."
                    }.orEmpty(),
                    Modifier.fillMaxSize().headBob(headBob),
                    framed = true,
                )
            }
            // Everything said over the scene goes in one column under the readout, so however many come
            // at once, and however large the text, none of them can cover another.
            Column(
                Modifier.align(Alignment.TopStart).fillMaxWidth().safeTopPadding().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FieldReadout(
                    point = state.fix?.point,
                    biome = definition.scene.biome,
                    sky = sky,
                    onDebugTap = if (BuildConfig.DEBUG) {
                        { debugWeather = Weather.entries[((debugWeather?.ordinal ?: -1) + 1) % Weather.entries.size] }
                    } else {
                        null
                    },
                    onDebugLongPress = if (BuildConfig.DEBUG) {
                        { debugTime = TimeOfDay.entries[((debugTime?.ordinal ?: -1) + 1) % TimeOfDay.entries.size] }
                    } else {
                        null
                    },
                )
                if (investigating) {
                    CluePips(
                        total = case.clues(definition).size,
                        found = found.size,
                        onReread = {
                            onLearn(Tip.TOOLBAR)
                            openClue = it
                            justFound = false
                        },
                    )
                }
                Column(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.recording && investigating) RecordingOverlay(onDone = onFinishRecording)
                    notice?.takeIf { !noticeWaits }?.let { FieldNotice(it) }
                }
            }
            Column(
                Modifier.align(Alignment.TopEnd).safeTopPadding().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (BuildConfig.DEBUG && state.debugWalkButton && case.phase == CasePhase.INVESTIGATING) {
                    SmallFloatingActionButton(
                        onClick = onDebugWalk,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("+25m", fontFamily = FieldFont) }
                    SmallFloatingActionButton(
                        onClick = onDebugSighting,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("Spot", fontFamily = FieldFont) }
                    SmallFloatingActionButton(
                        onClick = onDebugBait,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("Bait", fontFamily = FieldFont) }
                    SmallFloatingActionButton(
                        onClick = onDebugSign,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("Sign", fontFamily = FieldFont) }
                    SmallFloatingActionButton(
                        onClick = onDebugClue,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("Clue", fontFamily = FieldFont) }
                    SmallFloatingActionButton(
                        onClick = onDebugScare,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("Boo", fontFamily = FieldFont) }
                    SmallFloatingActionButton(
                        onClick = onDebugCam,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) { Text("Cam", fontFamily = FieldFont) }
                }
            }
            val bottomInset = if (side) Modifier.safeBottomPadding() else Modifier
            if (side) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .then(bottomInset)
                        .padding(horizontal = COMPASS_STICK_SIZE + 12.dp, vertical = 16.dp),
                ) {
                    Box(
                        Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(LureInk.copy(alpha = 0.62f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) { StatusLine(state, case, compact = true) }
                }
            }
            if (tip == Tip.TOOLBAR) {
                FieldTip(
                    "Tap Case to open your case file. The rest of your field kit is next to it.",
                    Modifier
                        // Beside the tools: over the case file, at the start of the strip, or by the column.
                        .align(if (side) Alignment.CenterEnd else Alignment.BottomStart)
                        .padding(bottom = if (side) 0.dp else COMPASS_STICK_SIZE, end = 12.dp, start = 12.dp),
                )
            }
            if (heading != null || scouting) {
                CompassStick(
                    headingDegrees = heading,
                    scouting = scouting && investigating,
                    stick = stick,
                    onStick = { stick = it },
                    modifier = Modifier.align(Alignment.BottomStart).then(bottomInset).padding(12.dp),
                )
            }
            if (investigating) {
                MoveModeSwitch(
                    scouting = scouting,
                    onChange = { on ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        stick = Offset.Zero
                        if (on) scoutHeading = compass
                        onScoutingChange(on)
                    },
                    modifier = Modifier.align(Alignment.BottomEnd).then(bottomInset).padding(12.dp),
                )
            }
            doorstep?.takeIf { investigating }?.let { house ->
                key(house) {
                    Doorstep(
                        seed = HOUSE_SEED + house,
                        time = sky.timeOfDay,
                        witness = doorClue?.let { found.getOrNull(it - 1)?.witness },
                        noAnswer = noteAt(Landmark.HOUSE, landmarkSeed, house),
                        onKnock = { onLookAt(Landmark.HOUSE, landmarkRoll(landmarkSeed, house)) },
                        onAnswered = {
                            openClue = doorClue
                            justFound = true
                        },
                        onLeave = { doorstep = null },
                        modifier = Modifier.fillMaxSize().then(bottomInset),
                    )
                }
            }
        }
    }

    // The creature's fright, over everything. It waits for the creature, a sign or a clue on
    // show to be done with, so it's never lost behind one.
    if (state.scare &&
        investigating &&
        openClue == null &&
        waitingClue == null &&
        doorstep == null &&
        !notesOpen &&
        glimpse == null &&
        shownSign == null
    ) {
        JumpScare(scareFrames) {
            onScareOver()
            notice = "Gone. Your heart's still pounding."
        }
    }

    if (caseFileOpen) {
        CaseFileSheet(
            state = state,
            case = case,
            definition = definition,
            onReread = {
                caseFileOpen = false
                openClue = it
                justFound = false
            },
            onPause = {
                caseFileOpen = false
                onPause()
            },
            onDrop = {
                caseFileOpen = false
                confirmingDrop = true
            },
            onClose = { caseFileOpen = false },
        )
    }

    if (notesOpen && investigating) {
        FieldNotesSheet(
            case = case,
            definition = definition,
            // The clue opens over the notes, so they're still there when it's put away.
            onReread = {
                openClue = it
                justFound = false
            },
            onMark = onMark,
            onNotes = onNotes,
            onClose = { notesOpen = false },
        )
    }

    if (confirmingDrop) {
        AlertDialog(
            onDismissRequest = { confirmingDrop = false },
            title = { Text("Drop this case?", fontFamily = FontFamily.Serif) },
            text = { Text("You'll lose the clues you've found and go back to the list of cases.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingDrop = false
                    onReturn()
                }) { Text("Drop it") }
            },
            dismissButton = { TextButton(onClick = { confirmingDrop = false }) { Text("Keep going") } },
        )
    }

    if (choosingBait && investigating && case.bait.isNotEmpty()) {
        BaitDialog(
            carried = case.bait,
            onUse = { lure ->
                choosingBait = false
                onUseBait(lure)
                notice = lure.used
                sound?.lure(lure)
                setOut = lure to (setOut?.second ?: 0) + 1
            },
            onDismiss = { choosingBait = false },
        )
    }

    val picture = state.camPicture
    // Fixed for each picture, so the frame doesn't change while the player keeps walking.
    val pictureSeed = remember(picture) { kotlin.random.Random.nextInt(0, Int.MAX_VALUE) }
    if (showingCam && picture != null && investigating) {
        TrailCamDialog(
            catch = picture,
            creatureId = definition.answerId,
            familiar = state.camFamiliar,
            seed = pictureSeed,
            onClose = {
                showingCam = false
                onCamSeen()
            },
        )
    }

    // Cases start once they're taken from the paper, so only a save from before that is still a lead.
    if (case.phase == CasePhase.LEAD) LeadDialog(definition, case.title(definition), onStart, onReturn)

    openClue?.let { number ->
        foundClues(case, definition).getOrNull(number - 1)?.let { clue ->
            ClueDialog(
                clue,
                definition.traitOf(clue),
                seed = (definition.id + clue.id).hashCode(),
                justFound,
                foundWhere,
            ) {
                openClue = null
                justFound = false
                // They've said their piece, so the player's back on their way.
                if (doorClue != null) {
                    doorClue = null
                    doorstep = null
                }
            }
        }
    }
}

@Composable
private fun LeadDialog(definition: CaseDefinition, headline: String, onStart: () -> Unit, onReturn: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("New lead: $headline", fontFamily = FontFamily.Serif) },
        // Just the story. How to play is taught on the scene, as each thing first comes up.
        text = { Text(definition.lead) },
        confirmButton = { Button(onClick = onStart) { Text("Take the case") } },
        dismissButton = { TextButton(onClick = onReturn) { Text("Pick another") } },
    )
}

@Composable
private fun ClueDialog(
    clue: Clue,
    trait: String?,
    seed: Int,
    justFound: Boolean,
    foundWhere: String?,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(clue.type.title, fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val witness = clue.witness
                if (witness == null) {
                    Text(
                        if (justFound) "You found this ${foundWhere ?: "along the way"}" else "From your case file",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    // Who handed it over, so it's never just a loose page.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WitnessPortrait(witness.figure)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (justFound) "${witness.who} gives you this" else "From your case file: ${witness.who}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                ClueArt(clue.type, trait, seed, Modifier.padding(end = 4.dp, bottom = 4.dp))
                Spacer(Modifier.height(14.dp))
                Text(clue.text)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Add to case file") } },
    )
}

/**
 * The case file, opened from the toolbar over the scene: the case, how the walk is going, each
 * clue to read again, and pausing or dropping the case.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CaseFileSheet(
    state: GameState,
    case: ActiveCase,
    definition: CaseDefinition,
    onReread: (Int) -> Unit,
    onPause: () -> Unit,
    onDrop: () -> Unit,
    onClose: () -> Unit,
) {
    val clues = case.clues(definition)
    val found = foundClues(case, definition)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .caseFileLines()
                .verticalScroll(rememberScrollState())
                .readable()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "CASE FILE",
                fontFamily = FieldFont,
                style = MaterialTheme.typography.labelMedium,
                color = Amber.copy(alpha = 0.8f),
            )
            Text(
                case.title(definition),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FieldFont,
                modifier = Modifier.offset(y = (-6).dp),
            )
            StatusLine(state, case)

            clues.indices.forEach { index ->
                ClueRow(
                    number = index + 1,
                    clue = found.getOrNull(index),
                    searching = index == found.size,
                    onReread = { onReread(index + 1) },
                )
            }
            TornEdge()

            if (case.phase == CasePhase.INVESTIGATING) {
                if (canPause(case, state.pausedCases)) {
                    OutlinedButton(onClick = onPause, modifier = Modifier.fillMaxWidth()) {
                        Text("Pause and return to the papers")
                    }
                } else {
                    Text(
                        "You have $MAX_PAUSED_CASES cases paused already. Finish or drop one to pause this one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onDrop, modifier = Modifier.fillMaxWidth()) {
                Text("Drop this case")
            }
        }
    }
}

/**
 * The tools along the toolbar for [case]: the case file always, and while investigating, the field
 * notes, making a guess, the trail cam, the recorder, and bait when there's any to use. A tool that's waiting
 * still answers a tap, with a line from [onExplain] saying what it's waiting for.
 */
private fun fieldTools(
    state: GameState,
    case: ActiveCase,
    foundAny: Boolean,
    allFound: Boolean,
    onCaseFile: () -> Unit,
    onNotes: () -> Unit,
    onDeduce: () -> Unit,
    onSetCam: () -> Unit,
    onRecord: () -> Unit,
    onBait: () -> Unit,
    onOpenCam: () -> Unit,
    onExplain: (String) -> Unit,
): List<FieldTool> {
    val caseFile = FieldTool("Case", "Open the case file", ToolIcon.CaseFile, onClick = onCaseFile)
    if (case.phase != CasePhase.INVESTIGATING) return listOf(caseFile)

    val notes = FieldTool("Notes", "Open your field notes", ToolIcon.Notes, onClick = onNotes)

    val left = guessesLeft(case)
    val guess = FieldTool(
        label = "Guess",
        description = if (left > 0) "Make a guess, $left left" else "Make a guess, none left for now",
        icon = ToolIcon.Guess,
        ready = left > 0,
        badge = left.takeIf { foundAny },
    ) {
        when {
            left > 0 -> onDeduce()
            !foundAny -> onExplain("Find a clue first. Each one you find earns a guess.")
            allFound -> onExplain("No guesses left on this one.")
            else -> onExplain("Find another clue to guess again.")
        }
    }

    val camLeft = camMetersLeft(case)
    // A picture it has sent waits on the cam itself, badged and pulsing, so nothing covers the scene.
    val pictureIn = state.camPicture != null
    val cam = FieldTool(
        label = if (camLeft == null || camLeft == 0.0) "Cam" else formatDistance(camLeft),
        description = when {
            pictureIn -> "Trail cam sent a picture, tap to see it"
            camLeft == null -> "Set the trail cam"
            else -> "Trail cam is out, ${formatDistance(camLeft)} to go"
        },
        icon = ToolIcon.TrailCam,
        ready = camLeft == null,
        progress = camLeft?.let { (1 - it / CAM_DEVELOP_METERS).toFloat() },
        badge = 1.takeIf { pictureIn },
        glows = pictureIn,
    ) {
        when {
            pictureIn -> onOpenCam()
            camLeft == null -> onSetCam()
            camLeft > 0.0 -> onExplain(
                "The trail cam is out. Go another ${formatDistance(camLeft)} and it'll send what it catches.",
            )
            else -> onExplain("The trail cam's picture is on its way.")
        }
    }

    val micLeft = recorderMetersLeft(case)
    val mic = FieldTool(
        label = when {
            state.recording -> "Rec"
            micLeft > 0.0 -> formatDistance(micLeft)
            else -> "Record"
        },
        description = when {
            state.recording -> "Recording"
            micLeft > 0.0 -> "Recorder resting, ${formatDistance(micLeft)} to go"
            else -> "Record sounds"
        },
        icon = ToolIcon.Recorder,
        ready = micLeft == 0.0 && !state.recording,
        progress = if (micLeft > 0.0) (1 - micLeft / RECORDER_REST_METERS).toFloat() else null,
    ) {
        when {
            state.recording -> Unit
            micLeft > 0.0 -> onExplain(
                "The recorder needs a rest. Go another ${formatDistance(micLeft)} to use it again.",
            )
            else -> onRecord()
        }
    }

    val bait = case.bait.firstOrNull()?.let { lure ->
        FieldTool(
            "Bait",
            "Use bait, ${case.bait.size} carried",
            ToolIcon.Bait(lure),
            badge = case.bait.size,
            onClick = onBait,
        )
    }
    return listOfNotNull(caseFile, notes, guess, cam, mic, bait)
}

/**
 * How the walk is going: distance, which way the tracks lead, and any trouble with the signal or
 * speed. [compact] keeps it to one short line, for the strip over the toolbar.
 */
@Composable
private fun StatusLine(state: GameState, case: ActiveCase, compact: Boolean = false) {
    val fix = state.fix
    val hint = nextHint(case)
    val walked = formatDistance(case.walkedMeters)
    val (message, color) = when {
        compact && state.scouting && case.phase == CasePhase.INVESTIGATING && hint != null ->
            "$SCOUTING_LABEL · Tracks lead ${compassPoint(hint)} · $walked" to Amber
        compact && state.tooFast ->
            "Moving too fast. This can wait until you're on foot." to
                MaterialTheme.colorScheme.error
        compact && fix != null && fix.accuracyMeters > 40 && !state.scouting ->
            "Weak GPS signal" to
                MaterialTheme.colorScheme.error
        compact && case.phase == CasePhase.INVESTIGATING && hint != null && !state.scouting && fix != null ->
            "Tracks lead ${compassPoint(hint)} · $walked walked" to Amber
        state.scouting && case.phase == CasePhase.INVESTIGATING && hint != null ->
            "$SCOUTING_LABEL · Tracks seem to lead ${compassPoint(hint)}, but any direction will do · " +
                "${formatDistance(case.walkedMeters)} covered" to Amber
        state.scouting -> "$SCOUTING_LABEL · ${formatDistance(case.walkedMeters)} covered" to
            MaterialTheme.colorScheme.onSurfaceVariant
        state.tooFast ->
            "Moving too fast. If you're in a vehicle, this can wait until you're on foot." to
                MaterialTheme.colorScheme.error
        fix == null -> "Finding your position..." to MaterialTheme.colorScheme.onSurfaceVariant
        fix.accuracyMeters > 40 ->
            "Weak GPS signal (within ${(fix.accuracyMeters * FEET_PER_METER).toInt()} ft)." to
                MaterialTheme.colorScheme.error
        case.phase == CasePhase.INVESTIGATING && hint != null ->
            "Tracks seem to lead ${compassPoint(hint)}, but any direction will do · " +
                "${formatDistance(case.walkedMeters)} walked" to Amber
        else -> "${formatDistance(case.walkedMeters)} walked" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        message,
        style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = color,
        maxLines = if (compact) 1 else Int.MAX_VALUE,
        overflow = TextOverflow.Ellipsis,
    )
}

/** One line per clue: read it again once found, or a note that the next one is still out there. */
@Composable
private fun ClueRow(number: Int, clue: Clue?, searching: Boolean, onReread: () -> Unit) {
    val rowModifier = if (clue != null) Modifier.clickable(onClick = onReread) else Modifier
    Row(
        modifier = rowModifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (clue != null) "✓" else "$number",
            fontWeight = FontWeight.Bold,
            color = if (clue != null) Moss else Amber,
            modifier = Modifier.width(24.dp),
        )
        Text(
            when {
                clue != null -> clue.type.title
                searching -> "Keep looking..."
                else -> "Still out there"
            },
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        if (clue != null) {
            Text(
                "Read again",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A witness's head and shoulders in a small round frame, cut from their standing art. */
@Composable
private fun WitnessPortrait(figure: WitnessFigure) {
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color(0xFF3A4247)),
        contentAlignment = Alignment.Center,
    ) {
        // The art is 100 units square with the head near the top, so it's drawn large and moved
        // down to bring their head and shoulders into the frame.
        val portrait = witnessPortrait(figure)
        Image(
            painterResource(portrait.frame),
            contentDescription = null,
            modifier = Modifier.requiredSize(portrait.size.dp).offset(y = portrait.down.dp),
        )
    }
}

/** How far off a witness stands when they turn up, in metres: a few seconds' walk, and in plain sight. */
private const val WITNESS_DISTANCE = 10f

/** How far ahead a clue lies when it turns up, in metres. A little beyond any bait, so they don't overlap. */
private const val CLUE_DISTANCE = 11f

/** While the case is cold, how often to check whether it's warmed up enough for far-off calls. */
private const val FAR_CALL_CHECK_MILLIS = 10_000L

/** The shortest wait between far-off calls, in seconds, so two never come on top of each other. */
private const val FAR_CALL_MIN_SECONDS = 20.0

/** How long after a far-off call starts the heartbeat comes, and the gap between its two beats. */
private const val HEARTBEAT_DELAY_MILLIS = 700L
private const val HEARTBEAT_GAP_MILLIS = 220L

/** How long after the recording stops its playback starts, and how loud it is. */
private const val TAPE_PLAYBACK_DELAY_MILLIS = 400L
private const val TAPE_LEVEL = 0.6f

/** How loud a familiar's call is: far off, but plain enough to know. */
private const val FAMILIAR_LEVEL = 0.5f

/** How often a familiar's call looks for a quiet moment. */
private const val FAMILIAR_CHECK_MILLIS = 500L

/** How long a clue found in a bush is seen lying there before it's opened. */
private const val BUSH_CLUE_MILLIS = 1_200L

/** How far the player walks on before a doorstep they were at is left behind. */
private const val DOORSTEP_METERS = 25.0

/** What the player sees at [mark], landmark number [index] of the walk: the same however often they look. */
private fun noteAt(mark: Landmark, seed: Long, index: Int): String =
    mark.note(SeededRandom(seed xor index.toLong()).nextInt(mark.notes.size))

/** The luck of landmark number [index], from 0 to 1, for whether a clue's there before it's close by. */
private fun landmarkRoll(seed: Long, index: Int): Double =
    SeededRandom(seed xor 0x6C6F6F6BL xor (index.toLong() shl 16)).nextDouble()

/** How far the player can walk on past a clue before it's shown to them anyway. */
private const val CLUE_WAITS_METERS = 30.0

/** How long a notice stays over the scene. */
private const val NOTICE_MILLIS = 3_500L

/** How far outside the creature a tap still counts, since it's small and only there a moment. */
private val SIGHTING_TAP_SLOP = 32.dp

/** How long a sighting lasts until the player has caught one: long enough to read the tip too. */
private const val FIRST_SIGHTING_SECONDS = 9.0

/** How long the creature takes to fade in, and to fade away again. */
private const val SIGHTING_FADE_SECONDS = 0.6

/** How clear it gets during a sighting: it's a glimpse, not a portrait. */
private const val SIGHTING_CLARITY = 0.85

/** How quickly it drifts across the view, in degrees a second, and how its gait keeps time. */
private const val SIGHTING_DRIFT = 2.0
private const val SIGHTING_STRIDES_PER_SECOND = 0.6

/** Where the creature is during a sighting, and how clearly it can be seen. */
private class Glimpse(
    val bearing: Double,
    val distance: Double,
    val movingRight: Boolean,
    val visibility: Double,
    val stride: Double,
)

/**
 * Runs a sighting while [showing]: the creature's [call] sounds, the phone buzzes, and it fades in
 * a little to one side of [heading], drifts across, and fades away after [seconds]. Then
 * [onMissed]. Null while there's nothing to see. [creatureId] sets how far off it shows itself: see
 * [sightingMeters].
 */
@Composable
private fun rememberSighting(
    showing: Boolean,
    heading: Double,
    call: String,
    creatureId: String,
    seconds: Double,
    onMissed: () -> Unit,
): Glimpse? {
    val haptics = LocalHapticFeedback.current
    val sound = LocalSound.current
    val missed by rememberUpdatedState(onMissed)
    val facing by rememberUpdatedState(heading)
    val length by rememberUpdatedState(seconds)
    var glimpse by remember { mutableStateOf<Glimpse?>(null) }
    LaunchedEffect(showing) {
        if (!showing) {
            glimpse = null
            return@LaunchedEffect
        }
        val random = kotlin.random.Random
        val right = random.nextBoolean()
        // It turns up off to one side, never dead ahead, and wanders towards the middle.
        val start = facing + (if (right) -1 else 1) * (8.0 + random.nextDouble() * 14.0)
        val distance = sightingMeters(creatureId, 14.0 + random.nextDouble() * 8.0)
        sound?.call(call)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val begin = withFrameNanos { it }
        while (isActive) {
            val t = (withFrameNanos { it } - begin) / 1e9
            if (t >= length) break
            val fade = minOf(t, length - t) / SIGHTING_FADE_SECONDS
            glimpse = Glimpse(
                bearing = start + (if (right) 1 else -1) * SIGHTING_DRIFT * t,
                distance = distance,
                movingRight = right,
                visibility = SIGHTING_CLARITY * fade.coerceIn(0.0, 1.0),
                stride = t * SIGHTING_STRIDES_PER_SECOND,
            )
        }
        glimpse = null
        missed()
    }
    return glimpse
}

/** The fastest the stick walks, a little under walking pace so going out on foot pays more. */
private const val SCOUT_MAX_SPEED = 1.3 // Metres per second.

/** How fast the stick backs the player up when pulled all the way back: a careful step or two. */
private const val SCOUT_BACK_SPEED = 0.7 // Metres per second.

/** How fast the stick turns the player when pushed all the way to one side. */
private const val SCOUT_TURN_SPEED = 90.0 // Degrees per second.

/** Below this much push, the stick is taken as centred, so a thumb resting on it doesn't drift. */
private const val STICK_DEAD_ZONE = 0.15f

/** How much scouting builds up before it's counted in the case. */
private const val SCOUT_REPORT_METERS = 2.0

/**
 * What the stick at [stick] does: a turn in degrees a second, and walking in metres a second,
 * negative for backing up. Up walks, down backs up more slowly, sideways turns, and a diagonal
 * does both.
 */
private fun stickMotion(stick: Offset): Pair<Double, Double> {
    fun live(value: Float): Double = if (abs(value) < STICK_DEAD_ZONE) {
        0.0
    } else {
        (abs(value) - STICK_DEAD_ZONE) / (1 - STICK_DEAD_ZONE) * sign(value).toDouble()
    }
    val forward = -live(stick.y)
    return live(stick.x) * SCOUT_TURN_SPEED to forward * if (forward > 0) SCOUT_MAX_SPEED else SCOUT_BACK_SPEED
}

/** Faint ruled lines behind the notes, like a page in a field notebook. */
private fun Modifier.caseFileLines(): Modifier = drawBehind {
    val gap = 26.dp.toPx()
    var y = gap * 1.6f
    while (y < size.height) {
        drawLine(Signal.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        y += gap
    }
}

/** A divider with a ragged edge, like a page torn out along the fold. */
@Composable
private fun TornEdge() {
    val color = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        val step = 6.dp.toPx()
        val path = Path().apply {
            moveTo(0f, size.height / 2)
            var x = 0f
            var up = true
            while (x < size.width) {
                x += step
                lineTo(x, if (up) 0f else size.height)
                up = !up
            }
        }
        drawPath(path, color, style = Stroke(1.dp.toPx()))
    }
}
