package com.idledatacenter.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular
import kotlin.math.cos
import kotlin.math.sin

/**
 * Space kept free at the bottom of every list, so the last row can always be scrolled clear of
 * the viral-moment bubble and banners that float there.
 */
val ListPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 120.dp)

@Composable
fun LabTab(
    ui: UiState,
    progress: List<FloatState>,
    popups: List<State<List<Popup>>>,
    bursts: List<IntState>,
    onRun: (Int) -> Unit,
    onBuy: (Int) -> Unit,
    onClaimGoal: (Int) -> Unit,
    onTrainFinal: () -> Unit = {},
    onShiftParadigm: () -> Unit = {},
    onSwapGoal: (Int) -> Unit = {},
    onDetails: (Int) -> Unit = {},
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (ui.goals.isNotEmpty()) {
            item(key = "goals") { GoalsCard(ui.goals, ui.swapLabel, onClaimGoal, onSwapGoal) }
        }
        items(ui.generators, key = { it.index }) { generator ->
            GeneratorCard(
                generator = generator,
                progress = progress[generator.index],
                popups = popups[generator.index],
                burst = bursts[generator.index],
                showTapHint = ui.showHint && generator.index == 0,
                onRun = onRun,
                onBuy = onBuy,
                onDetails = onDetails,
            )
        }

        ui.finalProject?.let { project ->
            item(key = "final") { FinalProjectCard(project, onTrainFinal, onShiftParadigm) }
        }

        ui.labBonus?.let { bonus ->
            item(key = "lab-bonus") { LabBonusCard(bonus) }
        }

        if (ui.hiddenGenerators > 0) {
            item(key = "hidden") {
                Text(
                    text = "🔒  ${ui.hiddenGenerators} more kinds of compute to discover",
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun GeneratorCard(
    generator: GeneratorUi,
    progress: FloatState,
    popups: State<List<Popup>>,
    burst: IntState,
    showTapHint: Boolean,
    onRun: (Int) -> Unit,
    onBuy: (Int) -> Unit,
    onDetails: (Int) -> Unit,
) {
    val owned = generator.owned > 0
    // Manual compute starts a run; compute the team runs gets rushed.
    val canTap = owned

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(72.dp),
            ) {
                RunButton(
                    index = generator.index,
                    name = generator.name,
                    dimmed = !owned,
                    canTap = canTap,
                    automated = generator.automated,
                    rush = generator.rush,
                    inviting = canTap && !generator.automated && !generator.running,
                    burst = burst,
                    onClick = { onRun(generator.index) },
                )
                Spacer(Modifier.height(6.dp))
                if (showTapHint) {
                    TapHint()
                } else {
                    OwnedCount(generator.owned)
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // The name opens the details sheet; the small "i" says so.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button, onClick = hapticClick { onDetails(generator.index) })
                            .semantics { contentDescription = "Details for ${generator.name}" }
                            .padding(vertical = 2.dp),
                    ) {
                        Text(
                            text = generator.name,
                            color = if (owned) Palette.Text else Palette.TextDim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        InfoDot()
                    }
                    when {
                        owned && generator.rush > 0f -> Tag("RUSH ×2", Palette.Amber)
                        owned && generator.automated -> Tag("AUTO", Palette.Teal)
                    }
                }
                Spacer(Modifier.height(6.dp))

                if (owned) {
                    Box {
                        RunBar(
                            progress = { progress.floatValue },
                            continuous = generator.continuous,
                            label = generator.revenueLabel,
                            trailing = generator.timeLabel,
                        )
                        PayoutPopups(popups, Modifier.align(Alignment.CenterEnd))
                    }
                    Spacer(Modifier.height(5.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ThinBar(
                            fraction = generator.milestoneFraction,
                            color = Palette.Violet,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = generator.milestoneLabel,
                            color = Palette.TextDim,
                            fontSize = 11.sp,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                        )
                    }
                } else {
                    Text(
                        text = generator.job,
                        color = Palette.TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                Spacer(Modifier.height(8.dp))
                val fx = LocalFx.current
                val anchor = "buy:${generator.index}"
                ActionButton(
                    title = when {
                        owned -> "Buy ×${generator.buyCount}"
                        generator.buyCount > 1 -> "Build ×${generator.buyCount}"
                        else -> "Build"
                    },
                    detail = generator.costLabel,
                    enabled = generator.canBuy,
                    onClick = {
                        // A fizz of sparks off the button for every purchase.
                        fx.sparkle(anchor)
                        onBuy(generator.index)
                    },
                    eta = generator.etaLabel,
                    repeatOnHold = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fxAnchor(fx, anchor),
                )
            }
        }
    }
}

/** "× 25" that pops when it goes up, so a purchase is felt as well as seen. */
@Composable
private fun OwnedCount(owned: Int) {
    val scale = remember { Animatable(1f) }
    val previous = remember { mutableIntStateOf(owned) }
    LaunchedEffect(owned) {
        if (owned > previous.intValue) {
            scale.snapTo(1.35f)
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
        previous.intValue = owned
    }
    Text(
        text = if (owned > 0) "× $owned" else "—",
        color = if (owned > 0) Palette.Text else Palette.TextDim,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        style = MaterialTheme.typography.bodyMedium.tabular(),
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    )
}

/** "+1.2K" labels that drift up from the end of the run bar and fade. */
@Composable
private fun PayoutPopups(popups: State<List<Popup>>, modifier: Modifier = Modifier) {
    Box(modifier = modifier.padding(end = 44.dp)) {
        for (popup in popups.value) {
            key(popup.id) {
                val t = remember { Animatable(0f) }
                LaunchedEffect(Unit) { t.animateTo(1f, tween(950, easing = LinearOutSlowInEasing)) }
                if (t.value < 1f) {
                    Text(
                        text = popup.text,
                        color = Palette.Teal,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        modifier = Modifier.graphicsLayer {
                            translationY = -t.value * 30.dp.toPx()
                            alpha = (1f - t.value) * 1.4f
                            val pop = 1f + 0.25f * (1f - t.value) * (1f - t.value)
                            scaleX = pop
                            scaleY = pop
                        },
                    )
                }
            }
        }
    }
}

/** A bouncing nudge under the very first laptop, in the space its count normally uses. */
@Composable
private fun TapHint() {
    val bounce by rememberInfiniteTransition(label = "tapHint").animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "tapHintY",
    )
    Text(
        text = "👆 Tap!",
        color = Palette.Amber,
        fontWeight = FontWeight.Black,
        fontSize = 14.sp,
        modifier = Modifier.graphicsLayer { translationY = bounce * density },
    )
}

/** The big round icon you tap to start a training run by hand. */
@Composable
private fun RunButton(
    index: Int,
    name: String,
    dimmed: Boolean,
    canTap: Boolean,
    automated: Boolean,
    rush: Float,
    inviting: Boolean,
    burst: IntState,
    onClick: () -> Unit,
) {
    // How much rush is left, eased between the snapshots the screen gets ten times a second.
    val rushLeft by animateFloatAsState(rush, tween(110, easing = LinearEasing), label = "rush")
    // A slow pulse on the ring says "tap me" while a manual generator sits idle.
    val pulse: State<Float> = if (inviting) {
        rememberInfiniteTransition(label = "invite").animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "inviteAlpha",
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }
    val ring = when {
        inviting -> Palette.Teal
        canTap && !automated -> Palette.TealDeep
        else -> Palette.Outline
    }

    // Squish while held.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.88f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "press")

    // A ring of sparks when a milestone doubles this compute's speed.
    val spark = remember { Animatable(1f) }
    val seenBurst = remember { mutableIntStateOf(burst.intValue) }
    LaunchedEffect(burst.intValue) {
        if (burst.intValue != seenBurst.intValue) {
            seenBurst.intValue = burst.intValue
            spark.snapTo(0f)
            spark.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = Modifier
            .size(64.dp)
            .drawBehind {
                drawCircle(
                    color = ring.copy(alpha = pulse.value),
                    radius = size.minDimension / 2 - 1.5.dp.toPx(),
                    style = Stroke(width = 3.dp.toPx()),
                )
                if (rushLeft > 0f) {
                    // The rush drains around the ring.
                    val stroke = 3.dp.toPx()
                    drawArc(
                        color = Palette.Amber,
                        startAngle = -90f,
                        sweepAngle = 360f * rushLeft,
                        useCenter = false,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                val s = spark.value
                if (s < 1f) {
                    val r0 = size.minDimension / 2
                    for (k in 0 until 10) {
                        val a = k * (Math.PI * 2 / 10) + 0.3
                        val r = r0 + s * 26.dp.toPx()
                        drawCircle(
                            color = (if (k % 2 == 0) Palette.Violet else Palette.Amber).copy(alpha = 1f - s),
                            radius = (1f - s) * 4.dp.toPx() + 1.dp.toPx(),
                            center = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat()),
                        )
                    }
                }
            }
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .padding(5.dp)
            .clip(CircleShape)
            .background(Palette.SurfaceHigh)
            .then(
                if (canTap) {
                    Modifier
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = hapticClick(onClick),
                        )
                        .semantics {
                            contentDescription = if (automated) "Rush your $name: double speed for a few seconds" else "Start a training run on $name"
                        }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        TierArt(index = index, size = 52.dp, dimmed = dimmed)
    }
}

/** Three short objectives with rewards, so there is always a next thing to aim for. */
@Composable
private fun GoalsCard(goals: List<GoalUi>, swapLabel: String?, onClaim: (Int) -> Unit, onSwap: (Int) -> Unit) {
    Panel(borderColor = if (goals.any { it.done }) Palette.Amber.copy(alpha = 0.6f) else Palette.Outline) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "GOALS",
                color = Palette.TextDim,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.6.sp,
                modifier = Modifier.weight(1f),
            )
            if (swapLabel != null) {
                Text(swapLabel, color = Palette.TextDim, fontSize = 10.sp, style = MaterialTheme.typography.labelSmall.tabular())
            }
        }
        for (goal in goals) {
            key(goal.slot, goal.text) {
                Spacer(Modifier.height(6.dp))
                GoalRow(goal, onClaim, onSwap)
            }
        }
    }
}

/** A small circled "i": this name opens more detail. */
@Composable
private fun InfoDot() {
    Box(
        modifier = Modifier
            .size(15.dp)
            .border(1.2.dp, Palette.TextDim.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("i", color = Palette.TextDim, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 9.sp)
    }
}

/** Two arrows chasing each other round: swap this goal for another. */
@Composable
private fun SwapButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 6.dp)
            .size(30.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = hapticClick(onClick))
            .semantics { contentDescription = "Swap this goal for another" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val stroke = 1.7.dp.toPx()
            val color = Palette.TextDim
            val inset = stroke
            val arcSize = androidx.compose.ui.geometry.Size(size.width - 2 * inset, size.height - 2 * inset)
            for (start in listOf(200f, 20f)) {
                drawArc(color, start, 130f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // An arrowhead at the end of each arc, pointing the way it turns.
                val a = Math.toRadians((start + 130f).toDouble())
                val r = arcSize.width / 2
                val end = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
                val along = Offset(-sin(a).toFloat(), cos(a).toFloat())
                val out = Offset(cos(a).toFloat(), sin(a).toFloat())
                val h = 3.6.dp.toPx()
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(end.x + along.x * h, end.y + along.y * h)
                    lineTo(end.x + out.x * h * 0.85f, end.y + out.y * h * 0.85f)
                    lineTo(end.x - out.x * h * 0.85f, end.y - out.y * h * 0.85f)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}

@Composable
private fun GoalRow(goal: GoalUi, onClaim: (Int) -> Unit, onSwap: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        // Fixed height: a Claim button appearing must not push the compute cards under the finger.
        // Read as one line: what to do, how far along, and the reward; the buttons stay separate.
        modifier = Modifier
            .height(42.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        if (goal.art != null) {
            ArtImage(goal.art, 26.dp, modifier = Modifier.padding(end = 6.dp))
        } else {
            Text(goal.icon, fontSize = 18.sp, modifier = Modifier.width(32.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = goal.text,
                color = if (goal.done) Palette.Text else Palette.Text.copy(alpha = 0.9f),
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ThinBar(
                    fraction = goal.fraction,
                    color = if (goal.done) Palette.Amber else Palette.Teal,
                    modifier = Modifier.weight(1f),
                )
                if (goal.progressLabel.isNotEmpty() && !goal.done) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = goal.progressLabel,
                        color = Palette.TextDim,
                        fontSize = 10.sp,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        if (goal.done) {
            ActionButton(
                title = "Claim",
                detail = goal.rewardLabel,
                enabled = true,
                onClick = { onClaim(goal.slot) },
                minHeight = 34.dp,
                modifier = Modifier
                    .width(128.dp)
                    .fxAnchor(LocalFx.current, "goal:${goal.slot}"),
            )
        } else {
            Text(
                text = "🎁 ${goal.rewardLabel}",
                color = Palette.Amber.copy(alpha = 0.75f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium.tabular(),
                textAlign = TextAlign.End,
            )
            // The swap button's space stays while swaps cool down, so rewards never jump sideways.
            if (goal.canSwap) SwapButton { onSwap(goal.slot) } else Spacer(Modifier.width(36.dp))
        }
    }
}

/** The last thing to build: finishing it ends this paradigm. */
@Composable
private fun FinalProjectCard(project: FinalProjectUi, onTrain: () -> Unit, onShift: () -> Unit) {
    Panel(borderColor = Palette.Violet.copy(alpha = if (project.affordable || project.done) 0.9f else 0.45f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtImage(Arts.RESEARCH, 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "FINAL PROJECT",
                    color = Palette.Violet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.6.sp,
                )
                Text("Superintelligence", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = if (project.done) {
                        "Trained. Begin a new paradigm whenever you are ready."
                    } else {
                        "One last training run, on everything you have built."
                    },
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (project.done) {
            ActionButton(
                title = "Begin a new paradigm",
                detail = "+${project.insights} 💡",
                enabled = true,
                accent = Palette.Violet,
                onClick = onShift,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            ThinBar(fraction = project.fraction, color = Palette.Violet)
            Spacer(Modifier.height(8.dp))
            ActionButton(
                title = "Train it",
                detail = project.costLabel,
                enabled = project.affordable,
                accent = Palette.Violet,
                onClick = onTrain,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Owning N of every kind of compute doubles all output; this shows how close the lab is. */
@Composable
private fun LabBonusCard(bonus: LabBonusUi) {
    Panel(borderColor = Palette.Violet.copy(alpha = 0.35f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌐", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lab-wide bonus" + if (bonus.timesEarned > 0) " · ×${1 shl minOf(bonus.timesEarned, 30)} earned" else "",
                    color = Palette.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    text = "Own ${bonus.target} of every kind of compute to double all output.",
                    color = Palette.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${bonus.kindsThere}/${bonus.kindsTotal}",
                color = Palette.Violet,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                style = MaterialTheme.typography.bodyMedium.tabular(),
            )
        }
        Spacer(Modifier.height(8.dp))
        ThinBar(
            fraction = bonus.kindsThere.toFloat() / bonus.kindsTotal,
            color = Palette.Violet,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
