package com.idledatacenter.app.data

import com.idledatacenter.app.game.Achievements
import com.idledatacenter.app.game.BoostType
import com.idledatacenter.app.game.BuyMode
import com.idledatacenter.app.game.GameState
import com.idledatacenter.app.game.Goal
import com.idledatacenter.app.game.GoalKind
import com.idledatacenter.app.game.JournalEntry
import com.idledatacenter.app.game.JournalKind
import com.idledatacenter.app.game.Perks
import com.idledatacenter.app.game.Upgrades
import org.json.JSONArray
import org.json.JSONObject

/** Converts a [GameState] to and from the JSON text that is stored on disk. */
object SaveCodec {
    const val VERSION = 1

    fun encode(state: GameState): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("params", finite(state.params))
        root.put("runEarnings", finite(state.runEarnings))
        root.put("lifetimeEarnings", finite(state.lifetimeEarnings))
        root.put("citations", finite(state.citations))
        root.put("citationsClaimed", finite(state.citationsClaimed))
        root.put("citationsSpent", finite(state.citationsSpent))
        root.put("perks", JSONObject().also { obj -> state.perks.forEach { (id, level) -> obj.put(id, level) } })

        val gens = JSONArray()
        for (gen in state.generators) {
            gens.put(
                JSONObject()
                    .put("owned", gen.owned)
                    .put("progress", finite(gen.progress))
                    .put("running", gen.running)
                    .put("automated", gen.automated),
            )
        }
        root.put("generators", gens)
        root.put("upgrades", JSONArray(state.upgrades.toList()))
        root.put("achievements", JSONArray(state.achievements.toList()))

        val goals = JSONArray()
        for (goal in state.goals) {
            goals.put(
                JSONObject()
                    .put("kind", goal.kind.name)
                    .put("index", goal.index)
                    .put("start", finite(goal.start))
                    .put("target", finite(goal.target)),
            )
        }
        root.put("goals", goals)
        root.put("goalsCompleted", state.goalsCompleted)
        root.put("highestTierEver", state.highestTierEver)
        root.put("tipsShown", JSONArray(state.tipsShown.toList()))
        val journal = JSONArray()
        for (entry in state.journal) {
            journal.put(
                JSONObject()
                    .put("time", entry.time)
                    .put("kind", entry.kind.name)
                    .put("title", entry.title)
                    .put("text", entry.text)
                    .put("index", entry.index),
            )
        }
        root.put("journal", journal)
        root.put("rerollReadyAt", finite(state.rerollReadyAt))
        root.put("autoProcure", state.autoProcure)
        root.put("longestAway", finite(state.longestAway))

        root.put("insights", state.insights)
        root.put("paradigms", state.paradigms)
        root.put("finalDone", state.finalDone)
        root.put("paradigmEarnings", finite(state.paradigmEarnings))
        root.put("lastDailyDay", state.lastDailyDay)
        root.put("dailyStreak", state.dailyStreak)
        root.put("taps", state.taps)
        root.put("runsCompleted", finite(state.runsCompleted))
        root.put("prestiges", state.prestiges)
        root.put("eventsCaught", state.eventsCaught)
        root.put("playSeconds", finite(state.playSeconds))
        root.put("runSeconds", finite(state.runSeconds))
        root.put("fastestShip", finite(state.fastestShip))
        root.put("bestIncome", finite(state.bestIncome))

        root.put("boost", state.boost?.name ?: "")
        root.put("boostRemaining", finite(state.boostRemaining))
        root.put("nextEventIn", finite(state.nextEventIn))
        root.put("lastSeen", state.lastSeen)

