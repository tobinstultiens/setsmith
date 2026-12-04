package io.github.tobinstultiens.setsmith.feature.log.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions

/**
 * The alert at the end of a rest (TLS-01): a vibration and a beep, each as the user's options say, once.
 *
 * - The vibration is three short pulses, marked as an alarm (`USAGE_ALARM`), so Android lets it through while the app
 *   is in the background and the screen is off.
 * - The beep is a tone the device generates ([ToneGenerator], no sound file): three short 1.3 kHz beeps. It plays on
 *   the alarm stream ([AudioManager.STREAM_ALARM]): the user asked for it in the app, it should be heard when the
 *   phone is set to vibrate or silent like an alarm clock, and the phone's alarm volume scales it. Its own volume
 *   ([RestTimerOptions.beepVolumePercent]) is relative to that.
 *
 * Both are started and left to play: the alert holds its own short wake lock, and the tone is released after it has
 * played, even if the service has stopped meanwhile. A device that cannot play one of them (no vibrator, no audio
 * focus for tones) skips it without failing.
 */
internal class RestTimerAlert(
    private val context: Context,
) {
    fun play(options: RestTimerOptions) {
        if (!options.vibrate && !options.beep) return
        keepAwakeForTheAlert()
        if (options.vibrate) vibrate()
        if (options.beep) beep(options.beepVolumePercent)
    }

    private fun keepAwakeForTheAlert() {
        val power = context.getSystemService(PowerManager::class.java) ?: return
        power
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "setsmith:rest_timer_alert")
            .apply { setReferenceCounted(false) }
            .acquire(ALERT_MILLIS + MARGIN_MILLIS)
    }

    private fun vibrate() {
        val vibrator = vibrator() ?: return
        if (!vibrator.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(PATTERN, -1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    private fun beep(volumePercent: Int) {
        val tone =
            try {
                ToneGenerator(AudioManager.STREAM_ALARM, volumePercent.coerceIn(0, ToneGenerator.MAX_VOLUME))
            } catch (_: RuntimeException) {
                // The device has no tone generator free right now: no beep, the vibration still plays.
                return
            }
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, ALERT_MILLIS.toInt())
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, ALERT_MILLIS + MARGIN_MILLIS)
    }

    private companion object {
        /** Three pulses of 300 ms with 200 ms between them. */
        val PATTERN = longArrayOf(0, 300, 200, 300, 200, 300)

        /** How long the alert plays at most: the beep's three tones end within it. */
        const val ALERT_MILLIS = 1300L
        const val MARGIN_MILLIS = 700L
    }
}
