package com.idledatacenter.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.idledatacenter.app.ui.theme.Palette
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Something the game wants drawn on the effects layer, named by the anchor it starts from. */
sealed interface FxEvent {
    /** Parameters flying from [from] into the counter in the header. */
    data class Coins(val from: String, val count: Int = 12) : FxEvent
    /** A ring of sparks thrown out from [at]. */
    data class Burst(val at: String) : FxEvent
}

/**
 * The effects layer: particles drawn on one canvas over the whole screen. Particles live in a
 * plain list and are advanced by a frame loop that only runs while there are any, and the canvas
 * reads the frame clock only while drawing, so effects never recompose the screen.
 */
class Fx {
    /** Centres of registered anchors, in root coordinates. */
    private val anchors = HashMap<String, Offset>()
    private val particles = ArrayList<Particle>()
    private val random = Random(System.nanoTime())

    /** The frame clock, in nanoseconds; drawing reads it so each frame repaints. */
    internal val clock = mutableLongStateOf(0L)
    internal var active by mutableStateOf(false)
        private set

    /** Bumped each time a flying parameter reaches the counter, so it can pulse. */
    val arrivals = mutableIntStateOf(0)

    /** Off when the player asked for less motion: nothing is spawned at all. */
    var enabled = true

    /** Screen density and size, set by the layer, so effects can be sized in dp. */
    internal var density = 1f
    internal var screen = Offset.Zero

    fun setAnchor(key: String, centre: Offset) {
        anchors[key] = centre
    }

    private fun anchor(key: String): Offset? =
        if (key == CENTER) Offset(screen.x / 2f, screen.y * 0.45f) else anchors[key]

    fun play(event: FxEvent) {
        when (event) {
            is FxEvent.Coins -> coins(event.from, event.count)
            is FxEvent.Burst -> burst(event.at)
        }
    }

    /** Parameters streaming from an anchor into the header's counter. */
    fun coins(from: String, count: Int = 12) {
        val start = anchor(from) ?: return
        val end = anchors[COUNTER] ?: return
        if (!enabled) {
            arrivals.intValue++
            return
        }
        val d = density
        repeat(count) { i ->
            // Bow each path out to one side so the stream fans out instead of moving as a line.
            val mid = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f)
            val bow = (random.nextFloat() - 0.5f) * 220f * d
            val control = Offset(mid.x + bow, mid.y + (random.nextFloat() - 0.2f) * 80f * d)
            val jitter = Offset((random.nextFloat() - 0.5f) * 30f * d, (random.nextFloat() - 0.5f) * 30f * d)
            add(
                Coin(
                    start = start + jitter,
                    control = control,
                    end = end + Offset((random.nextFloat() - 0.5f) * 40f * d, 0f),
                    delay = i * 0.035f + random.nextFloat() * 0.08f,
                    life = 0.62f + random.nextFloat() * 0.22f,
                    radius = (3.2f + random.nextFloat() * 2.2f) * d,
                    color = if (i % 4 == 3) Palette.Amber else Palette.Teal,
                ),
            )
        }
    }

    /** A ring and a spray of sparks, for catching a viral moment. */
    fun burst(at: String) {
        val centre = anchor(at) ?: return
        if (!enabled) return
        val d = density
        add(Ring(centre, maxRadius = 70f * d, life = 0.55f, color = Palette.Amber))
        val colors = listOf(Palette.Amber, Palette.Violet, Palette.Teal, Palette.AmberDeep)
        repeat(22) { i ->
            val angle = i * (Math.PI * 2 / 22) + random.nextDouble() * 0.25
            add(
                Spark(
                    origin = centre,
                    angle = angle.toFloat(),
                    distance = (50f + random.nextFloat() * 50f) * d,
                    life = 0.55f + random.nextFloat() * 0.3f,
                    radius = (2.5f + random.nextFloat() * 3f) * d,
                    color = colors[i % colors.size],
                ),
            )
        }
    }

    /** A small fizz of sparks, for a purchase. */
    fun sparkle(at: String) {
        val centre = anchor(at) ?: return
        if (!enabled || particles.size > MAX_PARTICLES) return
        val d = density
        repeat(9) {
            val angle = -Math.PI / 2 + (random.nextDouble() - 0.5) * Math.PI * 1.4
            add(
                Spark(
                    origin = centre + Offset((random.nextFloat() - 0.5f) * 120f * d, 0f),
                    angle = angle.toFloat(),
                    distance = (18f + random.nextFloat() * 26f) * d,
                    life = 0.4f + random.nextFloat() * 0.25f,
                    radius = (1.6f + random.nextFloat() * 1.8f) * d,
                    color = if (random.nextBoolean()) Palette.Amber else Color.White,
                ),
            )
        }
    }

    private fun add(p: Particle) {
        if (particles.size >= MAX_PARTICLES) particles.removeAt(0)
        particles += p
        active = true
    }

    /** Advances every particle; returns false once there are none left. */
    internal fun step(now: Long): Boolean {
        clock.longValue = now
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (p.born == 0L) p.born = now
            val t = (now - p.born) / 1e9f - p.delay
            if (t >= p.life) {
                if (p is Coin) arrivals.intValue++
                it.remove()
            }
        }
        if (particles.isEmpty()) active = false
        return active
    }

    internal fun draw(scope: DrawScope) {
        val now = clock.longValue
        for (p in particles) {
            if (p.born == 0L) continue
            val t = (now - p.born) / 1e9f - p.delay
            if (t < 0f) continue
            p.draw(scope, (t / p.life).coerceIn(0f, 1f))
        }
    }

    companion object {
        /** The parameter counter in the header: where coins land. */
        const val COUNTER = "counter"
        /** The middle of the screen, for things that come from a dialog that has just closed. */
        const val CENTER = "center"
        private const val MAX_PARTICLES = 400
    }
}

