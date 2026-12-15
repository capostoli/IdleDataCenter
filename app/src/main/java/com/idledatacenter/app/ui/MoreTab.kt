package com.idledatacenter.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

private enum class MoreSection(val label: String) {
    ACHIEVEMENTS("Achievements"),
    STATS("Stats"),
    SETTINGS("Settings"),
}

/** Everything that is not the core loop: achievements, statistics and settings. */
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
                        title = "${ui.achievementsUnlocked} of ${ui.achievements.size} unlocked",
                        subtitle = "Each achievement adds +1% to all output. " +
                            "Current bonus: ${ui.achievementBonusLabel}.",
                    )
                }
                items(ui.achievements, key = { it.id }) { achievement ->
                    AchievementRow(achievement)
                }
            }

            MoreSection.STATS -> {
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
        Row(verticalAlignment = Alignment.CenterVertically) {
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            onCheckedChange = onChange,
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