        root.put("soundOn", state.soundOn)
        root.put("hapticsOn", state.hapticsOn)
        root.put("scientific", state.scientific)
        root.put("reduceMotion", state.reduceMotion)
        root.put("buyMode", state.buyMode.name)
        return root.toString()
    }

    /** Returns null if the text is not a readable save, so the caller can start a fresh game. */
    fun decode(text: String): GameState? = try {
        val root = JSONObject(text)
        val state = GameState()
        state.params = root.optDouble("params", 0.0).sane()
        state.runEarnings = root.optDouble("runEarnings", 0.0).sane()
        state.lifetimeEarnings = root.optDouble("lifetimeEarnings", 0.0).sane()
        state.citations = root.optDouble("citations", 0.0).sane()
        state.citationsClaimed = root.optDouble("citationsClaimed", 0.0).sane()
        state.citationsSpent = root.optDouble("citationsSpent", 0.0).sane()
        root.optJSONObject("perks")?.let { obj ->
            for (def in Perks.all) {
                val level = obj.optInt(def.id, 0).coerceIn(0, def.maxLevel)
                if (level > 0) state.perks[def.id] = level
            }
        }

        val gens = root.optJSONArray("generators")
        if (gens != null) {
            for (i in 0 until minOf(gens.length(), state.generators.size)) {
                val obj = gens.optJSONObject(i) ?: continue
                val gen = state.generators[i]
                gen.owned = obj.optInt("owned", 0).coerceAtLeast(0)
                gen.progress = obj.optDouble("progress", 0.0).sane().coerceIn(0.0, 1.0)
                gen.running = obj.optBoolean("running", false)
                gen.automated = obj.optBoolean("automated", false)
            }
        }
        // The first laptop is free; never load into a lab with nothing to tap.
        if (state.generators[0].owned < 1) state.generators[0].owned = 1

        root.optJSONArray("upgrades")?.let { arr ->
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in Upgrades.byId) state.upgrades.add(id)
            }
        }
        val knownAchievements = Achievements.all.map { it.id }.toSet()
        root.optJSONArray("achievements")?.let { arr ->
            for (i in 0 until arr.length()) {
                val id = arr.optString(i)
                if (id in knownAchievements) state.achievements.add(id)
            }
        }

        root.optJSONArray("goals")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val kind = GoalKind.entries.firstOrNull { it.name == obj.optString("kind") } ?: continue
                val index = obj.optInt("index", -1)
                val needsCompute = kind == GoalKind.OWN || kind == GoalKind.HIRE
                if (needsCompute && index !in state.generators.indices) continue
                state.goals += Goal(kind, index, obj.optDouble("start", 0.0).sane(), obj.optDouble("target", 1.0).sane())
            }
        }
        state.goalsCompleted = root.optInt("goalsCompleted", 0).coerceAtLeast(0)
        state.highestTierEver = root.optInt("highestTierEver", -1).let { saved ->
            // Saves from before this field: the best we know is what is built now.
            if (saved < 0) state.generators.indexOfLast { it.owned > 0 } else saved
        }.coerceIn(0, state.generators.size - 1)
        root.optJSONArray("tipsShown")?.let { arr ->
            for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotEmpty() }?.let(state.tipsShown::add)
        }
        root.optJSONArray("journal")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val kind = JournalKind.entries.firstOrNull { it.name == obj.optString("kind") } ?: continue
                // A kind of compute for TIER entries, a perk's place in the list for PERK entries.
                val index = obj.optInt("index", -1).takeIf { it in 0..99 } ?: -1
                state.journal += JournalEntry(obj.optLong("time", 0L).coerceAtLeast(0L), kind, obj.optString("title"), obj.optString("text"), index)
            }
        }
        state.rerollReadyAt = root.optDouble("rerollReadyAt", 0.0).sane()
        state.autoProcure = root.optBoolean("autoProcure", true)
        state.longestAway = root.optDouble("longestAway", 0.0).sane()

        state.insights = root.optInt("insights", 0).coerceAtLeast(0)
        state.paradigms = root.optInt("paradigms", 0).coerceAtLeast(0)
        state.finalDone = root.optBoolean("finalDone", false)
        // Saves from before paradigms: everything so far was the first paradigm.
        state.paradigmEarnings = root.optDouble("paradigmEarnings", state.lifetimeEarnings).sane()
            .coerceIn(0.0, state.lifetimeEarnings)
        state.lastDailyDay = root.optLong("lastDailyDay", GameState.NEVER)
        state.dailyStreak = root.optInt("dailyStreak", 0).coerceIn(0, 7)
        state.taps = root.optLong("taps", 0L).coerceAtLeast(0L)
        state.runsCompleted = root.optDouble("runsCompleted", 0.0).sane()
        state.prestiges = root.optInt("prestiges", 0).coerceAtLeast(0)
        state.eventsCaught = root.optInt("eventsCaught", 0).coerceAtLeast(0)
        state.playSeconds = root.optDouble("playSeconds", 0.0).sane()
        state.runSeconds = root.optDouble("runSeconds", 0.0).sane()
        state.fastestShip = root.optDouble("fastestShip", 0.0).sane()
        state.bestIncome = root.optDouble("bestIncome", 0.0).sane()

        state.boost = BoostType.entries.firstOrNull { it.name == root.optString("boost") }
        state.boostRemaining = root.optDouble("boostRemaining", 0.0).sane()
        if (state.boost == null || state.boostRemaining <= 0.0) {
            state.boost = null
            state.boostRemaining = 0.0
        }
        state.nextEventIn = root.optDouble("nextEventIn", state.nextEventIn).sane()
        state.lastSeen = root.optLong("lastSeen", 0L)

        state.soundOn = root.optBoolean("soundOn", true)
        state.hapticsOn = root.optBoolean("hapticsOn", true)
        state.scientific = root.optBoolean("scientific", false)
        state.reduceMotion = root.optBoolean("reduceMotion", false)
        state.buyMode = BuyMode.entries.firstOrNull { it.name == root.optString("buyMode") } ?: BuyMode.X1
        state
    } catch (e: Exception) {
        null
    }

    private const val EXPORT_PREFIX = "IDC1:"

    /** A save as one line of text a player can paste somewhere safe. */
    fun export(state: GameState): String =
        EXPORT_PREFIX + java.util.Base64.getEncoder().encodeToString(encode(state).toByteArray(Charsets.UTF_8))

    /** Reads text made by [export]. Returns null for anything else. */
    fun import(text: String): GameState? {
        val trimmed = text.trim()
        if (!trimmed.startsWith(EXPORT_PREFIX)) return null
        return try {
            val json = String(java.util.Base64.getDecoder().decode(trimmed.removePrefix(EXPORT_PREFIX)), Charsets.UTF_8)
            decode(json)
        } catch (e: Exception) {
            // Not base64, not JSON, or not a save: all mean "that is not a save".
            null
        }
    }

    /** JSON cannot hold NaN or infinity. */
    private fun finite(value: Double): Double = if (value.isFinite()) value else 0.0

    private fun Double.sane(): Double = if (isFinite() && this >= 0.0) this else 0.0
}
