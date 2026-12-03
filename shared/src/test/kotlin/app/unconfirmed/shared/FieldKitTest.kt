package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FieldKitTest {
    private val definition = ALL_CASES.first()

    private fun case(walked: Double = 100.0) = ActiveCase(
        caseId = definition.id,
        state = definition.state,
        slot = 0,
        bearings = emptyList(),
        cluesFound = 1,
        phase = CasePhase.INVESTIGATING,
        walkedMeters = walked,
    )

    @Test
    fun theCamSendsItsPictureOnlyAfterAGoodWalk() {
        val set = setCam(case())
        assertTrue(camOut(set))
        assertEquals(CAM_DEVELOP_METERS, camMetersLeft(set))
        assertFalse(camDeveloped(set.copy(walkedMeters = set.walkedMeters + CAM_DEVELOP_METERS - 1)))
        assertTrue(camDeveloped(set.copy(walkedMeters = set.walkedMeters + CAM_DEVELOP_METERS)))
    }

    @Test
    fun settingTheCamAgainWhileItsOutChangesNothing() {
        val set = setCam(case())
        assertEquals(set, setCam(set.copy(walkedMeters = 150.0)).copy(walkedMeters = set.walkedMeters))
    }

    @Test
    fun theCamComesBackToTheKitWhateverItCaught() {
        val set = setCam(case())
        CamCatch.entries.forEach { assertNull(camSent(set, it, false, 0.0).camSetAtMeters) }
    }

    @Test
    fun aRealCatchBringsTheNextClueCloseAndAFalseOneDoesnt() {
        val set = setCam(case())
        assertEquals(0.0, camSent(set, CamCatch.DEER, false, 0.0).searchedMeters)
        assertEquals(MAX_SEARCH_METERS - SIGN_LEAD_METERS, camSent(set, CamCatch.SHAPE, false, 0.0).searchedMeters)
        assertEquals(
            MAX_SEARCH_METERS - SIGN_LEAD_METERS,
            recorded(case(), TapeCatch.CALL, false, 0.0).searchedMeters,
        )
    }

    @Test
    fun theRecorderRestsBetweenTakes() {
        assertEquals(0.0, recorderMetersLeft(case()))
        val used = recorded(case(), TapeCatch.WIND, false, 0.0)
        assertEquals(RECORDER_REST_METERS, recorderMetersLeft(used))
        assertEquals(0.0, recorderMetersLeft(used.copy(walkedMeters = used.walkedMeters + RECORDER_REST_METERS)))
    }

    @Test
    fun catchesAreRealAtTheSameOddsAsSigns() {
        assertTrue(camCatch(0.0, 0.0, 0.5).real)
        assertFalse(camCatch(0.0, 0.99, 0.5).real)
        assertTrue(tapeCatch(MAX_HEAT, realSignChance(MAX_HEAT) - 0.01, 0.0).real)
        assertFalse(tapeCatch(MAX_HEAT, realSignChance(MAX_HEAT) + 0.01, 0.0).real)
    }
}
