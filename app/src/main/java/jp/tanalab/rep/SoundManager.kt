package jp.tanalab.rep

import android.media.AudioManager
import android.media.ToneGenerator

class SoundManager {
    private val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)

    fun playBeep() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
    }
    
    fun playLowBeep() {
        toneGenerator.startTone(ToneGenerator.TONE_CDMA_PIP, 100)
    }
    
    fun playHighBeep() {
        toneGenerator.startTone(ToneGenerator.TONE_PROP_PROMPT, 300)
    }

    fun release() {
        toneGenerator.release()
    }
}
