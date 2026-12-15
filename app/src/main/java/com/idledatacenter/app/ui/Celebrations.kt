package com.idledatacenter.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.idledatacenter.app.ui.theme.Palette
import com.idledatacenter.app.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** 0 below [a], 1 above [b], smooth in between. */
private fun ramp(t: Float, a: Float, b: Float): Float {
    val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** A soft round puff that fades to nothing at its edge. */
private fun DrawScope.softPuff(color: Color, alpha: Float, radius: Float, center: Offset) {
    if (alpha <= 0.003f || radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.55f to color.copy(alpha = alpha * 0.6f),
            1f to color.copy(alpha = 0f),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/** Shows whichever celebration is playing, full screen. A tap skips it. */
@Composable
fun CelebrationHost(celebration: Celebration?, onDone: () -> Unit) {
    when (celebration) {
        is Celebration.Launch -> LaunchOverlay(celebration, onDone)
        is Celebration.Warp -> WarpOverlay(celebration, onDone)
        null -> Unit
    }
}

/** A time line from 0 to 1 over [millis], calling [onDone] at the end. */
@Composable
private fun rememberTimeline(key: Long, millis: Int, onDone: () -> Unit): Animatable<Float, *> {
    val t = remember(key) { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(key) {
        t.animateTo(1f, tween(millis, easing = LinearEasing))
        done()
    }
    return t
}

@Composable
private fun Modifier.skippable(label: String, onDone: () -> Unit): Modifier = this
    .fillMaxSize()
    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone)
    .semantics { contentDescription = label }

/** Shipping a model: the rocket lifts off on a column of fire and the citations land. */
@Composable
private fun LaunchOverlay(c: Celebration.Launch, onDone: () -> Unit) {
    val time = rememberTimeline(c.id, 3300, onDone)
    val stars = remember(c.id) {
        val r = Random(c.id)
        List(70) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) }
    }
    val density = LocalDensity.current.density
    BoxWithConstraints(Modifier.skippable("Model shipped. Tap to continue.", onDone)) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val rocketSize = 150.dp
        val rocketPx = rocketSize.value * density

        /** Rocket centre at time t: a shaky wait on the pad, then a climb that keeps speeding up. */
        fun rocketY(t: Float): Float {
            val pad = h * 0.78f
            val lift = ((t - 0.16f) / 0.5f).coerceIn(0f, 1f)
            return pad - (pad + rocketPx * 1.2f) * lift.pow(2.2f)
        }

        Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            val fade = ramp(t, 0f, 0.07f) * (1f - ramp(t, 0.9f, 1f))
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFF070A14), Color(0xFF1A1440), Color(0xFF2A1B4F))),
                alpha = 0.94f * fade,
            )
            for ((sx, sy, phase) in stars) {
                val tw = 0.45f + 0.55f * sin((t * 9f + phase * 6.28f)).let { it * it }
                drawCircle(Color.White.copy(alpha = 0.7f * tw * fade), (0.8f + phase * 1.4f) * density, Offset(sx * w, sy * h * 0.8f))
            }
            // Everything smoky clears once the rocket is gone, before the citations appear.
            val clear = 1f - ramp(t, 0.52f, 0.66f)
            // Smoke billowing sideways off the pad.
            val padSmoke = ramp(t, 0.08f, 0.3f) * clear
            for (k in 0 until 12) {
                val side = if (k % 2 == 0) 1f else -1f
                val grow = ramp(t, 0.1f + (k / 2) * 0.015f, 0.6f)
                val reach = (20f + (k / 2) * 34f) * grow * density
                softPuff(
                    color = Color(0xFF9AA3C0),
                    alpha = 0.42f * padSmoke,
                    radius = (30f + 34f * grow + k * 2f) * density,
                    center = Offset(w / 2 + side * reach, h * 0.84f - (k / 2) * 3f * density * grow),
                )
            }
            // A trail of smoke left behind on the climb, widening and thinning as it ages.
            if (t > 0.16f) {
                for (k in 0 until 80) {
                    val age = k / 80f
                    val back = t - k * 0.0045f
                    if (back < 0.16f) break
                    val y = rocketY(back) + rocketPx * 0.5f + age * 70f * density
                    softPuff(
                        color = Color(0xFFB7B0D8),
                        alpha = 0.3f * (1f - age) * clear,
                        radius = (12f + 30f * age) * density,
                        center = Offset(w / 2 + sin(back * 60f) * 4f * density * age, y),
                    )
                }
            }
            // The flame under the nozzle: a white-hot core cooling to orange, flickering.
            if (t in 0.05f..0.7f) {
                val thrust = ramp(t, 0.05f, 0.18f)
                val nozzle = Offset(w / 2, rocketY(t) + rocketPx * 0.4f)
                val length = (30f + 70f * ramp(t, 0.16f, 0.35f)) * density * thrust
                for (k in 12 downTo 0) {
                    val f = k / 12f
                    val flicker = 1f + 0.12f * sin(t * 260f + k * 1.7f)
                    val color = when {
                        f < 0.2f -> Color(0xFFFFF6DE)
                        f < 0.5f -> Palette.Amber
                        else -> Palette.AmberDeep
                    }
                    softPuff(
                        color = color,
                        alpha = (1f - f * 0.55f) * thrust,
                        radius = (20f - 11f * f) * density * flicker,
                        center = nozzle + Offset(0f, length * f),
                    )
                }
            }
        }
        // The rocket itself.
        val t = time.value
        val shake = if (t in 0.06f..0.2f) sin(t * 400f) * 2.5f * density else 0f
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    translationY = rocketY(t) - rocketPx / 2
                    translationX = shake
                    alpha = ramp(t, 0f, 0.06f)
                },
        ) {
            ArtImage(Arts.ROCKET, rocketSize)
        }
        // The payoff, once the rocket is gone.
        val show = ramp(t, 0.6f, 0.7f) * (1f - ramp(t, 0.92f, 1f))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = show
                    val s = 0.8f + 0.2f * ramp(t, 0.6f, 0.74f)
                    scaleX = s
                    scaleY = s
                },
        ) {
            ArtImage(Arts.CITATION, 96.dp)
            Spacer(Modifier.height(8.dp))
            Text("MODEL SHIPPED", color = Palette.Violet, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text(
                text = "+${c.citationsLabel} citations",
                color = Palette.Text,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.displaySmall.tabular(),
            )
            Text(
                text = "Your next lab starts at ${c.multiplierLabel} output",
                color = Palette.TextDim,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A paradigm shift: the stars stretch into lines, a flash, and the new paradigm's name. */
@Composable
private fun WarpOverlay(c: Celebration.Warp, onDone: () -> Unit) {
    val time = rememberTimeline(c.id, 3600, onDone)
    val stars = remember(c.id) {
        val r = Random(c.id)
        List(160) { Triple(r.nextFloat() * 2f * PI.toFloat(), r.nextFloat(), r.nextFloat()) }
    }
    val density = LocalDensity.current.density
    Box(Modifier.skippable("${c.title}. Tap to continue.", onDone)) {
        Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            val fade = ramp(t, 0f, 0.06f) * (1f - ramp(t, 0.9f, 1f))
            drawRect(Color(0xFF05060D), alpha = 0.96f * fade)
            val centre = Offset(size.width / 2, size.height * 0.45f)
            val reach = size.maxDimension * 0.75f
            // Speed builds to the flash, then the new sky settles.
            val speed = ramp(t, 0.05f, 0.55f).pow(2.5f) * (1f - ramp(t, 0.58f, 0.75f))
            for ((angle, base, hue) in stars) {
                val d0 = (base * 0.9f + 0.05f) * reach
                val travel = (base + t * (0.15f + 2.4f * speed)) % 1f
                val d = d0 * 0.25f + travel * reach
                val len = (4f + 260f * speed * travel) * density
                val dir = Offset(cos(angle), sin(angle))
                val head = centre + dir * d
                val tail = centre + dir * (d - len).coerceAtLeast(0f)
                val color = if (hue < 0.3f) Palette.Violet else if (hue < 0.45f) Palette.Teal else Color.White
                drawLine(
                    color = color.copy(alpha = (0.25f + 0.75f * travel) * fade),
                    start = tail,
                    end = head,
                    strokeWidth = (1f + 1.6f * travel) * density,
                    cap = StrokeCap.Round,
                )
            }
            // The flash.
            val flash = ramp(t, 0.5f, 0.58f) * (1f - ramp(t, 0.58f, 0.68f))
            if (flash > 0f) drawRect(Color.White, alpha = flash * 0.92f)
        }
        val t = time.value
        val show = ramp(t, 0.64f, 0.76f) * (1f - ramp(t, 0.92f, 1f))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = show
                    val s = 1.15f - 0.15f * ramp(t, 0.62f, 0.8f)
                    scaleX = s
                    scaleY = s
                },
        ) {
            Text("A NEW PARADIGM", color = Palette.Violet, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text(c.title, color = Palette.Text, fontSize = 40.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Text(
                text = c.detail,
                color = Palette.TextDim,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.graphicsLayer { translationY = (1f - show) * 12f * density },
            )
        }
    }
}
