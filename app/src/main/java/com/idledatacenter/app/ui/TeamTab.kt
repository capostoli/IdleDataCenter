package com.idledatacenter.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Team members automate a kind of compute so it trains without being tapped, even offline. */
@Composable
fun TeamTab(ui: UiState, onHire: (Int) -> Unit, onHireAll: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title") {
            SectionHeader(
                title = "Team",
                subtitle = "Hire someone to keep a kind of compute training on its own, " +
                    "even while the game is closed.",
                actionLabel = "Hire all",
                actionCount = ui.teamAffordable,
                onAction = onHireAll,
            )
        }

        items(ui.managers, key = { it.index }) { manager ->
            PurchaseRow(
                icon = manager.icon,
                art = manager.index,
                title = manager.name,
                caption = manager.role,
                subtitle = manager.effect,
                buttonLabel = manager.costLabel,
                enabled = manager.affordable,
                done = manager.hired,
                onClick = { onHire(manager.index) },
                eta = manager.etaLabel,
            )
        }
    }
}
