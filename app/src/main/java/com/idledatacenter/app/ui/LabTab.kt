package com.idledatacenter.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.game.BuyMode
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

/**
 * Space kept free at the bottom of every list, so the last row can always be scrolled clear of
 * the viral-moment bubble and banners that float there.
 */
val ListPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 120.dp)

@Composable
fun LabTab(
    ui: UiState,
    progress: List<FloatState>,
    onRun: (Int) -> Unit,
    onBuy: (Int) -> Unit,
    onBuyMode: (BuyMode) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "buy-mode") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Buy",
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp, end = 12.dp),
                )
                Segmented(
                    options = BuyMode.entries,
                    selected = ui.buyMode,
                    label = { it.label },
                    onSelect = onBuyMode,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (ui.showHint) {
            item(key = "hint") {
                Panel(borderColor = Palette.Teal.copy(alpha = 0.5f)) {
                    Text(
                        text = "Tap the laptop to start a training run. Each run adds parameters " +
                            "to your model. Spend them on more compute.",
                        color = Palette.Text,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
        }

        items(ui.generators, key = { it.index }) { generator ->
            GeneratorCard(
                generator = generator,
                progress = progress[generator.index],
                onRun = onRun,
                onBuy = onBuy,
            )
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
    onRun: (Int) -> Unit,
    onBuy: (Int) -> Unit,
) {
    val owned = generator.owned > 0
    val canTap = owned && !generator.automated

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(72.dp),
            ) {
                RunButton(
                    icon = generator.icon,
                    name = generator.name,
                    dimmed = !owned,
                    canTap = canTap,
                    inviting = canTap && !generator.running,
                    onClick = { onRun(generator.index) },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (owned) "× ${generator.owned}" else "—",
                    color = if (owned) Palette.Text else Palette.TextDim,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = generator.name,
                        color = if (owned) Palette.Text else Palette.TextDim,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (generator.automated) Tag("AUTO", Palette.Teal)
                }
                Spacer(Modifier.height(6.dp))

                if (owned) {
                    RunBar(
                        progress = { progress.floatValue },
                        continuous = generator.continuous,
                        label = generator.revenueLabel,
                        trailing = generator.timeLabel,
                    )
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
                ActionButton(
                    title = if (owned) "Buy ×${generator.buyCount}" else "Build",
                    detail = generator.costLabel,
                    enabled = generator.canBuy,
                    onClick = { onBuy(generator.index) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** The big round icon you tap to start a training run by hand. */
@Composable
private fun RunButton(
    icon: String,
    name: String,
    dimmed: Boolean,
    canTap: Boolean,
    inviting: Boolean,
    onClick: () -> Unit,
) {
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
        canTap -> Palette.TealDeep
        else -> Palette.Outline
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
            }
            .padding(5.dp)
            .clip(CircleShape)
            .background(Palette.SurfaceHigh)
            .then(
                if (canTap) {
                    Modifier
                        .clickable(role = Role.Button, onClick = hapticClick(onClick))
                        .semantics { contentDescription = "Start a training run on $name" }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = icon,
            fontSize = 26.sp,
            modifier = Modifier.alpha(if (dimmed) 0.35f else 1f),
        )
    }
}
