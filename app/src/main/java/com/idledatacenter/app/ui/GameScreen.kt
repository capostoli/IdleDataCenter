package com.idledatacenter.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.ui.unit.TextUnit
import com.idledatacenter.app.game.Fmt
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import com.idledatacenter.app.GameViewModel
import com.idledatacenter.app.Haptic
import com.idledatacenter.app.game.BuyMode
import com.idledatacenter.app.game.next
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

private enum class Tab(val label: String, val icon: String) {
    LAB("Lab", "🧪"),
    RESEARCH("Research", "💡"),
    TEAM("Team", "👥"),
    RELEASE("Release", "🚀"),
    MORE("More", "🏆"),
}

/** Longest step the simulation takes in one frame. Longer gaps are handled as offline time. */
private const val MAX_FRAME_SECONDS = 0.25

@Composable
fun GameScreen(viewModel: GameViewModel) {
    val ui = viewModel.ui
    var tab by rememberSaveable { mutableStateOf(Tab.LAB) }
    var confirmingShift by remember { mutableStateOf(false) }
    val tabStates = rememberSaveableStateHolder()

    // Strong haptics for big moments; taps already give their own light tick.
    val view = LocalView.current
    LaunchedEffect(viewModel) {
        viewModel.haptics.collect { kind ->
            view.performHapticFeedback(
                when (kind) {
                    Haptic.MILESTONE -> HapticFeedbackConstants.CONFIRM
                    Haptic.SHIP -> HapticFeedbackConstants.LONG_PRESS
                },
            )
        }
    }

    LaunchedEffect(tab) { viewModel.onTabShown(tab.name) }

    // Back from any other tab returns to the Lab; back on the Lab leaves the game as usual.
    BackHandler(enabled = tab != Tab.LAB) { tab = Tab.LAB }

    // The game loop: one engine step per display frame.
    LaunchedEffect(viewModel) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.0 else (now - last) / 1_000_000_000.0
                last = now
                viewModel.onFrame(dt.coerceIn(0.0, MAX_FRAME_SECONDS))
            }
        }
    }

    CompositionLocalProvider(LocalHapticsEnabled provides ui.settings.hapticsOn) {
        Scaffold(
            containerColor = Palette.Background,
            topBar = {
                Header(
                    ui = ui,
                    headline = viewModel.headline,
                    showBuyMode = tab == Tab.LAB && ui.showBuyMode,
                    onCycleBuyMode = { viewModel.setBuyMode(ui.buyMode.next()) },
                )
            },
            bottomBar = {
                BottomBar(
                    selected = tab,
                    onSelect = { tab = it },
                    researchBadge = ui.researchBadge,
                    teamBadge = ui.teamBadge,
                    releaseBadge = ui.releaseBadge,
                )
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                // Each tab keeps its own scroll position and sub-section while you are on another.
                tabStates.SaveableStateProvider(tab) {
                    when (tab) {
                        Tab.LAB -> LabTab(
                            ui = ui,
                            progress = viewModel.progress,
                            popups = viewModel.popups,
                            bursts = viewModel.milestoneBursts,
                            onRun = viewModel::tapGenerator,
                            onBuy = viewModel::buyGenerator,
                            onClaimGoal = viewModel::claimGoal,
                            onTrainFinal = viewModel::trainSuperintelligence,
                            onShiftParadigm = { confirmingShift = true },
                        )
                        Tab.RESEARCH -> ResearchTab(ui, onBuy = viewModel::buyUpgrade, onBuyAll = viewModel::buyAllResearch)
                        Tab.TEAM -> TeamTab(ui, onHire = viewModel::hireManager, onHireAll = viewModel::hireAll)
                        Tab.RELEASE -> ReleaseTab(ui, onShip = viewModel::shipModel, onBuyPerk = viewModel::buyPerk)
                        Tab.MORE -> MoreTab(
                            ui = ui,
                            isDebuggable = viewModel.isDebuggable,
                            onSound = viewModel::setSound,
                            onHaptics = viewModel::setHaptics,
                            onScientific = viewModel::setScientific,
                            onHardReset = viewModel::hardReset,
                            onExport = viewModel::exportSave,
                            onImport = viewModel::importSave,
                            onDebugGrant = viewModel::debugGrant,
                            onDebugEvent = viewModel::debugTriggerEvent,
                        )
                    }
                }

                // Overlays live at the bottom, toast-style, so they never cover the controls at
                // the top of a tab. The bubble rides above the banner when both are showing.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    EventBubble(
                        visible = ui.eventVisible,
                        fraction = ui.eventFraction,
                        onClick = viewModel::collectEvent,
                    )
                    BannerHost(
                        banner = viewModel.banner,
                        onDismiss = viewModel::dismissBanner,
                    )
                }
            }
        }

        viewModel.offlineReport?.let { report ->
            OfflineDialog(report, onDismiss = viewModel::dismissOfflineReport)
        }
        // The daily grant waits its turn behind any other dialog rather than stacking on top.
        val dailyOffer = viewModel.daily
        if (dailyOffer != null && viewModel.offlineReport == null && viewModel.ending == null && !confirmingShift) {
            DailyDialog(dailyOffer, onCollect = viewModel::claimDaily)
        }
        viewModel.ending?.let { ending ->
            EndingDialog(
                ending,
                onShift = { confirmingShift = true },
                onKeepPlaying = viewModel::dismissEnding,
            )
        }
        val project = ui.finalProject
        if (confirmingShift && project != null) {
            AlertDialog(
                onDismissRequest = { confirmingShift = false },
                containerColor = Palette.SurfaceHigh,
                titleContentColor = Palette.Text,
                textContentColor = Palette.Text,
                title = { Text("Begin a new paradigm?") },
                text = {
                    Text(
                        "Your lab, citations and perks start over. You keep achievements, stats and " +
                            "insights, and gain ${project.insights} more: every model you ship will earn " +
                            "${project.citationBoostAfterLabel} more citations.",
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        confirmingShift = false
                        viewModel.shiftParadigm()
                    }) { Text("Begin", color = Palette.Violet, fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmingShift = false }) { Text("Not yet", color = Palette.TextDim) }
                },
            )
        }
    }
}

