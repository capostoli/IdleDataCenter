package com.idledatacenter.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

/**
 * Everything about one kind of compute: what a run pays, how fast it goes, what multiplies it,
 * who runs it, and the speed milestones around where you are. Opened from a compute card's name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratorDetailSheet(detail: GeneratorDetailUi, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Straight to full height: there is no half-open state, so one Back always closes it.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Palette.SurfaceHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Palette.Outline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TierArt(detail.index, 72.dp, dimmed = detail.owned == 0)
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    Text(detail.name, color = Palette.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(detail.job, color = Palette.TextDim, fontSize = 13.sp)
                    Text(
                        text = if (detail.owned > 0) "× ${detail.owned} owned" else "Not built yet",
                        color = if (detail.owned > 0) Palette.Teal else Palette.TextDim,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            for (row in detail.facts) FactRow(row.label, row.value)

            Spacer(Modifier.height(14.dp))
            Text(
                text = "SPEED MILESTONES",
                color = Palette.TextDim,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.6.sp,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for ((at, reached) in detail.milestones) {
                    Text(
                        text = if (reached) "✓ $at" else "$at",
                        color = if (reached) Palette.TextOnAccent else Palette.TextDim,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (reached) Palette.Violet else Palette.Background)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Each milestone doubles this compute's training speed.",
                color = Palette.TextDim,
                fontSize = 12.sp,
            )

            detail.story?.let { story ->
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "“$story”",
                    color = Palette.TextDim,
                    fontStyle = FontStyle.Italic,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}
