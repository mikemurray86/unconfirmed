package app.unconfirmed.game.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.ALL_CASES
import app.unconfirmed.shared.ClueType
import app.unconfirmed.shared.FIELD_GUIDES
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Not a check: draws the picture for every clue type and trait any creature has, the way the app
 * draws it, to app/build/clue-art/TYPE_trait.png, for the review page `just preview` opens
 * (tools/creature_page.py). Excluded from ordinary test runs: see app/build.gradle.kts.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-xhdpi")
class ClueArtExportTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun drawEveryClue() {
        val out = File(System.getProperty("clueArt.out") ?: "build/clue-art").apply { mkdirs() }
        val suspects = FIELD_GUIDES.values.flatten() + ALL_CASES.flatMap { it.suspects }
        val shown = suspects.flatMap { it.traits.entries }.map { it.key to it.value }.toSet()
        val pairs = shown.sortedWith(compareBy({ it.first.ordinal }, { it.second })).toList()
        val current = mutableStateOf<Pair<ClueType, String>>(pairs.first())
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                ClueArt(current.value.first, current.value.second, seed = 7, modifier = Modifier.width(240.dp))
            }
        }
        for (pair in pairs) {
            current.value = pair
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            File(out, "${pair.first.name}_${pair.second}.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