@Composable
private fun OfflineDialog(report: OfflineReport, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.SurfaceHigh,
        titleContentColor = Palette.Text,
        textContentColor = Palette.Text,
        title = { Text("While you were away") },
        text = {
            Column {
                if (report.earnedLabel == null) {
                    Text(
                        text = "You were gone ${report.awayLabel}, but nobody was hired, so nothing was trained. " +
                            "Hire a team member on the Team tab and your lab keeps working while you are away.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                    return@Column
                }
                Text(
                    text = "Your team kept training for ${report.awayLabel}.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "+${report.earnedLabel}",
                    color = Palette.Teal,
                    fontWeight = FontWeight.Black,
                    fontSize = 32.sp,
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                )
                Text("parameters collected", color = Palette.TextDim, fontSize = 13.sp)
                if (report.breakdown.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    for (row in report.breakdown) {
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(row.label, color = Palette.TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(row.value, color = Palette.Text, fontSize = 13.sp, style = MaterialTheme.typography.bodyMedium.tabular())
                        }
                    }
                }
                if (report.capped) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Your lab stops after ${report.capLabel} unattended. The Night Shift perk keeps it going longer.",
                        color = Palette.Amber,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (report.earnedLabel == null) "Got it" else "Nice", color = Palette.Teal, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun EndingDialog(ending: EndingUi, onShift: () -> Unit, onKeepPlaying: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepPlaying,
        containerColor = Palette.SurfaceHigh,
        titleContentColor = Palette.Text,
        textContentColor = Palette.Text,
        icon = { ArtImage(Arts.RESEARCH, 88.dp) },
        title = { Text("Superintelligence") },
        text = {
            Column {
                Text(
                    text = "It started on a gaming laptop. Now a swarm around the sun trains a mind " +
                        "that has read every paper you shipped. Its first suggestion: start again, " +
                        "but think about the problem differently.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(12.dp))
                for (row in ending.stats) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(row.label, color = Palette.TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(row.value, color = Palette.Text, fontSize = 13.sp, style = MaterialTheme.typography.bodyMedium.tabular())
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "A new paradigm gives you ${ending.insights} insight${if (ending.insights == 1) "" else "s"}: " +
                        "every model you ship will earn ${ending.citationBoostAfterLabel} more citations.",
                    color = Palette.Violet,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onShift) {
                Text("New paradigm", color = Palette.Violet, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepPlaying) { Text("Keep playing", color = Palette.TextDim) }
        },
    )
}

@Composable
private fun DailyDialog(daily: DailyUi, onCollect: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCollect,
        containerColor = Palette.SurfaceHigh,
        titleContentColor = Palette.Text,
        textContentColor = Palette.Text,
        title = { Text("Daily compute grant") },
        text = {
            Column {
                Text(
                    text = "Come back every day to climb the ladder. Miss a day and it starts again.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    for (step in 1..7) {
                        val reached = step <= daily.day
                        val today = step == daily.day
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        today -> Palette.Teal
                                        reached -> Palette.Teal.copy(alpha = 0.3f)
                                        else -> Palette.Surface
                                    },
                                )
                                .border(1.dp, if (step == 7) Palette.AmberDeep else Color.Transparent, RoundedCornerShape(8.dp)),
                        ) {
                            Text(
                                text = if (step == 7) "🔥" else step.toString(),
                                color = if (today) Palette.Background else Palette.Text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Day ${daily.day} of 7",
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                )
                Text(
                    text = "+${daily.rewardLabel}",
                    color = Palette.Teal,
                    fontWeight = FontWeight.Black,
                    fontSize = 32.sp,
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                )
                Text(
                    text = if (daily.hype) "parameters and a Hype Cycle" else "parameters",
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCollect) {
                Text("Collect", color = Palette.Teal, fontWeight = FontWeight.Bold)
            }
        },
    )
}

// ------------------------------------------------------------------------ header

@Composable
private fun Header(ui: UiState, headline: String, showBuyMode: Boolean, onCycleBuyMode: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF14203F), Palette.Background)))
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "PARAMETERS · ${ui.eraLabel.uppercase()}",
                color = Palette.TextDim,
                maxLines = 1,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.6.sp,
                modifier = Modifier.weight(1f),
            )
            // Always laid out so the header never changes height; only shown on the Lab tab
            // once bulk buying is worth having.
            BuyModeChip(
                mode = ui.buyMode,
                visible = showBuyMode,
                onClick = onCycleBuyMode,
            )
        }
        RollingCounter(
            value = ui.params,
            scientific = ui.settings.scientific,
            color = Palette.Teal,
            fontSize = 40.sp,
        )
        // Fixed height, so the boost and citation pills appearing never nudge the screen down.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(30.dp)) {
            Text(
                text = ui.incomeLabel ?: "Tap your compute to start training",
                color = if (ui.incomeLabel != null) Palette.Text else Palette.TextDim,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium.tabular(),
            )
            Spacer(Modifier.weight(1f))
            if (ui.boost != null) {
                Pill(
                    text = "${ui.boost.icon} ${ui.boost.effect} · ${ui.boost.secondsLabel}",
                    color = Palette.Amber,
                )
            }
            if (ui.citationBonusLabel != null) {
                Spacer(Modifier.width(6.dp))
                Pill(text = "📜 ${ui.citationBonusLabel}", color = Palette.Violet)
            }
        }
        Spacer(Modifier.height(6.dp))
        NewsTicker(headline)
    }
}

