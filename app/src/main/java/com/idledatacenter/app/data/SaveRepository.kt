package com.idledatacenter.app.data

import android.content.Context
import androidx.core.content.edit
import com.idledatacenter.app.game.GameState

/**
 * Stores the save in SharedPreferences. Each save first moves the previous one to a backup slot,
 * so a save that is somehow unreadable costs a few seconds of progress instead of all of it.
 */
class SaveRepository(context: Context) {

    private val prefs = context.getSharedPreferences("idle_data_center", Context.MODE_PRIVATE)

    fun load(): GameState? =
        prefs.getString(KEY_STATE, null)?.let(SaveCodec::decode)
            ?: prefs.getString(KEY_BACKUP, null)?.let(SaveCodec::decode)

    fun save(state: GameState) {
        val previous = prefs.getString(KEY_STATE, null)
        prefs.edit {
            if (previous != null && SaveCodec.decode(previous) != null) putString(KEY_BACKUP, previous)
            putString(KEY_STATE, SaveCodec.encode(state))
        }
    }

    private companion object {
        const val KEY_STATE = "state"
        const val KEY_BACKUP = "state_backup"
    }
}
