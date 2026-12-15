package com.idledatacenter.app.game

enum class BuyMode(val label: String, val count: Int) {
    X1("×1", 1),
    X10("×10", 10),
    X100("×100", 100),
    /** Up to the next speed milestone. */
    NEXT("NEXT", 0),
    MAX("MAX", 0),
}

/** The buy amount after this one, wrapping around. */
fun BuyMode.next(): BuyMode = BuyMode.entries[(ordinal + 1) % BuyMode.entries.size]

/** A temporary lab-wide bonus handed out by a viral moment. */
enum class BoostType(val title: String, val icon: String, val effect: String, val duration: Double) {
    HYPE("Hype Cycle", "🔥", "×7 parameters", 30.0),
    OVERCLOCK("Overclock", "⚡", "×3 training speed", 45.0),
}

class GeneratorState(
    var owned: Int = 0,
    /** Fraction of the current training run that is done, 0..1. */
    var progress: Double = 0.0,
    var running: Boolean = false,
    var automated: Boolean = false,
    /** Seconds of rush left: tapping compute your team runs doubles its speed for a while. Not saved. */
    var rush: Double = 0.0,
)

/** What a journal entry is about, which picks its picture. */
enum class JournalKind { START, TIER, SHIP, PERK, FINAL, PARADIGM }

/**
 * One line in the lab journal. [time] is wall-clock epoch millis, or 0 for entries written
 * from an older save, whose dates are unknown. [index] is the kind of compute for TIER entries.
 */
data class JournalEntry(
    val time: Long,
    val kind: JournalKind,
    val title: String,
    val text: String,
    val index: Int = -1,
)

/** Everything that gets saved. Plain mutable data: all rules live in [GameEngine]. */
class GameState {
    var params = 0.0
    /** Parameters collected since the last model was shipped. */
    var runEarnings = 0.0
    /** Parameters collected across every run. Drives citations. */
    var lifetimeEarnings = 0.0
    var citations = 0.0
    var citationsClaimed = 0.0
    /** Citations spent on perks. Spending does not reduce the bonus from [citations]. */
    var citationsSpent = 0.0
    /** Perk id to level owned. */
    val perks: MutableMap<String, Int> = LinkedHashMap()

    val generators: List<GeneratorState> = List(Generators.size) { GeneratorState() }
    val upgrades: MutableSet<String> = LinkedHashSet()
    val achievements: MutableSet<String> = LinkedHashSet()

    /** Goals on offer right now; see [GoalBook]. */
    val goals: MutableList<Goal> = ArrayList()
    var goalsCompleted = 0
    /** The highest kind of compute ever built, across every run. Story lines play past it. */
    var highestTierEver = 0
    /** One-time tips the player has already seen. */
    val tipsShown: MutableSet<String> = LinkedHashSet()
    /** The lab journal, oldest first. */
    val journal: MutableList<JournalEntry> = ArrayList()
    /** [playSeconds] at which a goal can be swapped again. */
    var rerollReadyAt = 0.0
    /** The Procurement perk is buying for you. The player can switch it off. */
    var autoProcure = true

    /** Local calendar day (days since the epoch) the daily grant was last collected. */
    var lastDailyDay = NEVER
    /** Step of the daily ladder collected on [lastDailyDay], 1..7. */
    var dailyStreak = 0

    /** Insights from past paradigms: each makes every citation worth more. Never reset. */
    var insights = 0
    /** Paradigm shifts so far. */
    var paradigms = 0
    /** The Superintelligence project is finished in this paradigm. */
    var finalDone = false
    /**
     * Parameters collected in this paradigm, which citations are earned from. Kept apart from
     * [lifetimeEarnings] rather than as a difference: after an ending lifetime is so large that
     * a new paradigm's early earnings would vanish in the subtraction.
     */
    var paradigmEarnings = 0.0

    var taps = 0L
    var runsCompleted = 0.0
    var prestiges = 0
    var eventsCaught = 0
    var playSeconds = 0.0
    /** Play time in this lab, since the last ship or paradigm shift. */
    var runSeconds = 0.0
    /** Quickest lab-to-ship time so far, or 0 before the first ship. */
    var fastestShip = 0.0
    var bestIncome = 0.0
    /** Longest time away that paid out, in seconds. */
    var longestAway = 0.0

    var boost: BoostType? = null
    var boostRemaining = 0.0
    var eventActive = false
    var eventRemaining = 0.0
    var nextEventIn = Balance.FIRST_EVENT_DELAY

    /** Wall-clock time (epoch millis) the game last ran, for offline progress. 0 = never. */
    var lastSeen = 0L

    var soundOn = true
    var hapticsOn = true
    var scientific = false
    /** Fewer particles and overlays, for players who prefer less motion. */
    var reduceMotion = false
    var buyMode = BuyMode.X1

    init {
        generators[0].owned = 1
    }

    companion object {
        /** A day long before any real one, for "never collected". */
        const val NEVER = -10L
    }
}
