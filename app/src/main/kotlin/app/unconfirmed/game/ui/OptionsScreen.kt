package app.unconfirmed.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.game.LocalSound
import app.unconfirmed.shared.TOP_FAME_LEVEL
import app.unconfirmed.shared.fameTitle
import app.unconfirmed.shared.stateName

/**
 * The game's settings, on a page at the back of the field journal: sound, traveler mode and where
 * the traveler is reading the paper from, and the way to About and to requesting a cryptid.
 */
@Composable
fun OptionsScreen(
    travelerMode: Boolean,
    visitingState: String?,
    homeState: String?,
    /** Set when the player picked their home state themselves, to open the map and change it. */
    onChangeHome: (() -> Unit)?,
    /** Set when the game has no location permission, to ask for it. */
    onUseLocation: (() -> Unit)?,
    onTravelerMode: (Boolean) -> Unit,
    /** Opens the map to pick whose paper to read. */
    onChooseTravel: () -> Unit,
    onOpenAbout: () -> Unit,
    /** Null when the tips are already showing, so there's nothing to bring back. */
    onShowTips: (() -> Unit)?,
    jumpScares: Boolean,
    onJumpScares: (Boolean) -> Unit,
    falseReports: Boolean,
    onFalseReports: (Boolean) -> Unit,
    /** Null when there's no contact to send requests to. */
    onOpenRequest: (() -> Unit)?,
    /** Debug builds only: whether the +25m button is on, and how to flip it. Null hides the switch. */
    debugWalkButton: Pair<Boolean, (Boolean) -> Unit>?,
    /** Debug builds only: the fame level played at in place of the journal's, and how to set it. */
    debugFameLevel: Pair<Int?, (Int?) -> Unit>? = null,
    /** Debug builds only: whether every state's papers are printed, and how to flip it. */
    debugAllStates: Pair<Boolean, (Boolean) -> Unit>? = null,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .desk()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .readable()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        InkButton("← Back to the journal", onBack, fill = Paper)
        PaperSheet(seed = 44, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .ruledLines(margin = 32.dp)
                    .padding(start = 40.dp, end = 16.dp, top = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Options", fontFamily = HandFont, fontSize = 32.sp, lineHeight = 36.sp)

                LocalSound.current?.let { sound ->
                    Setting("Sound", "The sounds of the night, and a chime when a clue turns up.", sound.enabled) {
                        sound.turnOn(it)
                    }
                }

                onChangeHome?.let { HomePicker(homeState, it) }
                onUseLocation?.let { PencilLink("Use my location instead", it) }

                Setting(
                    "Traveler mode",
                    "Read another state's paper and take its cases as if you were there. Clues still " +
                        "turn up by walking wherever you really are.",
                    travelerMode,
                    onTravelerMode,
                )
                if (travelerMode) TravelPicker(visitingState, homeState, onChooseTravel)

                Setting(
                    "Jump scares",
                    "Once in a long while, something lunges out at you. Turn this off if you'd rather " +
                        "not be startled while you walk.",
                    jumpScares,
                    onJumpScares,
                )

                Setting(
                    "False reports",
                    "Some stories in the papers, yours and the wire's, turn out to be an ordinary animal: " +
                        "a bear, a coyote, a crane. The field guide lists them too, and naming the wrong one " +
                        "costs you, either way.",
                    falseReports,
                    onFalseReports,
                )

                debugWalkButton?.let { (shown, setShown) ->
                    Setting("Debug: +25m button", "Counts as walking 25 m, to play sitting down.", shown, setShown)
                }
                debugAllStates?.let { (shown, setShown) ->
                    Setting(
                        "Debug: every state's papers",
                        "Prints all the states' papers. Off shows only those a player would get.",
                        shown,
                        setShown,
                    )
                }
                debugFameLevel?.let { (level, setLevel) -> DebugFamePicker(level, setLevel) }

                onShowTips?.let { PencilLink("Show the field tips again", it) }
                onOpenRequest?.let { PencilLink("Request a cryptid", it) }
                PencilLink("About Unconfirmed", onOpenAbout)
            }
        }
    }
}

/** Debug builds only: steps the fame level played at, down to the journal's own at the bottom. */
@Composable
private fun DebugFamePicker(level: Int?, onChange: (Int?) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Debug: fame", fontFamily = HandFont, fontSize = 22.sp)
            Text(
                level?.let { "Level $it, ${fameTitle(it)}" } ?: "From the journal",
                fontFamily = HandFont,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                color = BluePencil,
            )
        }
        InkButton("−", { onChange(level?.let { if (it == 0) null else it - 1 }) }, fill = Paper)
        InkButton("+", { onChange(((level ?: -1) + 1).coerceAtMost(TOP_FAME_LEVEL)) }, fill = Paper)
    }
}

/** A setting that's on or off: its name, a line on what it does, and a switch. */
@Composable
private fun Setting(name: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, fontFamily = HandFont, fontSize = 22.sp)
            Text(note, fontFamily = HandFont, fontSize = 16.sp, lineHeight = 20.sp, color = BluePencil)
        }
        Switch(
            checked = on,
            // The whole row toggles it, so the switch itself is only a picture of the setting.
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Paper,
                checkedTrackColor = BluePencil,
                uncheckedThumbColor = Ink.copy(alpha = 0.6f),
                uncheckedTrackColor = Paper,
                uncheckedBorderColor = Ink.copy(alpha = 0.6f),
            ),
        )
    }
}

/** The home state the player picked, with no location to find it from, and the way to change it. */
@Composable
private fun HomePicker(home: String?, onChange: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("You're in", fontFamily = HandFont, fontSize = 22.sp)
        Text(
            "You picked this. Once your location can show your state, that takes over.",
            fontFamily = HandFont,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            color = BluePencil,
        )
        InkButton("${home?.let(::stateName) ?: "Outside the United States"}  · change", onChange, fill = Card)
    }
}

/** Where the traveler is reading the paper from, and the way to the map to pick another. */
@Composable
private fun TravelPicker(visiting: String?, home: String?, onChoose: () -> Unit) {
    val homeLabel = home?.let { "Home (${stateName(it)})" } ?: "Home"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Reading the paper from", fontFamily = HandFont, fontSize = 18.sp)
        InkButton("${visiting?.let(::stateName) ?: homeLabel}  · change", onChoose, fill = Card)
    }
}

/** A page of the journal to turn to, written as an underlined note. */
@Composable
private fun PencilLink(text: String, onClick: () -> Unit) {
    Text(
        "$text →",
        fontFamily = HandFont,
        fontSize = 20.sp,
        color = RedPencil,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
    )
}
