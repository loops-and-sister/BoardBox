package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.ui.theme.BoardThemeId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundCue {
    CLICK,
    MOVE,
    DICE_ROLL,
    CAPTURE,
    WIN,
    ERROR,
    TURN_CHANGE
}

class SoundEffectsEngine(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var volume: Float = 0.75f

    @Volatile
    var vibrationEnabled: Boolean = true

    @Volatile
    var activeTheme: BoardThemeId = BoardThemeId.CYBERPUNK

    fun play(cue: SoundCue) {
        if (vibrationEnabled) {
            vibrateForCue(cue)
        }
        if (!soundEnabled || volume <= 0.01f) return

        val pitchScale = activeTheme.soundPitchMultiplier
        val vol = volume.coerceIn(0f, 1f)

        scope.launch {
            runCatching {
                when (cue) {
                    SoundCue.CLICK -> playToneSequence(listOf(520f * pitchScale to 45), vol * 0.45f)
                    SoundCue.MOVE -> playToneSequence(listOf(420f * pitchScale to 55, 560f * pitchScale to 55), vol * 0.55f)
                    SoundCue.DICE_ROLL -> playToneSequence(
                        listOf(
                            310f * pitchScale to 40,
                            460f * pitchScale to 40,
                            370f * pitchScale to 40,
                            590f * pitchScale to 60
                        ),
                        vol * 0.6f
                    )
                    SoundCue.CAPTURE -> playToneSequence(listOf(640f * pitchScale to 65, 320f * pitchScale to 95), vol * 0.7f)
                    SoundCue.TURN_CHANGE -> playToneSequence(listOf(440f * pitchScale to 50, 660f * pitchScale to 65), vol * 0.4f)
                    SoundCue.ERROR -> playToneSequence(listOf(240f to 90, 180f to 110), vol * 0.6f)
                    SoundCue.WIN -> playToneSequence(
                        listOf(
                            523.25f * pitchScale to 85,
                            659.25f * pitchScale to 85,
                            783.99f * pitchScale to 95,
                            1046.5f * pitchScale to 180
                        ),
                        vol * 0.75f
                    )
                }
            }
        }
    }

    private fun vibrateForCue(cue: SoundCue) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() != true) return
            val durationMs = when (cue) {
                SoundCue.CLICK -> 12L
                SoundCue.MOVE -> 18L
                SoundCue.TURN_CHANGE -> 15L
                SoundCue.DICE_ROLL -> 30L
                SoundCue.CAPTURE -> 45L
                SoundCue.ERROR -> 55L
                SoundCue.WIN -> 90L
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }
    }

    private fun playToneSequence(notes: List<Pair<Float, Int>>, masterVolume: Float) {
        val sampleRate = 22050
        val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
        if (totalSamples <= 0) return

        val pcm = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, durationMs) in notes) {
            val count = (sampleRate * durationMs) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val env = exp(-5.5 * (i.toDouble() / count.coerceAtLeast(1)))
                val wave = sin(2.0 * PI * freq * t) * 0.8 + sin(4.0 * PI * freq * t) * 0.2
                val sample = (wave * env * masterVolume * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                pcm[cursor++] = sample.toShort()
            }
        }

        val bufferBytes = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bufferBytes)
            .build()

        track.write(pcm, 0, pcm.size)
        track.play()
        val totalDurationMs = notes.sumOf { it.second }.toLong()
        Thread.sleep(totalDurationMs + 25L)
        track.stop()
        track.release()
    }
}
