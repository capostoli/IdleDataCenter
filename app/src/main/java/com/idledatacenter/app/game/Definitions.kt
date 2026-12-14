package com.idledatacenter.app.game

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

class AchievementDef(
    val id: String,
    val name: String,
    val description: String,
    val isUnlocked: (GameState) -> Boolean,
)

object Achievements {
    private fun owns(index: Int, count: Int): (GameState) -> Boolean = { it.generators[index].owned >= count }
    private fun earned(amount: Double): (GameState) -> Boolean = { it.lifetimeEarnings >= amount }
    private fun everyGenerator(count: Int): (GameState) -> Boolean = { s -> s.generators.all { it.owned >= count } }

    val all: List<AchievementDef> = listOf(
        AchievementDef("first_run", "Hello, World", "Complete your first training run") { it.runsCompleted >= 1 },
        AchievementDef("laptop_25", "LAN Party", "Own 25 Gaming Laptops", owns(0, 25)),
        AchievementDef("laptop_100", "Laptop Farm", "Own 100 Gaming Laptops", owns(0, 100)),

        AchievementDef("own_1", "Under the Desk", "Build a GPU Workstation", owns(1, 1)),
        AchievementDef("own_2", "Rack 'Em Up", "Build a Server Rack", owns(2, 1)),
        AchievementDef("own_3", "Herding GPUs", "Build a GPU Cluster", owns(3, 1)),
        AchievementDef("own_4", "Hall Pass", "Build a Data Hall", owns(4, 1)),
        AchievementDef("own_5", "Hyperscaler", "Build a Hyperscale Campus", owns(5, 1)),
        AchievementDef("own_6", "Fab-ulous", "Build a Chip Fab", owns(6, 1)),
        AchievementDef("own_7", "Star in a Jar", "Build a Fusion Gigasite", owns(7, 1)),
        AchievementDef("own_8", "Low Earth Compute", "Build an Orbital Compute Ring", owns(8, 1)),
        AchievementDef("own_9", "Kardashev II", "Build a Dyson Swarm", owns(9, 1)),

        AchievementDef("earn_1e3", "Kiloparameter", "Collect 1K parameters in total", earned(1e3)),
        AchievementDef("earn_1e6", "Small Model", "Collect 1M parameters in total", earned(1e6)),
        AchievementDef("earn_1e9", "Billion-Parameter Club", "Collect 1B parameters in total", earned(1e9)),
        AchievementDef("earn_1e12", "Trillion-Parameter Club", "Collect 1T parameters in total", earned(1e12)),
        AchievementDef("earn_1e15", "Frontier Model", "Collect 1Qa parameters in total", earned(1e15)),
        AchievementDef("earn_1e18", "Too Big to Eval", "Collect 1Qi parameters in total", earned(1e18)),
        AchievementDef("earn_1e24", "Weights of the World", "Collect 1Sp parameters in total", earned(1e24)),

        AchievementDef("taps_100", "Button Masher", "Start 100 training runs by hand") { it.taps >= 100 },
        AchievementDef("taps_1000", "Carpal Tunnel", "Start 1,000 training runs by hand") { it.taps >= 1_000 },

        AchievementDef("manager_1", "Delegation", "Hire your first team member") { s ->
            s.generators.any { it.automated }
        },
        AchievementDef("manager_all", "Lights-Out Lab", "Automate every kind of compute") { s ->
            s.generators.all { it.automated }
        },

        AchievementDef("upgrade_5", "Incremental Progress", "Buy 5 research upgrades") { it.upgrades.size >= 5 },
        AchievementDef("upgrade_20", "State of the Art", "Buy 20 research upgrades") { it.upgrades.size >= 20 },
        AchievementDef("upgrade_all", "Nothing Left to Ablate", "Buy every research upgrade") {
            it.upgrades.size >= Upgrades.all.size
        },

        AchievementDef("prestige_1", "Model Card", "Ship your first model") { it.prestiges >= 1 },
        AchievementDef("prestige_5", "Release Cadence", "Ship 5 models") { it.prestiges >= 5 },

        AchievementDef("event_1", "Going Viral", "Catch a viral moment") { it.eventsCaught >= 1 },
        AchievementDef("event_10", "Hype Surfer", "Catch 10 viral moments") { it.eventsCaught >= 10 },

        AchievementDef("all_25", "Vertical Integration", "Own 25 of every kind of compute", everyGenerator(25)),
        AchievementDef("all_100", "Compute Overhang", "Own 100 of every kind of compute", everyGenerator(100)),

        AchievementDef("play_1h", "Long Training Run", "Play for one hour") { it.playSeconds >= 3_600 },
    )
}

object Balance {
    /** Each citation adds this much to all output. */
    const val CITATION_BONUS = 0.02
    /** Each achievement adds this much to all output. */
    const val ACHIEVEMENT_BONUS = 0.01
    /**
     * Citations earned in total = CITATION_SCALE * (lifetime parameters / CITATION_BASE) ^ CITATION_POWER.
     * A cube root means doubling your citations takes eight times the parameters, which keeps
     * each new model from being much quicker to ship than the last.
     */
    const val CITATION_SCALE = 2.4
    const val CITATION_BASE = 1e6
    const val CITATION_POWER = 1.0 / 3.0

    const val MAX_OFFLINE_SECONDS = 24.0 * 3600.0

    const val FIRST_EVENT_DELAY = 90.0
    const val EVENT_MIN_DELAY = 75.0
    const val EVENT_MAX_DELAY = 200.0
    const val EVENT_VISIBLE_SECONDS = 14.0
    /** A compute grant pays out this many seconds of the whole lab's output. */
    const val GRANT_SECONDS = 90.0
    const val GRANT_MINIMUM = 25.0
}
