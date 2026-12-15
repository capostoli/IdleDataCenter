package com.idledatacenter.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.ui.theme.Palette

/** One-off research purchases that multiply output. */
@Composable
fun ResearchTab(ui: UiState, onBuy: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title") {
            SectionTitle(
                title = "Research",
                subtitle = "Breakthroughs permanently multiply output for this model. " +
                    "${ui.upgradesOwned} of ${ui.upgradesTotal} discovered.",
            )
        }

        if (ui.upgrades.isEmpty()) {
            item(key = "empty") {
                EmptyNote(
                    if (ui.upgradesOwned >= ui.upgradesTotal) {
                        "Every breakthrough has been made. Ship the model to research it all again, faster."
                    } else {
                        "Nothing left to research with your current compute. Build something bigger."
                    },
                )
            }
        }

        items(ui.upgrades, key = { it.id }) { upgrade ->
            PurchaseRow(
                icon = upgrade.icon,
                art = upgrade.art,
                title = upgrade.name,
                subtitle = upgrade.effect,
                buttonLabel = upgrade.costLabel,
                enabled = upgrade.affordable,
                onClick = { onBuy(upgrade.id) },
            )
        }
    }
}

/** Shared row layout for upgrades and team members: icon, two lines of text, a price button. */
@Composable
fun PurchaseRow(
    icon: String,
    art: Int? = null,
    title: String,
    subtitle: String,
    buttonLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    caption: String? = null,
    done: Boolean = false,
    dimmed: Boolean = false,
) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, dimmed = dimmed, art = art)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Palette.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (caption != null) {
                    Text(
                        text = caption,
                        color = Palette.Violet,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
                Text(
                    text = subtitle,
                    color = Palette.TextDim,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (done) {
                Tag("HIRED", Palette.Teal)
            } else {
                ActionButton(
                    title = buttonLabel,
                    enabled = enabled,
                    onClick = onClick,
                    modifier = Modifier.width(96.dp),
                )
            }
        }
    }
}
