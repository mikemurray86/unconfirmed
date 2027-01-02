package app.unconfirmed.game

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.unconfirmed.game.ui.swims
import app.unconfirmed.shared.ALL_CASES
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.BAIT_LEFT_BEHIND_METERS
import app.unconfirmed.shared.CAM_DEVELOP_METERS
import app.unconfirmed.shared.CLUE_NEAR_METERS
import app.unconfirmed.shared.CamCatch
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.CasePhase
import app.unconfirmed.shared.Cell
import app.unconfirmed.shared.ClueSpot
import app.unconfirmed.shared.ClueType
import app.unconfirmed.shared.FALSE_REPORT_CASES
import app.unconfirmed.shared.FameStanding
import app.unconfirmed.shared.FollowUp
import app.unconfirmed.shared.GeoPoint
import app.unconfirmed.shared.JournalEntry
import app.unconfirmed.shared.Landmark
import app.unconfirmed.shared.Letter
import app.unconfirmed.shared.LocationFix
import app.unconfirmed.shared.Lure
import app.unconfirmed.shared.MAX_WIRE_PAPERS
import app.unconfirmed.shared.Mailbag
import app.unconfirmed.shared.MovementTracker
import app.unconfirmed.shared.Photo
import app.unconfirmed.shared.PresenceStage
import app.unconfirmed.shared.Region
import app.unconfirmed.shared.STATE_NAMES
import app.unconfirmed.shared.SearchStep
import app.unconfirmed.shared.SeededRandom
import app.unconfirmed.shared.Sign
import app.unconfirmed.shared.SignFinding
import app.unconfirmed.shared.SignKind
import app.unconfirmed.shared.StateBorders
import app.unconfirmed.shared.Suspect
import app.unconfirmed.shared.SuspectMark
import app.unconfirmed.shared.TapeCatch
import app.unconfirmed.shared.baitTurnsUp
import app.unconfirmed.shared.camCatch
import app.unconfirmed.shared.camDeveloped
import app.unconfirmed.shared.camOut
import app.unconfirmed.shared.camSent
import app.unconfirmed.shared.canBeSighted
import app.unconfirmed.shared.canPause
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.caseSeed
import app.unconfirmed.shared.casesIn
import app.unconfirmed.shared.closedStates
import app.unconfirmed.shared.clueBushShakes
import app.unconfirmed.shared.clueNear
import app.unconfirmed.shared.clueSign
import app.unconfirmed.shared.dayWindow
import app.unconfirmed.shared.editionSeed
import app.unconfirmed.shared.fameMidway
import app.unconfirmed.shared.fameStanding
import app.unconfirmed.shared.familiarCalling
import app.unconfirmed.shared.familiarOnCam
import app.unconfirmed.shared.feltHeatAfter
import app.unconfirmed.shared.followUpOn
import app.unconfirmed.shared.guessesLeft
import app.unconfirmed.shared.heatOf
import app.unconfirmed.shared.isFalseReport
import app.unconfirmed.shared.isLetter
import app.unconfirmed.shared.journalEntryFor
import app.unconfirmed.shared.lookFindsClue
import app.unconfirmed.shared.lureAt
import app.unconfirmed.shared.mailbagOpen
import app.unconfirmed.shared.newLetter
import app.unconfirmed.shared.newPresenceStage
import app.unconfirmed.shared.nextClueSpot
import app.unconfirmed.shared.paperCases
import app.unconfirmed.shared.paperSeed
import app.unconfirmed.shared.pickClueTypes
import app.unconfirmed.shared.pickHeadline
import app.unconfirmed.shared.pickTeaser
import app.unconfirmed.shared.presenceStages
import app.unconfirmed.shared.recorded
import app.unconfirmed.shared.recorderMetersLeft
import app.unconfirmed.shared.regionAt
import app.unconfirmed.shared.runToday
import app.unconfirmed.shared.scareComes
import app.unconfirmed.shared.searchStep
import app.unconfirmed.shared.sendingStates
import app.unconfirmed.shared.setCam
import app.unconfirmed.shared.sightingAppears
import app.unconfirmed.shared.signAt
import app.unconfirmed.shared.signTurnsUp
import app.unconfirmed.shared.skyPoint
import app.unconfirmed.shared.solvedOn
import app.unconfirmed.shared.stateName
import app.unconfirmed.shared.suggestedBearings
import app.unconfirmed.shared.tapeCatch
import app.unconfirmed.shared.weekWindow
import app.unconfirmed.shared.wireCases
import app.unconfirmed.shared.wireFrom
import app.unconfirmed.shared.withMark
import app.unconfirmed.shared.withNotes
import app.unconfirmed.shared.withPick
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

sealed interface WorldStatus {
    data object WaitingForLocation : WorldStatus
    data object LocatingState : WorldStatus

    /**
     * The player's fix is outside every US state, so the game can't tell whose paper to give them.
     * They pick on the map, or say they're outside the United States.
     */
    data object ChoosingState : WorldStatus
    data object Ready : WorldStatus

    /**
     * The player has no case open. [local] are the cases reported in [state], which is null outside
     * the United States. [elsewhere] lists the other states' cases, and is only filled in debug builds.
     * [headlines] and [teasers] say which headline and teaser today's paper runs each case with, by
     * case id. [region] is the scenery where the player is, which the local cases' photos show.
     * [wire] are stories from neighboring states' papers, which reach the player once they've followed
     * up every creature in their own (see [wireCases]); each state's are printed in a paper of its own.
     *
     * [fameLevel] is how famous the player is, which changes how the paper credits them.
     *
     * Once more states are sending than the wire can carry ([MAX_WIRE_PAPERS]), [wireChoices] lists
     * them, nearest first, and the player picks one for the day on the map. [wireChosen] says whether
     * they have yet, and [wireFrom] is the state they picked, or null if they're keeping to their own
     * paper. Until then [wireChoices] is empty and the nearest states' papers come in by themselves.
     *
     * [followUp] is the page on the player's own last reports, if the paper is running one. It's
     * extra: the stories are the same with or without it.
     */
    data class ChoosingCase(
        val state: String?,
        val local: List<CaseDefinition>,
        val elsewhere: List<CaseDefinition>,
        val headlines: Map<String, Int> = emptyMap(),
        val teasers: Map<String, Int> = emptyMap(),
        val region: Region? = null,
        val wire: List<CaseDefinition> = emptyList(),
        val wireChoices: List<String> = emptyList(),
        val wireChosen: Boolean = false,
        val wireFrom: String? = null,
        val fameLevel: Int = 0,
        val followUp: FollowUp? = null,
    ) : WorldStatus {
        fun regionOf(case: CaseDefinition): Region = region?.takeIf { case in local } ?: case.region

        fun headlineOf(case: CaseDefinition): String = case.headline(headlines[case.id] ?: 0)
        fun teaserOf(case: CaseDefinition): String = case.teaser(teasers[case.id] ?: 0)
    }
}

/** The states a traveler can visit: every one with cases of its own, in order of name. */
val TRAVEL_STATES: List<String> = STATE_NAMES.keys.filter { casesIn(it).isNotEmpty() }.sortedBy(::stateName)

/** How a clue was found, which sets how the screen shows it. */
enum class ClueFind {
    /** It turned up by itself as they walked: it's on the ground, or a witness has come over with it. */
    WALKING,