private sealed class Particle(val delay: Float, val life: Float) {
    var born = 0L
    abstract fun draw(scope: DrawScope, t: Float)
}

private class Coin(
    val start: Offset,
    val control: Offset,
    val end: Offset,
    delay: Float,
    life: Float,
    val radius: Float,
    val color: Color,
) : Particle(delay, life) {
    override fun draw(scope: DrawScope, t: Float) {
        // Ease in: they gather speed as they are pulled into the counter.
        val e = t * t * (1.6f - 0.6f * t)
        val u = 1f - e
        val pos = Offset(
            u * u * start.x + 2 * u * e * control.x + e * e * end.x,
            u * u * start.y + 2 * u * e * control.y + e * e * end.y,
        )
        val size = radius * (1f - 0.45f * e)
        scope.drawCircle(color.copy(alpha = 0.22f), size * 2.6f, pos)
        scope.drawCircle(color, size, pos)
        scope.drawCircle(Color.White.copy(alpha = 0.85f), size * 0.42f, pos)
    }
}

private class Spark(
    val origin: Offset,
    val angle: Float,
    val distance: Float,
    life: Float,
    val radius: Float,
    val color: Color,
) : Particle(0f, life) {
    override fun draw(scope: DrawScope, t: Float) {
        val out = 1f - (1f - t) * (1f - t)
        val r = distance * out
        val pos = Offset(origin.x + r * cos(angle), origin.y + r * sin(angle))
        scope.drawCircle(color.copy(alpha = (1f - t) * 0.95f), radius * (1f - 0.6f * t), pos)
    }
}

private class Ring(val centre: Offset, val maxRadius: Float, life: Float, val color: Color) : Particle(0f, life) {
    override fun draw(scope: DrawScope, t: Float) {
        val out = 1f - (1f - t) * (1f - t)
        scope.drawCircle(
            color = color.copy(alpha = (1f - t) * 0.8f),
            radius = maxRadius * out,
            center = centre,
            style = Stroke(width = (1f - t) * 6f * scope.density),
        )
    }
}

val LocalFx = staticCompositionLocalOf { Fx() }

/** True when the player asked for less motion (or turned animations off system-wide). */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Registers this element's centre as an effects anchor under [key]. */
fun Modifier.fxAnchor(fx: Fx, key: String): Modifier = onGloballyPositioned { coords ->
    fx.setAnchor(key, coords.boundsInRoot().center)
}

/** Draws the effects over everything else. Touches pass straight through. */
@Composable
fun FxLayer(fx: Fx, modifier: Modifier = Modifier) {
    fx.density = LocalDensity.current.density
    LaunchedEffect(fx.active) {
        if (!fx.active) return@LaunchedEffect
        while (withFrameNanos { now -> fx.step(now) }) Unit
    }
    Canvas(modifier.fillMaxSize()) {
        fx.screen = Offset(size.width, size.height)
        if (fx.active) fx.draw(this)
    }
}
