package app.unconfirmed.game.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.unconfirmed.game.BuildConfig
import app.unconfirmed.game.GameState
import app.unconfirmed.game.GameViewModel
import app.unconfirmed.game.TRAVEL_STATES
import app.unconfirmed.game.WorldStatus
import app.unconfirmed.game.locationUpdates
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.CasePhase
import app.unconfirmed.shared.STATE_NAMES
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.stateName
import kotlinx.coroutines.delay

@Composable
fun GameApp(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var access by remember { mutableStateOf(locationAccess(context)) }
    // Set once Android has stopped showing the permission prompt, so the only way on is Settings.
    var promptBlocked by rememberSaveable { mutableStateOf(false) }
    val requestLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        access = locationAccess(context)
        promptBlocked = access != LocationAccess.PRECISE &&
            context.findActivity()?.shouldShowRequestPermissionRationale(FINE_LOCATION) == false
    }
    // The player may have changed the permission in Settings while the game was in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = locationAccess(context)
        if (access == LocationAccess.PRECISE) promptBlocked = false
        // Letters keep coming while the game is closed.
        viewModel.checkMail()
    }
    val hasLocation = access == LocationAccess.PRECISE

    // RESUMED ties GPS to the game being on screen: there's no background location at all. Full
    // GPS only runs while walking a case on foot; elsewhere a coarse fix now and then saves battery.
    val precise = state.wantsPreciseLocation
    LaunchedEffect(hasLocation, lifecycle, precise) {
        if (!hasLocation) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            locationUpdates(context, precise).collect { viewModel.onLocation(it, precise) }
        }
    }

    var showingJournal by rememberSaveable { mutableStateOf(false) }
    val openJournal = { showingJournal = true }
    var showingMail by rememberSaveable { mutableStateOf(false) }
    var showingFolder by rememberSaveable { mutableStateOf(false) }
    var showingAbout by rememberSaveable { mutableStateOf(false) }
    var showingRequest by rememberSaveable { mutableStateOf(false) }
    var showingOptions by rememberSaveable { mutableStateOf(false) }
    // The map for picking a state, open over whatever screen asked for it.
    var mapFor by rememberSaveable { mutableStateOf<MapPurpose?>(null) }
    val pickHome = { mapFor = MapPurpose.HOME }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val case = state.activeCase
        val definition = case?.let { caseById(it.caseId) }
        when {
            !state.safetyAccepted -> SafetyScreen(viewModel::acceptSafety)
            mapFor == MapPurpose.HOME -> HomeStateMap(
                note = "Tap the state you're in to read its paper. Whenever the game can find you " +
                    "from your location, it uses that instead.",
                current = state.homeState,
                onPick = {
                    viewModel.pickHomeState(it)
                    mapFor = null
                },
                onBack = { mapFor = null },
            )
            mapFor == MapPurpose.TRAVEL -> StateMapScreen(
                title = "Where to?",
                note = "Tap a state to read its paper and take its cases as if you were there.",
                pickable = TRAVEL_STATES.toSet(),
                current = state.visitingState,
                confirmLabel = { "Read the ${stateName(it)} paper" },
                notPickableNote = { "No cases reported in ${stateName(it)} yet." },
                choices = listOf(MapChoice(state.homeState?.let { "Home (${stateName(it)})" } ?: "Home", null)),
                onPick = {
                    viewModel.travelTo(it)
                    mapFor = null
                },
                onBack = { mapFor = null },
            )
            // About and requests open from Options, and going back from them returns there.
            showingAbout -> AboutScreen { showingAbout = false }
            showingRequest -> RequestCryptidScreen { showingRequest = false }
            showingJournal -> JournalScreen(
                entries = state.journal,
                areaState = state.areaState,
                fame = state.fame,
                optionsOpen = showingOptions,
                onOptions = { showingOptions = it },
                optionsPage = { side ->
                    OptionsPage(
                        side = side,
                        travelerMode = state.travelerMode,
                        visitingState = state.visitingState,
                        homeState = state.homeState,
                        onChangeHome = if (state.homeStatePicked) pickHome else null,
                        // Playing without location, the player can still turn it on from here.
                        onUseLocation = when {
                            hasLocation -> null
                            promptBlocked -> ({ context.openAppSettings() })
                            else -> ({ requestLocation.launch(arrayOf(FINE_LOCATION, COARSE_LOCATION)) })
                        },
                        onTravelerMode = viewModel::setTravelerMode,
                        onChooseTravel = { mapFor = MapPurpose.TRAVEL },
                        onOpenAbout = { showingAbout = true },
                        onShowTips = if (state.knownTips.isNotEmpty()) viewModel::resetTips else null,
                        jumpScares = state.jumpScares,
                        onJumpScares = viewModel::setJumpScares,
                        falseReports = state.falseReports,
                        onFalseReports = viewModel::setFalseReports,
                        // Requests go to the game's contact, so there's nowhere to send one without it.
                        onOpenRequest = if (BuildConfig.GAME_CONTACT.isNotBlank()) {
                            (
                                {
                                    showingRequest = true
                                }
                                )
                        } else {
                            null
                        },
                        debugWalkButton = if (BuildConfig.DEBUG) {
                            state.debugWalkButton to viewModel::setDebugWalkButton
                        } else {
                            null
                        },
                        debugFameLevel = if (BuildConfig.DEBUG) {
                            state.debugFameLevel to viewModel::setDebugFameLevel
                        } else {
                            null
                        },
                        debugAllStates = if (BuildConfig.DEBUG) {
                            state.debugAllStates to viewModel::setDebugAllStates
                        } else {
                            null
                        },
                    )
                },
                onBack = {
                    showingOptions = false
                    showingJournal = false
                },
            )
            showingMail && case == null -> MailbagScreen(
                letters = state.waitingLetters.orEmpty(),
                onChoose = {
                    showingMail = false
                    viewModel.chooseLetter(it)
                },
                onBack = { showingMail = false },
            )
            showingFolder && case == null && state.pausedCases.isNotEmpty() -> CaseFolderScreen(
                paused = state.pausedCases,
                onResume = {
                    showingFolder = false
                    viewModel.resumeCase(it)
                },
                onBack = { showingFolder = false },
            )
            // Without location, the player can still pick their state and play by scouting.
            !hasLocation && !state.homeStatePicked -> LocationNeededScreen(
                access = access,
                promptBlocked = promptBlocked,
                onRequest = { requestLocation.launch(arrayOf(FINE_LOCATION, COARSE_LOCATION)) },
                onOpenSettings = { context.openAppSettings() },
                onPickState = pickHome,
            )
            case != null && definition != null -> when (case.phase) {
                CasePhase.LEAD, CasePhase.INVESTIGATING -> InvestigationRoute(state, case, definition, viewModel)
                CasePhase.ENCOUNTER -> EncounterScreen(
                    creatureId = definition.answerId,
                    guessedRight = definition.answerId in case.guesses,
                    cluesFound = case.cluesFound,
                    scene = definition.scene,
                    region = case.region ?: definition.region,
                    point = state.skyPointFor(case),
                    onFinished = viewModel::finishEncounter,
                    taken = case.photos,
                    onPhoto = viewModel::keepPhoto,
                )
                CasePhase.NAMING -> DeductionScreen(
                    case = case,
                    definition = definition,
                    mode = DeductionMode.NAME,
                    onBack = null,
                    onDeduce = viewModel::nameCreature,
                )
                CasePhase.DONE -> ResultScreen(
                    case = case,
                    definition = definition,
                    journal = state.journal,
                    onAnotherCase = viewModel::takeAnotherCase,
                    onOpenJournal = openJournal,
                    onSketchShown = viewModel::sketchShown,
                )
            }
            else -> WorldStatusScreen(
                state = state,
                viewModel = viewModel,
                onOpenJournal = openJournal,
                onOpenMail = { showingMail = true },
                onOpenFolder = { showingFolder = true },
                onPickState = pickHome,
            )
        }
    }
}