    /** It was in the bush the player took a look at. */
    BUSH,

    /** It was at a landmark the player searched. */
    LANDMARK,

    /** The witness was in when the player knocked. */
    DOOR,
}

data class GameState(
    val safetyAccepted: Boolean,
    val status: WorldStatus = WorldStatus.WaitingForLocation,
    val fix: LocationFix? = null,
    val tooFast: Boolean = false,
    val activeCase: ActiveCase? = null,
    /** The number (from 1) of a clue that just turned up, so the screen can announce it. */
    val foundClueNumber: Int? = null,
    /** How the clue in [foundClueNumber] was found. */
    val foundBy: ClueFind = ClueFind.WALKING,
    /**
     * True while the creature is showing itself in the search. Tapping it starts the encounter.
     * It's never saved: a sighting that's closed away is simply missed.
     */
    val sighting: Boolean = false,
    /**
     * Bait lying on the ground just ahead, waiting to be picked up, or null. It's never saved, and
     * it's left behind once the player has walked on past it.
     */
    val groundBait: Lure? = null,
    /** Every case the player has closed, oldest first. */
    val journal: List<JournalEntry> = emptyList(),
    /** The US state the player is standing in, once known. */
    val areaState: String? = null,
    /** Investigations set aside to pick up later, oldest first. */
    val pausedCases: List<ActiveCase> = emptyList(),
    /** The readers' letters the player hasn't finished with. See [waitingLetters]. */
    val mailbag: Mailbag = Mailbag(),
    /**
     * Whether traveler mode is on: the player can read another state's paper, and take its cases,
     * as if they were there. Off unless the player turns it on in Options.
     */
    val travelerMode: Boolean = false,
    /** The US state the player is really in, once known, whatever paper they're reading. */
    val homeState: String? = null,
    /** In traveler mode, the state whose paper the player is reading, or null for their own. */
    val visitingState: String? = null,
    /**
     * Whether [homeState] is one the player picked themselves, because neither GPS nor the
     * phone's geocoder could say. A lookup that works later replaces it.
     */
    val homeStatePicked: Boolean = false,
    /** Debug builds only: whether the investigation shows a button that counts as walking 25 m. */
    val debugWalkButton: Boolean = false,
    /** Debug builds only: the fame level to play at in place of the journal's, or null to use the journal. */
    val debugFameLevel: Int? = null,
    /** Debug builds only: whether every state's papers are printed, below the ones the player gets. */
    val debugAllStates: Boolean = true,
    /**
     * Whether the player is scouting: moving through the scene with the on-screen stick instead
     * of on foot. GPS walking doesn't count while it's on. Either way is always open to them.
     */
    val scouting: Boolean = false,
    /** The tips the player no longer needs, having done what each one shows. */
    val knownTips: Set<Tip> = emptySet(),
    /**
     * Something catching the player's eye just now, for them to take a look at or walk on by.
     * It's never saved: it's only there a few moments.
     */
    val sign: Sign? = null,
    /** True while the creature lunges at the player: its one fright of the case. Never saved. */
    val scare: Boolean = false,
    /**
     * Where the player stands for fame, in the state they're reading the paper from (see
     * [FameStanding]), or null until that state is known.
     */
    val fame: FameStanding? = null,
    /** The fame level the player was last told about, so a rise or a fall is announced once. */
    val fameLevelSeen: Int = 0,
    /** The states that closed when the player last fell a level, while that's still to be told. */
    val closedStates: List<String> = emptyList(),
    /** Whether the player is happy to be startled now and then. They can turn it off in Options. */
    val jumpScares: Boolean = true,
    /**
     * Whether the paper runs false reports, where what people saw was an ordinary animal, and the
     * field guide lists those animals. Off unless the player turns it on in Options.
     */
    val falseReports: Boolean = false,
    /** A change in how the place feels, for the screen to say once. Never saved. See [PresenceStage]. */
    val presenceNotice: PresenceStage? = null,
    /** The picture the trail cam has sent, waiting for the player to look. Never saved. */
    val camPicture: CamCatch? = null,
    /** Who's in [camPicture] when it's [CamCatch.FAMILIAR]. Never saved. */
    val camFamiliar: Suspect? = null,
    /** A creature the player is a specialist in, calling from far off, for the screen to play once. Never saved. */
    val familiarCall: Suspect? = null,
    /** True while the recorder is running. Never saved. */
    val recording: Boolean = false,
    /** What the last recording picked up, for the screen to play back. Never saved. */
    val tapeResult: TapeCatch? = null,
) {
    /**
     * Whether the game needs precise, every-second GPS: only while investigating on foot, where
     * walking counts. Everywhere else a coarse fix now and then is enough to know where they are.
     */
    val wantsPreciseLocation: Boolean
        get() = activeCase?.phase == CasePhase.INVESTIGATING && !scouting

    /**
     * The letters waiting in the mailbag, oldest first, or null until the player's first confirmed
     * cryptid opens it. A letter whose case is under way or paused isn't waiting.
     */
    val waitingLetters: List<Letter>?
        get() = if (mailbagOpen(journal)) {
            mailbag.waiting((pausedCases + listOfNotNull(activeCase)).map { it.caseId })
        } else {
            null
        }

    /** Whose sky is over [case], its daylight and weather: the player's, or that of the state it's from. */
    fun skyPointFor(case: ActiveCase): GeoPoint? = skyPoint(case.state, homeState, fix?.point)
}

/** A tip shown over the scene for a new player, until they've done what it shows once. */
enum class Tip(val key: String) {
    /** Bait lies on the ground: tap it to pick it up. */
    BAIT("knows_bait"),

    /** The creature is showing itself: tap it to raise the camera. */
    SIGHTING("knows_sighting"),

    /** Something's moving out there: tap it to take a look. */
    SIGN("knows_sign"),

    /** A clue has turned up on the ground: tap it to take a closer look. */
    CLUE("knows_clue"),

    /** Something to pass on the walk, like an empty cabin: tap it to take a look. */
    LANDMARK("knows_landmark"),

    /** The case file and field kit are in the toolbar along the bottom: tap one to use it. */
    TOOLBAR("knows_toolbar"),
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(PREFS_GAME, Context.MODE_PRIVATE)

    // Where the player was last seen, kept apart from the game's progress so a backup never takes
    // it off the phone. See res/xml/backup_rules.xml.
    private val place = placePrefs(application)
    private val json = Json { ignoreUnknownKeys = true }
    private val tracker = MovementTracker()

    // The last state lookup. It's kept across restarts, so a player with no signal can still play
    // where they were last time, and only redone on moving into a new cell.
    private var knownState: String? = place.getString(KEY_STATE, null)?.ifEmpty { null }

    // Only a state is kept with its cell. An older version could save "outside the US" with one,
    // and that's now asked again instead.
    private var stateCell: Cell? = loadStateCell()?.takeIf { knownState != null }

    // Whether knownState is the player's own pick, for when a fix can't say: location is off, the
    // device never gets a signal indoors, or it's outside every US state. A fix inside one replaces it.
    private var statePicked: Boolean = place.getBoolean(KEY_STATE_PICKED, false)
    private var lookingUp = false

