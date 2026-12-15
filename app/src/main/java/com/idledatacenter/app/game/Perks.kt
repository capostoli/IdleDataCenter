package com.idledatacenter.app.game

import kotlin.math.pow

/**
 * A permanent perk bought with citations. Spending citations on perks does not lower the +2%
 * output bonus they give: perks are an extra reward for shipping, never a trade-off against it.
 */
class PerkDef(
    val id: String,
    val name: String,
    val icon: String,
    /** Citations each level costs; the perk is maxed when they run out. */
    val costs: List<Double>,
    /** What owning each level does, in order. Index 0 describes level 1. */
    val effects: List<String>,
) {
    val maxLevel: Int get() = costs.size
}

object Perks {
    const val HEAD_START = "head_start"
    const val ALUMNI = "alumni"
    const val NIGHT_SHIFT = "night_shift"
    const val PRESS = "press"
    const val GRANTS = "grants"
    const val RETENTION = "retention"
    const val PEER_REVIEW = "peer_review"
    const val PROCUREMENT = "procurement"

    /** How many units of each early kind of compute Head Start hands out. */
    const val HEAD_START_UNITS = 10

    /** Team member price after each Alumni Network level. */
    val alumniCostMultiplier = listOf(1.0, 0.7, 0.45, 0.25)

    /** Goal reward multiplier after each Grant Writer level. */
    val grantMultiplier = listOf(1.0, 1.25, 1.5, 2.0)

    /** Extra hours of offline progress per Night Shift level. */
    const val NIGHT_SHIFT_HOURS = 12.0

    private val peerReviewLevels = 10

    val all: List<PerkDef> = listOf(
        PerkDef(
            PEER_REVIEW, "Peer Review", "🔬",
            costs = List(peerReviewLevels) { 50.0 * 4.0.pow(it) },
            effects = List(peerReviewLevels) { "All output ×${1L shl (it + 1)}" },
        ),
        PerkDef(
            HEAD_START, "Head Start", "🏁",
            costs = listOf(5.0, 30.0, 150.0),
            effects = listOf(
                "Each new lab starts with 10 Gaming Laptops",
                "…and 10 GPU Workstations",
                "…and 10 Server Racks",
            ),
        ),
        PerkDef(
            ALUMNI, "Alumni Network", "🎓",
            costs = listOf(10.0, 60.0, 300.0),
            effects = listOf("Team members cost 30% less", "Team members cost 55% less", "Team members cost 75% less"),
        ),
        PerkDef(
            GRANTS, "Grant Writer", "✍️",
            costs = listOf(10.0, 70.0, 350.0),
            effects = listOf("Goal rewards ×1.25", "Goal rewards ×1.5", "Goal rewards ×2"),
        ),
        PerkDef(
            PRESS, "Press Office", "📣",
            costs = listOf(20.0, 120.0),
            effects = listOf("Viral moments come 30% more often", "…and their boosts last 50% longer"),
        ),
        PerkDef(
            NIGHT_SHIFT, "Night Shift", "🌙",
            costs = listOf(15.0, 90.0),
            effects = listOf("Your team trains up to 36 hours while you are away", "…up to 48 hours"),
        ),
        PerkDef(
            RETENTION, "Retention Bonus", "🤝",
            costs = listOf(400.0),
            effects = listOf("Team members stay hired when you ship a model"),
        ),
        PerkDef(
            PROCUREMENT, "Procurement", "🤖",
            costs = listOf(60.0, 250.0),
            effects = listOf(
                "Hires each team member the moment you can afford them",
                "…and buys research the moment you can afford it",
            ),
        ),
    )

    val byId: Map<String, PerkDef> = all.associateBy { it.id }
}
