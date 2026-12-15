package com.idledatacenter.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.semantics
import com.idledatacenter.app.game.Fmt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

private enum class MoreSection(val label: String) {
    ACHIEVEMENTS("Awards"),
    STATS("Stats"),
    JOURNAL("Journal"),
    SETTINGS("Settings"),
}

/** Everything that is not the core loop: achievements, statistics, the journal and settings. */
@Composable
fun MoreTab(
    ui: UiState,
    isDebuggable: Boolean,
    onSound: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onScientific: (Boolean) -> Unit,
    onHardReset: () -> Unit,
    onExport: () -> String,
    onImport: (String) -> Boolean,
    onDebugGrant: () -> Unit,
    onDebugEvent: () -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onDebugWarp: () -> Unit = {},
) {
    var section by rememberSaveable { mutableStateOf(MoreSection.ACHIEVEMENTS) }
    var confirmingReset by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<String?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "sections") {
            Segmented(
                options = MoreSection.entries,
                selected = section,
                label = { it.label },
                onSelect = { section = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (section) {
            MoreSection.ACHIEVEMENTS -> {
                item(key = "achievements-title") {
                    SectionTitle(
                        title = "${ui.achievementsUnlocked} of ${ui.achievements.size} achievements",
                        subtitle = "Each achievement adds +1% to all output. " +
                            "Current bonus: ${ui.achievementBonusLabel}.",
                    )
                }
                items(ui.achievements, key = { it.id }) { achievement ->
                    AchievementRow(achievement)
                }
            }

            MoreSection.STATS -> {
                item(key = "income-chart") {
                    Panel {
                        Text("Income", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        IncomeChart(ui.incomeHistory, ui.settings.scientific)
                    }
                }
                item(key = "stats") {
                    Panel {
                        for (row in ui.stats) FactRow(row.label, row.value)
                    }
                }
                item(key = "shares") {
                    Panel {
                        Text("Who earns it", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Each kind of compute's share of what the lab makes right now.",
                            color = Palette.TextDim,
                            fontSize = 12.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (ui.incomeShares.isEmpty()) {
                            Text("Nothing is training yet.", color = Palette.TextDim, fontSize = 13.sp)
                        }
                        for (share in ui.incomeShares) ShareRow(share)
                    }
                }
                item(key = "multipliers") {
                    Panel {
                        Text("What multiplies it", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Bonuses that apply to every kind of compute. Research and speed " +
                                "milestones for one kind are on its card.",
                            color = Palette.TextDim,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        if (ui.multipliers.isEmpty()) {
                            Text("No lab-wide bonuses yet.", color = Palette.TextDim, fontSize = 13.sp)
                        }
                        for (row in ui.multipliers) FactRow(row.label, row.value, Palette.Teal)
                    }
                }
            }

            MoreSection.JOURNAL -> {
                item(key = "journal-title") {
                    SectionTitle(
                        title = "Lab journal",
                        subtitle = "New compute, shipped models, perks and paradigms, newest first.",
                    )
                }
                items(ui.journal, key = { "journal-" + it.key }) { entry -> JournalRow(entry) }
            }

            MoreSection.SETTINGS -> {
                item(key = "toggles") {
                    Panel {
                        ToggleRow("Sound effects", ui.settings.soundOn, onSound)
                        ToggleRow("Haptic feedback", ui.settings.hapticsOn, onHaptics)
                        ToggleRow("Scientific notation", ui.settings.scientific, onScientific)
                        ToggleRow("Reduce motion", ui.settings.reduceMotion, onReduceMotion)
                    }
                }
                item(key = "credits") {
                    Panel {
                        Text("Credits", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Idle Data Center is open source under the MIT licence.\n" +
                                "3D icons modelled and rendered in Blender for this game.\n" +
                                "Typeface: Space Grotesk by The Space Grotesk Project Authors, " +
                                "SIL Open Font License 1.1.",
                            color = Palette.TextDim,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
                item(key = "backup") {
                    Panel {
                        Text("Back up your lab", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Copy your save as text and keep it somewhere safe, or paste one back in " +
                                "to carry your lab to another phone.",
                            color = Palette.TextDim,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row {
                            ActionButton(
                                title = "Copy save",
                                enabled = true,
                                accent = Palette.Teal,
                                onClick = {
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Idle Data Center save", onExport()))
                                    saveMessage = "Save copied to the clipboard."
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            ActionButton(
                                title = "Paste save",
                                enabled = true,
                                accent = Palette.Teal,
                                onClick = {
                                    val text = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                                    if (text.isNullOrBlank()) {
                                        saveMessage = "Copy a save to the clipboard first."
                                    } else {
                                        pendingImport = text
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        saveMessage?.let {
                            Spacer(Modifier.height(8.dp))
                            Text(it, color = Palette.Teal, fontSize = 13.sp)
                        }
                    }
                }
                item(key = "reset") {
                    Panel {
                        Text("Start over", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = "Erases everything, including citations and achievements. This cannot be undone.",
                            color = Palette.TextDim,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        ActionButton(
                            title = "Erase all progress",
                            enabled = true,
                            accent = Palette.Red,
                            onClick = { confirmingReset = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (isDebuggable) {
                    item(key = "debug") {
                        Panel {
                            Text("Developer tools", color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                text = "Only shown in debug builds.",
                                color = Palette.TextDim,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row {
                                ActionButton(
                                    title = "Grant parameters",
                                    enabled = true,
                                    accent = Palette.Teal,
                                    onClick = onDebugGrant,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                ActionButton(
                                    title = "Viral moment",
                                    enabled = true,
                                    accent = Palette.Teal,
                                    onClick = onDebugEvent,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            ActionButton(
                                title = "Preview paradigm warp",
                                enabled = true,
                                accent = Palette.Violet,
                                onClick = onDebugWarp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item(key = "about") {
                    val version = remember(context) {
                        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                            .getOrNull() ?: ""
                    }
                    Text(
                        text = "Idle Data Center $version",
                        color = Palette.TextDim,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    pendingImport?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            containerColor = Palette.SurfaceHigh,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Text,
            title = { Text("Replace this lab?") },
            text = { Text("The save on your clipboard replaces everything here, including citations and achievements.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    saveMessage = if (onImport(text)) "Save imported." else "That text is not an Idle Data Center save."
                }) { Text("Replace", color = Palette.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("Cancel", color = Palette.TextDim) }
            },
        )
    }

    if (confirmingReset) {
        AlertDialog(
            onDismissRequest = { confirmingReset = false },
            containerColor = Palette.SurfaceHigh,
            titleContentColor = Palette.Text,
            textContentColor = Palette.Text,
            title = { Text("Erase all progress?") },
            text = { Text("Your lab, citations, achievements and stats will be deleted for good.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingReset = false
                    onHardReset()
                }) { Text("Erase", color = Palette.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingReset = false }) { Text("Cancel", color = Palette.TextDim) }
            },
        )
    }
}

@Composable
private fun AchievementRow(achievement: AchievementUi) {
    Panel(borderColor = if (achievement.unlocked) Palette.Amber.copy(alpha = 0.5f) else Palette.Outline) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics(mergeDescendants = true) {
                stateDescription = if (achievement.unlocked) "Unlocked" else "Locked, ${(achievement.progress * 100).toInt()}% of the way"
            },
        ) {
            IconBadge("🏆", dimmed = !achievement.unlocked, size = 40.dp, art = Arts.TROPHY)
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    text = achievement.name,
                    color = if (achievement.unlocked) Palette.Text else Palette.TextDim,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(
                    text = achievement.description,
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                )
                if (!achievement.unlocked && achievement.progress > 0f) {
                    Spacer(Modifier.height(6.dp))
                    ThinBar(
                        fraction = achievement.progress,
                        color = Palette.Amber.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun JournalRow(entry: JournalUi) {
    Panel {
        Row(verticalAlignment = Alignment.Top) {
            ArtImage(entry.art, 40.dp)
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(entry.timeLabel, color = Palette.TextDim, fontSize = 11.sp, letterSpacing = 0.4.sp)
                Text(entry.title, color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(entry.text, color = Palette.TextDim, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/**
 * The lab's income over the last few minutes, as a line with a soft fill. Readings come every
 * few seconds while the game is open; the chart starts empty each time the app does.
 */
@Composable
private fun IncomeChart(samples: List<Double>, scientific: Boolean) {
    if (samples.size < 2) {
        Text(
            text = "A reading every few seconds while you play. Check back in a minute.",
            color = Palette.TextDim,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        return
    }
    val peak = samples.max()
    Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)) {
        Text(
            // Readings are five seconds apart, so n of them span n - 1 gaps.
            "Last ${Fmt.duration((samples.size - 1) * 5.0)}",
            color = Palette.TextDim,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            "peak ${Fmt.number(peak, scientific)} / sec",
            color = Palette.Teal,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall.tabular(),
        )
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(86.dp)
            .semantics { contentDescription = "Income chart, peak ${Fmt.number(peak, scientific)} per second" },
    ) {
        // Headroom above the peak, so a steady income is not a line along the top edge.
        val top = if (peak > 0.0) peak * 1.2 else 1.0
        val stepX = size.width / (samples.size - 1)
        val pad = 3.dp.toPx()
        fun y(v: Double) = pad + (size.height - 2 * pad) * (1f - (v / top).toFloat().coerceIn(0f, 1f))
        val line = Path()
        samples.forEachIndexed { i, v -> if (i == 0) line.moveTo(0f, y(v)) else line.lineTo(i * stepX, y(v)) }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        // Faint guides at the top, middle and bottom.
        for (k in 0..2) {
            val gy = pad + (size.height - 2 * pad) * k / 2f
            drawLine(Palette.Outline.copy(alpha = 0.5f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
        }
        drawPath(fill, Brush.verticalGradient(listOf(Palette.Teal.copy(alpha = 0.28f), Palette.Teal.copy(alpha = 0f))))
        drawPath(line, Palette.Teal, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(Palette.Teal, radius = 3.5.dp.toPx(), center = Offset(size.width, y(samples.last())))
    }
}

@Composable
private fun ShareRow(share: ShareUi) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        TierArt(share.index, 26.dp)
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row {
                Text(share.name, color = Palette.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(
                    share.label,
                    color = Palette.Teal,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }
            Spacer(Modifier.height(3.dp))
            ThinBar(fraction = share.fraction, color = Palette.Teal, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    // The whole row is the switch, so the label is a target too and is read with its state.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Palette.Text,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.TextOnAccent,
                checkedTrackColor = Palette.Teal,
                uncheckedThumbColor = Palette.TextDim,
                uncheckedTrackColor = Palette.Background,
                uncheckedBorderColor = Palette.Outline,
            ),
        )
    }
}
