package app.unconfirmed.game.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.JournalRank
import app.unconfirmed.shared.stateName
import app.unconfirmed.shared.suspectOn
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The report card for a closed case, and a button to share it. The card is what gets sent: drawn
 * here on the result screen, and copied as a picture when the player taps Share. It shows the best
 * photo, what it was, the state and how the player did, and never where they actually walked.
 */
@Composable
fun ShareableReport(case: ActiveCase, definition: CaseDefinition, stamp: String, title: String?, text: String) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
        ) {
            ReportCard(case, definition, stamp, title)
        }
        InkButton("Share report", { scope.launch { shareReport(context, layer.toImageBitmap(), text) } }, fill = Card)
    }
}

@Composable
private fun ReportCard(case: ActiveCase, definition: CaseDefinition, stamp: String, title: String?) {
    val answer = definition.answer
    val correct = case.deductionId == answer.id
    val best = case.photos.maxByOrNull { it.score }
    // A little room round the card, so its shadow is in the picture too.
    Box(Modifier.padding(6.dp)) {
        PaperSheet(Modifier.width(300.dp), fill = Newsprint, seed = case.caseId.hashCode(), shadow = 3.dp) {
            Column(
                Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallCaps("Unconfirmed · Field report", size = 11, color = Ink.copy(alpha = 0.7f))
                if (best != null) {
                    val region = case.region ?: definition.region
                    PhotoPrint(best, answer.id, definition.scene, region, width = 220.dp)
                }
                Text(
                    answer.name,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    lineHeight = 30.sp,
                    color = Ink,
                    textAlign = TextAlign.Center,
                )
                val confirmed = stamp == JournalRank.CONFIRMED.label
                SmallCaps(stamp, size = 14, color = if (confirmed) Moss else RedPencil)
                Text(
                    "${stateName(definition.state)} · photo ${case.photoScore ?: 0} of 100 · " +
                        formatDistance(case.walkedMeters),
                    fontFamily = FieldFont,
                    fontSize = 13.sp,
                    color = Ink.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
                if (!correct) {
                    val named = suspectOn(definition, case.deductionId)?.name ?: "nothing"
                    Text("Named it: $named", fontFamily = HandFont, fontSize = 18.sp, color = RedPencil)
                }
                title?.let { Text("Filed by a $it", fontFamily = HandFont, fontSize = 18.sp, color = BluePencil) }
            }
        }
    }
}

/**
 * Saves [image] where the share sheet can reach it, and opens the share sheet with it and [text].
 * It's kept in the app's cache, and each share writes over the last.
 */
private suspend fun shareReport(context: Context, image: ImageBitmap, text: String) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        File(dir, "field-report.png").also { file ->
            file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share your report"))
}

/** The folder in the cache that shared pictures go in: see res/xml/share_paths.xml. */
private const val SHARE_DIR = "shared"
