package com.idledatacenter.app.game

import kotlin.math.ln

/** A tier of compute that runs training jobs and produces parameters. */
data class GeneratorDef(
    val index: Int,
    val name: String,
    val icon: String,
    /** Flavour text for what one training run on this hardware produces. */
    val job: String,
    val baseCost: Double,
    /** Each unit costs this many times more than the previous one. */
    val costGrowth: Double,
    /** Seconds for one training run before any speed bonuses. */
    val baseTime: Double,
    /** Parameters earned per run, per unit owned, before multipliers. */
    val baseRevenue: Double,
    val managerName: String,
    val managerRole: String,
    val managerCost: Double,
)

object Generators {
    val all: List<GeneratorDef> = listOf(
        GeneratorDef(0, "Gaming Laptop", "💻", "Fine-tunes a spam filter", 4.0, 1.08, 1.0, 1.0,
            "Ivy Intern", "Eager Intern", 1_000.0),
        GeneratorDef(1, "GPU Workstation", "🖥️", "Trains a cat detector", 70.0, 1.14, 3.0, 55.0,
            "Gus Gradient", "Grad Student", 15_000.0),
        GeneratorDef(2, "Server Rack", "🗄️", "Trains a chess bot", 900.0, 1.13, 6.0, 600.0,
            "Rhea Rack", "Sysadmin", 120_000.0),
        GeneratorDef(3, "GPU Cluster", "🎛️", "Trains a chatbot", 11_000.0, 1.125, 12.0, 6_500.0,
            "Kai Kube", "Cluster Wrangler", 1.2e6),
        GeneratorDef(4, "Data Hall", "🏢", "Trains an image generator", 140_000.0, 1.12, 25.0, 75_000.0,
            "Dana Hall", "Facilities Manager", 1.5e7),
        GeneratorDef(5, "Hyperscale Campus", "🏭", "Trains a coding assistant", 1.8e6, 1.115, 60.0, 1.1e6,
            "Sky Scale", "VP of Infrastructure", 2e8),
        GeneratorDef(6, "Chip Fab", "🔬", "Trains a protein folder", 2.5e7, 1.11, 180.0, 2e7,
            "Lita Graphy", "Fab Director", 3e9),
        GeneratorDef(7, "Fusion Gigasite", "⚛️", "Trains a world model", 3.5e8, 1.105, 600.0, 4e8,
            "Toka Mak", "Plasma Physicist", 5e10),
        GeneratorDef(8, "Orbital Compute Ring", "🛰️", "Trains an AGI prototype", 5e9, 1.10, 1_800.0, 7e9,
            "Ollie Orbit", "Launch Director", 8e11),
        GeneratorDef(9, "Dyson Swarm", "☀️", "Trains a superintelligence", 7.5e10, 1.095, 7_200.0, 1.7e11,
            "Dee Dyson", "Stellar Engineer", 1.5e13),
    )

    val size: Int get() = all.size
}

/** A one-off research purchase that multiplies output. */
data class UpgradeDef(
    val id: String,
    val name: String,
    val cost: Double,
    /** Index of the generator this boosts, or [ALL] for every generator. */
    val generator: Int,
    val multiplier: Double,
) {
    companion object {
        const val ALL = -1
    }
}

object Upgrades {
    private val tierCostFactor = doubleArrayOf(2_000.0, 400_000.0, 100_000_000.0)

    private val tierNames: List<List<String>> = listOf(
        listOf("Cooling Pad", "External GPU", "Overclocked Fans"),
        listOf("Liquid Cooling", "Dual GPUs", "Mixed Precision"),
        listOf("Hot-Swap Bays", "Redundant Power", "Gradient Checkpointing"),
        listOf("InfiniBand Fabric", "Job Scheduler", "Data Parallelism"),
        listOf("Hot Aisle Containment", "Immersion Cooling", "Flash Attention"),
        listOf("Private Substation", "Custom Accelerators", "Synthetic Data Flywheel"),
        listOf("EUV Lithography", "3D Chip Stacking", "Wafer-Scale Chips"),
        listOf("Superconducting Magnets", "Tritium Breeding", "Direct Energy Capture"),
        listOf("Radiator Sails", "Laser Downlinks", "Zero-G Assembly"),
        listOf("Self-Replicating Mirrors", "Star Lifting", "Matrioshka Shells"),
    )

