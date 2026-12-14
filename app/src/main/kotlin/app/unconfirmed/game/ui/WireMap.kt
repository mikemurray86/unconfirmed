package app.unconfirmed.game.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.FameStanding
import app.unconfirmed.shared.TOP_FAME_LEVEL
import app.unconfirmed.shared.stateName

/** A page of news about the player themselves, on the desk, with one button to go on. */
@Composable
private fun NoticePage(
    title: String,
    body: String,
    aside: String,
    asideColor: Color,
    action: String,
    onContinue: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .desk()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PaperSheet(seed = title.hashCode(), tilt = -1.2f, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(title, fontFamily = HandFont, fontSize = 32.sp, lineHeight = 36.sp)
                Text(body, fontFamily = HandFont, fontSize = 20.sp, lineHeight = 25.sp)
                Text(aside, fontFamily = HandFont, fontSize = 20.sp, lineHeight = 25.sp, color = asideColor)
                InkButton(action, onContinue)
            }
        }
    }
}

/** Said once for each new fame level: what the player is known as now, and that more papers are listening. */
@Composable
fun FameNotice(fame: FameStanding, home: String?, onContinue: () -> Unit) {
    NoticePage(
        title = "Your fame has grown",
        body = "Word of your work has spread beyond ${stateName(home)}. The papers are calling you " +
            "${article(fame.title)}${fame.title.lowercase()} now.",
        aside = if (fame.level >= TOP_FAME_LEVEL) {
            "Every paper in the country sends you its reports now. Keep the photos sharp and the names " +
                "right: every wrong name costs you."
        } else if (fame.toPick > 0) {
            "More papers want your reports. Pick where word spreads next: each state you pick will " +
                "send you its stories."
        } else {
            "Keep the photos sharp and the names right. Every wrong name costs you."
        },
        asideColor = BluePencil,
        action = if (fame.toPick > 0) "Choose where word spreads" else "Back to the papers",
        onContinue = onContinue,
    )
}

