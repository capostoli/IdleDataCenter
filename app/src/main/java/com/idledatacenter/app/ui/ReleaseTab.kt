package com.idledatacenter.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

/** Prestige: ship the model, bank citations, start a new lab. */
@Composable
fun ReleaseTab(
    ui: UiState,
    onShip: () -> Unit,
    onBuyPerk: (String) -> Unit,
    onSwitchPerk: (String, Boolean) -> Unit = { _, _ -> },
) {
    val prestige = ui.prestige
    var confirming by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title") {
            SectionTitle(
                title = "Release",
                subtitle = "Ship your model to the world and start a new lab from scratch. " +
                    "The fame you earn stays with you as citations.",
            )
        }

        item(key = "citations") {
            Panel(borderColor = Palette.Violet.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge("📜", size = 52.dp, art = Arts.CITATION)
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text("CITATIONS", color = Palette.TextDim, fontSize = 11.sp, letterSpacing = 1.2.sp)
                        Text(
                            text = prestige.citationsLabel,
                            color = Palette.Violet,
                            fontWeight = FontWeight.Black,
                            fontSize = 30.sp,
                            style = MaterialTheme.typography.headlineMedium.tabular(),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Each citation adds +2% to all output. Current bonus: ${prestige.bonusLabel}.",
                    color = Palette.Text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
                prestige.insightsLabel?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Palette.Violet, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }

        item(key = "pending") {
            Panel {
                FactRow("Ready to claim", "+${prestige.pendingLabel} citations", Palette.Violet)
                FactRow("Bonus after shipping", prestige.bonusAfterLabel, Palette.Text)
                FactRow(
                    "All output after shipping",
                    prestige.multiplierLabel,
                    if (prestige.recommended) Palette.Teal else Palette.Text,
                )
                FactRow(prestige.lifetimeTitle, prestige.lifetimeLabel, Palette.Text)
                FactRow("This lab", prestige.runTimeLabel, Palette.Text)
                prestige.paceLabel?.let { FactRow("Citation pace", it, Palette.Text) }
                FactRow("Models shipped", prestige.modelsShipped.toString(), Palette.Text)
                prestige.fastestLabel?.let { FactRow("Quickest ship", it, Palette.Text) }
                Spacer(Modifier.height(10.dp))
                ThinBar(
                    fraction = prestige.progress,
                    color = Palette.Violet,
                    height = 6.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${prestige.nextInLabel} more parameters until the next citation",
                    color = Palette.TextDim,
                    fontSize = 12.sp,
                )
            }
        }

        if (prestige.canShip) item(key = "advice") {
            Text(
                text = if (prestige.recommended) {
                    "Good time to ship: your next lab will produce ${prestige.multiplierLabel} as much."
                } else {
                    "Most labs keep training until shipping would at least double their output."
                },
                color = if (prestige.recommended) Palette.Teal else Palette.TextDim,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "ship") {
            // Breathes and glows once shipping would at least double output.
            val glow = if (prestige.recommended) {
                rememberInfiniteTransition(label = "shipGlow").animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
                    label = "shipGlowT",
                )
            } else {
                remember { mutableFloatStateOf(0f) }
            }
            ActionButton(
                title = if (prestige.canShip) "Ship the model" else "Collect more parameters to earn a citation",
                leadingArt = if (prestige.canShip) Arts.ROCKET else null,
                detail = if (prestige.canShip) "+${prestige.pendingLabel}" else null,
                detailArt = if (prestige.canShip) Arts.CITATION else null,
                enabled = prestige.canShip,
                accent = Palette.Violet,
                minHeight = 52.dp,
                onClick = { confirming = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val g = glow.value
                        if (g > 0f) {
                            val spread = 3.dp.toPx() + g * 5.dp.toPx()
                            drawRoundRect(
                                color = Palette.Violet.copy(alpha = 0.18f + 0.3f * g),
                                topLeft = Offset(-spread, -spread),
                                size = Size(size.width + spread * 2, size.height + spread * 2),
                                cornerRadius = CornerRadius(10.dp.toPx() + spread),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    },
            )
        }

        item(key = "note") {
            Text(
                text = "Shipping resets your parameters, compute, team and research. " +
                    "Citations, perks, achievements and stats are kept.",
                color = Palette.TextDim,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item(key = "perks-title") {
            Spacer(Modifier.height(10.dp))
            SectionTitle(
                title = "Lab perks",
                subtitle = "Spend citations on permanent perks. Spending never lowers your citation " +
                    "bonus. ${ui.spendableLabel} to spend.",
            )
        }
        items(ui.perks, key = { "perk-" + it.id }) { perk ->
            PerkRow(perk, onBuy = { onBuyPerk(perk.id) }, onSwitch = { onSwitchPerk(perk.id, it) })
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = Palette.SurfaceHigh,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Text,
            title = { Text("Ship the model?") },
            text = {
                Column {
                    Text(
                        "You will gain ${prestige.pendingLabel} citations (bonus becomes ${prestige.bonusAfterLabel}, " +
                            "${prestige.multiplierLabel} output) and your lab starts over.",
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${prestige.spendableAfterLabel} citations to spend on perks afterwards" +
                            if (prestige.perksWithinReach.isEmpty()) "." else ", enough for ${readableList(prestige.perksWithinReach)}.",
                        color = Palette.Violet,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    if (!prestige.recommended) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Your next lab would only be ${prestige.multiplierLabel} as productive. " +
                                "Most labs keep training until shipping at least doubles their output.",
                            color = Palette.Amber,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onShip()
                }) { Text("Ship it", color = Palette.Violet, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Keep training", color = Palette.TextDim) }
            },
        )
    }
}

/** "A", "A or B", "A, B or C": each is within reach, not necessarily all at once. */
private fun readableList(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " or " + items.last()
}

@Composable
private fun PerkRow(perk: PerkUi, onBuy: () -> Unit, onSwitch: (Boolean) -> Unit) {
    val owned = perk.current != null
    Panel(borderColor = if (owned) Palette.Violet.copy(alpha = 0.4f) else Palette.Outline) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(perk.icon, size = 44.dp, dimmed = !owned && !perk.affordable, art = perk.art)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = perk.name,
                        color = Palette.Text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(perk.levelLabel, color = Palette.TextDim, fontSize = 11.sp)
                }
                if (perk.current != null) {
                    Text(perk.current, color = Palette.Violet, fontSize = 13.sp, lineHeight = 17.sp)
                }
                if (perk.next != null) {
                    Text(
                        text = if (owned) "Next: ${perk.next}" else perk.next,
                        color = Palette.TextDim,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
        if (perk.switchedOn != null) {
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.toggleable(value = perk.switchedOn, role = Role.Switch, onValueChange = onSwitch),
            ) {
                Text(
                    text = if (perk.switchedOn) "Buying for you" else "Switched off",
                    color = if (perk.switchedOn) Palette.Text else Palette.TextDim,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = perk.switchedOn,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Palette.TextOnAccent,
                        checkedTrackColor = Palette.Violet,
                        uncheckedThumbColor = Palette.TextDim,
                        uncheckedTrackColor = Palette.Background,
                        uncheckedBorderColor = Palette.Outline,
                    ),
                )
            }
        }
        if (perk.costLabel != null) {
            Spacer(Modifier.height(8.dp))
            ActionButton(
                title = if (owned) "Upgrade" else "Unlock",
                detail = perk.costLabel,
                detailArt = Arts.CITATION,
                enabled = perk.affordable,
                accent = Palette.Violet,
                onClick = onBuy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun FactRow(label: String, value: String, valueColor: Color = Palette.Text) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Palette.TextDim,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            style = MaterialTheme.typography.bodyMedium.tabular(),
        )
    }
}
