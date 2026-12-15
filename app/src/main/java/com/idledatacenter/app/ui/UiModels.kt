package com.idledatacenter.app.ui

import androidx.compose.runtime.Immutable
import com.idledatacenter.app.game.BuyMode

/*
 * Immutable snapshots of the game for the UI. Text is pre-formatted here so that a row only
 * recomposes when something it actually shows has changed.
 */

@Immutable
data class GeneratorUi(
    val index: Int,
    val name: String,
    val icon: String,
    val job: String,
    val owned: Int,
    val running: Boolean,
    val automated: Boolean,
    /** Runs finish too fast to animate, so the bar shows a steady stream instead. */
    val continuous: Boolean,
    val revenueLabel: String,
    val timeLabel: String,
    val buyCount: Int,
    val costLabel: String,
    val canBuy: Boolean,
    val milestoneFraction: Float,
    val milestoneLabel: String,
    /** "45s": how long until the lab can afford the next purchase, or null. */
    val etaLabel: String? = null,
    /** Share of the rush still to run, 0 when not rushed. */
    val rush: Float = 0f,
)

@Immutable
data class UpgradeUi(
    val id: String,
    val name: String,
    val icon: String,
    /** Picture number in [Arts]. */
    val art: Int,
    val effect: String,
    val costLabel: String,
    val affordable: Boolean,
    val etaLabel: String? = null,
)

@Immutable
data class ManagerUi(
    val index: Int,
    val name: String,
    val role: String,
    val icon: String,
    val effect: String,
    val costLabel: String,
    val affordable: Boolean,
    val hired: Boolean,
    val etaLabel: String? = null,
)

@Immutable
data class PrestigeUi(
    val citationsLabel: String,
    val bonusLabel: String,
    val pendingLabel: String,
    val bonusAfterLabel: String,
    val canShip: Boolean,
    /** What [lifetimeLabel] counts: after a paradigm shift, only this paradigm earns citations. */
    val lifetimeTitle: String,
    val lifetimeLabel: String,
    /** Parameters still to collect before one more citation becomes claimable. */
    val nextInLabel: String,
    val progress: Float,
    val modelsShipped: Int,
    /** "×1.85": how much larger all output gets if you ship now. */
    val multiplierLabel: String,
    /** Shipping now would at least double output. */
    val recommended: Boolean,
    /** "12 insights: every ship earns +60% citations", or null before the first paradigm shift. */
    val insightsLabel: String?,
    /** How long this lab has been running. */
    val runTimeLabel: String,
    /** "120 / hour": citations earned per hour of this lab, or null early on. */
    val paceLabel: String?,
    /** Quickest ship so far, or null before the first. */
    val fastestLabel: String?,
    /** Citations there would be to spend after shipping now. */
    val spendableAfterLabel: String = "",
    /** Perks (or next levels) shipping now would newly make affordable, by name, or empty. */
    val perksWithinReach: List<String> = emptyList(),
)

/** A permanent perk in the Release tab, bought with citations. */
@Immutable
data class PerkUi(
    val id: String,
    val icon: String,
    /** Picture number in [Arts]. */
    val art: Int,
    val name: String,
    /** "Level 1 of 3" or "Not owned". */
    val levelLabel: String,
    /** What the levels owned so far do, or null if none are owned. */
    val current: String?,
    /** What the next level adds, or null once maxed. */
    val next: String?,
    val costLabel: String?,
    val affordable: Boolean,
    /** For a perk that does something on its own: whether it is switched on. Null otherwise. */
    val switchedOn: Boolean? = null,
)

/** Progress toward owning N of every kind of compute, which doubles all output. */
@Immutable
data class LabBonusUi(
    val target: Int,
    val kindsThere: Int,
    val kindsTotal: Int,
    val timesEarned: Int,
)

@Immutable
data class AchievementUi(
    val id: String,
    val name: String,
    val description: String,
    val unlocked: Boolean,
    /** 0..1 toward unlocking. */
    val progress: Float,
)

/** One goal in the Lab's goal card. */
@Immutable
data class GoalUi(
    val slot: Int,
    val icon: String,
    /** Picture number in [Arts], or null to show [icon]. */
    val art: Int?,
    val text: String,
    val fraction: Float,
    /** "12 / 25", shown while the goal is in progress. */
    val progressLabel: String,
    val done: Boolean,
    val rewardLabel: String,
    /** The goal can be swapped for another right now. */
    val canSwap: Boolean = false,
)

/** One line of the lab journal. */
@Immutable
data class JournalUi(
    val key: Int,
    /** Picture number in [Arts]. */
    val art: Int,
    val title: String,
    val text: String,
    /** "Dec 14, 8:31 PM", or "Before the journal" for entries backfilled from an older save. */
    val timeLabel: String,
)

/** Everything the compute details sheet shows. */
@Immutable
data class GeneratorDetailUi(
    val index: Int,
    val name: String,
    val job: String,
    val owned: Int,
    val facts: List<StatRow>,
    /** Speed milestones around the current count, and whether each is reached. */
    val milestones: List<Pair<Int, Boolean>>,
    /** The story line from when it was first built, or null before that. */
    val story: String?,
)