    // The cell last looked up, whatever it found, so moving about inside it doesn't look it up again.
    private var lookedUpCell: Cell? = stateCell

    // Whether the last fix was outside every US state, with no pick of the player's own to use.
    private var outsideStates = false

    // The day the paper on show was printed for, so a fix after midnight prints the next one.
    private var printedDay: Long? = null

    // How far the player has gone since bait turned up on the ground ahead.
    private var baitPassedMeters = 0.0

    private val _state = MutableStateFlow(
        run {
            val traveler = prefs.getBoolean(KEY_TRAVELER, false)
            val visiting = prefs.getString(KEY_VISITING, null)?.takeIf { traveler && it in TRAVEL_STATES }
            GameState(
                safetyAccepted = prefs.getBoolean(KEY_SAFETY, false),
                debugWalkButton = BuildConfig.DEBUG && prefs.getBoolean(KEY_DEBUG_WALK_BUTTON, false),
                debugFameLevel = prefs.getInt(KEY_DEBUG_FAME_LEVEL, -1).takeIf { BuildConfig.DEBUG && it >= 0 },
                debugAllStates = !BuildConfig.DEBUG || prefs.getBoolean(KEY_DEBUG_ALL_STATES, true),
                scouting = prefs.getBoolean(KEY_SCOUTING, false),
                knownTips = Tip.entries.filter { prefs.getBoolean(it.key, false) }.toSet(),
                jumpScares = prefs.getBoolean(KEY_JUMP_SCARES, true),
                falseReports = prefs.getBoolean(KEY_FALSE_REPORTS, false),
                fameLevelSeen = prefs.getInt(KEY_FAME_LEVEL_SEEN, 0),
                travelerMode = traveler,
                homeState = knownState,
                homeStatePicked = statePicked,
                visitingState = visiting,
                activeCase = loadCase(),
                journal = loadJournal(),
                pausedCases = loadPaused(),
                mailbag = loadMailbag(),
                areaState = visiting ?: knownState,
            )
        }.let { if (it.activeCase != null) it.copy(status = WorldStatus.Ready) else it },
    )
    val state: StateFlow<GameState> = _state.asStateFlow()

    init {
        // A player who picked their state can play without any fix, or without location at all,
        // so the paper opens straight away instead of waiting for GPS that may never come.
        if (statePicked) offerCases()
    }

    private val hasKnownState: Boolean
        get() = stateCell != null || statePicked || _state.value.visitingState != null
    private val currentState: String? get() = _state.value.visitingState ?: knownState

    fun acceptSafety() {
        prefs.edit { putBoolean(KEY_SAFETY, true) }
        _state.update { it.copy(safetyAccepted = true) }
    }

    /** Handles a new [fix]. [precise] says whether it came from precise, every-second GPS. */
    fun onLocation(fix: LocationFix, precise: Boolean) {
        // Walking only counts on foot in a case. Anywhere else the fix still places the player, for
        // the sky and their state, but it's a coarse, low-power one that the tracker never sees,
        // so it starts afresh from the first precise fix.
        val onFoot = precise && _state.value.wantsPreciseLocation
        val walked = if (onFoot) tracker.update(fix) else 0.0
        if (!onFoot) tracker.reset()
        val tooFast = onFoot && tracker.isTooFast
        // Nothing happens at driving speed: a creature already showing slips away unseen.
        _state.update { it.copy(fix = fix, tooFast = tooFast, sighting = it.sighting && !tooFast) }
        updateState(fix)
        val case = _state.value.activeCase
        when {
            // Once the paper's printed, it's only printed again for a new day: a new cell or state
            // reprints it from updateState, and every other change from wherever it's made.
            case == null -> if (_state.value.status !is WorldStatus.ChoosingCase || today() != printedDay) offerCases()
            case.phase == CasePhase.INVESTIGATING && walked > 0 ->
                saveCase(walkOn(case.copy(walkedMeters = case.walkedMeters + walked), walked))
        }
    }

    /**
     * Works out the player's state on moving into a new cell, from the borders that ship with the
     * game. Nothing is looked up online, so it works on any device, with or without a connection.
     */
    private fun updateState(fix: LocationFix) {
        val cell = Cell.containing(fix.point)
        if (cell == lookedUpCell || lookingUp) return
        lookingUp = true
        viewModelScope.launch {
            // The first lookup reads the borders in, so it's kept off the main thread.
            val code = withContext(Dispatchers.Default) { StateBorders.stateAt(cell.center) }
            lookingUp = false
            lookedUpCell = cell
            when {
                // Inside a state, the borders say where the player is, over any pick of theirs.
                code != null -> {
                    stateCell = cell
                    knownState = code
                    statePicked = false
                    outsideStates = false
                    place.edit {
                        putString(KEY_STATE, code)
                        putString(KEY_STATE_CELL, json.encodeToString(Cell.serializer(), cell))
                        remove(KEY_STATE_PICKED)
                    }
                }
                // Outside them all, a pick the player made stands, as they know where they are.
                statePicked -> Unit
                // Otherwise they're asked, with the map.
                else -> {
                    stateCell = null
                    knownState = null
                    outsideStates = true
                    place.edit {
                        remove(KEY_STATE)
                        remove(KEY_STATE_CELL)
                    }
                }
            }
            _state.update {
                it.copy(homeState = knownState, homeStatePicked = statePicked, areaState = currentState)
            }
            if (_state.value.activeCase == null) offerCases()
        }
    }

    /**
     * Everything walking [walked] more metres does: the search, then how the place feels and
     * whether the trail cam has anything to send. Nothing happens at driving speed.
     */
    private fun walkOn(case: ActiveCase, walked: Double): ActiveCase {
        val searched = search(case, walked)
        if (!_state.value.scouting && tracker.isTooFast) return searched
        return sense(searched, walked)
    }

    /**
     * Presence eases towards the case's heat as the player walks, and each new [PresenceStage] it
     * reaches is said once. A trail cam that's been out long enough sends its picture. Now and then
     * a creature the player knows well turns up too, on the cam or calling: see [familiarsAbout].
     */
    private fun sense(case: ActiveCase, walked: Double): ActiveCase {
        val definition = caseById(case.caseId) ?: return case
        if (case.phase != CasePhase.INVESTIGATING) return case
        val heat = heatOf(case, definition)
        var sensed = case.copy(feltHeat = feltHeatAfter(case.feltHeat, heat, walked))
        newPresenceStage(sensed.presenceShown, sensed.feltHeat)?.let { stage ->
            _state.update { it.copy(presenceNotice = stage) }
            sensed = sensed.copy(presenceShown = presenceStages(sensed.feltHeat))
        }
        if (camDeveloped(sensed) && _state.value.camPicture == null) {
            val caught = camCatch(heat, Random.nextDouble(), Random.nextDouble())
            // Only ever in place of a false alarm, so it never costs the player a real catch.
            val familiar = if (caught.real) {
                null
            } else {
                familiarOnCam(_state.value.journal, sensed, definition, Random.nextDouble(), Random.nextDouble()) {
                    !swims(it.id)
                }
            }
            val catch = if (familiar != null) CamCatch.FAMILIAR else caught
            _state.update { it.copy(camPicture = catch, camFamiliar = familiar) }
            sensed = camSent(sensed, catch, sensed.allCluesFound(definition), heat)
            if (familiar != null) sensed = sensed.copy(familiarCaught = true)
        }
        familiarCalling(
            _state.value.journal,
            sensed,
            definition,
            walked,
            Random.nextDouble(),
            Random.nextDouble(),
        )?.let { familiar ->
            _state.update { it.copy(familiarCall = familiar) }
            sensed = sensed.copy(familiarCalled = true)
        }
        return sensed
    }

