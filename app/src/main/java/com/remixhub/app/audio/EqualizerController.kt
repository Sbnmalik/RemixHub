package com.remixhub.app.audio

import android.media.MediaPlayer
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.util.Log
import java.util.IdentityHashMap

class EqualizerController {

    private val effects =
        IdentityHashMap<MediaPlayer, Equalizer>()

    var enabled: Boolean = false
        private set

    var bassDb: Int = 0
        private set

    var midDb: Int = 0
        private set

    var trebleDb: Int = 0
        private set

    fun configure(
        enabled: Boolean,
        bassDb: Int,
        midDb: Int,
        trebleDb: Int
    ) {
        this.enabled = enabled
        this.bassDb = bassDb.coerceIn(-10, 10)
        this.midDb = midDb.coerceIn(-10, 10)
        this.trebleDb = trebleDb.coerceIn(-10, 10)

        effects.values.forEach { effect ->
            try {
                applySettings(effect)
            } catch (error: Exception) {
                Log.w(
                    "RemixHub",
                    "Failed to update equalizer",
                    error
                )
            }
        }
    }

    fun attach(player: MediaPlayer): Boolean {
        if (effects.containsKey(player)) {
            return true
        }

        var effect: Equalizer? = null

        return try {
            effect = Equalizer(
                0,
                player.audioSessionId
            )

            applySettings(effect)

            effects[player] = effect
            true

        } catch (error: Exception) {
            Log.w(
                "RemixHub",
                "Equalizer unavailable for audio session",
                error
            )

            effect?.release()
            false
        }
    }

    private fun applySettings(effect: Equalizer) {
        val range = effect.bandLevelRange

        val minimum = range[0].toInt()
        val maximum = range[1].toInt()

        for (index in 0 until effect.numberOfBands.toInt()) {
            val band = index.toShort()

            // Android returns frequency in millihertz.
            val frequencyHz =
                effect.getCenterFreq(band) / 1000.0

            val requestedDb = when {
                frequencyHz < 250.0 -> bassDb
                frequencyHz < 4000.0 -> midDb
                else -> trebleDb
            }

            // Android EQ levels use millibels:
            // 100 millibels = 1 decibel.
            val millibels = (requestedDb * 100)
                .coerceIn(minimum, maximum)
                .toShort()

            effect.setBandLevel(band, millibels)
        }

        val result = effect.setEnabled(enabled)

        check(result == AudioEffect.SUCCESS) {
            "Equalizer enable/disable failed: $result"
        }
    }

    fun releaseAll() {
        effects.values.forEach { effect ->
            try {
                effect.release()
            } catch (error: Exception) {
                Log.w(
                    "RemixHub",
                    "Equalizer cleanup failed",
                    error
                )
            }
        }

        effects.clear()
    }

    val attachedCount: Int
        get() = effects.size
}