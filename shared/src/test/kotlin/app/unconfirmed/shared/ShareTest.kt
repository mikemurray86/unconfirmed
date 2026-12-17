package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShareTest {
    private val case = ALL_CASES.first { it.state == "MT" }
    private val other = case.suspects.first { it.id != case.answerId && !it.ordinary }

    @Test
    fun aRightNameSaysHowFarItGot() {
        assertEquals(
            "Confirmed: the ${case.answer.name}, in Montana. Best photo 90 of 100.",
            shareText(case, case.answerId, 90).lines().first(),
        )
        assertTrue(shareText(case, case.answerId, 20).startsWith("Sighted"))
    }

    @Test
    fun aWrongNameOwnsUpToIt() {
        assertEquals(
            "Named it the ${other.name}, in Montana. It was the ${case.answer.name}.",
            shareText(case, other.id, 90).lines().first(),
        )
    }

    @Test
    fun aFalseReportSeenThroughIsDebunked() {
        val bear = FALSE_REPORT_CASES.first()
        assertTrue(shareText(bear, bear.answerId, 50).startsWith("Looked into a monster report"))
    }

    @Test
    fun itEndsWithWhereToFindTheGame() {
        assertTrue(shareText(case, case.answerId, 90).endsWith(GAME_SITE))
    }
}
