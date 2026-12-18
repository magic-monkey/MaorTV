package tv.own.owntv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tv.own.owntv.R
import tv.own.owntv.core.brand.AppIcon
import tv.own.owntv.core.brand.AppIconSwitcher
import tv.own.owntv.ui.theme.stageAccent

/**
 * The icon colour the launcher shows right now. The in-app logo follows it, not the saved choice, so
 * logo and home-screen icon change together after the restart.
 */
@Composable
fun rememberAppliedIcon(): AppIcon {
    val context = LocalContext.current
    return remember(context) { AppIconSwitcher.applied(context) }
}

/**
 * The MaorTV M mark drawn from the new v10 gradient artwork (`maortv_mark`): the main M glyph
 * alone on its dark tile, without the inner "Maor" lettering, so it stays legible at sidebar and
 * picker sizes. [followAccent] is kept for callers from the old themed badge mark and is unused.
 */
@Composable
fun BrandMark(icon: AppIcon, size: Dp, modifier: Modifier = Modifier, followAccent: Boolean = true) {
    // The new MaorTV mark carries its own gradient tile; the old accent-triangle overlay is retired.
    if (followAccent) Unit
    Image(
        painterResource(icon.mark),
        contentDescription = null,
        modifier = modifier.size(size),
    )
}

/**
 * The wordmark: "Maor" in cream, "TV" in [tv] (the accent), drawn from core's two vectors at
 * [width]. Both share one viewport, so the height follows the drawing's own aspect.
 */
@Composable
fun Wordmark(width: Dp, modifier: Modifier = Modifier, tv: Color = stageAccent.accent, my: Color = WordmarkCream) {
    Box(modifier.width(width).height(width * WordmarkAspect)) {
        Image(painterResource(R.drawable.owntv_wordmark_my), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(my))
        Image(painterResource(R.drawable.owntv_wordmark_tv), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(tv))
    }
}

/**
 * Height / width of the wordmark: "Maor" and "TV" are drawn on one 866.195 × 178.42 viewport
 * (SF Rounded Bold, cap height 178, as in the v12 brand lockup). Constant so the lockup cannot
 * drift from the artwork.
 */
private const val WordmarkAspect = 178.42f / 866.195f

val WordmarkCream = Color(0xFFFFF6EE)

/**
 * The lockup (Brand tab, C column): the mark, then the wordmark.
 *
 * The wordmark is [WordmarkRatio] × the mark's width, which puts its cap height at ~0.45 × the mark
 * (36 → 58 wide, cap ≈ 16 dp). The old lockup sat at 0.50 and its About page at 0.36 — the two never
 * agreed — so this is the middle, and both places now use it. Side by side the gap is 0.23 × the mark
 * (14 / 62); [stacked] (the preview pane) puts the mark above with a 0.2 × gap.
 */
@Composable
fun BrandLockup(
    modifier: Modifier = Modifier,
    markSize: Int = 36,
    stacked: Boolean = false,
) {
    val icon = rememberAppliedIcon()
    val parts = @Composable {
        BrandMark(icon, markSize.dp)
        // On a light theme "Maor" takes the text colour; the cream is for dark surfaces.
        Wordmark((markSize * WordmarkRatio).dp, my = if (tv.own.owntv.ui.theme.LocalStagePalette.current.isLight) tv.own.owntv.ui.theme.StageColors.Text else WordmarkCream)
    }
    if (stacked) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy((markSize * 0.2f).dp),
        ) { parts() }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((markSize * 0.23f).dp),
        ) { parts() }
    }
}

/** Wordmark width per unit of mark width: 2.19 keeps the cap at ~0.45 × the mark for "MaorTV". */
private const val WordmarkRatio = 2.19f
