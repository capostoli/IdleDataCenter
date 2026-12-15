package com.idledatacenter.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular

/** Whether taps should buzz. Provided once at the top of the screen from the player's settings. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

/** Wraps a click handler so it also gives a light haptic tick when haptics are on. */
@Composable
fun hapticClick(onClick: () -> Unit): () -> Unit {
    val view = LocalView.current
    val enabled = LocalHapticsEnabled.current
    return {
        if (enabled) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onClick()
    }
}

val CardShape = RoundedCornerShape(16.dp)
private val ButtonShape = RoundedCornerShape(10.dp)

/** The standard raised card every list row sits on. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    borderColor: Color = Palette.Outline,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Palette.Surface)
            .border(1.dp, borderColor, CardShape)
            .padding(12.dp),
        content = content,
    )
}

/**
 * The game's one button style: a label on the left and an optional value (usually a cost) on
 * the right. Greyed out but still readable when the player cannot afford it.
 */
@Composable
fun ActionButton(
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    accent: Color = Palette.Amber,
    minHeight: Dp = 40.dp,
    /** "45s": shown dimly beside the title while the player waits to afford it. */
    eta: String? = null,
    /** Keep firing [onClick], faster and faster, while the button is held down. */
    repeatOnHold: Boolean = false,
    /** A picture in [Arts] before the title, such as the rocket on Ship. */
    leadingArt: Int? = null,
    /** A picture in [Arts] before [detail], such as the citation scroll on a price. */
    detailArt: Int? = null,
) {
    val content = if (enabled) Palette.TextOnAccent else Palette.TextDim
    // A quick squish while pressed makes every purchase feel physical.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.95f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "press")
    val click = hapticClick(onClick)
    val latestClick by rememberUpdatedState(click)
    var holding by remember { mutableStateOf(false) }
    if (repeatOnHold) {
        // A long press starts the repeat; letting go (or running out of money, which disables
        // the button and cancels the press) stops it.
        LaunchedEffect(holding, pressed) {
            if (!holding) return@LaunchedEffect
            if (!pressed) {
                holding = false
                return@LaunchedEffect
            }
            var wait = 240L
            while (true) {
                latestClick()
                delay(wait)
                wait = (wait * 0.82).toLong().coerceAtLeast(55L)
            }
        }
    }
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }
            .defaultMinSize(minHeight = minHeight)
            .clip(ButtonShape)
            .background(
                if (enabled) {
                    Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.18f), accent))
                } else {
                    Brush.verticalGradient(listOf(Palette.Disabled, Palette.Disabled))
                },
            )
            .then(
                if (repeatOnHold) {
                    Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(color = Color.White),
                        enabled = enabled,
                        role = Role.Button,
                        hapticFeedbackEnabled = false,
                        onLongClick = { holding = true },
                        onClick = click,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = ripple(color = Color.White),
                        enabled = enabled,
                        role = Role.Button,
                        onClick = click,
                    )
                },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (detail == null) Arrangement.Center else Arrangement.Start,
    ) {
        if (leadingArt != null) {
            ArtImage(leadingArt, 24.dp, dimmed = !enabled)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            color = content,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
        )
        if (eta != null && !enabled) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "in $eta",
                color = content.copy(alpha = 0.75f),
                fontSize = 11.sp,
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.tabular(),
            )
        }
        if (detail != null) {
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            if (detailArt != null) {
                ArtImage(detailArt, 20.dp, dimmed = !enabled)
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = detail,
                color = content,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium.tabular(),
            )
        }
    }
}

/** A row of mutually exclusive choices, e.g. the buy amount. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.Surface)
            .border(1.dp, Palette.Outline, RoundedCornerShape(12.dp))
            .padding(3.dp),
    ) {
        for (option in options) {
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) Palette.SurfaceHigh else Color.Transparent)
                    .clickable(role = Role.Tab, onClick = hapticClick { onSelect(option) })
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label(option),
                    color = if (isSelected) Palette.Teal else Palette.TextDim,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A small rounded label such as AUTO or HIRED. */
@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** The round emoji badge used for generators, upgrades and team members. */
@Composable
fun IconBadge(
    icon: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    dimmed: Boolean = false,
    /** A rendered picture from [Arts] to show instead of [icon]. */
    art: Int? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Palette.SurfaceHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            ArtImage(art, size * 0.92f, dimmed = dimmed)
        } else {
            Text(
                text = icon,
                fontSize = (size.value * 0.46f).sp,
                modifier = Modifier.alpha(if (dimmed) 0.35f else 1f),
            )
        }
    }
}

/**
 * Progress of a training run. [progress] is read while drawing, so the bar animates every
 * frame without recomposing anything.
 */
@Composable
fun RunBar(
    progress: () -> Float,
    continuous: Boolean,
    label: String,
    trailing: String,
    modifier: Modifier = Modifier,
) {
    // Only spin up the stripe animation for rows that actually show it.
    val shimmer: State<Float> = if (continuous) {
        rememberInfiniteTransition(label = "stream").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "streamOffset",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Palette.Background)
            .drawBehind {
                if (continuous) {
                    drawRect(Palette.TealDeep)
                    // Diagonal stripes sliding right: the runs are a blur.
                    val stripe = size.height * 1.4f
                    var x = -stripe * 2 + shimmer.value * stripe * 2
                    while (x < size.width) {
                        drawLine(
                            color = Palette.Teal.copy(alpha = 0.22f),
                            start = Offset(x, size.height),
                            end = Offset(x + stripe, 0f),
                            strokeWidth = stripe * 0.45f,
                        )
                        x += stripe * 2
                    }
                } else {
                    val fraction = progress().coerceIn(0f, 1f)
                    if (fraction > 0f) {
                        val width = size.width * fraction
                        drawRect(Palette.TealDeep, size = Size(width, size.height))
                        drawRect(
                            Palette.Teal,
                            topLeft = Offset((width - 3.dp.toPx()).coerceAtLeast(0f), 0f),
                            size = Size(3.dp.toPx().coerceAtMost(width), size.height),
                        )
                    }
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = Palette.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                modifier = Modifier.weight(1f),
            )
            if (trailing.isNotEmpty()) {
                Text(
                    text = trailing,
                    // Bright enough to stay readable once the fill slides underneath it.
                    color = Palette.Text.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                )
            }
        }
    }
}

/** A thin static progress track, e.g. toward the next ownership milestone. */
@Composable
fun ThinBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(Palette.Background)
            .drawBehind {
                drawRect(color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
            },
    )
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier = modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text(
            text = title,
            color = Palette.Text,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            modifier = Modifier.semantics { heading() },
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Palette.TextDim,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
fun EmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Palette.TextDim,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        textAlign = TextAlign.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
    )
}