    private val global: List<UpgradeDef> = listOf(
        UpgradeDef("global_0", "Residual Connections", 2.5e7, UpgradeDef.ALL, 2.0),
        UpgradeDef("global_1", "Attention Mechanism", 5e10, UpgradeDef.ALL, 2.0),
        UpgradeDef("global_2", "Model Distillation", 1e14, UpgradeDef.ALL, 2.0),
        UpgradeDef("global_3", "Curriculum Learning", 2e17, UpgradeDef.ALL, 2.0),
        UpgradeDef("global_4", "Recursive Self-Improvement", 5e20, UpgradeDef.ALL, 3.0),
    )

    val all: List<UpgradeDef> = buildList {
        for (gen in Generators.all) {
            for (tier in tierCostFactor.indices) {
                add(
                    UpgradeDef(
                        id = "gen${gen.index}_$tier",
                        name = tierNames[gen.index][tier],
                        cost = gen.baseCost * tierCostFactor[tier],
                        generator = gen.index,
                        multiplier = 3.0,
                    ),
                )
            }
        }
        addAll(global)
    }.sortedBy { it.cost }

    val byId: Map<String, UpgradeDef> = all.associateBy { it.id }
}

/** Owning this many of one generator doubles its training speed (once per threshold). */
val Milestones: List<Int> = buildList {
    addAll(listOf(25, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000))
    var next = 1250
    while (next <= 10_000) {
        add(next)
        next += 250
    }
}

/**
 * An achievement is a number to reach: [measure] reads it from the game, [target] is the goal.
 * Keeping it numeric lets the achievements list show how close each one is.
 */
class AchievementDef(
    val id: String,
    val name: String,
    val description: String,
    val target: Double,
    /** Lifetime-parameter goals span many orders of magnitude, so their progress is shown on a log scale. */
    val logScale: Boolean = false,
    val measure: (GameState) -> Double,
) {
    fun isUnlocked(state: GameState): Boolean = measure(state) >= target

    /** 0..1, for a progress bar. */
    fun progress(state: GameState): Float {
        val value = measure(state).coerceAtLeast(0.0)
        val fraction = if (logScale) ln(1.0 + value) / ln(1.0 + target) else value / target
        return fraction.toFloat().coerceIn(0f, 1f)
    }
}

object Achievements {
    private fun owns(index: Int, count: Int) =
        count.toDouble() to { s: GameState -> s.generators[index].owned.toDouble() }

    private fun everyGenerator(count: Int) =
        count.toDouble() to { s: GameState -> s.generators.minOf { it.owned }.toDouble() }

    private fun def(id: String, name: String, description: String, goal: Pair<Double, (GameState) -> Double>) =
        AchievementDef(id, name, description, goal.first, measure = goal.second)

    private fun earned(id: String, name: String, amount: Double, label: String) =
        AchievementDef(id, name, "Collect $label parameters in total", amount, logScale = true) { it.lifetimeEarnings }

