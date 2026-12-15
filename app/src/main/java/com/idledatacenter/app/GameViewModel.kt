package com.idledatacenter.app

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import com.idledatacenter.app.audio.Sfx
import com.idledatacenter.app.audio.SoundManager
import com.idledatacenter.app.data.SaveRepository
import com.idledatacenter.app.game.Achievements
import com.idledatacenter.app.game.Balance
import com.idledatacenter.app.game.BuyMode
import com.idledatacenter.app.data.SaveCodec
import com.idledatacenter.app.game.BoostType
import com.idledatacenter.app.game.Daily
import com.idledatacenter.app.game.Fmt
import com.idledatacenter.app.game.GameEngine
import com.idledatacenter.app.game.GameState
import com.idledatacenter.app.game.Generators
import com.idledatacenter.app.game.GoalBook
import com.idledatacenter.app.game.GoalKind
import com.idledatacenter.app.game.JournalEntry
import com.idledatacenter.app.game.JournalKind
import com.idledatacenter.app.game.Milestones
import com.idledatacenter.app.game.News
import com.idledatacenter.app.game.OutcomeKind
import com.idledatacenter.app.game.Perks
import com.idledatacenter.app.game.Story
import com.idledatacenter.app.game.UpgradeDef
import com.idledatacenter.app.game.Upgrades
import com.idledatacenter.app.ui.AchievementUi
import com.idledatacenter.app.ui.Banner
import com.idledatacenter.app.ui.BannerTone
import com.idledatacenter.app.ui.Arts
import com.idledatacenter.app.ui.BoostUi
import com.idledatacenter.app.ui.Celebration
import com.idledatacenter.app.ui.DailyUi
import com.idledatacenter.app.ui.EndingUi
import com.idledatacenter.app.ui.FinalProjectUi
import com.idledatacenter.app.ui.Fx
import com.idledatacenter.app.ui.FxEvent
import com.idledatacenter.app.ui.OfflineRow
import com.idledatacenter.app.ui.GeneratorDetailUi
import com.idledatacenter.app.ui.GeneratorUi
import com.idledatacenter.app.ui.JournalUi
import com.idledatacenter.app.ui.GoalUi
import com.idledatacenter.app.ui.LabBonusUi
import com.idledatacenter.app.ui.ManagerUi
import com.idledatacenter.app.ui.OfflineReport
import com.idledatacenter.app.ui.PerkUi
import com.idledatacenter.app.ui.Popup
import com.idledatacenter.app.ui.PrestigeUi
import com.idledatacenter.app.ui.SettingsUi
import com.idledatacenter.app.ui.ShareUi
import com.idledatacenter.app.ui.StatRow
import com.idledatacenter.app.ui.UiState
import com.idledatacenter.app.ui.UpgradeUi
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Kinds of haptic accent, mapped to platform constants by the screen. */
enum class Haptic { MILESTONE, SHIP }

