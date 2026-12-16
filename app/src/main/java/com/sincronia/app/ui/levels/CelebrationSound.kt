package com.sincronia.app.ui.levels

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer

/**
 * Sprint 8 (answer of 12/12: "as comemorações também têm som"): a short sound in the style of the theme.
 * Only with the phone out of silent and vibrate, and with the option on in Perfil.
 */
object CelebrationSound {
    fun play(context: Context, sound: Int, enabled: Boolean) {
        if (!enabled) return
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val player = MediaPlayer.create(context, sound, attributes, audio.generateAudioSessionId()) ?: return
        player.setOnCompletionListener { it.release() }
        player.start()
    }
}
