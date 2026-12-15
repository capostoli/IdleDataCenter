package com.idledatacenter.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.idledatacenter.app.R

enum class Sfx(val resId: Int, val volume: Float) {
    TAP(R.raw.sfx_tap, 0.5f),
    BUY(R.raw.sfx_buy, 0.6f),
    UPGRADE(R.raw.sfx_upgrade, 0.7f),
    EVENT(R.raw.sfx_event, 0.6f),
    BONUS(R.raw.sfx_bonus, 0.8f),
    ACHIEVEMENT(R.raw.sfx_achievement, 0.8f),
    PRESTIGE(R.raw.sfx_prestige, 0.9f),
    LAUNCH(R.raw.sfx_launch, 1.0f),
    WARP(R.raw.sfx_warp, 0.9f),
    PERK(R.raw.sfx_perk, 0.8f),
    RUSH(R.raw.sfx_rush, 0.6f),
    COINS(R.raw.sfx_coins, 0.7f),
}

/** Plays the short sound effects. Everything is preloaded so playback is instant. */
class SoundManager(context: Context) {

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val loaded = HashSet<Int>()
    private val ids: Map<Sfx, Int>

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) synchronized(loaded) { loaded.add(sampleId) }
        }
        ids = Sfx.entries.associateWith { pool.load(context, it.resId, 1) }
    }

    fun play(sfx: Sfx) {
        val id = ids[sfx] ?: return
        val ready = synchronized(loaded) { id in loaded }
        if (ready) pool.play(id, sfx.volume, sfx.volume, 1, 0, 1f)
    }

    fun release() {
        pool.release()
    }
}