@Immutable
data class StatRow(val label: String, val value: String)

/** One kind of compute's share of the lab's output, for the Stats breakdown. */
@Immutable
data class ShareUi(val index: Int, val name: String, val fraction: Float, val label: String)

@Immutable
data class SettingsUi(
    val soundOn: Boolean,
    val hapticsOn: Boolean,
    val scientific: Boolean,
    val reduceMotion: Boolean,
)

@Immutable
data class BoostUi(
    val icon: String,
    /** Picture number in [Arts]. */
    val art: Int,
    val title: String,
    val effect: String,
    val secondsLabel: String,
)

@Immutable
data class UiState(
    /** Raw parameter count, for the header's rolling counter. */
    val params: Double,
    val paramsLabel: String,
    /** "+1.2K / sec", or null while nothing is training. */
    val incomeLabel: String?,
    val citationBonusLabel: String?,
    val showHint: Boolean,
    val buyMode: BuyMode,
    val showBuyMode: Boolean,
    val labBonus: LabBonusUi?,
    val goals: List<GoalUi>,
    val generators: List<GeneratorUi>,
    val hiddenGenerators: Int,
    val upgrades: List<UpgradeUi>,
    val upgradesOwned: Int,
    val upgradesTotal: Int,
    /** How many pieces of research the lab can afford right now. */
    val researchAffordable: Int,
    /** How many team members the lab can afford right now. */
    val teamAffordable: Int,
    val managers: List<ManagerUi>,
    val prestige: PrestigeUi,
    val perks: List<PerkUi>,
    /** Citations not yet spent on perks. */
    val spendableLabel: String,
    val achievements: List<AchievementUi>,
    val achievementsUnlocked: Int,
    val achievementBonusLabel: String,
    val stats: List<StatRow>,
    /** What multiplies the lab's output, biggest first. */
    val multipliers: List<StatRow>,
    /** Each kind of compute's share of output. */
    val incomeShares: List<ShareUi>,
    val settings: SettingsUi,
    val boost: BoostUi?,
    val eventVisible: Boolean,
    val eventFraction: Float,
    val researchBadge: Boolean,
    val teamBadge: Boolean,
    val releaseBadge: Boolean,
    /** The last project, once a Dyson Swarm is built. */
    val finalProject: FinalProjectUi?,
    /** "Garage era": how far along this lab is. */
    val eraLabel: String,
    /** 0..4, the era's number, which tints the header. */
    val era: Int = 0,
    /** "New swap in 4:12" while goal swaps are cooling down, or null when one is ready. */
    val swapLabel: String? = null,
    /** Income readings, oldest first, a few seconds apart. */
    val incomeHistory: List<Double> = emptyList(),
    val journal: List<JournalUi> = emptyList(),
    /** The compute whose details sheet is open, or null. */
    val detail: GeneratorDetailUi? = null,
)

/** The Superintelligence project that ends a paradigm. */
@Immutable
data class FinalProjectUi(
    val costLabel: String,
    val fraction: Float,
    val affordable: Boolean,
    val done: Boolean,
    /** Insights a paradigm shift would give now. */
    val insights: Int,
    /** "+90%": extra citations from every ship after the shift. */
    val citationBoostAfterLabel: String,
)

/** The ending screen, shown once the Superintelligence project is finished. */
@Immutable
data class EndingUi(
    val stats: List<StatRow>,
    val insights: Int,
    val citationBoostAfterLabel: String,
)

/** Shown once when the player comes back after being away. */
@Immutable
data class OfflineReport(
    val awayLabel: String,
    /** Null when nothing was earned: the lab had no team. */
    val earnedLabel: String?,
    /** What was earned, for the count-up. */
    val earned: Double,
    val capped: Boolean,
    /** Biggest earners first. */
    val breakdown: List<OfflineRow>,
    val capLabel: String,
)

/** One kind of compute's takings while the player was away. */
@Immutable
data class OfflineRow(val index: Int, val name: String, val value: String)

/** Today's step on the daily grant ladder. */
@Immutable
data class DailyUi(
    /** 1..7. */
    val day: Int,
    val rewardLabel: String,
    val hype: Boolean,
)

enum class BannerTone { ACHIEVEMENT, BONUS, RELEASE, TIP, STORY }

/** A full-screen moment that plays once: a ship's launch or a paradigm's warp. */
sealed interface Celebration {
    val id: Long

    @Immutable
    data class Launch(override val id: Long, val citationsLabel: String, val multiplierLabel: String) : Celebration

    @Immutable
    data class Warp(override val id: Long, val title: String, val detail: String) : Celebration
}

/** A short notice that slides in at the bottom of the screen. */
@Immutable
data class Banner(
    val id: Long,
    val icon: String,
    val title: String,
    val detail: String,
    val tone: BannerTone,
    /** How long it stays up; tips and story lines need time to read. */
    val seconds: Double,
    /** Picture number in [Arts] to show instead of [icon]. */
    val art: Int? = null,
)

/** A "+1.2K" that floats up from a run bar when it pays out. */
@Immutable
data class Popup(val id: Long, val text: String)