@Composable
private fun InvestigationRoute(
    state: app.unconfirmed.game.GameState,
    case: ActiveCase,
    definition: CaseDefinition,
    viewModel: GameViewModel,
) {
    var deducing by rememberSaveable { mutableStateOf(false) }
    if (deducing) {
        BackHandler { deducing = false }
        DeductionScreen(
            case = case,
            definition = definition,
            mode = DeductionMode.GUESS,
            onBack = { deducing = false },
            onDeduce = { suspectId ->
                deducing = false
                viewModel.guess(suspectId)
            },
        )
    } else {
        InvestigationScreen(
            state = state,
            case = case,
            definition = definition,
            onStart = viewModel::startInvestigating,
            onReturn = viewModel::returnCase,
            onPause = viewModel::pauseCase,
            onFindShown = viewModel::findShown,
            onDeduce = { deducing = true },
            onDebugWalk = { viewModel.debugWalk() },
            onDebugSighting = viewModel::debugSighting,
            onEngage = viewModel::engageSighting,
            onMissSighting = viewModel::missSighting,
            onPickUpBait = viewModel::pickUpBait,
            onBaitGone = viewModel::baitGone,
            onUseBait = viewModel::useBait,
            onDebugBait = viewModel::debugBait,
            onScoutingChange = viewModel::setScouting,
            onScout = viewModel::scout,
            onFollowSign = viewModel::followSign,
            onSignGone = viewModel::signGone,
            onDebugSign = viewModel::debugSign,
            onLookAt = viewModel::lookAt,
            onDebugClue = viewModel::debugClue,
            onLearn = viewModel::learn,
            onScareOver = viewModel::scareOver,
            onDebugScare = viewModel::debugScare,
            onPresenceSaid = viewModel::presenceSaid,
            onSetCam = viewModel::setTrailCam,
            onCamSeen = viewModel::camPictureSeen,
            onFamiliarHeard = viewModel::familiarHeard,
            onDebugCam = viewModel::debugCam,
            onStartRecording = viewModel::startRecording,
            onFinishRecording = viewModel::finishRecording,
            onTapeHeard = viewModel::tapeHeard,
            onMark = viewModel::markSuspect,
            onNotes = viewModel::writeNotes,
        )
    }
}