/** Said once when a fall in fame closes states: which ones stopped sending, and how to win them back. */
@Composable
fun CorrectionNotice(fame: FameStanding, closed: List<String>, onContinue: () -> Unit) {
    val names = closed.map(::stateName)
    val list = when (names.size) {
        0 -> null
        1 -> names.single()
        else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
    val papers = if (names.size == 1) "paper has" else "papers have"
    val stopped = when {
        list == null -> ""
        // Too many to name, such as falling from the top, where every state was sending.
        names.size > MAX_NAMED_CLOSED -> " The papers in ${names.size} states have stopped sending you reports."
        else -> " The $list $papers stopped sending you reports."
    }
    NoticePage(
        title = "A correction ran",
        body = "Your last wrong name made the papers. You're ${article(fame.title)}${fame.title.lowercase()} again." +
            stopped,
        aside = "Name what you see correctly and bring back good photos, and they'll start sending again.",
        asideColor = RedPencil,
        action = "Back to the papers",
        onContinue = onContinue,
    )
}

/** The most closed states a correction names. Past this it gives how many. */
private const val MAX_NAMED_CLOSED = 4

/** "a " or "an " before [title], or nothing for a title that reads without one. */
private fun article(title: String): String = when {
    // An adjective, not a job: "calling you syndicated".
    title == "Syndicated" -> ""
    title.first().lowercaseChar() in "aeiou" -> "an "
    else -> "a "
}

/**
 * The map for picking where word spreads next, when the player's fame lets them open more states.
 * Only states bordering [home] or one already open can be picked, and the player picks them all
 * before any opens: tapping a pick again, or its tag, takes it back. Once every slot is filled, one
 * button opens them all. There's no going back from the map itself until then.
 */
@Composable
fun OpenStateMap(home: String?, fame: FameStanding, onPick: (List<String>) -> Unit) {
    // Picks can come in rounds: a pick's neighbors only join the frontier once it has opened. So a
    // new round (more states open) starts empty, or last round's picks would fill it and lock the map.
    var picks by rememberSaveable(fame.open) { mutableStateOf(emptyList<String>()) }
    val chosen = picks.filter { it in fame.frontier }
    val full = chosen.size >= fame.toPick
    StateMapScreen(
        title = "Where should word spread?",
        note = "Pick states next to ones you know. Their papers will start sending you reports.",
        summary = { FameReach(home, fame, chosen, onTakeBack = { picks = chosen - it }) },
        // Picks never open up their own neighbors: those wait until the picks have opened.
        pickable = (if (full) chosen else fame.frontier).toSet(),
        current = null,
        confirmLabel = { "" },
        notPickableNote = {
            when {
                it == home -> "That's your own paper. It always comes."
                it in fame.open -> "${stateName(it)} is already sending you reports."
                full && it in fame.frontier ->
                    "You've picked as many as your fame allows. Tap one of your picks to take it back."
                else -> "Word hasn't reached ${stateName(it)} yet. Pick a state that borders your own or " +
                    "one already sending you reports."
            }
        },
        choices = emptyList(),
        onPick = {},
        onBack = null,
        home = home,
        open = fame.open.toSet(),
        picks = chosen.toSet(),
        onToggle = { picks = if (it in chosen) chosen - it else chosen + it },
        actions = {
            if (full && chosen.isNotEmpty()) {
                val label = chosen.singleOrNull()?.let { "Open the ${stateName(it)} paper" }
                    ?: "Open these ${chosen.size} papers"
                InkButton(label, { onPick(chosen) })
            }
        },
    )
}

/**
 * The map for picking which state's reports to follow up today, once there are more than the wire
 * can carry. Only [sending] states can be picked; [home] is marked so the player can find their bearings.
 * [upcoming] are where word could spread next, drawn dotted. [onBack] is null until they've picked
 * for the day, as there's nothing to go back to.
 */
@Composable
fun WireMap(
    home: String?,
    sending: List<String>,
    current: String?,
    upcoming: List<String>,
    onPick: (String?) -> Unit,
    onBack: (() -> Unit)?,
    /** Where the player stands for fame, to show how far word of them has spread. */
    fame: FameStanding? = null,
) {
    StateMapScreen(
        title = "Where to today?",
        summary = fame?.let { { FameReach(home, it) } },
        note = "The states in white have reports waiting for you. Pick one to follow up today. Your " +
            "own paper always comes too." +
            if (upcoming.isNotEmpty()) " Dotted states are where word could spread next." else "",
        pickable = sending.toSet(),
        current = current,
        confirmLabel = { "Follow up ${stateName(it)}" },
        notPickableNote = {
            when {
                it == home -> "That's your own paper. It always comes."
                it in upcoming -> "Word hasn't reached ${stateName(it)} yet. A little more fame and it could."
                else -> "No reports from ${stateName(it)} for you yet."
            }
        },
        choices = listOf(MapChoice("Just my own paper", null)),
        onPick = onPick,
        onBack = onBack,
        home = home,
        upcoming = upcoming.toSet(),
    )
}

/**
 * How far word of the player has spread: a line saying so, then a tag for each state that knows
 * them. Their own state is in blue and those sending reports in light blue, as on the map. States
 * [chosen] to open next are in red, and tapping one hands it to [onTakeBack]. Each state their fame
 * could still open is an empty, dashed tag.
 */
@Composable
private fun FameReach(
    home: String?,
    fame: FameStanding,
    chosen: List<String> = emptyList(),
    onTakeBack: ((String) -> Unit)? = null,
) {
    val reached = fame.open.size
    val slots = fame.toPick
    val states = { n: Int -> if (n == 1) "1 state" else "$n states" }
    val line = when {
        fame.level >= TOP_FAME_LEVEL -> "Word of you has reached every state."
        reached == 0 -> "Word of you hasn't left ${stateName(home)} yet."
        else -> "Word of you has reached ${states(reached)} beyond ${stateName(home)}."
    } + when {
        slots > 0 -> " Your fame can reach ${states(reached + slots)}."
        else -> ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(line, fontFamily = HandFont, fontSize = 18.sp, lineHeight = 22.sp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            home?.let { StateTag(it, HomeStateFill, note = "home") }
            // Past a handful, the states already sending are one tag: the map shows which they are.
            if (fame.open.size > MAX_OPEN_TAGS) {
                StateTag(
                    states(fame.open.size),
                    OpenStateFill,
                    description = "${states(fame.open.size)} sending you reports",
                )
            } else {
                fame.open.forEach { StateTag(it, OpenStateFill) }
            }
            chosen.forEach { state ->
                StateTag(state, PickedStateFill, onTakeBack = onTakeBack?.let { { it(state) } })
            }
            repeat((slots - chosen.size).coerceAtLeast(0)) { StateTag(null, Color.Transparent) }
        }
    }
}

/** The most states already sending that get a tag each. Past this they share one. */
private const val MAX_OPEN_TAGS = 6

/**
 * A small tag for a state, [code] printed on it, or a dashed empty one for a state still to pick.
 * A [description] stands in for the state's name, for a tag that isn't one state.
 */
@Composable
private fun StateTag(
    code: String?,
    fill: Color,
    note: String? = null,
    onTakeBack: (() -> Unit)? = null,
    description: String? = null,
) {
    val tag = onTakeBack?.let { Modifier.clickable(onClickLabel = "Take back", role = Role.Button, onClick = it) }
        ?: Modifier
    Box(
        tag
            .height(26.dp)
            .widthIn(min = 36.dp)
            .drawBehind {
                val corner = CornerRadius(4.dp.toPx())
                drawRoundRect(fill, cornerRadius = corner)
                val stroke = if (code == null) {
                    val dash = 3.dp.toPx()
                    Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
                } else {
                    Stroke(1.dp.toPx())
                }
                drawRoundRect(
                    if (code ==
                        null
                    ) {
                        BluePencil
                    } else {
                        Ink.copy(alpha = 0.6f)
                    },
                    cornerRadius = corner,
                    style = stroke,
                )
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            when {
                code == null -> "?"
                note != null -> "$code · $note"
                onTakeBack != null -> "$code ×"
                else -> code
            },
            fontFamily = HandFont,
            fontSize = 16.sp,
            color = if (code == null) BluePencil else Ink,
            modifier = Modifier.semantics {
                contentDescription = when {
                    description != null -> description
                    code == null -> "A state still to pick"
                    note != null -> "${stateName(code)}, your $note state"
                    onTakeBack != null -> "${stateName(code)}, picked"
                    else -> "${stateName(code)}, sending you reports"
                }
            },
        )
    }
}