    val all: List<AchievementDef> = listOf(
        AchievementDef("first_run", "Hello, World", "Complete your first training run", 1.0) { it.runsCompleted },
        def("laptop_25", "LAN Party", "Own 25 Gaming Laptops", owns(0, 25)),
        def("laptop_100", "Laptop Farm", "Own 100 Gaming Laptops", owns(0, 100)),
        def("laptop_1000", "Laptop Landfill", "Own 1,000 Gaming Laptops", owns(0, 1000)),

        def("own_1", "Under the Desk", "Build a GPU Workstation", owns(1, 1)),
        def("own_2", "Rack 'Em Up", "Build a Server Rack", owns(2, 1)),
        def("own_3", "Herding GPUs", "Build a GPU Cluster", owns(3, 1)),
        def("own_4", "Hall Pass", "Build a Data Hall", owns(4, 1)),
        def("own_5", "Hyperscaler", "Build a Hyperscale Campus", owns(5, 1)),
        def("own_6", "Fab-ulous", "Build a Chip Fab", owns(6, 1)),
        def("own_7", "Star in a Jar", "Build a Fusion Gigasite", owns(7, 1)),
        def("own_8", "Low Earth Compute", "Build an Orbital Compute Ring", owns(8, 1)),
        def("own_9", "Kardashev II", "Build a Dyson Swarm", owns(9, 1)),

        earned("earn_1e3", "Kiloparameter", 1e3, "1K"),
        earned("earn_1e6", "Small Model", 1e6, "1M"),
        earned("earn_1e9", "Billion-Parameter Club", 1e9, "1B"),
        earned("earn_1e12", "Trillion-Parameter Club", 1e12, "1T"),
        earned("earn_1e15", "Frontier Model", 1e15, "1Qa"),
        earned("earn_1e18", "Too Big to Eval", 1e18, "1Qi"),
        earned("earn_1e21", "Scaling Hypothesis", 1e21, "1Sx"),
        earned("earn_1e24", "Weights of the World", 1e24, "1Sp"),

        AchievementDef("taps_100", "Button Masher", "Tap your compute 100 times", 100.0) { it.taps.toDouble() },
        AchievementDef("taps_1000", "Carpal Tunnel", "Tap your compute 1,000 times", 1_000.0) { it.taps.toDouble() },

        AchievementDef("manager_1", "Delegation", "Hire your first team member", 1.0) { s ->
            s.generators.count { it.automated }.toDouble()
        },
        AchievementDef("manager_all", "Lights-Out Lab", "Automate every kind of compute", Generators.size.toDouble()) { s ->
            s.generators.count { it.automated }.toDouble()
        },

        AchievementDef("upgrade_5", "Incremental Progress", "Buy 5 research upgrades", 5.0) { it.upgrades.size.toDouble() },
        AchievementDef("upgrade_20", "State of the Art", "Buy 20 research upgrades", 20.0) { it.upgrades.size.toDouble() },
        AchievementDef("upgrade_all", "Nothing Left to Ablate", "Buy every research upgrade", Upgrades.all.size.toDouble()) {
            it.upgrades.size.toDouble()
        },

        AchievementDef("prestige_1", "Model Card", "Ship your first model", 1.0) { it.prestiges.toDouble() },
        AchievementDef("prestige_5", "Release Cadence", "Ship 5 models", 5.0) { it.prestiges.toDouble() },
        AchievementDef("prestige_25", "Continuous Deployment", "Ship 25 models", 25.0) { it.prestiges.toDouble() },
        AchievementDef("ship_fast", "Move Fast", "Ship a model within 10 minutes of starting its lab", 1.0) {
            if (it.fastestShip > 0.0 && it.fastestShip <= 600.0) 1.0 else 0.0
        },
        AchievementDef("perks_all", "Fully Vested", "Own every perk", Perks.all.size.toDouble()) { s ->
            s.perks.count { it.value > 0 }.toDouble()
        },

        AchievementDef("event_1", "Going Viral", "Catch a viral moment", 1.0) { it.eventsCaught.toDouble() },
        AchievementDef("event_10", "Hype Surfer", "Catch 10 viral moments", 10.0) { it.eventsCaught.toDouble() },
        AchievementDef("event_50", "Trendsetter", "Catch 50 viral moments", 50.0) { it.eventsCaught.toDouble() },

        AchievementDef("goal_10", "Goal Getter", "Complete 10 goals", 10.0) { it.goalsCompleted.toDouble() },
        AchievementDef("goal_50", "OKRs Exceeded", "Complete 50 goals", 50.0) { it.goalsCompleted.toDouble() },
        AchievementDef("goal_200", "Overachiever", "Complete 200 goals", 200.0) { it.goalsCompleted.toDouble() },
        AchievementDef("streak_7", "Creature of Habit", "Collect the daily grant seven days in a row", 7.0) {
            it.dailyStreak.toDouble()
        },
        AchievementDef("away_8h", "Sleep Is for Humans", "Come back to a lab that trained for 8 hours without you", 8 * 3600.0) {
            it.longestAway
        },

        AchievementDef("final", "Superintelligence", "Finish the Superintelligence project", 1.0) {
            if (it.finalDone || it.paradigms > 0) 1.0 else 0.0
        },
        AchievementDef("paradigm", "Paradigm Shift", "Begin a new paradigm", 1.0) { it.paradigms.toDouble() },
        AchievementDef("paradigm_3", "Structure of Revolutions", "Reach the third paradigm", 2.0) { it.paradigms.toDouble() },

        def("all_25", "Vertical Integration", "Own 25 of every kind of compute", everyGenerator(25)),
        def("all_100", "Compute Overhang", "Own 100 of every kind of compute", everyGenerator(100)),
        def("all_200", "Overprovisioned", "Own 200 of every kind of compute", everyGenerator(200)),

        AchievementDef("play_1h", "Long Training Run", "Play for one hour", 3_600.0) { it.playSeconds },
    )
}