    /** The screen has said how the place feels now. */
    fun presenceSaid() {
        _state.update { it.copy(presenceNotice = null) }
    }

    /** The screen has played the familiar's call. */
    fun familiarHeard() {
        _state.update { it.copy(familiarCall = null) }
    }

    /** Sets the trail cam where the player is. It sends a picture once they've walked on a way. */
    fun setTrailCam() {
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING || camOut(case)) return
        saveCase(setCam(case))
    }

    /** The player has looked at the trail cam's picture. */
    fun camPictureSeen() {
        _state.update { it.copy(camPicture = null, camFamiliar = null) }
    }

    /** Debug builds only: the trail cam sends a picture on the next step, setting it first if need be. */
    fun debugCam() {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        saveCase(case.copy(camSetAtMeters = case.walkedMeters - CAM_DEVELOP_METERS))
        debugWalk(1.0)
    }

    /** Starts the recorder, if it's had its rest since the last take. */
    fun startRecording() {
        val current = _state.value
        val case = current.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING || current.recording || recorderMetersLeft(case) > 0.0) return
        _state.update { it.copy(recording = true, tapeResult = null) }
    }

    /** The recording has run its length: see what's on the tape. */
    fun finishRecording() {
        val current = _state.value
        val case = current.activeCase ?: return
        val definition = caseById(case.caseId) ?: return
        if (!current.recording) return
        val heat = heatOf(case, definition)
        val catch = tapeCatch(heat, Random.nextDouble(), Random.nextDouble())
        _state.update { it.copy(recording = false, tapeResult = catch) }
        if (case.phase == CasePhase.INVESTIGATING) saveCase(recorded(case, catch, case.allCluesFound(definition), heat))
    }

    /** The screen has played back the recording. */
    fun tapeHeard() {
        _state.update { it.copy(tapeResult = null) }
    }

    /** Whether the player is on foot and going too fast for anything to happen. Scouting is always fine. */
    private val atDrivingSpeed: Boolean get() = !_state.value.scouting && tracker.isTooFast

    /** The next clue on [case] is found, by [how], for the screen to show. */
    private fun findClue(case: ActiveCase, how: ClueFind): ActiveCase {
        val found = case.cluesFound + 1
        // Whatever bush it was in has nothing left to find.
        _state.update {
            it.copy(
                foundClueNumber = found,
                foundBy = how,
                sign = it.sign?.takeIf { sign -> sign.finding != SignFinding.CLUE },
            )
        }
        return case.copy(cluesFound = found, searchedMeters = 0.0)
    }

    /**
     * The player takes a look at [landmark], or knocks if it's a house. Returns whether that found
     * the next clue: see [lookFindsClue]. [roll] is the landmark's own number from 0 to 1.
     */
    fun lookAt(landmark: Landmark, roll: Double): Boolean {
        val case = _state.value.activeCase ?: return false
        val definition = caseById(case.caseId) ?: return false
        if (case.phase != CasePhase.INVESTIGATING || atDrivingSpeed) return false
        if (!lookFindsClue(case, definition, landmark, roll)) return false
        saveCase(findClue(case, if (landmark == Landmark.HOUSE) ClueFind.DOOR else ClueFind.LANDMARK))
        return true
    }

    /** Debug builds only: brings the next clue close by, to be found in a bush, at a landmark or by knocking. */
    fun debugClue() {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        saveCase(case.copy(searchedMeters = maxOf(case.searchedMeters, CLUE_NEAR_METERS)))
    }

    /**
     * Walking can bring the next clue close by at any moment, in any direction, for the player to
     * find: see [ClueSpot]. If they don't, it soon turns up by itself. The suggested heading is
     * only a hint, so nobody is ever sent towards a particular place. Never at driving speed.
     * Once there's a clue, the creature may show itself too, sooner the hotter the case: see
     * [heatOf]. A step that turns up a clue never brings a sighting as well.
     */
    private fun search(case: ActiveCase, walked: Double): ActiveCase {
        val definition = caseById(case.caseId) ?: return case
        if (atDrivingSpeed) return case
        // The fright comes on its own: a step that brings it brings nothing else.
        val current = _state.value
        val clear = !current.sighting && current.sign == null && current.groundBait == null && !current.scare
        if (current.jumpScares && clear && scareComes(case, walked, Random.nextDouble())) {
            _state.update { it.copy(scare = true) }
            return case.copy(scared = true, searchedMeters = case.searchedMeters + walked)
        }
        lookForBait(walked)
        lookForSign(case, definition, walked)
        nextClueSpot(case, definition)?.let { spot ->
            when (searchStep(case.searchedMeters, walked, spot, Random.nextDouble())) {
                SearchStep.TURNS_UP -> return findClue(case, ClueFind.WALKING)
                SearchStep.NEAR -> return case.copy(searchedMeters = CLUE_NEAR_METERS)
                SearchStep.NOTHING -> Unit
            }
        }
        val searched = case.copy(searchedMeters = case.searchedMeters + walked)
        // Nor does one while the bush a clue is in is shaking, as the two could lie over each other.
        val now = _state.value
        if (!canBeSighted(searched) || now.sighting || now.sign?.finding == SignFinding.CLUE) return searched
        if (sightingAppears(heatOf(searched, definition), searched.sightingMeters, walked, Random.nextDouble())) {
            _state.update { it.copy(sighting = true) }
            return searched.copy(sightingMeters = 0.0)
        }
        return searched.copy(sightingMeters = searched.sightingMeters + walked)
    }

    /**
     * Notes a guess at the creature while searching, one for each clue found. The player isn't told
     * whether it's right: it only changes how soon the creature shows itself.
     */
    fun guess(suspectId: String) {
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING || guessesLeft(case) == 0) return
        saveCase(case.copy(guesses = case.guesses + suspectId))
    }

    /** Pencils [mark] beside a suspect in the field notes, or rubs it out for null. It's only for the player. */
    fun markSuspect(suspectId: String, mark: SuspectMark?) = changeCase { withMark(it, suspectId, mark) }

    /** Keeps what the player has written in the field notes. */
    fun writeNotes(text: String) = changeCase { withNotes(it, text) }

    /**
     * Now and then the player comes across bait. It waits on the ground until they pick it up or
     * walk on past it: see [baitGone]. There's no limit to how much they can carry.
     */
    private fun lookForBait(walked: Double) {
        if (_state.value.groundBait != null) {
            baitPassedMeters += walked
            if (baitPassedMeters >= BAIT_LEFT_BEHIND_METERS) _state.update { it.copy(groundBait = null) }
        } else if (baitTurnsUp(walked, Random.nextDouble())) {
            baitPassedMeters = 0.0
            _state.update { it.copy(groundBait = lureAt(Random.nextDouble())) }
        }
    }

    /**
     * Now and then something catches the player's eye: a sign. Only one at a time, and never while
     * the creature itself is showing. With a clue close by in the scenery, the next is the bush it's
     * in, and it shakes again further on if they let it go.
     */
    private fun lookForSign(case: ActiveCase, definition: CaseDefinition, walked: Double) {
        val current = _state.value
        if (current.sign != null || current.sighting) return
        if (clueNear(case, definition) && nextClueSpot(case, definition) == ClueSpot.SCENERY) {
            if (clueBushShakes(walked, Random.nextDouble())) _state.update { it.copy(sign = clueSign()) }
            return
        }
        if (!signTurnsUp(walked, Random.nextDouble())) return
        val sign = signAt(
            heatOf(case, definition),
            Random.nextDouble(),
            Random.nextDouble(),
            Random.nextDouble(),
            Random.nextDouble(),
        )
        _state.update { it.copy(sign = sign) }
    }

    /**
     * The player took a look at the sign. If it was the bush the next clue is in, they've found it.
     * If it was the creature's, the next clue, or the creature itself, is close now: see [followSign].
     */
    fun followSign() {
        val current = _state.value
        val sign = current.sign ?: return
        val case = current.activeCase ?: return
        val definition = caseById(case.caseId) ?: return
        _state.update { it.copy(sign = null) }
        learn(Tip.SIGN)
        if (case.phase != CasePhase.INVESTIGATING) return
        if (sign.finding == SignFinding.CLUE) {
            // It may have turned up by itself while the bush was still shaking.
            if (clueNear(case, definition) && !atDrivingSpeed) saveCase(findClue(case, ClueFind.BUSH))
            return
        }
        saveCase(
            app.unconfirmed.shared.followSign(case, sign, case.allCluesFound(definition), heatOf(case, definition)),
        )
    }

    /** The creature's fright is over. */
    fun scareOver() {
        _state.update { it.copy(scare = false) }
    }

    /** Turns jump scares on or off, and remembers it. */
    fun setJumpScares(on: Boolean) {
        prefs.edit { putBoolean(KEY_JUMP_SCARES, on) }
        _state.update { it.copy(jumpScares = on, scare = it.scare && on) }
    }

    /**
     * Turns false reports on or off, and remembers it. The paper changes straight away. A case
     * already under way keeps the field guide it started with.
     */
    fun setFalseReports(on: Boolean) {
        prefs.edit { putBoolean(KEY_FALSE_REPORTS, on) }
        _state.update { it.copy(falseReports = on) }
        offerCases()
    }

    /** Debug builds only: the creature lunges now, whatever the odds. */
    fun debugScare() {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        _state.update { it.copy(scare = true) }
    }

    /** The sign slipped by without the player taking a look. */
    fun signGone() {
        _state.update { it.copy(sign = null) }
    }

    /** Debug builds only: something catches the player's eye now. */
    fun debugSign() {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        val definition = caseById(case.caseId) ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        val sign = signAt(
            heatOf(case, definition),
            Random.nextDouble(),
            Random.nextDouble(),
            Random.nextDouble(),
            Random.nextDouble(),
        )
        _state.update { it.copy(sign = sign) }
    }

    /** The player walked on past the bait on the ground, and it's lost. */
    fun baitGone() {
        _state.update { it.copy(groundBait = null) }
    }

    /** Picks up the bait lying ahead. */
    fun pickUpBait() {
        val lure = _state.value.groundBait ?: return
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        _state.update { it.copy(groundBait = null) }
        learn(Tip.BAIT)
        saveCase(case.copy(bait = case.bait + lure))
    }

    /**
     * Sets out one [lure] the player is carrying. Whether it suits the creature only shows in how
     * soon it turns up: see [heatOf].
     */
    fun useBait(lure: Lure) {
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING || lure !in case.bait) return
        saveCase(case.copy(bait = case.bait - lure, luresUsed = case.luresUsed + lure))
    }

    /** Debug builds only: puts a random lure ahead, on the ground or in a shaking bush. */
    fun debugBait() {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        val lure = lureAt(Random.nextDouble())
        if (Random.nextBoolean()) {
            _state.update { it.copy(sign = Sign(SignKind.RUSTLE, SignFinding.BAIT, lure)) }
        } else {
            baitPassedMeters = 0.0
            _state.update { it.copy(groundBait = lure) }
        }
    }

    /** The player tapped the creature while it showed itself: on to the encounter. */
    fun engageSighting() {
        val case = _state.value.activeCase ?: return
        if (!_state.value.sighting || case.phase != CasePhase.INVESTIGATING) return
        // On foot at driving speed the encounter waits; scouting is fine, as a passenger might be.
        if (_state.value.tooFast && !_state.value.scouting) return
        _state.update { it.copy(sighting = false) }
        learn(Tip.SIGHTING)
        saveCase(case.copy(phase = CasePhase.ENCOUNTER, sightingMeters = 0.0))
    }

    /** The creature slipped away before the player tapped it. It stays close, so it's back soon. */
    fun missSighting() {
        if (!_state.value.sighting) return
        _state.update { it.copy(sighting = false) }
        changeCase { it.copy(missedSightings = it.missedSightings + 1, sightingMeters = 0.0) }
    }

    /** Debug builds only: brings the creature out now, if there's a clue to go on. */
    fun debugSighting() {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        if (canBeSighted(case)) _state.update { it.copy(sighting = true) }
    }

    fun findShown() {
        _state.update { it.copy(foundClueNumber = null) }
    }

    /** Shows the cases reported in the player's state, until they pick one. */
    private fun offerCases() {
        val current = _state.value
        if (current.activeCase != null) return
        val status = when {
            current.fix == null && current.visitingState == null && !statePicked -> WorldStatus.WaitingForLocation
            outsideStates && !statePicked && current.visitingState == null -> WorldStatus.ChoosingState
            !hasKnownState -> WorldStatus.LocatingState
            else -> {
                val fame = refreshFame()
                checkMail()
                // A paused case is picked up from its own card, so it isn't offered again as new, and
                // nor is another story about the same creature.
                val paused = current.pausedCases.map { it.caseId }.toSet()
                val pausedCreatures = paused.mapNotNull { caseById(it)?.answerId }.toSet()
                val day = today()
                printedDay = day
                val edition = editionSeed(day, prefs.getInt(KEY_SLOT, 0))
                // The day's paper holds steady. A creature set aside gives its place to the next in
                // the day's draw. One followed up from it today goes to the back of the draw, so it
                // comes round again once the rest have run and a small state's paper stays full.
                val papers = paperSeed(day)
                // With false reports on, every paper can carry them: the player's own and the wire's.
                val local = runToday(
                    paperCases(currentState, current.falseReports),
                    papers xor currentState.hashCode().toLong(),
                    skip = pausedCreatures,
                    solved = solvedOn(current.journal, currentState, day),
                )
                // Past what the wire can carry, the player picks one state's paper for the day. A pick
                // of a state with nothing to send is asked again. Other states send every creature
                // they report, met or not, and refill the same way the home paper does.
                val sending = sendingStates(currentState, fame.open, current.falseReports)
                val choosing = sending.size > MAX_WIRE_PAPERS
                val pick = if (choosing) wirePickFor(day)?.takeIf { it.isEmpty() || it in sending } else null
                val wire = when {
                    !choosing -> wireCases(
                        currentState,
                        fame.open,
                        current.journal,
                        papers,
                        day,
                        falseReports = current.falseReports,
                        skip = pausedCreatures,
                    )
                    pick.isNullOrEmpty() -> emptyList()
                    else -> wireFrom(pick, current.journal, papers, day, current.falseReports, pausedCreatures)
                }
                val elsewhere = if (BuildConfig.DEBUG && current.debugAllStates) {
                    (ALL_CASES + if (current.falseReports) FALSE_REPORT_CASES else emptyList())
                        .filter { it !in local && it !in wire && it.id !in paused }
                } else {
                    emptyList()
                }
                val printed = local + wire + elsewhere
                val headlines = printed.associate { it.id to pickHeadline(it, edition) }
                val teasers = printed.associate { it.id to pickTeaser(it, edition) }
                WorldStatus.ChoosingCase(
                    currentState,
                    local,
                    elsewhere,
                    headlines,
                    teasers,
                    currentRegion(),
                    wire,
                    wireChoices = if (choosing) sending else emptyList(),
                    wireChosen = pick != null,
                    wireFrom = pick?.ifEmpty { null },
                    fameLevel = fame.level,
                    followUp = followUpOn(current.journal, day, fame.level),
                )
            }
        }
        if (status != current.status) _state.update { it.copy(status = status) }
    }

    /** Brings any letters that have come since the last look: see [Mailbag.delivered]. */
    fun checkMail() {
        val current = _state.value
        if (!mailbagOpen(current.journal)) return
        val bag = current.mailbag.delivered(System.currentTimeMillis()) { letters ->
            newLetter(current.journal, letters, SeededRandom(Random.nextLong()))
        }
        if (bag != current.mailbag) saveMailbag(bag)
    }

    private fun saveMailbag(mailbag: Mailbag) {
        prefs.edit { putString(KEY_MAILBAG, json.encodeToString(Mailbag.serializer(), mailbag)) }
        _state.update { it.copy(mailbag = mailbag) }
    }

    /** The day it is by the phone's own clock and time zone. See [dayWindow]. */
    private fun today(): Long = dayWindow(System.currentTimeMillis())

    /** The state picked to hear from on [day], "" for the player's own paper only, or null if none yet. */
    private fun wirePickFor(day: Long): String? = prefs.getString(KEY_WIRE_PICK, null)
        ?.split(':', limit = 2)
        ?.takeIf { it.size == 2 && it[0] == day.toString() }
        ?.get(1)

    /** The states the player has picked to open from [home], in the order they picked them. */
    private fun pickedStates(home: String?): List<String> {
        if (home == null) return emptyList()
        val saved = prefs.getString(KEY_OPENED_STATES, null) ?: return emptyList()
        return runCatching { json.decodeFromString(OPENED_SERIALIZER, saved)[home].orEmpty() }.getOrDefault(emptyList())
    }

    private fun savePicked(home: String, picked: List<String>) {
        val saved = prefs.getString(KEY_OPENED_STATES, null)
            ?.let { runCatching { json.decodeFromString(OPENED_SERIALIZER, it) }.getOrNull() }
            .orEmpty()
        prefs.edit { putString(KEY_OPENED_STATES, json.encodeToString(OPENED_SERIALIZER, saved + (home to picked))) }
    }

    /**
     * Works out where the player stands for fame in the state they're reading the paper from, and
     * which states closed if they've fallen a level since they were last told.
     */
    private fun refreshFame(): FameStanding {
        val home = currentState
        val picked = pickedStates(home)
        val override = _state.value.debugFameLevel?.takeIf { BuildConfig.DEBUG }?.let(::fameMidway)
        val standing = fameStanding(home, _state.value.journal, picked, override)
        val seen = prefs.getInt(KEY_FAME_LEVEL_SEEN, 0)
        val closed = if (standing.level < seen) closedStates(home, picked, seen, standing.level) else emptyList()
        _state.update { it.copy(fame = standing, fameLevelSeen = seen, closedStates = closed) }
        return standing
    }

    /** The player has read that their fame rose or fell. Each change is only told once. */
    fun noticeFameLevel() {
        val level = _state.value.fame?.level ?: return
        prefs.edit { putInt(KEY_FAME_LEVEL_SEEN, level) }
        offerCases()
    }

    /**
     * Opens the papers of [states] to the player, in the order they chose them, as the states their
     * fame lets them pick. Each must border their home or a state already open; any that don't, or
     * past as many as their fame allows, are left out.
     */
    fun pickOpenedStates(states: List<String>) {
        val home = currentState ?: return
        val fame = _state.value.fame ?: return
        var open = fame.open
        var picked = pickedStates(home)
        for (state in states.distinct().filter { it in fame.frontier }.take(fame.toPick)) {
            picked = withPick(picked, open, state)
            open = open + state
        }
        savePicked(home, picked)
        offerCases()
    }

    /** Hears from [state]'s paper for the rest of the day, or only the player's own for null. */
    fun pickWireState(state: String?) {
        val day = today()
        prefs.edit { putString(KEY_WIRE_PICK, "$day:${state.orEmpty()}") }
        offerCases()
    }

    /** Opens [caseId] where the player is standing. Its trail comes from the cell and the week. */
    fun chooseCase(caseId: String) {
        val current = _state.value
        if (current.activeCase != null || current.pausedCases.any { it.caseId == caseId }) return
        val definition = caseById(caseId) ?: return
        // Kept as the paper printed it, even if the day has turned over since the page was drawn.
        val printed = (current.status as? WorldStatus.ChoosingCase)?.headlines?.get(caseId)
        openCase(definition, printed)
        // They took it from the story itself, so there's no lead to show them again.
        startInvestigating()
    }

    /** Goes out on the letter behind [caseId]. It stays in the mailbag until its case is closed. */
    fun chooseLetter(caseId: String) {
        val current = _state.value
        val letter = current.waitingLetters.orEmpty().firstOrNull { it.caseId == caseId } ?: return
        if (current.activeCase != null) return
        openCase(caseById(caseId) ?: return, headline = null, clueTypes = listOf(letter.clueType), animals = true)
        // They've just read the letter, so there's no lead to show them again.
        startInvestigating()
    }

    /**
     * Opens [definition] under its [headline], with the [clueTypes] given, or drawn for it if none are.
     * With [animals], its field guide has the ordinary animals in it whatever the player's setting, as
     * any letter could be a false report.
     */
    private fun openCase(
        definition: CaseDefinition,
        headline: Int?,
        clueTypes: List<ClueType>? = null,
        animals: Boolean = false,
    ) {
        val current = _state.value
        val slot = prefs.getInt(KEY_SLOT, 0)
        val cell = current.fix?.let { Cell.containing(it.point) } ?: stateCell ?: Cell(0, 0)
        val seed = caseSeed(cell, weekWindow(System.currentTimeMillis()), slot)
        val types = clueTypes ?: pickClueTypes(definition, seed)
        saveCase(
            ActiveCase(
                caseId = definition.id,
                // A case from another state is played as if the player were there: its scenery,
                // wildlife and sky, and the state it's filed under in the journal.
                state = definition.state,
                region = if (definition.state == currentState) currentRegion() else definition.region,
                slot = slot,
                bearings = suggestedBearings(seed, types.size),
                clueTypes = types,
                headline = headline ?: pickHeadline(definition, editionSeed(today(), slot)),
                falseReports = animals || current.falseReports || definition.isFalseReport,
            ),
        )
        _state.update { it.copy(status = WorldStatus.Ready) }
    }

    /**
     * The scenery where the player is standing, from their state and position. While visiting
     * another state in traveler mode, the real position doesn't apply, so it's the state's usual.
     */
    private fun currentRegion(): Region {
        val current = _state.value
        val point = if (current.visitingState == null) current.fix?.point ?: stateCell?.center else null
        return regionAt(currentState, point)
    }

    /**
     * The player says which state they're in, [code], or null for outside the United States, when
     * the game can't tell: location is off, there's no signal, or the fix is outside every US
     * state. It's kept for next time, until a fix inside a state replaces it.
     */
    fun pickHomeState(code: String?) {
        if (code != null && code !in STATE_NAMES) return
        knownState = code
        statePicked = true
        place.edit {
            putString(KEY_STATE, code.orEmpty())
            putBoolean(KEY_STATE_PICKED, true)
        }
        _state.update { it.copy(homeState = code, homeStatePicked = true, areaState = currentState) }
        offerCases()
    }

    /**
     * Until the player names the creature, they can drop the case and pick a different one. The
     * next case gets the same trail, so dropping isn't a way to reroll it.
     */
    fun returnCase() {
        val phase = _state.value.activeCase?.phase
        if (phase != CasePhase.LEAD && phase != CasePhase.INVESTIGATING) return
        saveCase(null)
        offerCases()
    }

    /** Sets the investigation aside, clues and all, and goes back to the list of cases. */
    fun pauseCase() {
        val current = _state.value
        val case = current.activeCase
        if (!canPause(case, current.pausedCases) || case == null) return
        val paused = current.pausedCases + case
        prefs.edit {
            putInt(KEY_SLOT, prefs.getInt(KEY_SLOT, 0) + 1)
            putString(KEY_PAUSED, json.encodeToString(ListSerializer(ActiveCase.serializer()), paused))
            remove(KEY_CASE)
        }
        _state.update {
            it.copy(
                activeCase = null,
                pausedCases = paused,
                sighting = false,
                groundBait = null,
                sign = null,
                scare = false,
                presenceNotice = null,
                camPicture = null,
                camFamiliar = null,
                familiarCall = null,
                recording = false,
                tapeResult = null,
            )
        }
        offerCases()
    }

    /** Picks a paused investigation back up where the player left it. */
    fun resumeCase(caseId: String) {
        val current = _state.value
        if (current.activeCase != null) return
        val case = current.pausedCases.firstOrNull { it.caseId == caseId } ?: return
        val paused = current.pausedCases - case
        prefs.edit {
            putString(KEY_PAUSED, json.encodeToString(ListSerializer(ActiveCase.serializer()), paused))
            putString(KEY_CASE, json.encodeToString(ActiveCase.serializer(), case))
        }
        _state.update { it.copy(activeCase = case, pausedCases = paused, status = WorldStatus.Ready) }
    }

    fun startInvestigating() = changeCase {
        it.copy(phase = CasePhase.INVESTIGATING, startedAtMillis = System.currentTimeMillis())
    }

    /**
     * Keeps the encounter's [photos], then asks the player what they saw. The best photo is what
     * the journal rank goes by. A save from before naming came after the photo already has its
     * creature named, so it's filed straight away.
     */
    fun finishEncounter(photos: List<Photo>) {
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.ENCOUNTER) return
        val shot = case.copy(photoScore = photos.maxOfOrNull { it.score } ?: 0, photos = photos)
        if (shot.deductionId != null) file(shot) else saveCase(shot.copy(phase = CasePhase.NAMING))
    }

    /**
     * Keeps a photo the moment it's taken, so an encounter closed partway through comes back with
     * that film already used rather than a fresh roll.
     */
    fun keepPhoto(photo: Photo) {
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.ENCOUNTER) return
        saveCase(case.copy(photos = case.photos + photo))
    }

    /** Names the creature the player photographed, and files the case in the journal. */
    fun nameCreature(suspectId: String) {
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.NAMING) return
        file(case.copy(deductionId = suspectId))
    }

    private fun file(case: ActiveCase) {
        val done = case.copy(phase = CasePhase.DONE, finishedAtMillis = System.currentTimeMillis())
        val definition = caseById(done.caseId) ?: return
        journalEntryFor(done, definition, UUID.randomUUID().toString())?.let(::addToJournal)
        if (definition.isLetter) saveMailbag(_state.value.mailbag.without(definition.id))
        // Confirming the first cryptid opens the mailbag, with a letter already in it.
        checkMail()
        saveCase(done)
    }

    private fun addToJournal(entry: JournalEntry) {
        val journal = _state.value.journal + entry
        prefs.edit { putString(KEY_JOURNAL, json.encodeToString(ListSerializer(JournalEntry.serializer()), journal)) }
        _state.update { it.copy(journal = journal) }
        refreshFame()
    }

    /** The player has seen the sketch they earned by confirming a creature, so it isn't shown again. */
    fun sketchShown() {
        val case = _state.value.activeCase ?: return
        if (case.phase == CasePhase.DONE) saveCase(case.copy(sketchShown = true))
    }

    fun takeAnotherCase() {
        prefs.edit { putInt(KEY_SLOT, prefs.getInt(KEY_SLOT, 0) + 1) }
        saveCase(null)
        offerCases()
    }

    /**
     * Switches between walking on foot and scouting with the stick, and remembers the choice. Back
     * on foot, the tracker starts afresh, so the way covered while scouting isn't counted again.
     */
    fun setScouting(on: Boolean) {
        if (on == _state.value.scouting) return
        prefs.edit { putBoolean(KEY_SCOUTING, on) }
        if (!on) tracker.reset()
        _state.update { it.copy(scouting = on, tooFast = false) }
    }

    /**
     * Counts [meters] covered with the stick while scouting. It searches just as walking does, so
     * clues turn up at the same rate either way.
     */
    fun scout(meters: Double) {
        val current = _state.value
        val case = current.activeCase ?: return
        if (!current.scouting || case.phase != CasePhase.INVESTIGATING || meters <= 0.0) return
        saveCase(walkOn(case.copy(walkedMeters = case.walkedMeters + meters), meters))
    }

    /** Debug builds only: counts as walking [meters], so a case can be played sitting down. */
    fun debugWalk(meters: Double = DEBUG_WALK_METERS) {
        if (!BuildConfig.DEBUG) return
        val case = _state.value.activeCase ?: return
        if (case.phase != CasePhase.INVESTIGATING) return
        saveCase(walkOn(case.copy(walkedMeters = case.walkedMeters + meters), meters))
    }

    /**
     * Debug builds only: plays at fame [level] in place of what the journal earns, or from the
     * journal again for null. A rise or fall is told as it would be in play, and opens or closes
     * states the same way.
     */
    fun setDebugFameLevel(level: Int?) {
        if (!BuildConfig.DEBUG) return
        prefs.edit { if (level == null) remove(KEY_DEBUG_FAME_LEVEL) else putInt(KEY_DEBUG_FAME_LEVEL, level) }
        _state.update { it.copy(debugFameLevel = level) }
        offerCases()
    }

    /** Debug builds only: prints every state's papers, or only those the player would really get. */
    fun setDebugAllStates(shown: Boolean) {
        if (!BuildConfig.DEBUG) return
        prefs.edit { putBoolean(KEY_DEBUG_ALL_STATES, shown) }
        _state.update { it.copy(debugAllStates = shown) }
        offerCases()
    }

    /** Debug builds only: shows or hides the button that counts as walking, and remembers the choice. */
    fun setDebugWalkButton(shown: Boolean) {
        if (!BuildConfig.DEBUG) return
        prefs.edit { putBoolean(KEY_DEBUG_WALK_BUTTON, shown) }
        _state.update { it.copy(debugWalkButton = shown) }
    }

    /** Brings back the tips on picking up bait and tapping the creature, as for a new player. */
    fun resetTips() {
        prefs.edit { Tip.entries.forEach { remove(it.key) } }
        _state.update { it.copy(knownTips = emptySet()) }
    }

    /** The player has done what [tip] shows, so it's no longer needed. */
    fun learn(tip: Tip) {
        if (tip in _state.value.knownTips) return
        prefs.edit { putBoolean(tip.key, true) }
        _state.update { it.copy(knownTips = it.knownTips + tip) }
    }

    /** Turns traveler mode on or off, and remembers it. Turning it off brings the player home. */
    fun setTravelerMode(on: Boolean) {
        prefs.edit { putBoolean(KEY_TRAVELER, on) }
        _state.update { it.copy(travelerMode = on) }
        if (!on) travelTo(null)
    }

    /**
     * In traveler mode, reads [state]'s paper as if the player were there, or their own again for
     * null. The choice is kept for next time.
     */
    fun travelTo(state: String?) {
        val current = _state.value
        val visiting = state?.takeIf { current.travelerMode && it in TRAVEL_STATES }
        if (visiting == current.visitingState) return
        prefs.edit { if (visiting == null) remove(KEY_VISITING) else putString(KEY_VISITING, visiting) }
        _state.update { it.copy(visitingState = visiting, areaState = visiting ?: knownState) }
        offerCases()
    }

    private fun changeCase(change: (ActiveCase) -> ActiveCase) {
        _state.value.activeCase?.let { saveCase(change(it)) }
    }

    private fun saveCase(case: ActiveCase?) {
        prefs.edit {
            if (case == null) {
                remove(KEY_CASE)
            } else {
                putString(KEY_CASE, json.encodeToString(ActiveCase.serializer(), case))
            }
        }
        // A sighting only lasts while the search does.
        val searching = case?.phase == CasePhase.INVESTIGATING
        _state.update {
            it.copy(
                activeCase = case,
                sighting = it.sighting && searching,
                groundBait = it.groundBait.takeIf { searching },
                sign = it.sign.takeIf { searching },
                scare = it.scare && searching,
                presenceNotice = it.presenceNotice.takeIf { searching },
                camPicture = it.camPicture.takeIf { searching },
                camFamiliar = it.camFamiliar.takeIf { searching },
                familiarCall = it.familiarCall.takeIf { searching },
                recording = it.recording && searching,
                tapeResult = it.tapeResult.takeIf { searching },
            )
        }
    }

    private fun loadStateCell(): Cell? = place.getString(KEY_STATE_CELL, null)?.let { saved ->
        runCatching { json.decodeFromString(Cell.serializer(), saved) }.getOrNull()
    }

    private fun loadJournal(): List<JournalEntry> = prefs.getString(KEY_JOURNAL, null)?.let { saved ->
        runCatching { json.decodeFromString(ListSerializer(JournalEntry.serializer()), saved) }.getOrNull()
    }.orEmpty()

    /** A saved case whose definition no longer exists, or from the map version, is dropped. */
    private fun loadCase(): ActiveCase? = prefs.getString(KEY_CASE, null)?.let { saved ->
        runCatching { json.decodeFromString(ActiveCase.serializer(), saved) }.getOrNull()
    }?.takeIf { caseById(it.caseId) != null }

    private fun loadPaused(): List<ActiveCase> = prefs.getString(KEY_PAUSED, null)?.let { saved ->
        runCatching { json.decodeFromString(ListSerializer(ActiveCase.serializer()), saved) }.getOrNull()
    }.orEmpty().filter { caseById(it.caseId) != null }

    /** The saved mailbag, without any letter whose creatures are no longer in the game. */
    private fun loadMailbag(): Mailbag = prefs.getString(KEY_MAILBAG, null)?.let { saved ->
        runCatching { json.decodeFromString(Mailbag.serializer(), saved) }.getOrNull()
    }?.let { bag -> bag.copy(letters = bag.letters.filter { caseById(it.caseId) != null }) } ?: Mailbag()

    private companion object {
        /** The player's progress and settings. Auto Backup copies this file. */
        const val PREFS_GAME = "game"

        /** The last state lookup and the cell it was made in. Never backed up. */
        const val PREFS_PLACE = "place"

        /**
         * The place prefs, moving the last lookup out of the game prefs if an older version left
         * it there.
         */
        private fun placePrefs(context: Context): SharedPreferences {
            val game = context.getSharedPreferences(PREFS_GAME, Context.MODE_PRIVATE)
            val place = context.getSharedPreferences(PREFS_PLACE, Context.MODE_PRIVATE)
            if (game.contains(KEY_STATE) || game.contains(KEY_STATE_CELL)) {
                place.edit {
                    game.getString(KEY_STATE, null)?.let { putString(KEY_STATE, it) }
                    game.getString(KEY_STATE_CELL, null)?.let { putString(KEY_STATE_CELL, it) }
                }
                game.edit {
                    remove(KEY_STATE)
                    remove(KEY_STATE_CELL)
                }
            }
            return place
        }

        const val KEY_SAFETY = "safety_accepted"
        const val KEY_SLOT = "case_slot"
        const val KEY_CASE = "active_case"
        const val KEY_PAUSED = "paused_cases"
        const val KEY_JOURNAL = "journal"
        const val KEY_MAILBAG = "mailbag"
        const val KEY_STATE = "state_code"
        const val KEY_STATE_CELL = "state_cell"
        const val KEY_STATE_PICKED = "state_picked"
        const val KEY_DEBUG_WALK_BUTTON = "debug_walk_button"
        const val KEY_DEBUG_FAME_LEVEL = "debug_fame_level"
        const val KEY_DEBUG_ALL_STATES = "debug_all_states"
        const val KEY_SCOUTING = "scouting"
        const val KEY_JUMP_SCARES = "jump_scares"
        const val KEY_FALSE_REPORTS = "false_reports"
        const val KEY_TRAVELER = "traveler_mode"
        const val KEY_VISITING = "visiting_state"
        const val KEY_FAME_LEVEL_SEEN = "fame_level_seen"
        const val KEY_OPENED_STATES = "opened_states"
        private val OPENED_SERIALIZER = MapSerializer(String.serializer(), ListSerializer(String.serializer()))
        const val KEY_WIRE_PICK = "wire_pick"
        const val DEBUG_WALK_METERS = 25.0
    }
}
