package app.unconfirmed.game.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.game.LocalSound
import app.unconfirmed.shared.TOP_FAME_LEVEL
import app.unconfirmed.shared.fameTitle
import app.unconfirmed.shared.stateName

/**
 * The game's settings, on the page at the back of the journal, behind the Options bookmark: sound,
 * traveler mode and where the traveler is reading the paper from, and the way to About and to
 * requesting a cryptid.
 */
@Composable
fun OptionsPage(
    side: PageSide,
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
) {
    BookPage(side, CRYPTIPEDIA, "Options", folio = null) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = PAGE_END),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SmallCaps("Options", size = 22, spacing = 3f, bold = true, textAlign = TextAlign.Center)
                BookItalic(
                    "Being the author's arrangements for the work",
                    size = 13,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            RubricHeading("In the Field")
            LocalSound.current?.let { sound ->
                Setting("Sound", "The sounds of the night, and a chime when a clue turns up.", sound.enabled) {
                    sound.turnOn(it)
                }
            }
            Setting(
                "Jump scares",
                "Once in a long while, something lunges out at you. Turn this off if you'd rather " +
                    "not be startled while you explore.",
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

            RubricHeading("Whereabouts")
            onChangeHome?.let { HomePicker(homeState, it) }
            onUseLocation?.let { CrossReference("Use my location instead →", it) }
            Setting(
                "Traveler mode",
                "Read another state's paper and take its cases as if you were there, under " +
                    "that state's sky and weather. Clues still turn up as you scout or walk, wherever you really are.",
                travelerMode,
                onTravelerMode,
            )
            if (travelerMode) TravelPicker(visitingState, homeState, onChooseTravel)

            if (debugWalkButton != null || debugAllStates != null || debugFameLevel != null) {
                RubricHeading("For the Printer")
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
            }

            RubricHeading("See Also")
            Column {
                onShowTips?.let { CrossReference("Show the field tips again →", it) }
                onOpenRequest?.let { CrossReference("Request a cryptid →", it) }
                CrossReference("About Unconfirmed →", onOpenAbout)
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
            SettingName("Debug: fame")
            BookItalic(level?.let { "Level $it, ${fameTitle(it)}" } ?: "From the journal", size = 13)
        }
        PrintedButton("−") { onChange(level?.let { if (it == 0) null else it - 1 }) }
        PrintedButton("+") { onChange(((level ?: -1) + 1).coerceAtMost(TOP_FAME_LEVEL)) }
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
            SettingName(name)
            BookItalic(note, size = 13, color = Ink.copy(alpha = 0.7f))
        }
        Switch(
            checked = on,
            // The whole row toggles it, so the switch itself is only a picture of the setting.
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BookPaper,
                checkedTrackColor = Rubric,
                checkedBorderColor = Rubric,
                uncheckedThumbColor = Ink.copy(alpha = 0.5f),
                uncheckedTrackColor = BookPaper,
                uncheckedBorderColor = Ink.copy(alpha = 0.5f),
            ),
        )
    }
}

/** The home state the player picked, with no location to find it from, and the way to change it. */
@Composable
private fun HomePicker(home: String?, onChange: () -> Unit) {
    Column {
        SettingName("Home")
        BookItalic(
            "You picked this. Once your location can show your state, that takes over.",
            size = 13,
            color = Ink.copy(alpha = 0.7f),
        )
        CrossReference("${home?.let(::stateName) ?: "Outside the United States"} · change →", onChange)
    }
}

/** Where the traveler is reading the paper from, and the way to the map to pick another. */
@Composable
private fun TravelPicker(visiting: String?, home: String?, onChoose: () -> Unit) {
    val homeLabel = home?.let { "Home (${stateName(it)})" } ?: "Home"
    Column {
        BookItalic("Reading the paper from", size = 13, color = Ink.copy(alpha = 0.7f))
        CrossReference("${visiting?.let(::stateName) ?: homeLabel} · change →", onChoose)
    }
}

/** A setting's name, printed in the book face. */
@Composable
private fun SettingName(name: String) {
    Text(name, fontFamily = BookFont, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink)
}

/** A small printed box to press, for stepping a number up or down. */
@Composable
private fun PrintedButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(6.dp)
            .border(0.8.dp, Ink.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = BookFont, fontSize = 18.sp, color = Ink)
    }
}
