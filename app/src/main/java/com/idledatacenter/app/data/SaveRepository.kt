package com.idledatacenter.app.data

import android.content.Context
import com.idledatacenter.app.game.GameState

/** Stores the single save slot in SharedPreferences. */
class SaveRepository(context: Context) {

    private val prefs = context.getSharedPreferences("idle_data_center", Context.MODE_PRIVATE)

    fun load(): GameState? {
        val text = prefs.getString(KEY_STATE, null) ?: return null
        return SaveCodec.decode(text)
    }

    fun save(state: GameState) {
        prefs.edit().putString(KEY_STATE, SaveCodec.encode(state)).apply()
    }

    private companion object {
        const val KEY_STATE = "state"
    }
}