/** One satirical headline at a time; long ones scroll past like a TV news crawl. */
@Composable
private fun NewsTicker(headline: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Palette.Surface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = "NEWS",
            color = Palette.TextOnAccent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Palette.Amber)
                .padding(horizontal = 5.dp, vertical = 1.dp),
        )
        Spacer(Modifier.width(8.dp))
        AnimatedContent(
            targetState = headline,
            transitionSpec = {
                (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
            },
            modifier = Modifier.weight(1f),
            label = "headline",
        ) { line ->
            Text(
                text = line,
                color = Palette.TextDim,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = 1_500,
                    repeatDelayMillis = 2_000,
                    velocity = 40.dp,
                ),
            )
        }
    }
}

/** One button that cycles ×1 → ×10 → ×100 → MAX. */
@Composable
private fun BuyModeChip(mode: BuyMode, visible: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .alpha(if (visible) 1f else 0f)
            .clip(RoundedCornerShape(10.dp))
            .background(Palette.Amber.copy(alpha = 0.14f))
            .border(1.dp, Palette.Amber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .clickable(enabled = visible, role = Role.Button, onClick = hapticClick(onClick))
            .semantics { contentDescription = "Buy amount ${mode.label}. Tap to change." }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("BUY", color = Palette.TextDim, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = mode.label,
            color = Palette.Amber,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.labelLarge.tabular(),
            modifier = Modifier.width(44.dp),
        )
    }
}

