package app.unconfirmed.shared

import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.test.Test
import kotlin.test.assertTrue

class SoundscapeTest {
    private val rate = 22_050

    private fun Soundscape.seconds(s: Float): FloatArray = FloatArray((rate * s).toInt()).also { render(it) }

    @Test
    fun `stays within range and never silent while the music plays`() {
        val sound = Soundscape(rate)
        val out = sound.seconds(30f)
        assertTrue(peak(out) <= 1f, "peak ${peak(out)}")
        // Every second has something in it: the drone never drops out.
        out.toList().chunked(rate).forEach { second -> assertTrue(rms(second.toFloatArray()) > 0.005f) }
    }

    @Test
    fun `sits quietly under a walk`() {
        val sound = Soundscape(rate)
        sound.seconds(5f)
        val level = rms(sound.seconds(20f))
        // Background music: well below full scale, but clearly there.
        assertTrue(level in 0.02f..0.1f, "rms $level")
    }

    @Test
    fun `the clue cue stands out from the music`() {
        val sound = Soundscape(rate)
        sound.seconds(5f)
        val before = peak(sound.seconds(1f))
        sound.chime()
        val cue = peak(sound.seconds(1f))
        assertTrue(cue > before * 1.4f, "cue $cue against music $before")
    }

    @Test
    fun `every creature call stands out from the music and stays in range`() {
        for (kind in listOf(CALL_SHRILL, CALL_HOWL, CALL_SPLASH, CALL_VOICE, CALL_KNOCK, CALL_NONE)) {
            val sound = Soundscape(rate)
            sound.seconds(5f)
            val before = rms(sound.seconds(1.5f))
            sound.call(kind)
            val call = sound.seconds(1.5f)
            assertTrue(rms(call) > before * 1.3f, "$kind: ${rms(call)} against music $before")
            assertTrue(peak(call) <= 1f, "$kind peaks at ${peak(call)}")
        }
    }

    /** What [change] adds to the sound over the next [seconds], against a twin left alone. */
    private fun added(seconds: Float, change: Soundscape.() -> Unit): Pair<Float, FloatArray> {
        val plain = Soundscape(rate).apply { seconds(5f) }
        val changed = Soundscape(rate).apply { seconds(5f) }
        changed.change()
        val a = plain.seconds(seconds)
        val b = changed.seconds(seconds)
        return rms(FloatArray(a.size) { b[it] - a[it] }) to b
    }

    @Test
    fun `a far-off call can be heard but is quieter than one close by`() {
        val music = rms(Soundscape(rate).apply { seconds(5f) }.seconds(2f))
        for (kind in listOf(CALL_SHRILL, CALL_HOWL, CALL_SPLASH, CALL_VOICE, CALL_KNOCK, CALL_NONE)) {
            val (far, heard) = added(2f) { farCall(kind, 0.7f) }
            val (near, _) = added(2f) { call(kind) }
            assertTrue(far > music * 0.25f, "$kind: far adds $far against music $music")
            assertTrue(far < near, "$kind: far adds $far against near $near")
            assertTrue(peak(heard) <= 1f, "$kind peaks at ${peak(heard)}")
        }
    }

    @Test
    fun `tape hiss sits under the music`() {
        val music = rms(Soundscape(rate).apply { seconds(5f) }.seconds(2f))
        val (hiss, _) = added(2f) { hiss = true }
        assertTrue(hiss > music * 0.05f, "hiss $hiss against music $music")
        assertTrue(hiss < music * 0.6f, "hiss $hiss against music $music")
    }

    @Test
    fun `every lure set out stands out from the music and stays in range`() {
        val problems = Lure.entries.mapNotNull { lure ->
            val sound = Soundscape(rate)
            sound.seconds(5f)
            val before = rms(sound.seconds(1.5f))
            sound.lure(lure)
            val set = sound.seconds(1.5f)
            "$lure: ${rms(set)} against music $before, peak ${peak(set)}"
                .takeUnless { rms(set) > before * 1.3f && peak(set) <= 1f }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("; "))
    }

