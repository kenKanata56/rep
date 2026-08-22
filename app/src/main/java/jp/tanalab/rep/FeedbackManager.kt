package jp.tanalab.rep

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class FeedbackManager(context: Context) {
    private val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
    private val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    fun playBeep() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
        vibrate(100)
    }
    
    fun playLowBeep() {
        toneGenerator.startTone(ToneGenerator.TONE_CDMA_PIP, 100)
    }
    
    fun playHighBeep() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_PROMPT, 300)
        vibrate(300)
    }

    private fun vibrate(durationMillis: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMillis, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMillis)
        }
    }

    fun release() {
        toneGenerator.release()
    }
}
