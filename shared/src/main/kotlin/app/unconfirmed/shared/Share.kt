package app.unconfirmed.shared

/** Where a friend can find the game, at the end of anything the player shares. */
const val GAME_SITE = "https://mikemurray86.github.io/unconfirmed/"

/**
 * What goes with a shared report: one line on how the case went, then where to find the game. It
 * says only what the report card shows, and nothing about where the player was.
 */
fun shareText(definition: CaseDefinition, namedId: String?, photoScore: Int): String {
    val answer = definition.answer
    val state = stateName(definition.state)
    val correct = namedId == answer.id
    val named = suspectOn(definition, namedId)?.name
    val rank = journalRank(true, photoScore).label
    val line = when {
        correct && answer.ordinary -> "Looked into a monster report in $state. Only a ${answer.name.lowercase()}."
        correct -> "$rank: the ${answer.name}, in $state. Best photo $photoScore of 100."
        named != null -> "Named it the $named, in $state. It was the ${answer.name}."
        else -> "Went looking in $state. It was the ${answer.name}."
    }
    return "$line\n\nSomething's out there. Come see. Unconfirmed: $GAME_SITE"
}
