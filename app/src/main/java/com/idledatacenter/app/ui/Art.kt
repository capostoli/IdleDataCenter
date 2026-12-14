package com.idledatacenter.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.game.Generators

/** The picture for a kind of compute. Every screen draws tiers through this one function. */
@Composable
fun TierArt(index: Int, size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Text(
            text = Generators.all[index].icon,
            fontSize = (size.value * 0.56f).sp,
            modifier = Modifier.alpha(if (dimmed) 0.35f else 1f),
        )
    }
}