    @Test
    fun `every field cue stands out from the music and stays in range`() {
        val problems = FieldCue.entries.mapNotNull { cue ->
            val sound = Soundscape(rate)
            sound.seconds(5f)
            val before = rms(sound.seconds(1f))
            sound.cue(cue)
            val heard = sound.seconds(1f)
            "$cue: ${rms(heard)} against music $before, peak ${peak(heard)}"
                .takeUnless { rms(heard) > before * 1.3f && peak(heard) <= 1f }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("; "))
    }

    @Test
    fun `tension makes it heavier`() {
        val calm = Soundscape(rate, seed = 3)
        val tense = Soundscape(rate, seed = 3).apply { tension = 1f }
        calm.seconds(6f)
        tense.seconds(6f)
        val calmLevel = rms(calm.seconds(10f))
        val tenseLevel = rms(tense.seconds(10f))
        assertTrue(tenseLevel > calmLevel * 1.15f, "tense $tenseLevel against calm $calmLevel")
    }

    @Test
    fun `the chords wander and quicken as it heats up`() {
        val cold = Soundscape(rate, seed = 5).apply { seconds(180f) }
        val hot = Soundscape(rate, seed = 5).apply { tension = 1f }.apply { seconds(180f) }
        assertTrue(cold.chordsHeard.size > 4, "more than the old four chords: ${cold.chordsHeard.size}")
        assertTrue(
            hot.chordChanges > cold.chordChanges * 1.6f,
            "hot ${hot.chordChanges} against cold ${cold.chordChanges}",
        )
    }

    @Test
    fun `with the music off only the cue sounds, and the volume fades out`() {
        val sound = Soundscape(rate).apply { music = false }
        sound.seconds(4f)
        assertTrue(peak(sound.seconds(1f)) < 0.001f)
        sound.chime()
        assertTrue(peak(sound.seconds(1f)) > 0.1f)

        val fading = Soundscape(rate)
        fading.seconds(3f)
        fading.volume = 0f
        fading.seconds(3f)
        assertTrue(fading.silent)
    }

    /** Not a check: writes a minute to listen to, at shared/build/soundscape-preview.wav. See `just soundscape`. */
    @Test
    fun `writes a preview`() {
        val sound = Soundscape(rate)
        val parts = listOf(
            sound.seconds(40f),
            sound.apply { chime() }.seconds(10f),
            // Heating up on a walk, which runs to half tension, then an encounter.
            sound.apply { tension = 0.2f }.seconds(30f),
            sound.apply { tension = 0.5f }.seconds(30f),
            sound.apply { tension = 1f }.seconds(25f),
            sound.apply { chime() }.seconds(5f),
        ) + Lure.entries.map { sound.apply { lure(it) }.seconds(2.5f) } +
            FieldCue.entries.map { sound.apply { cue(it) }.seconds(2f) }
        val all = FloatArray(parts.sumOf { it.size })
        var at = 0
        parts.forEach {
            it.copyInto(all, at)
            at += it.size
        }
        writeWav(File("build/soundscape-preview.wav"), all)
    }

    private fun writeWav(file: File, samples: FloatArray) {
        file.parentFile.mkdirs()
        DataOutputStream(FileOutputStream(file).buffered()).use { out ->
            fun le32(v: Int) = out.writeInt(Integer.reverseBytes(v))
            fun le16(v: Int) = out.writeShort(java.lang.Short.reverseBytes(v.toShort()).toInt())
            out.writeBytes("RIFF")
            le32(36 + samples.size * 2)
            out.writeBytes("WAVEfmt ")
            le32(16)
            le16(1)
            le16(1)
            le32(rate)
            le32(rate * 2)
            le16(2)
            le16(16)
            out.writeBytes("data")
            le32(samples.size * 2)
            samples.forEach { le16((it.coerceIn(-1f, 1f) * 32767).toInt()) }
        }
    }
}
