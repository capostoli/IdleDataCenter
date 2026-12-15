package com.idledatacenter.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.idledatacenter.app.R
import com.idledatacenter.app.game.BoostType
import com.idledatacenter.app.game.Perks

/**
 * The rendered 3D pictures (made in Blender by art/build_icons.py). Numbers 0..9 are the kinds of
 * compute, in order; the rest are symbols.
 */
object Arts {
    const val CITATION = 10
    const val RESEARCH = 11
    const val VIRAL = 12
    const val TROPHY = 13
    const val PERK_PEER_REVIEW = 14
    const val PERK_HEAD_START = 15
    const val PERK_ALUMNI = 16
    const val PERK_GRANTS = 17
    const val PERK_PRESS = 18
    const val PERK_NIGHT_SHIFT = 19
    const val PERK_RETENTION = 20
    const val PERK_PROCUREMENT = 21
    const val HYPE = 22
    const val OVERCLOCK = 23
    const val GRANT = 24
    const val ROCKET = 25

    /** The picture for a perk, by its id in [Perks]. */
    fun perk(id: String): Int = when (id) {
        Perks.PEER_REVIEW -> PERK_PEER_REVIEW
        Perks.HEAD_START -> PERK_HEAD_START
        Perks.ALUMNI -> PERK_ALUMNI
        Perks.GRANTS -> PERK_GRANTS
        Perks.PRESS -> PERK_PRESS
        Perks.NIGHT_SHIFT -> PERK_NIGHT_SHIFT
        Perks.RETENTION -> PERK_RETENTION
        else -> PERK_PROCUREMENT
    }

    /** The picture for a viral boost. */
    fun boost(type: BoostType): Int = when (type) {
        BoostType.HYPE -> HYPE
        BoostType.OVERCLOCK -> OVERCLOCK
    }

    internal val drawables = intArrayOf(
        R.drawable.art_gen0,
        R.drawable.art_gen1,
        R.drawable.art_gen2,
        R.drawable.art_gen3,
        R.drawable.art_gen4,
        R.drawable.art_gen5,
        R.drawable.art_gen6,
        R.drawable.art_gen7,
        R.drawable.art_gen8,
        R.drawable.art_gen9,
        R.drawable.art_citation,
        R.drawable.art_research,
        R.drawable.art_viral,
        R.drawable.art_trophy,
        R.drawable.art_perk_peer_review,
        R.drawable.art_perk_head_start,
        R.drawable.art_perk_alumni,
        R.drawable.art_perk_grants,
        R.drawable.art_perk_press,
        R.drawable.art_perk_night_shift,
        R.drawable.art_perk_retention,
        R.drawable.art_perk_procurement,
        R.drawable.art_boost_hype,
        R.drawable.art_boost_overclock,
        R.drawable.art_boost_grant,
        R.drawable.art_rocket,
    )
}

/** Nearly grey: for things not yet owned or unlocked. */
private val dimFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.15f) })

/** One of the rendered pictures, by its number in [Arts]. Decorative: rows name what it shows. */
@Composable
fun ArtImage(art: Int, size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Image(
        painter = painterResource(Arts.drawables[art]),
        contentDescription = null,
        colorFilter = if (dimmed) dimFilter else null,
        alpha = if (dimmed) 0.45f else 1f,
        modifier = modifier.size(size),
    )
}

/** The picture for a kind of compute. Every screen draws tiers through this one function. */
@Composable
fun TierArt(index: Int, size: Dp, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    ArtImage(index, size, modifier, dimmed)
}