@Composable
private fun WorldStatusScreen(
    state: GameState,
    viewModel: GameViewModel,
    onOpenJournal: () -> Unit,
    onOpenMail: () -> Unit,
    onOpenFolder: () -> Unit,
    onPickState: () -> Unit,
) {
    when (val status = state.status) {
        WorldStatus.WaitingForLocation -> WaitingForLocationScreen(onPickState)
        WorldStatus.LocatingState -> LoadingScreen("Checking which reports cover this area...")
        // There's nothing to go back to, so the map is the whole screen until they pick.
        WorldStatus.ChoosingState -> HomeStateMap(
            note = "Your location looks to be outside the United States. Tap the state you're in " +
                "to read its paper, or say you're outside it.",
            current = null,
            onPick = viewModel::pickHomeState,
            onBack = null,
        )
        WorldStatus.Ready -> LoadingScreen("Opening the case file...")
        is WorldStatus.ChoosingCase -> CasePapers(
            state,
            status,
            viewModel,
            onOpenJournal,
            onOpenMail,
            onOpenFolder,
        )
    }
}

/**
 * The papers to pick a case from. A rise or fall in fame is told first, the once; then, if the
 * player's fame lets them open more states, they pick those on the map. Once more states are
 * sending than the wire can carry, they pick whose reports to follow up for the day, and can come
 * back to that map from the papers to change their mind.
 */
@Composable
private fun CasePapers(
    state: GameState,
    status: WorldStatus.ChoosingCase,
    viewModel: GameViewModel,
    onOpenJournal: () -> Unit,
    onOpenMail: () -> Unit,
    onOpenFolder: () -> Unit,
) {
    var changingWire by rememberSaveable { mutableStateOf(false) }
    val fame = state.fame
    val choosing = status.wireChoices.isNotEmpty()
    when {
        fame != null && fame.level > state.fameLevelSeen -> FameNotice(fame, status.state, viewModel::noticeFameLevel)
        fame != null && fame.level < state.fameLevelSeen ->
            CorrectionNotice(fame, state.closedStates, viewModel::noticeFameLevel)
        fame != null && fame.toPick > 0 -> OpenStateMap(status.state, fame, viewModel::pickOpenedStates)
        choosing && (!status.wireChosen || changingWire) -> WireMap(
            home = status.state,
            sending = status.wireChoices,
            current = status.wireFrom,
            upcoming = fame?.frontier.orEmpty(),
            onPick = {
                changingWire = false
                viewModel.pickWireState(it)
            },
            onBack = if (status.wireChosen) ({ changingWire = false }) else null,
            fame = fame,
        )
        else -> CaseSelectionScreen(
            status = status,
            paused = state.pausedCases,
            onChoose = viewModel::chooseCase,
            onResume = viewModel::resumeCase,
            onOpenJournal = onOpenJournal,
            letters = state.waitingLetters?.size,
            onOpenMail = onOpenMail,
            onOpenFolder = onOpenFolder,
            onChangeWire = if (choosing) ({ changingWire = true }) else null,
            fame = fame,
        )
    }
}

private const val FINE_LOCATION = Manifest.permission.ACCESS_FINE_LOCATION
private const val COARSE_LOCATION = Manifest.permission.ACCESS_COARSE_LOCATION

private enum class LocationAccess { PRECISE, APPROXIMATE, NONE }

