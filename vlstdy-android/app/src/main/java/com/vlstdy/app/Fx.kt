package com.vlstdy.app

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*

/** Haptics + sounds (generated tones, no audio files needed). Both can be switched off in the app. */
object Fx {
    private val h = Handler(Looper.getMainLooper())

    @Suppress("DEPRECATION")
    private fun vib(c: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) c.getSystemService(VibratorManager::class.java).defaultVibrator
        else c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

    private fun buzz(c: Context, effect: Int, ms: Long) {
        if (!Store.haptics(c)) return
        val e = if (Build.VERSION.SDK_INT >= 29) VibrationEffect.createPredefined(effect)
                else VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
        try { vib(c).vibrate(e) } catch (_: Exception) {}
    }

    private fun tone(c: Context, type: Int, ms: Int, delay: Long = 0) {
        if (!Store.sound(c)) return
        h.postDelayed({
            try {
                val t = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
                t.startTone(type, ms)
                h.postDelayed({ t.release() }, ms + 150L)
            } catch (_: Exception) {}
        }, delay)
    }

    fun tick(c: Context) = buzz(c, VibrationEffect.EFFECT_TICK, 15)
    fun click(c: Context) = buzz(c, VibrationEffect.EFFECT_CLICK, 30)
    fun start(c: Context) { buzz(c, VibrationEffect.EFFECT_CLICK, 40); tone(c, ToneGenerator.TONE_PROP_BEEP, 120) }
    fun goal(c: Context) {
        buzz(c, VibrationEffect.EFFECT_HEAVY_CLICK, 90)
        tone(c, ToneGenerator.TONE_PROP_ACK, 200); tone(c, ToneGenerator.TONE_PROP_BEEP2, 200, 260)
    }
    fun levelUp(c: Context) {
        buzz(c, VibrationEffect.EFFECT_HEAVY_CLICK, 120)
        tone(c, ToneGenerator.TONE_DTMF_5, 120); tone(c, ToneGenerator.TONE_DTMF_8, 120, 150); tone(c, ToneGenerator.TONE_DTMF_D, 240, 300)
    }
    fun blocked(c: Context) { buzz(c, VibrationEffect.EFFECT_HEAVY_CLICK, 150); tone(c, ToneGenerator.TONE_SUP_ERROR, 300) }
}