@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        style = MaterialTheme.typography.labelMedium.tabular(),
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

// ------------------------------------------------------------------------ bottom bar

@Composable
private fun BottomBar(
    selected: Tab,
    onSelect: (Tab) -> Unit,
    researchBadge: Boolean,
    teamBadge: Boolean,
    releaseBadge: Boolean,
) {
    NavigationBar(containerColor = Palette.Surface, tonalElevation = 0.dp) {
        for (tab in Tab.entries) {
            val badge = when (tab) {
                Tab.RESEARCH -> researchBadge
                Tab.TEAM -> teamBadge
                Tab.RELEASE -> releaseBadge
                else -> false
            }
            NavigationBarItem(
                selected = tab == selected,
                onClick = hapticClick { onSelect(tab) },
                icon = {
                    Box {
                        Text(tab.icon, fontSize = 20.sp)
                        if (badge) {
                            // Something on this tab is affordable right now.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Palette.Amber)
                                    .border(1.5.dp, Palette.Surface, CircleShape),
                            )
                        }
                    }
                },
                label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = Palette.SurfaceHigh,
                    selectedTextColor = Palette.Teal,
                    unselectedTextColor = Palette.TextDim,
                ),
            )
        }
    }
}

// ------------------------------------------------------------------------ viral moment

/** The tappable bonus that pops up every couple of minutes, with a ring that counts down. */
@Composable
private fun EventBubble(
    visible: Boolean,
    fraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = scaleIn() + fadeIn(),
        exit = scaleOut() + fadeOut(),
        modifier = modifier,
    ) {
        val pulse by rememberInfiniteTransition(label = "viral").animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
            label = "viralScale",
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }
                    .drawBehind {
                        val stroke = 4.dp.toPx()
                        drawArc(
                            color = Palette.Amber,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction,
                            useCenter = false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF4A3B7A), Palette.SurfaceHigh)))
                    .clickable(role = Role.Button, onClick = hapticClick(onClick))
                    .semantics { contentDescription = "Collect the viral moment bonus" },
                contentAlignment = Alignment.Center,
            ) {
                ArtImage(Arts.VIRAL, 46.dp)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Viral moment!",
                color = Palette.Amber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Palette.Background.copy(alpha = 0.9f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

// ------------------------------------------------------------------------ banners

@Composable
private fun BannerHost(banner: Banner?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    // Remember the last banner so it can still be drawn while it slides away.
    val last = remember { arrayOfNulls<Banner>(1) }
    if (banner != null) last[0] = banner
    val shown = last[0]

    AnimatedVisibility(
        visible = banner != null,
        enter = expandVertically() + slideInVertically { it } + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier.padding(top = 8.dp),
    ) {
        if (shown != null) {
            val accent = when (shown.tone) {
                BannerTone.ACHIEVEMENT -> Palette.Amber
                BannerTone.BONUS -> Palette.Teal
                BannerTone.RELEASE -> Palette.Violet
                BannerTone.TIP -> Palette.Teal
                BannerTone.STORY -> Palette.Violet
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Palette.SurfaceHigh)
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    // Banners float over the end of the list, so let a tap clear them early.
                    .clickable(onClickLabel = "Dismiss", onClick = onDismiss)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (shown.art != null) ArtImage(shown.art, 34.dp) else Text(shown.icon, fontSize = 24.sp)
                Column(modifier = Modifier.padding(start = 12.dp)) {
                    Text(
                        text = shown.title,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = shown.detail,
                        color = Palette.Text,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * The parameter total. Small changes show at once; a big jump (a grant, a return from offline)
 * rolls up over half a second so the gain registers.
 */
@Composable
private fun RollingCounter(value: Double, scientific: Boolean, color: Color, fontSize: TextUnit) {
    var shown by remember { mutableDoubleStateOf(value) }
    LaunchedEffect(value) {
        val start = shown
        if (value <= start || value - start < start * 0.08 + 1.0) {
            shown = value
            return@LaunchedEffect
        }
        Animatable(0f).animateTo(1f, tween(550, easing = FastOutSlowInEasing)) {
            shown = start + (value - start) * this.value
        }
    }
    Text(
        text = Fmt.number(shown, scientific),
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = fontSize * 1.15f,
        maxLines = 1,
        style = MaterialTheme.typography.displaySmall.tabular(),
    )
}