private fun locationAccess(context: Context): LocationAccess = when {
    ContextCompat.checkSelfPermission(context, FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ->
        LocationAccess.PRECISE
    ContextCompat.checkSelfPermission(context, COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ->
        LocationAccess.APPROXIMATE
    else -> LocationAccess.NONE
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/**
 * Approximate location only updates every few minutes and is blurred by up to a few kilometres,
 * which can't measure a walk, so the game asks for precise location and explains why.
 */
@Composable
private fun LocationNeededScreen(
    access: LocationAccess,
    promptBlocked: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickState: () -> Unit,
) {
    val why = "Unconfirmed uses your location while it's open to find which state you're in, so " +
        "you get local cases, and to measure how far you've walked when you play on foot, " +
        "which is what turns up clues. It never tracks you in the background or keeps a record " +
        "of where you've been. It works out your state on your device, and only the " +
        "weather service sees roughly where you are."
    val approximate = "\n\nYou've allowed approximate location. That's too blurry to measure a walk, so " +
        "the game needs precise location to work."
    val settings = "\n\nYour phone won't ask again, so turn it on in Settings: Permissions, then " +
        "Location, then \"Allow only while using the app\" with \"Use precise location\" on."
    MessageScreen(
        title = if (access == LocationAccess.APPROXIMATE) "Precise location needed" else "Location needed",
        body = why + (if (access == LocationAccess.APPROXIMATE) approximate else "") +
            (if (promptBlocked) settings else "") +
            "\n\nOr play without location: pick your state to read its paper, and scout with the " +
            "on-screen stick. You can turn location on later in Options.",
        action = if (promptBlocked) "Open Settings" to onOpenSettings else "Allow location" to onRequest,
    ) { OutlinedButton(onClick = onPickState) { Text("Play without location") } }
}

@Composable
private fun SafetyScreen(onAccept: () -> Unit) {
    MessageScreen(
        title = "Before you go looking",
        body = "Scout from wherever you are with the on-screen stick, or take the hunt " +
            "outside on foot. If you head out:\n\n" +
            "• Watch where you're going, not your screen.\n" +
            "• The game never sends you anywhere. Clues turn up wherever you go.\n" +
            "• Tracks only hint at a direction. Ignore them if that way isn't safe or open.\n" +
            "• Stay on public paths and sidewalks, and respect private property.\n" +
            "• Cases never need you out at night. Go in daylight.\n\n" +
            "Your own judgment comes first.",
        action = "Understood" to onAccept,
    )
}

/**
 * Waits for the first fix. If none comes, say indoors or on a device with no GPS, the player can
 * pick their state instead, and scout with the on-screen stick until a fix turns up.
 */
@Composable
private fun WaitingForLocationScreen(onPickState: () -> Unit) {
    var waitedLong by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(GPS_PATIENCE_MILLIS)
        waitedLong = true
    }
    if (!waitedLong) {
        // Anyone who knows the device has no signal, a reviewer on a tablet indoors say, can go
        // straight to the map without waiting out the patience.
        LoadingScreen("Waiting for a GPS signal. Stepping outside can help.") {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onPickState) { Text("Skip and pick my state on a map") }
        }
        return
    }
    MessageScreen(
        title = "No GPS signal yet",
        body = "Your device hasn't found where it is. Stepping outside can help, and the game " +
            "keeps listening. Until then, tell the game which state you're in to read its paper, " +
            "and scout with the on-screen stick.",
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(28.dp))
        OutlinedButton(onClick = onPickState) { Text("Pick my state on a map") }
    }
}

private const val GPS_PATIENCE_MILLIS = 20_000L

/** The map for saying which state the player is in, or that they're outside the United States. */
@Composable
private fun HomeStateMap(note: String, current: String?, onPick: (String?) -> Unit, onBack: (() -> Unit)?) {
    StateMapScreen(
        title = "Where are you?",
        note = note,
        pickable = STATE_NAMES.keys,
        current = current,
        confirmLabel = { "I'm in ${stateName(it)}" },
        notPickableNote = { "" },
        choices = listOf(MapChoice("Outside the United States", null)),
        onPick = onPick,
        onBack = onBack,
    )
}

/** What the state map was opened for: saying where the player is, or where to read the paper from. */
private enum class MapPurpose { HOME, TRAVEL }

@Composable
private fun LoadingScreen(message: String, extra: (@Composable () -> Unit)? = null) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(24.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge)
        extra?.invoke()
    }
}

@Composable
fun MessageScreen(
    title: String,
    body: String,
    action: Pair<String, () -> Unit>? = null,
    secondary: Pair<String, () -> Unit>? = null,
    /** Anything else the screen offers, below its buttons. */
    extra: (@Composable () -> Unit)? = null,
    /** Anything to show under the body, above the buttons. */
    detail: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .readable()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Serif,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge)
        detail?.let {
            Spacer(Modifier.height(20.dp))
            it()
        }
        action?.let { (label, onClick) ->
            Spacer(Modifier.height(28.dp))
            Button(onClick = onClick) { Text(label) }
        }
        secondary?.let { (label, onClick) ->
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onClick) { Text(label) }
        }
        extra?.let {
            Spacer(Modifier.height(if (action == null && secondary == null) 28.dp else 8.dp))
            it()
        }
    }
}