/**
 * Owns the running game: advances the engine every frame, publishes UI snapshots,
 * plays sounds and saves progress.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = SaveRepository(app)
    private val sounds = SoundManager(app)

    private var state: GameState = repo.load() ?: GameState()
    private var engine = GameEngine(state)

    init {
        engine.goals.refill()
        startJournal()
    }

    /** True for debug builds; unlocks the developer tools in Settings. */
    val isDebuggable: Boolean = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /** Seconds since each kind of compute last had a run going; feeds the income readout. */
    private val idleSeconds = DoubleArray(Generators.size) { Double.MAX_VALUE }

    /** Floating "+N" labels per kind of compute, newest last. Changes only when one is added. */
    val popups: List<MutableState<List<Popup>>> = List(Generators.size) { mutableStateOf(emptyList()) }

    /** Bumped when a kind of compute crosses a speed milestone, to play a burst on its icon. */
    val milestoneBursts: List<MutableIntState> = List(Generators.size) { mutableIntStateOf(0) }

    private val popupPending = DoubleArray(Generators.size)
    private val popupTimer = DoubleArray(Generators.size)
    private var nextPopupId = 0L

    /** Big moments that deserve a stronger buzz than a button tap. Collected by the screen. */
    val haptics = MutableSharedFlow<Haptic>(extraBufferCapacity = 8)

    /** Particles to play on the effects layer. Collected by the screen. */
    val fxEvents = MutableSharedFlow<FxEvent>(extraBufferCapacity = 16)

    /** Per-generator run progress (0..1), written every frame and read only while drawing. */
    val progress: List<MutableFloatState> = List(Generators.size) { mutableFloatStateOf(0f) }

    /** Income readings for the Stats chart, oldest first. Not saved. */
    private val incomeSamples = ArrayDeque<Double>()
    private var incomeSnapshot: List<Double> = emptyList()
    private var sampleTimer = 0.0
    /** What the header last showed as income, which is what the chart samples. */
    private var lastIncome = 0.0

    /**
     * The journal as the UI shows it, newest first; rebuilt only when an entry is added. Keyed on
     * the newest entry as well as the count: once the journal is full, the count stops changing.
     */
    private var journalCache: List<JournalUi> = emptyList()
    private var journalCacheSize = -1
    private var journalCacheNewest: JournalEntry? = null

    /** The kind of compute whose details sheet is open, or null. */
    private var detailIndex: Int? = null

    var ui: UiState by mutableStateOf(buildUi())
        private set

    var offlineReport: OfflineReport? by mutableStateOf(null)
        private set

    var banner: Banner? by mutableStateOf(null)
        private set

    /** The ending screen, while it is open. */
    var ending: EndingUi? by mutableStateOf(null)
        private set

    /** The full-screen launch or warp, while it plays. */
    var celebration: Celebration? by mutableStateOf(null)
        private set

    fun dismissCelebration() {
        celebration = null
    }

    /** Animations are switched off for the whole phone; the screen reports this. */
    var systemReduceMotion = false

    /** Calm mode: the setting, or the phone's own. No full-screen scenes, short sounds. */
    private val motionReduced get() = state.reduceMotion || systemReduceMotion

    /** Today's daily grant, while it waits to be collected. */
    var daily: DailyUi? by mutableStateOf(null)
        private set

    /** The news ticker's current line. */
    var headline: String by mutableStateOf("")
        private set

    private val recentHeadlines = ArrayDeque<String>()
    private var newsTimer = 0.0
    private val newsRandom = kotlin.random.Random(System.nanoTime())

    private val bannerQueue = ArrayDeque<Banner>()
    private var bannerSecondsLeft = 0.0
    private var nextBannerId = 0L

    private var paused = true
    private var uiTimer = 0.0
    private var achievementTimer = 0.0
    private var saveTimer = 0.0

    // ---------------------------------------------------------------- lifecycle

    fun onResume() {
        val now = System.currentTimeMillis()
        if (state.lastSeen > 0L) {
            // Negative if the clock was turned back; that pays nothing, and lastSeen stays put so
            // turning it forward again cannot pay the same hours twice.
            val away = (now - state.lastSeen) / 1000.0
            if (away > 1.0) {
                val earned = engine.simulateOffline(away)
                val worthSaying = away >= OFFLINE_REPORT_SECONDS && earned > 0.0
                // Nothing earned because nobody was hired: say so, once the lab is past the opening.
                val idleLab = away >= IDLE_NUDGE_SECONDS && earned <= 0.0 && state.lifetimeEarnings >= IDLE_NUDGE_AFTER_EARNED
                if (worthSaying || idleLab) {
                    val breakdown = engine.lastOfflineEarnings.withIndex()
                        .filter { it.value > 0.0 }
                        .sortedByDescending { it.value }
                        .take(OFFLINE_BREAKDOWN_ROWS)
                        .map { OfflineRow(it.index, Generators.all[it.index].name, "+" + num(it.value)) }
                    offlineReport = OfflineReport(
                        awayLabel = Fmt.duration(min(away, engine.maxOfflineSeconds())),
                        earnedLabel = if (earned > 0.0) num(earned) else null,
                        earned = earned,
                        capped = away > engine.maxOfflineSeconds(),
                        breakdown = breakdown,
                        capLabel = Fmt.duration(engine.maxOfflineSeconds()),
                    )
                }
            }
        }
        state.lastSeen = max(state.lastSeen, now)
        paused = false
        checkAchievements()
        refresh()
    }

    fun onPause() {
        paused = true
        persist()
    }

    override fun onCleared() {
        persist()
        sounds.release()
    }

    /**
     * Saves within a second of a purchase. Not at once, so tapping Buy twenty times does not
     * write twenty saves, but soon enough that the system killing the app loses nothing.
     */
    private fun saveSoon() {
        saveTimer = max(saveTimer, AUTOSAVE_SECONDS - SAVE_SOON_SECONDS)
    }

    private fun persist() {
        state.lastSeen = max(state.lastSeen, System.currentTimeMillis())
        repo.save(state)
    }

    /** Called once per display frame with the seconds since the previous frame. */
    fun onFrame(dt: Double) {
        if (paused || dt <= 0.0) return

        val hadEvent = state.eventActive
        engine.tick(dt)
        if (!hadEvent && state.eventActive) play(Sfx.EVENT)
        if (engine.procuredHires.isNotEmpty() || engine.procuredResearch > 0) reportProcurement()

        sampleTimer += dt
        if (sampleTimer >= INCOME_SAMPLE_SECONDS) {
            sampleTimer = 0.0
            incomeSamples.addLast(lastIncome)
            while (incomeSamples.size > INCOME_SAMPLES) incomeSamples.removeFirst()
            incomeSnapshot = incomeSamples.toList()
        }

        for (i in progress.indices) {
            val gen = state.generators[i]
            progress[i].floatValue = if (gen.running) gen.progress.toFloat() else 0f
            idleSeconds[i] = if (gen.running) 0.0 else idleSeconds[i] + dt
            queuePopup(i, engine.lastTickEarnings[i], dt)
        }

        tickBanner(dt)

        newsTimer -= dt
        if (newsTimer <= 0.0) nextHeadline()

        achievementTimer += dt
        if (achievementTimer >= 0.5) {
            achievementTimer = 0.0
            checkAchievements()
            checkTips()
            checkDaily()
            engine.goals.retireImpossible()
        }
        saveTimer += dt
        if (saveTimer >= AUTOSAVE_SECONDS) {
            saveTimer = 0.0
            persist()
        }
        uiTimer += dt
        if (uiTimer >= UI_REFRESH_SECONDS) refresh()
    }

    // ---------------------------------------------------------------- player actions

    /** The tab on screen, by name; tips about it are not shown as banners. */
    private var visibleTab: String? = null

    fun onTabShown(name: String) {
        visibleTab = name
    }

    /** Starts a run by hand, or rushes compute the team already runs. */
    fun tapGenerator(index: Int) {
        if (state.generators[index].automated) {
            if (engine.rush(index)) {
                play(Sfx.RUSH)
                refresh()
            }
            return
        }
        if (engine.startRun(index)) {
            play(Sfx.TAP)
            refresh()
        }
    }

    /** A tinkle as parameters land in the counter; the screen calls this. */
    fun playCoins() = play(Sfx.COINS)

    /** Swaps an unfinished goal for another, once every few minutes. */
    fun swapGoal(slot: Int) {
        if (engine.rerollGoal(slot)) {
            play(Sfx.TAP)
            refresh()
        }
    }

    fun showDetails(index: Int) {
        detailIndex = index
        refresh()
    }

    fun hideDetails() {
        detailIndex = null
        refresh()
    }

    fun setAutoProcure(on: Boolean) {
        state.autoProcure = on
        saveSoon()
        refresh()
    }

    /** Says who the Procurement perk hired. Research it buys goes by quietly: it would be every few seconds. */
    private fun reportProcurement() {
        val hires = engine.procuredHires.toList()
        engine.procuredHires.clear()
        engine.procuredResearch = 0
        saveSoon()
        if (hires.isNotEmpty()) {
            play(Sfx.UPGRADE)
            if (hires.size == 1) {
                val def = Generators.all[hires.single()]
                showBanner("🤖", "Procurement hired ${def.managerName}", "Your ${GoalBook.plural(def.name)} now train on their own.", BannerTone.BONUS, art = Arts.PERK_PROCUREMENT)
            } else {
                showBanner("🤖", "Procurement hired ${hires.size}", hires.joinToString(", ") { Generators.all[it].managerName }, BannerTone.BONUS, art = Arts.PERK_PROCUREMENT)
            }
        }
        checkAchievements()
        refresh()
    }

    fun buyGenerator(index: Int) {
        val gen = state.generators[index]
        val milestonesBefore = engine.milestonesReached(gen.owned)
        val globalBefore = engine.globalMilestonesReached()
        if (!engine.buyGenerator(index)) return
        play(Sfx.BUY)
        saveSoon()

        if (index > state.highestTierEver) {
            state.highestTierEver = index
            val def = Generators.all[index]
            showBanner(def.icon, "${def.name} online", Story.tierUnlocked[index], BannerTone.STORY, STORY_SECONDS, art = index)
            journal(JournalKind.TIER, "${def.name} online", Story.tierUnlocked[index], index)
            // Let the ticker talk about the new hardware straight away.
            newsTimer = min(newsTimer, 1.5)
        }

        val gainedSpeed = engine.milestonesReached(gen.owned) - milestonesBefore
        if (gainedSpeed > 0) {
            play(Sfx.UPGRADE)
            milestoneBursts[index].intValue++
            buzz(Haptic.MILESTONE)
            val def = Generators.all[index]
            showBanner(
                "⚡",
                "${def.name} × ${engine.previousMilestone(gen.owned)}",
                "Training speed ×${1 shl gainedSpeed}",
                BannerTone.BONUS,
                art = Arts.OVERCLOCK,
            )
        }
        if (engine.globalMilestonesReached() > globalBefore) {
            showBanner(
                "🌐",
                "Lab-wide bonus",
                "Every kind of compute reached ${engine.previousMilestone(state.generators.minOf { it.owned })}: all output ×2",
                BannerTone.BONUS,
            )
        }
        checkAchievements()
        refresh()
    }

    fun setBuyMode(mode: BuyMode) {
        state.buyMode = mode
        refresh()
    }

    fun hireManager(index: Int) {
        if (engine.hireManager(index)) {
            play(Sfx.UPGRADE)
            saveSoon()
            checkAchievements()
            refresh()
        }
    }

    fun buyUpgrade(id: String) {
        if (engine.buyUpgrade(id)) {
            play(Sfx.UPGRADE)
            saveSoon()
            checkAchievements()
            refresh()
        }
    }

    /** Buys every affordable piece of research, cheapest first. */
    fun buyAllResearch() {
        val bought = engine.buyAllResearch()
        if (bought == 0) return
        play(Sfx.UPGRADE)
        saveSoon()
        if (bought > 1) showBanner("💡", "$bought breakthroughs", "Every affordable piece of research, bought.", BannerTone.BONUS, art = Arts.RESEARCH)
        checkAchievements()
        refresh()
    }

    /** Hires every affordable team member, cheapest first. */
    fun hireAll() {
        val hired = engine.hireAll()
        if (hired == 0) return
        play(Sfx.UPGRADE)
        saveSoon()
        if (hired > 1) showBanner("👥", "$hired new hires", "Their compute now trains on its own.", BannerTone.BONUS)
        checkAchievements()
        refresh()
    }

    fun claimGoal(slot: Int) {
        val reward = engine.claimGoal(slot)
        if (reward <= 0.0) return
        fxEvents.tryEmit(FxEvent.Coins("goal:$slot"))
        play(Sfx.BONUS)
        buzz(Haptic.MILESTONE)
        checkAchievements()
        refresh()
    }

    fun buyPerk(id: String) {
        if (engine.buyPerk(id)) {
            play(Sfx.PERK)
            buzz(Haptic.MILESTONE)
            val def = Perks.byId[id]
            val level = engine.perkLevel(id)
            if (def != null) {
                val title = if (def.maxLevel > 1) "${def.name} ${roman(level)}" else def.name
                showBanner(def.icon, title, def.effects[level - 1], BannerTone.RELEASE, art = Arts.perk(id))
                journal(JournalKind.PERK, title, def.effects[level - 1], Perks.all.indexOf(def))
            }
            persist()
            refresh()
        }
    }

    fun collectEvent() {
        val outcome = engine.collectEvent() ?: return
        fxEvents.tryEmit(FxEvent.Burst("viral"))
        if (outcome.paid) fxEvents.tryEmit(FxEvent.Coins("viral", 16))
        play(Sfx.BONUS)
        val art = when (outcome.kind) {
            OutcomeKind.HYPE -> Arts.HYPE
            OutcomeKind.OVERCLOCK -> Arts.OVERCLOCK
            OutcomeKind.GRANT -> Arts.GRANT
            OutcomeKind.TALENT -> outcome.index.takeIf { it >= 0 }
            OutcomeKind.BREAKTHROUGH -> Arts.RESEARCH
        }
        showBanner(outcome.icon, outcome.title, outcome.detail, BannerTone.BONUS, art = art)
        checkAchievements()
        refresh()
    }

    fun shipModel() {
        val multiplier = engine.shipMultiplier()
        val labTime = state.runSeconds
        val record = state.prestiges > 0 && labTime < state.fastestShip
        val gained = engine.prestige()
        if (gained < 1.0) return
        journal(
            JournalKind.SHIP,
            "Model ${state.prestiges} shipped",
            "+${num(gained)} citations after ${Fmt.duration(labTime)} in the lab" +
                (if (record) ", the quickest yet." else ".") +
                " The next lab starts at ${multiplierLabel(multiplier)} output.",
        )
        if (!motionReduced) {
            celebration = Celebration.Launch(System.nanoTime(), num(gained), multiplierLabel(multiplier))
        }
        // The lift-off goes with the launch scene; without it, the shorter fanfare.
        play(if (motionReduced) Sfx.PRESTIGE else Sfx.LAUNCH)
        buzz(Haptic.SHIP)
        popups.forEach { it.value = emptyList() }
        showBanner(
            "🚀",
            "Model shipped!",
            "+${Fmt.number(gained, state.scientific)} citations. A new lab awaits.",
            BannerTone.RELEASE,
            art = Arts.ROCKET,
        )
        checkAchievements()
        persist()
        refresh()
    }

    fun dismissOfflineReport() {
        if (offlineReport?.earnedLabel != null) fxEvents.tryEmit(FxEvent.Coins(Fx.CENTER, 18))
        offlineReport = null
    }

    /** Spends the parameters on the Superintelligence project: the end of this paradigm. */
    fun trainSuperintelligence() {
        if (!engine.finishFinalProject()) return
        journal(
            JournalKind.FINAL,
            "Superintelligence",
            "Paradigm ${roman(state.paradigms + 1)} reaches its end: ${state.prestiges} models shipped, " +
                "${num(state.paradigmEarnings)} parameters collected.",
        )
        play(Sfx.PRESTIGE)
        buzz(Haptic.SHIP)
        ending = EndingUi(
            stats = listOf(
                StatRow("Time played", Fmt.duration(state.playSeconds)),
                StatRow("Parameters collected", num(state.lifetimeEarnings)),
                StatRow("Models shipped", state.prestiges.toString()),
                StatRow("Citations earned", num(state.citationsClaimed + engine.pendingCitations())),
                StatRow("Viral moments caught", state.eventsCaught.toString()),
            ),
            insights = engine.pendingInsights(),
            citationBoostAfterLabel = citationBoostLabel(state.insights + engine.pendingInsights()),
        )
        checkAchievements()
        persist()
        refresh()
    }

    fun dismissEnding() {
        ending = null
    }

    /** Starts over in a new paradigm, for insights. */
    fun shiftParadigm() {
        val gained = engine.paradigmShift()
        if (gained == 0) return
        journal(
            JournalKind.PARADIGM,
            "Paradigm ${roman(state.paradigms + 1)} begins",
            "+$gained insight${if (gained == 1) "" else "s"}. Back to one laptop, with every citation worth more.",
        )
        ending = null
        if (!motionReduced) {
            celebration = Celebration.Warp(
                System.nanoTime(),
                "Paradigm ${roman(state.paradigms + 1)}",
                "+$gained insight${if (gained == 1) "" else "s"}. Every model you ship\nnow earns ${citationBoostLabel(state.insights)} more citations.",
            )
        }
        popups.forEach { it.value = emptyList() }
        play(if (motionReduced) Sfx.PRESTIGE else Sfx.WARP)
        buzz(Haptic.SHIP)
        showBanner(
            "🌌",
            "Paradigm ${roman(state.paradigms + 1)}",
            "+$gained insight${if (gained == 1) "" else "s"}: every ship now earns ${citationBoostLabel(state.insights)} more citations.",
            BannerTone.STORY,
            STORY_SECONDS,
        )
        checkAchievements()
        persist()
        refresh()
    }

    private fun citationBoostLabel(insights: Int): String =
        Fmt.percent(engine.citationGainMultiplier(insights) - 1.0)

    fun claimDaily() {
        val paid = Daily.claim(engine, today()) ?: run {
            daily = null
            return
        }
        daily = null
        fxEvents.tryEmit(FxEvent.Coins(Fx.CENTER, 18))
        play(Sfx.BONUS)
        buzz(Haptic.MILESTONE)
        if (paid.hype) {
            showBanner("🔥", "A week in a row!", "Hype Cycle: ${BoostType.HYPE.effect} for ${engine.boostDuration(BoostType.HYPE).toInt()}s", BannerTone.BONUS, art = Arts.HYPE)
        }
        checkAchievements()
        persist()
        refresh()
    }

    /** The save as one line of text, for the player to keep somewhere safe. */
    fun exportSave(): String {
        persist()
        return SaveCodec.export(state)
    }

    /** Replaces the game with an exported one. Returns false if the text is not a save. */
    fun importSave(text: String): Boolean {
        val loaded = SaveCodec.import(text) ?: return false
        loaded.lastSeen = System.currentTimeMillis()
        replaceState(loaded)
        showBanner("📥", "Save imported", "Welcome back to your lab.", BannerTone.BONUS)
        return true
    }

    fun setSound(on: Boolean) {
        state.soundOn = on
        if (on) play(Sfx.TAP)
        refresh()
    }

    fun setHaptics(on: Boolean) {
        state.hapticsOn = on
        refresh()
    }

    fun setScientific(on: Boolean) {
        state.scientific = on
        refresh()
    }

    fun setReduceMotion(on: Boolean) {
        state.reduceMotion = on
        refresh()
    }

    /** Wipes all progress, keeping only the player's settings. */
    fun hardReset() {
        val fresh = GameState()
        fresh.soundOn = state.soundOn
        fresh.hapticsOn = state.hapticsOn
        fresh.scientific = state.scientific
        fresh.reduceMotion = state.reduceMotion
        replaceState(fresh)
    }

    private fun replaceState(next: GameState) {
        state = next
        engine = GameEngine(state)
        engine.goals.refill()
        recentHeadlines.clear()
        newsTimer = 0.0
        bannerQueue.clear()
        banner = null
        offlineReport = null
        daily = null
        popups.forEach { it.value = emptyList() }
        incomeSamples.clear()
        incomeSnapshot = emptyList()
        detailIndex = null
        journalCacheSize = -1
        startJournal()
        persist()
        refresh()
    }

    // Developer tools (debug builds only) -----------------------------------------

    fun debugGrant() {
        if (!isDebuggable) return
        engine.grant(max(1e6, state.params * 1000.0))
        checkAchievements()
        refresh()
    }

    /** Plays the paradigm warp without ending anything, to check how it looks. */
    fun debugWarp() {
        if (!isDebuggable) return
        play(Sfx.WARP)
        celebration = Celebration.Warp(System.nanoTime(), "Paradigm ${roman(state.paradigms + 2)}", "A preview of the paradigm shift.\nNothing has changed.")
    }

    fun debugTriggerEvent() {
        if (!isDebuggable) return
        engine.triggerEvent()
        play(Sfx.EVENT)
        refresh()
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Turns payouts into floating labels. Every hand-started run gets its own; automated compute
     * that pays out many times a second is bundled into one label every [POPUP_INTERVAL_SECONDS].
     */
    private fun queuePopup(index: Int, earned: Double, dt: Double) {
        popupTimer[index] += dt
        if (earned > 0.0) popupPending[index] += earned
        val pending = popupPending[index]
        if (pending <= 0.0) return
        val automated = state.generators[index].automated
        if (automated && popupTimer[index] < POPUP_INTERVAL_SECONDS) return
        popupPending[index] = 0.0
        popupTimer[index] = 0.0
        val list = popups[index].value
        popups[index].value = (if (list.size >= MAX_POPUPS) list.drop(1) else list) +
            Popup(nextPopupId++, "+${num(pending)}")
    }

    private fun buzz(kind: Haptic) {
        if (state.hapticsOn) haptics.tryEmit(kind)
    }

    private fun play(sfx: Sfx) {
        if (state.soundOn) sounds.play(sfx)
    }

    private fun checkAchievements() {
        val unlocked = engine.checkAchievements()
        if (unlocked.isEmpty()) return
        play(Sfx.ACHIEVEMENT)
        buzz(Haptic.MILESTONE)
        // Several at once (a big grant, a long time away) collapse into one banner instead of a
        // queue that would sit over the bottom of the screen for half a minute.
        if (unlocked.size == 1) {
            val def = unlocked.single()
            showBanner("🏆", def.name, "${def.description} · +1% output", BannerTone.ACHIEVEMENT, art = Arts.TROPHY)
        } else {
            showBanner(
                "🏆",
                "${unlocked.size} achievements unlocked",
                unlocked.joinToString(", ") { it.name } + " · +${unlocked.size}% output",
                BannerTone.ACHIEVEMENT,
                art = Arts.TROPHY,
            )
        }
    }

    private fun showBanner(
        icon: String,
        title: String,
        detail: String,
        tone: BannerTone,
        seconds: Double = BANNER_SECONDS,
        art: Int? = null,
    ) {
        val next = Banner(nextBannerId++, icon, title, detail, tone, seconds, art)
        if (banner == null) {
            banner = next
            bannerSecondsLeft = seconds
        } else {
            if (bannerQueue.size >= MAX_QUEUED_BANNERS) bannerQueue.removeFirst()
            bannerQueue.addLast(next)
        }
    }

    private fun tickBanner(dt: Double) {
        if (banner == null) return
        bannerSecondsLeft -= dt
        if (bannerSecondsLeft <= 0.0) dismissBanner()
    }

    /** Clears the current banner and shows the next queued one, if any. */
    fun dismissBanner() {
        val next = bannerQueue.removeFirstOrNull()
        banner = next
        // Hurry through a backlog so a burst of unlocks does not linger.
        val seconds = next?.seconds ?: BANNER_SECONDS
        bannerSecondsLeft = if (bannerQueue.isEmpty()) seconds else seconds * 0.6
    }

    private fun today(): Long = java.time.LocalDate.now().toEpochDay()

    /** Offers the daily grant once the opening is over and nothing else is on screen. */
    private fun checkDaily() {
        if (daily != null || offlineReport != null || ending != null || celebration != null) return
        if (state.lifetimeEarnings < DAILY_AFTER_EARNED && state.prestiges == 0) return
        val offer = Daily.offer(engine, today()) ?: return
        daily = DailyUi(offer.day, num(offer.parameters), offer.hype)
    }

    private fun nextHeadline() {
        newsTimer = NEWS_SECONDS
        val highest = state.generators.indexOfLast { it.owned > 0 }.coerceAtLeast(0)
        val line = News.next(max(highest, 0), state.prestiges, recentHeadlines, newsRandom)
        recentHeadlines.addLast(line)
        while (recentHeadlines.size > NEWS_MEMORY) recentHeadlines.removeFirst()
        headline = line
    }

    /**
     * One-time pointers, each shown the first moment it becomes relevant. They name the tab to
     * open, since a badge alone does not say what is waiting there.
     */
    private fun checkTips() {
        val gens = state.generators
        fun tip(id: String, icon: String, title: String, detail: String, tab: String? = null) {
            if (!state.tipsShown.add(id)) return
            // Already looking at the tab the tip points to: a banner would only cover it.
            if (tab != null && tab == visibleTab) return
            showBanner(icon, title, detail, BannerTone.TIP, TIP_SECONDS)
        }
        if (gens[0].owned >= BUY_MODE_SHOWN_AT && state.prestiges == 0) {
            tip("buy_mode", "🛒", "Buy in bulk", "Tap BUY ×1 (top right) for ×10, ×100, NEXT (to the next speed boost) or MAX. Hold a Buy button to keep buying.")
        }
        if (gens.indices.any { gens[it].owned > 0 && !gens[it].automated && engine.canAfford(engine.managerCost(it)) }) {
            tip("team", "👥", "You can hire help", "Open Team: a team member runs one kind of compute for you, even while the game is closed.", "TEAM")
        }
        if (Upgrades.all.any { def ->
                def.id !in state.upgrades && engine.canAfford(def.cost) &&
                    (def.generator == UpgradeDef.ALL || gens[def.generator].owned > 0)
            }
        ) {
            tip("research", "💡", "Research is ready", "Open Research for one-off breakthroughs that triple a kind of compute's output.", "RESEARCH")
        }
        if (gens.any { it.automated }) {
            tip("rush", "👆", "Rush your compute", "Tap a hired machine's icon to double its speed for a few seconds. Keep tapping to keep it going.")
        }
        if (engine.shipMultiplier() >= RECOMMENDED_SHIP_MULTIPLIER) {
            tip("ship", "🚀", "Time to ship?", "Shipping your model now would double all output in your next lab. See Release.", "RELEASE")
        }
    }

    private fun refresh() {
        uiTimer = 0.0
        ui = buildUi()
    }

    // ---------------------------------------------------------------- journal

    private fun journal(kind: JournalKind, title: String, text: String, index: Int = -1) {
        state.journal += JournalEntry(System.currentTimeMillis(), kind, title, text, index)
        // Keep the founding entry; drop the oldest after it.
        while (state.journal.size > JOURNAL_MAX) state.journal.removeAt(1)
    }

    /**
     * Opens the journal for a new game, or for a save from before there was one, with what is
     * known about it: the compute it has built and how often it has shipped, undated.
     */
    private fun startJournal() {
        if (state.journal.isNotEmpty()) return
        val now = System.currentTimeMillis()
        val fresh = state.lifetimeEarnings <= 0.0 && state.prestiges == 0
        state.journal += JournalEntry(
            if (fresh) now else 0L,
            JournalKind.START,
            "The lab opens",
            "One gaming laptop in a garage. Every lab starts somewhere.",
            0,
        )
        if (fresh) return
        for (i in 1..state.highestTierEver) {
            state.journal += JournalEntry(0L, JournalKind.TIER, "${Generators.all[i].name} online", Story.tierUnlocked[i], i)
        }
        if (state.prestiges > 0) {
            state.journal += JournalEntry(0L, JournalKind.SHIP, "${state.prestiges} model${if (state.prestiges == 1) "" else "s"} shipped", "Before the journal was kept.")
        }
        state.journal += JournalEntry(now, JournalKind.START, "The journal begins", "From here on, the lab keeps notes.")
    }

    private fun journalUi(): List<JournalUi> {
        if (journalCacheSize == state.journal.size && journalCacheNewest === state.journal.lastOrNull()) return journalCache
        val format = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
        journalCache = state.journal.mapIndexed { i, entry ->
            JournalUi(
                key = i,
                art = when (entry.kind) {
                    JournalKind.START -> 0
                    JournalKind.TIER -> entry.index.coerceIn(0, Generators.size - 1)
                    JournalKind.SHIP -> Arts.ROCKET
                    JournalKind.PERK -> Arts.perk(Perks.all.getOrNull(entry.index)?.id ?: "")
                    JournalKind.FINAL -> Arts.RESEARCH
                    JournalKind.PARADIGM -> Arts.VIRAL
                },
                title = entry.title,
                text = entry.text,
                timeLabel = if (entry.time > 0L) format.format(java.util.Date(entry.time)) else "Before the journal",
            )
        }.asReversed().toList()
        journalCacheSize = state.journal.size
        journalCacheNewest = state.journal.lastOrNull()
        return journalCache
    }

    /** The compute details sheet's contents. */
    private fun buildDetail(i: Int, rates: DoubleArray, income: Double): GeneratorDetailUi {
        val def = Generators.all[i]
        val gen = state.generators[i]
        val reached = engine.milestonesReached(gen.owned)
        val facts = buildList {
            if (gen.owned > 0) {
                add(StatRow("One run takes", Fmt.duration(engine.cycleTime(i))))
                add(StatRow("Each run pays", num(engine.revenuePerCycle(i))))
                add(StatRow("Per second", num(engine.ratePerSecond(i))))
                if (income > 0.0 && rates[i] > 0.0) {
                    val f = rates[i] / income
                    add(StatRow("Share of lab income", if (f < 0.01) "<1%" else "${Math.round(f * 100)}%"))
                }
            }
            add(StatRow("Training speed", "×${1L shl reached}" + if (gen.rush > 0.0) " (rushed ×2)" else ""))
            add(StatRow("Output multiplier", multiplierLabel(engine.profitMultiplier(i))))
            val research = Upgrades.all.filter { it.generator == i }
            add(StatRow("Research", "${research.count { it.id in state.upgrades }} of ${research.size} bought"))
            add(
                StatRow(
                    "Team",
                    if (gen.automated) "${def.managerName}, hired" else "${def.managerName}, ${num(engine.managerCost(i))} to hire",
                ),
            )
            add(StatRow("Next one costs", num(engine.costFor(i, 1))))
        }
        // A short window of milestones: the last two reached and the next four.
        val from = (reached - 2).coerceAtLeast(0)
        val milestones = Milestones.drop(from).take(6).map { it to (gen.owned >= it) }
        return GeneratorDetailUi(
            index = i,
            name = def.name,
            job = def.job,
            owned = gen.owned,
            facts = facts,
            milestones = milestones,
            story = when {
                i == 0 -> "Where every lab starts: a gaming laptop, a garage, and a lot of fan noise."
                i <= state.highestTierEver -> Story.tierUnlocked[i]
                else -> null
            },
        )
    }

    private fun num(value: Double): String = Fmt.number(value, state.scientific)

    private fun roman(n: Int): String {
        val numerals = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
        var rest = n
        val out = StringBuilder()
        for ((value, letters) in numerals) while (rest >= value) { out.append(letters); rest -= value }
        return out.toString()
    }

    private fun buildUi(): UiState {
        val gens = state.generators
        // What the lab is earning right now: automated compute plus anything you have been
        // tapping in the last few seconds.
        val rates = DoubleArray(gens.size)
        var income = 0.0
        for (i in gens.indices) {
            if (gens[i].automated || idleSeconds[i] < MANUAL_INCOME_GRACE_SECONDS) {
                rates[i] = engine.ratePerSecond(i)
                income += rates[i]
            }
        }
        lastIncome = income
        /** How long until the lab can afford [cost] at today's income, if that is worth saying. */
        fun eta(cost: Double): String? {
            if (income <= 0.0 || state.params >= cost) return null
            val seconds = (cost - state.params) / income
            return if (seconds > ETA_MAX_SECONDS) null else Fmt.duration(seconds)
        }
        val highestOwned = gens.indexOfLast { it.owned > 0 }
        val visibleCount = min(Generators.size, highestOwned + 2)

        val generatorRows = ArrayList<GeneratorUi>(visibleCount)
        val managerRows = ArrayList<ManagerUi>(visibleCount)
        var teamBadge = false
        var teamAffordable = 0

        for (i in 0 until visibleCount) {
            val def = Generators.all[i]
            val gen = gens[i]
            val owned = gen.owned > 0
            val cycle = engine.cycleTime(i)
            val continuous = owned && gen.automated && cycle < CONTINUOUS_CYCLE_SECONDS
            val count = engine.purchaseCount(i)
            val cost = engine.costFor(i, count)
            val from = engine.previousMilestone(gen.owned)
            val to = engine.nextMilestone(gen.owned)

            generatorRows += GeneratorUi(
                index = i,
                name = def.name,
                icon = def.icon,
                job = def.job,
                owned = gen.owned,
                running = gen.running,
                automated = gen.automated,
                continuous = continuous,
                revenueLabel = when {
                    !owned -> def.job
                    continuous -> "+${num(engine.ratePerSecond(i))} / sec"
                    else -> "+${num(engine.revenuePerCycle(i))}"
                },
                timeLabel = when {
                    !owned || continuous -> ""
                    // Never "0.0s": a run about to finish still reads as a moment away.
                    gen.running -> Fmt.duration(max(cycle * (1.0 - gen.progress), 0.1))
                    else -> Fmt.duration(cycle)
                },
                buyCount = count,
                costLabel = num(cost),
                canBuy = engine.canAfford(cost),
                milestoneFraction = if (to == null) 1f
                else ((gen.owned - from).toFloat() / (to - from)).coerceIn(0f, 1f),
                milestoneLabel = if (to == null) "max speed" else "speed ×2 at $to",
                etaLabel = eta(cost),
                rush = (gen.rush / Balance.RUSH_MAX).toFloat().coerceIn(0f, 1f),
            )

            val affordable = owned && !gen.automated && engine.canAfford(engine.managerCost(i))
            if (affordable) {
                teamBadge = true
                teamAffordable++
            }
            managerRows += ManagerUi(
                index = i,
                name = def.managerName,
                role = def.managerRole,
                icon = def.icon,
                effect = if (owned) "Runs your ${def.name}s on autopilot"
                else "Build a ${def.name} first",
                costLabel = num(engine.managerCost(i)),
                affordable = affordable,
                hired = gen.automated,
                etaLabel = if (owned && !gen.automated) eta(engine.managerCost(i)) else null,
            )
        }

        val upgradeRows = ArrayList<UpgradeUi>()
        var researchBadge = false
        var researchAffordable = 0
        for (def in Upgrades.all) {
            if (def.id in state.upgrades || !engine.researchVisible(def)) continue
            val global = def.generator == UpgradeDef.ALL
            val affordable = engine.canAfford(def.cost)
            if (affordable) {
                researchBadge = true
                researchAffordable++
            }
            val times = "×${def.multiplier.toInt()}"
            upgradeRows += UpgradeUi(
                id = def.id,
                name = def.name,
                icon = if (global) "🧠" else Generators.all[def.generator].icon,
                art = if (global) Arts.RESEARCH else def.generator,
                effect = if (global) "All output $times"
                else "${Generators.all[def.generator].name} output $times",
                costLabel = num(def.cost),
                affordable = affordable,
                etaLabel = eta(def.cost),
            )
        }

        val pending = engine.pendingCitations()
        val shipMultiplier = engine.shipMultiplier()
        val currentAt = engine.lifetimeForCurrentCitation()
        val nextAt = engine.lifetimeForNextCitation()
        val prestige = PrestigeUi(
            citationsLabel = num(state.citations),
            bonusLabel = Fmt.percent(state.citations * Balance.CITATION_BONUS),
            pendingLabel = num(pending),
            bonusAfterLabel = Fmt.percent((state.citations + pending) * Balance.CITATION_BONUS),
            canShip = pending >= 1.0,
            lifetimeTitle = if (state.paradigms > 0) "Parameters this paradigm" else "Lifetime parameters",
            lifetimeLabel = num(state.paradigmEarnings),
            nextInLabel = num(max(nextAt - state.paradigmEarnings, 0.0)),
            progress = if (nextAt <= currentAt) 0f
            else ((state.paradigmEarnings - currentAt) / (nextAt - currentAt)).toFloat().coerceIn(0f, 1f),
            modelsShipped = state.prestiges,
            multiplierLabel = multiplierLabel(shipMultiplier),
            recommended = shipMultiplier >= RECOMMENDED_SHIP_MULTIPLIER,
            insightsLabel = if (state.insights > 0) {
                "Paradigm ${roman(state.paradigms + 1)} · ${state.insights} insight${if (state.insights == 1) "" else "s"}: " +
                    "every ship earns ${citationBoostLabel(state.insights)} more citations."
            } else {
                null
            },
            runTimeLabel = Fmt.duration(state.runSeconds),
            paceLabel = if (state.runSeconds >= 60.0 && pending >= 1.0) "${num(pending / state.runSeconds * 3600.0)} / hour" else null,
            fastestLabel = if (state.fastestShip > 0.0) Fmt.duration(state.fastestShip) else null,
            spendableAfterLabel = num(engine.availableCitations() + pending),
            // Only perks shipping puts in reach: ones affordable already are not news.
            perksWithinReach = Perks.all.filter { def ->
                val cost = engine.perkCost(def.id)
                cost != null && cost > engine.availableCitations() && cost <= engine.availableCitations() + pending
            }.map { def -> if (def.maxLevel > 1 && engine.perkLevel(def.id) > 0) "${def.name} ${roman(engine.perkLevel(def.id) + 1)}" else def.name },
        )

        val achievementRows = Achievements.all.map {
            val unlocked = it.id in state.achievements
            AchievementUi(it.id, it.name, it.description, unlocked, if (unlocked) 1f else it.progress(state))
        }

        val spendable = engine.availableCitations()
        var perkBadge = false
        val perkRows = Perks.all.map { def ->
            val level = engine.perkLevel(def.id)
            val cost = engine.perkCost(def.id)
            val affordable = cost != null && spendable >= cost
            if (affordable) perkBadge = true
            PerkUi(
                id = def.id,
                icon = def.icon,
                art = Arts.perk(def.id),
                name = def.name,
                levelLabel = if (level == 0) "Not owned" else "Level $level of ${def.maxLevel}",
                current = if (level == 0) null else def.effects[level - 1],
                next = def.effects.getOrNull(level),
                costLabel = cost?.let { num(it) },
                affordable = affordable,
                switchedOn = if (def.id == Perks.PROCUREMENT && level > 0) state.autoProcure else null,
            )
        }

        val swapLeft = engine.rerollSecondsLeft()
        val goalRows = state.goals.mapIndexed { slot, goal ->
            val book = engine.goals
            val done = book.isDone(goal)
            val have = (book.value(goal) - goal.start).coerceAtLeast(0.0)
            val need = goal.target - goal.start
            GoalUi(
                slot = slot,
                icon = GoalBook.icon(goal),
                art = when (goal.kind) {
                    GoalKind.OWN, GoalKind.HIRE -> goal.index
                    GoalKind.RESEARCH -> Arts.RESEARCH
                    GoalKind.VIRAL -> Arts.VIRAL
                    GoalKind.EARN -> Arts.GRANT
                    GoalKind.TAPS -> null
                },
                text = GoalBook.describe(goal, state.scientific),
                fraction = book.fraction(goal),
                progressLabel = when (goal.kind) {
                    GoalKind.HIRE -> ""
                    GoalKind.OWN -> if (goal.target <= 1.0) "" else "${goal.start.toLong() + have.toLong()} / ${goal.target.toLong()}"
                    GoalKind.EARN -> "${num(have)} / ${num(need)}"
                    else -> "${have.toLong()} / ${need.toLong()}"
                },
                done = done,
                rewardLabel = "+${num(book.reward(goal))}",
                canSwap = !done && swapLeft <= 0.0,
            )
        }

        val stats = listOf(
            StatRow("Parameters this run", num(state.runEarnings)),
            StatRow("Lifetime parameters", num(state.lifetimeEarnings)),
            StatRow("Best income", "${num(state.bestIncome)} / sec"),
            StatRow("Training runs completed", num(state.runsCompleted)),
            StatRow("Taps on compute", num(state.taps.toDouble())),
            StatRow("Models shipped", state.prestiges.toString()),
            StatRow("Citations", num(state.citations)),
            StatRow("Paradigm", roman(state.paradigms + 1)),
            StatRow("Insights", state.insights.toString()),
            StatRow("Viral moments caught", state.eventsCaught.toString()),
            StatRow("Goals completed", state.goalsCompleted.toString()),
            StatRow("Research this run", "${state.upgrades.size} / ${Upgrades.all.size}"),
            StatRow("Achievements", "${state.achievements.size} / ${Achievements.all.size}"),
            StatRow("Time played", Fmt.duration(state.playSeconds)),
            StatRow("This lab", Fmt.duration(state.runSeconds)),
            StatRow("Quickest ship", if (state.fastestShip > 0.0) Fmt.duration(state.fastestShip) else "—"),
        )

        val multipliers = buildList {
            if (state.citations > 0) add(StatRow("Citations", multiplierLabel(engine.citationMultiplier())))
            val peer = engine.perkLevel(Perks.PEER_REVIEW)
            if (peer > 0) add(StatRow("Peer Review perk", multiplierLabel(Math.pow(2.0, peer.toDouble()))))
            val labWide = engine.globalMilestonesReached()
            if (labWide > 0) add(StatRow("Lab-wide bonus", multiplierLabel(Math.pow(2.0, labWide.toDouble()))))
            val globalResearch = state.upgrades.mapNotNull { Upgrades.byId[it] }
                .filter { it.generator == UpgradeDef.ALL }
                .fold(1.0) { acc, def -> acc * def.multiplier }
            if (globalResearch > 1.0) add(StatRow("Lab-wide research", multiplierLabel(globalResearch)))
            if (state.achievements.isNotEmpty()) add(StatRow("Achievements", multiplierLabel(engine.achievementMultiplier())))
            when (state.boost) {
                BoostType.HYPE -> add(StatRow("Hype Cycle (now)", "×7"))
                BoostType.OVERCLOCK -> add(StatRow("Overclock (now)", "×3 speed"))
                null -> Unit
            }
        }
        val incomeShares = if (income <= 0.0) emptyList() else gens.indices
            .filter { rates[it] > 0.0 }
            .sortedByDescending { rates[it] }
            .map { i ->
                val f = rates[i] / income
                ShareUi(i, Generators.all[i].name, f.toFloat(), if (f < 0.01) "<1%" else "${Math.round(f * 100)}%")
            }

        val boost = state.boost?.let {
            BoostUi(it.icon, Arts.boost(it), it.title, it.effect, "${ceil(state.boostRemaining).toInt()}s")
        }

        val lowest = gens.minOf { it.owned }
        val kindsBuilt = gens.count { it.owned > 0 }
        val labBonusTarget = engine.nextMilestone(lowest)
        val labBonus = if (kindsBuilt < LAB_BONUS_SHOWN_AT_KINDS || labBonusTarget == null) null else LabBonusUi(
            target = labBonusTarget,
            kindsThere = gens.count { it.owned >= labBonusTarget },
            kindsTotal = gens.size,
            timesEarned = engine.globalMilestonesReached(),
        )

        return UiState(
            params = state.params,
            paramsLabel = num(state.params),
            incomeLabel = if (income > 0.0) "+${num(income)} / sec" else null,
            citationBonusLabel = if (state.citations > 0) Fmt.percent(state.citations * Balance.CITATION_BONUS) else null,
            showHint = state.lifetimeEarnings < HINT_UNTIL_EARNED && state.prestiges == 0,
            buyMode = state.buyMode,
            showBuyMode = state.buyMode != BuyMode.X1 || state.prestiges > 0 ||
                gens.any { it.owned >= BUY_MODE_SHOWN_AT },
            labBonus = labBonus,
            goals = goalRows,
            generators = generatorRows,
            hiddenGenerators = Generators.size - visibleCount,
            upgrades = upgradeRows,
            upgradesOwned = state.upgrades.size,
            upgradesTotal = Upgrades.all.size,
            researchAffordable = researchAffordable,
            teamAffordable = teamAffordable,
            managers = managerRows,
            prestige = prestige,
            perks = perkRows,
            spendableLabel = num(spendable),
            achievements = achievementRows,
            achievementsUnlocked = state.achievements.size,
            achievementBonusLabel = Fmt.percent(state.achievements.size * Balance.ACHIEVEMENT_BONUS),
            stats = stats,
            multipliers = multipliers,
            incomeShares = incomeShares,
            settings = SettingsUi(state.soundOn, state.hapticsOn, state.scientific, state.reduceMotion),
            boost = boost,
            eventVisible = state.eventActive,
            eventFraction = (state.eventRemaining / Balance.EVENT_VISIBLE_SECONDS).toFloat().coerceIn(0f, 1f),
            researchBadge = researchBadge,
            teamBadge = teamBadge,
            releaseBadge = shipMultiplier >= RECOMMENDED_SHIP_MULTIPLIER || perkBadge,
            finalProject = if (engine.finalProjectUnlocked()) {
                FinalProjectUi(
                    costLabel = num(Balance.FINAL_PROJECT_COST),
                    fraction = (state.params / Balance.FINAL_PROJECT_COST).toFloat().coerceIn(0f, 1f),
                    affordable = engine.canFinishFinalProject(),
                    done = state.finalDone,
                    insights = engine.pendingInsights(),
                    citationBoostAfterLabel = citationBoostLabel(state.insights + engine.pendingInsights()),
                )
            } else {
                null
            },
            eraLabel = ERAS[highestOwned.coerceAtLeast(0)],
            era = highestOwned.coerceAtLeast(0) / 2,
            swapLabel = if (swapLeft > 0.0) "Swap a goal again in ${Fmt.duration(swapLeft)}" else null,
            incomeHistory = incomeSnapshot,
            journal = journalUi(),
            detail = detailIndex?.let { buildDetail(it, rates, income) },
        )
    }

    private fun multiplierLabel(m: Double): String = when {
        m < 10.0 -> "×" + String.format(java.util.Locale.US, "%.2f", m)
        m < 100.0 -> "×" + String.format(java.util.Locale.US, "%.1f", m)
        else -> "×" + num(m)
    }

    private companion object {
        const val UI_REFRESH_SECONDS = 0.1
        /** Waits longer than this are not worth a countdown on a button. */
        const val ETA_MAX_SECONDS = 7 * 24 * 3600.0
        const val POPUP_INTERVAL_SECONDS = 0.9
        const val MAX_POPUPS = 3
        /** A manual run that ended this recently still counts toward the income readout. */
        const val MANUAL_INCOME_GRACE_SECONDS = 3.0
        /** Shipping is suggested once it would at least double output. */
        const val RECOMMENDED_SHIP_MULTIPLIER = 2.0
        /** Bulk buying appears once you own this many of something. */
        const val BUY_MODE_SHOWN_AT = 10
        /** The lab-wide bonus card appears once this many kinds of compute are built. */
        const val LAB_BONUS_SHOWN_AT_KINDS = 4
        const val AUTOSAVE_SECONDS = 15.0
        const val SAVE_SOON_SECONDS = 1.0
        const val OFFLINE_REPORT_SECONDS = 60.0
        const val BANNER_SECONDS = 2.8
        const val MAX_QUEUED_BANNERS = 6
        /** Below this, a run is over before the bar can be read, so show a steady stream. */
        const val CONTINUOUS_CYCLE_SECONDS = 0.3
        const val HINT_UNTIL_EARNED = 6.0
        const val TIP_SECONDS = 6.0
        /** Era names by the biggest compute this lab owns. */
        val ERAS = listOf(
            "Garage era", "Garage era", "Startup era", "Startup era", "Hyperscaler era",
            "Hyperscaler era", "Megaproject era", "Megaproject era", "Stellar era", "Stellar era",
        )
        /** The daily grant waits until the player has found their feet. */
        const val DAILY_AFTER_EARNED = 1_000.0
        const val OFFLINE_BREAKDOWN_ROWS = 3
        /** Away this long with no team: nudge toward hiring. */
        const val IDLE_NUDGE_SECONDS = 5 * 60.0
        const val IDLE_NUDGE_AFTER_EARNED = 500.0
        const val STORY_SECONDS = 6.5
        const val NEWS_SECONDS = 15.0
        /** The income chart takes a reading this often... */
        const val INCOME_SAMPLE_SECONDS = 5.0
        /** ...and keeps this many: ten minutes. */
        const val INCOME_SAMPLES = 120
        const val JOURNAL_MAX = 300
        /** Headlines remembered to avoid repeats. */
        const val NEWS_MEMORY = 12
    }
}
