package app.unconfirmed.game.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.FameStanding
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
        aside = if (fame.toPick > 0) {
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
    val stopped = list?.let { " The $it $papers stopped sending you reports." }.orEmpty()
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

/** "a " or "an " before [title], or nothing for a title that reads without one. */
private fun article(title: String): String = when {
    title.startsWith("Known") || title.startsWith("Famous") -> ""
    title.first().lowercaseChar() in "aeiou" -> "an "
    else -> "a "
}

/**
 * The map for picking where word spreads next, when the player's fame lets them open more states.
 * Only states bordering [home] or one already open can be picked; there's no going back until all
 * of [FameStanding.toPick] are picked.
 */
@Composable
fun OpenStateMap(home: String?, fame: FameStanding, onPick: (String) -> Unit) {
    StateMapScreen(
        title = "Where should word spread?",
        note = "Pick a state next to one you know. Its paper will start sending you reports." +
            if (fame.toPick > 1) " You can pick ${fame.toPick} more." else "",
        pickable = fame.frontier.toSet(),
        current = null,
        confirmLabel = { "Open the ${stateName(it)} paper" },
        notPickableNote = {
            when {
                it == home -> "That's your own paper. It always comes."
                it in fame.open -> "${stateName(it)} is already sending you reports."
                else -> "Word hasn't reached ${stateName(it)} yet. Pick a state that borders one you know."
            }
        },
        choices = emptyList(),
        onPick = { it?.let(onPick) },
        onBack = null,
        home = home,
        open = fame.open.toSet(),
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
) {
    StateMapScreen(
        title = "Where to today?",
        note = "The states in white have reports waiting for you. Pick one to follow up today. Your " +
            "own paper always comes too. Dotted states are where word could spread next.",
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