/** One line of story for the first time each kind of compute is built. Index matches [Generators]. */
object Story {
    val tierUnlocked: List<String> = listOf(
        "",
        "Your first real GPU. The fans spin up, the lights dim, and the cat detector is 97% sure the dog is a cat.",
        "A whole rack of servers. You name each one after a famous mathematician. They all crash at once anyway.",
        "Thousands of GPUs on one network. The chatbot has already learned to open every answer with an apology.",
        "A data hall the size of a football pitch. The power company now sends you a fruit basket every month.",
        "A hyperscale campus. The local paper calls it \"the humming\". Your model writes better press releases than you do.",
        "You make your own chips now. Cleanroom suits are mandatory; dancing in them is optional but encouraged.",
        "A star in a jar powers the training runs. The electricity bill is finally a rounding error.",
        "Compute in orbit: free cooling, endless sunlight, and a two-second ping to the office.",
        "A swarm of mirrors wraps the sun. Your model politely asks what it should do with the rest of the galaxy.",
    )
}

object Balance {
    /** Each citation adds this much to all output. */
    const val CITATION_BONUS = 0.02
    /** Price of the Superintelligence project, the end of a paradigm. */
    const val FINAL_PROJECT_COST = 1e24
    /** Insights from a paradigm shift: the square root of (citations claimed / this), at least 1. */
    const val INSIGHT_CITATIONS = 1000.0
    /** Each insight makes shipping earn this share more citations (0.05: +5% each). */
    const val INSIGHT_BONUS = 0.05
    /** Each achievement adds this much to all output. */
    const val ACHIEVEMENT_BONUS = 0.01
    /**
     * Citations earned in total = CITATION_SCALE * (lifetime parameters / CITATION_BASE) ^ CITATION_POWER.
     * A fourth root means doubling your citations takes sixteen times the parameters, which keeps
     * later labs from collapsing into a few minutes each once perks stack up (see BalanceTest).
     */
    const val CITATION_SCALE = 5.1
    const val CITATION_BASE = 1e6
    const val CITATION_POWER = 1.0 / 4.0

    const val MAX_OFFLINE_SECONDS = 24.0 * 3600.0

    const val FIRST_EVENT_DELAY = 90.0
    const val EVENT_MIN_DELAY = 75.0
    const val EVENT_MAX_DELAY = 200.0
    const val EVENT_VISIBLE_SECONDS = 14.0
    /** A compute grant pays out this many seconds of the whole lab's output. */
    const val GRANT_SECONDS = 90.0
    const val GRANT_MINIMUM = 25.0
    /** Chance a viral moment is a rare one: a free team member or a free piece of research. */
    const val SPECIAL_EVENT_CHANCE = 0.2

    /** How many goals are on offer at once. */
    const val GOAL_SLOTS = 3
    /** The smallest reward a goal pays, so early goals still feel worth claiming. */
    const val GOAL_REWARD_MINIMUM = 50.0
    /** Before automation, goals pay on this share of what tapping everything nonstop would earn. */
    const val GOAL_POTENTIAL_SHARE = 0.3
    /** Seconds of play between goal swaps. */
    const val REROLL_COOLDOWN = 300.0

    /** Rushing: each tap on compute your team runs adds this many seconds of double speed... */
    const val RUSH_PER_TAP = 1.5
    /** ...up to this many. */
    const val RUSH_MAX = 8.0
    const val RUSH_SPEED = 2.0

    /** How often the Procurement perk goes shopping, in seconds. */
    const val PROCURE_INTERVAL = 1.0
}
