package tv.own.owntv.features.shell.components

import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import tv.own.owntv.ui.theme.animationsOn
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import tv.own.owntv.R
import tv.own.owntv.core.nav.MainSection
import tv.own.owntv.core.settings.SettingsRepository.NavLength
import tv.own.owntv.core.settings.SettingsRepository.NavSize
import tv.own.owntv.ui.components.BrandMark
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.Wordmark
import tv.own.owntv.ui.components.rememberAppliedIcon
import tv.own.owntv.ui.stage.StageFocus
import tv.own.owntv.ui.stage.StageSurface
import tv.own.owntv.ui.stage.drawBoxShadow
import tv.own.owntv.ui.stage.stageGlass
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.LocalStagePalette
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.ownTvTween
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText
import java.text.NumberFormat

/** What the Stage rail shows right now: the Navigation setting plus where focus is (see OwnTVShell). */
enum class RailState {
    /** A 7 px accent glow at the screen edge; the items stay focusable so ◀ can still reach them. */
    HIDDEN,
    /** The 84 px icon capsule: Floating at rest, or Size = Compact. */
    CAPSULE,
    /** The chosen Size over a scrim: the floating rail while it holds focus. */
    OPEN,
    /** The chosen Size without the scrim: Navigation = Docked. */
    PINNED,
}

/**
 * What the rail's "Now Playing" item shows: the docked channel's logo, or the equalizer while Audio
 * Mode is running (there is no picture to stand for then).
 */
data class NowPlayingRail(val logoUrl: String?, val audioMode: Boolean, val playing: Boolean)

/**
 * The rail order for this build: Search, Home, Live TV, Cinema, Guide. More last.
 *
 * 直播 + 影视：点播（Movies / Series）、体育（Sports）、下载（Downloads）、本地文件（Files）分区
 * 不再出现在导航栏。它们的代码仍在 core 里，只是没有入口；需要恢复时把对应 MainSection 加回来即可。
 */
private val StageRailOrder = listOf(
    MainSection.SEARCH, MainSection.HOME, MainSection.LIVE_TV, MainSection.CINEMA, MainSection.EPG,
)

/** The rail's width with names: Normal 280 · Wide 340 · Extra wide 400; Compact is the 84 capsule. */
private val NavSize.openWidth get() = when (this) {
    NavSize.COMPACT -> 84
    NavSize.NORMAL -> 280
    NavSize.WIDE -> 340
    NavSize.EXTRA_WIDE -> 400
}

/** The space a docked rail takes from the content, from the screen edge: 28 + 84 capsule, 24 + width with names. */
fun railDockedReserve(size: NavSize) =
    if (size == NavSize.COMPACT) (28 + 84 + 16).mpx else (24 + size.openWidth + 16).mpx

/**
 * Where content starts below the top-right cluster (34 + its 68 height + a gap) on screens that have not
 * been redrawn for Stage yet. Each screen's own phase takes this away as it gets the full canvas.
 */
val StageContentTop = 110.mpx

/**
 * The Stage navigation rail: a floating glass capsule, the rail at its
 * [size] over a scrim or docked, or only the accent glow at the edge. [count] is the number beside an
 * item (Wide and up) and [detail] the line under its name (Extra wide), null for none. [length] Full
 * runs the rail the height of the screen. Entering the rail from the content always lands on the
 * selected section, and ▶ out of it returns to exactly where the content was ([contentFocusRequester]).
 */
@Composable
fun StageRail(
    state: RailState,
    size: NavSize,
    length: NavLength,
    selected: MainSection,
    visibleSections: Set<MainSection>,
    onSelect: (MainSection) -> Unit,
    /**
     * Where the cursor is, before OK: moving through the rail opens each section in turn, so the
     * remote never needs a second press just to see a page. The shell debounces it.
     */
    onSectionFocused: (MainSection) -> Unit = {},
    count: (MainSection) -> Int?,
    detail: @Composable (MainSection) -> String?,
    profileName: String,
    profileLine: String,
    onSwitchProfile: () -> Unit,
    onPickAvatar: () -> Unit,
    modifier: Modifier = Modifier,
    /** The profile's drawn avatar (-1 = none) and its own picture (blank = none). */
    avatarId: Int = -1,
    avatarPath: String = "",
    selectedItemFocusRequester: FocusRequester,
    contentFocusRequester: FocusRequester,
    /** A screen's own way in, when it has one (Home returns to the exact control left from). */
    enterContent: (() -> Boolean)? = null,
    onFocused: () -> Unit,
    nowPlaying: NowPlayingRail?,
    onNowPlaying: () -> Unit,
    /**
     * A release newer than this build, or null for none. Non-null draws the breathing update beacon
     * above the brand — the one rail item that only exists while there is something to install.
     */
    updateVersion: String? = null,
    /** OK on the beacon: the shell opens the update dialog. */
    onUpdateClick: () -> Unit = {},
) {
    val open = (state == RailState.OPEN || state == RailState.PINNED) && size != NavSize.COMPACT
    val counts = size >= NavSize.WIDE
    val details = size == NavSize.EXTRA_WIDE
    val full = length == NavLength.FULL
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    var hasFocus by remember { mutableStateOf(false) }
    // The beacon's bubble is drawn in this root Box, not in the rail: the rail clips its own contents
    // to the animated width, so a bubble budded inside it would be cut off in the 84 px capsule.
    var rootOrigin by remember { mutableStateOf(Rect.Zero) }
    var beaconBounds by remember { mutableStateOf(Rect.Zero) }
    var beaconFocused by remember { mutableStateOf(false) }
    var railRight by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    // Search, Settings and More all land on a rail item: Search has its own, Settings lives behind More.
    val focusSection = when {
        selected == MainSection.SETTINGS || selected == MainSection.MORE -> MainSection.MORE
        selected == MainSection.SEARCH || selected in visibleSections -> selected
        else -> StageRailOrder.firstOrNull { it in visibleSections } ?: MainSection.MORE
    }
    val items = StageRailOrder.filter { it == MainSection.SEARCH || it in visibleSections } + MainSection.MORE

    // Slide in from the edge (320 ms, or a snap with animations off) when the rail leaves HIDDEN. A rail
    // that opens from the capsule already on screen widens in place instead: sliding it in from off-screen
    // made the capsule vanish and come back, a visible double take.
    val slide = remember { Animatable(0f) }
    val slideSpec: androidx.compose.animation.core.AnimationSpec<Float> = ownTvTween(320)
    val capsuleWidth = 84.mpx
    val openWidth = size.openWidth.mpx
    // The width the names are laid out at. A compact rail that widens on focus is handed Compact again the
    // moment it starts to close, and its rows measured at 84 squeezed the icons for the whole narrowing; the
    // last width with names stays until the rail is back in its capsule.
    var namesWidth by remember { mutableStateOf(maxOf(openWidth, NavSize.NORMAL.openWidth.mpx)) }
    if (openWidth > capsuleWidth) namesWidth = openWidth
    val hidden = state == RailState.HIDDEN
    val railWidth = remember { Animatable(if (open) openWidth else capsuleWidth, Dp.VectorConverter) }
    val widthSpec: androidx.compose.animation.core.AnimationSpec<Dp> = ownTvTween(320)
    var wasHidden by remember { mutableStateOf(hidden) }
    LaunchedEffect(open, hidden, openWidth) {
        val target = if (open) openWidth else capsuleWidth
        // In or out of HIDDEN the rail only slides, at its final width, exactly as before: growing while
        // it slides in would be two motions at once.
        if (hidden || wasHidden) railWidth.snapTo(target) else launch { railWidth.animateTo(target, widthSpec) }
        wasHidden = hidden
        slide.animateTo(if (hidden) -1f else 0f, slideSpec)
    }
    // Names stay laid out until the width has closed back to the capsule, so collapsing mirrors opening
    // instead of re-centring the icons in a rail that is still wide. Derived, so the rail recomposes when
    // this flips, not on every frame of the widening.
    val shown by remember(open, capsuleWidth) { derivedStateOf { open || railWidth.value > capsuleWidth } }
    // Names fade in over the second half of the widening (and out over the first half of the narrowing),
    // so a rail too narrow for them never shows them squeezed down to an ellipsis. A lambda, read in
    // each label's draw layer only.
    val namesAlpha: () -> Float = {
        ((railWidth.value - capsuleWidth) / (namesWidth - capsuleWidth).coerceAtLeast(1.mpx) * 2f - 1f).coerceIn(0f, 1f)
    }
    // Into the page: the screen's own way in when it has one, the page's requester otherwise. A
    // failure is worth a retry — the page may be one frame short of composing.
    val enterContentNow: () -> Boolean = {
        enterContent?.invoke() == true ||
            runCatching { contentFocusRequester.requestFocus() }.getOrDefault(false)
    }

    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.boundsInWindow() },
    ) {
        if (state == RailState.OPEN && open) {
            Box(Modifier.fillMaxSize().background(StageColors.Scrim))
        }
        if (state == RailState.HIDDEN) RailEdgeGlow(Modifier.align(Alignment.CenterStart))

        val edge = if (shown) 24.mpx else 28.mpx
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = edge)
                .then(if (full) Modifier.padding(vertical = 24.mpx).fillMaxHeight() else Modifier)
                // Where the beacon's bubble buds from: the rail's right edge at its animated width.
                .onGloballyPositioned { railRight = it.boundsInWindow().right }
                // The animated width is read here, in layout, so each frame of the widening re-lays the
                // rail out without recomposing it.
                .layout { measurable, constraints ->
                    val w = railWidth.value.roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
                    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                    layout(w, placeable.height) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    val travel = (railWidth.value + edge).toPx()
                    translationX = slide.value * travel * (if (rtl) -1f else 1f)
                }
                // Fades as it slides out, so its shadow never lingers at the edge once hidden.
                .alpha(if (state == RailState.HIDDEN) (1f + slide.value).coerceIn(0f, 1f) else 1f)
                .onFocusChanged {
                    // Every entry from the content lands on the selected section, not on whatever item
                    // happens to line up; moves inside the rail do not re-trigger this.
                    val entered = it.hasFocus && !hasFocus
                    hasFocus = it.hasFocus
                    if (it.hasFocus) onFocused()
                    if (entered) scope.launch { runCatching { selectedItemFocusRequester.requestFocus() } }
                }
                .focusProperties {
                    onExit = {
                        val out = if (rtl) FocusDirection.Left else FocusDirection.Right
                        if (requestedFocusDirection == out) {
                            // Focus cannot be moved from inside a focus change: stop this one, and let
                            // the screen place focus itself on the next frame.
                            cancelFocusChange()
                            scope.launch {
                                withFrameNanos { }
                                if (!enterContentNow()) {
                                    // One more frame: a screen whose own way in is still composing.
                                    withFrameNanos { }
                                    enterContentNow()
                                }
                            }
                        }
                    }
                }
                // ▶ always leaves for the content. The open rail can cover the content's left
                // column (More's sheet), and then the D-pad search finds nothing to its right and focus
                // simply stayed in the rail.
                .onKeyEvent { e ->
                    val out = if (rtl) Key.DirectionLeft else Key.DirectionRight
                    if (e.key != out) return@onKeyEvent false
                    if (e.type == KeyEventType.KeyDown) scope.launch {
                        withFrameNanos { }
                        if (!enterContentNow()) {
                            withFrameNanos { }
                            enterContentNow()
                        }
                    }
                    true
                }
                .focusGroup()
                .stageGlass(if (shown) 34.mpx else 42.mpx, overContent = true)
                // The open rail keeps the capsule's vertical sizes (16 padding, 58 rows, the same gaps), so
                // opening and closing only change the width: the rail never grows or shrinks in height.
                .padding(horizontal = if (shown) 16.mpx else 0.mpx, vertical = 16.mpx)
                // While it widens, the rows are laid out at the open rail's width and clipped to the
                // current one, so the icons are never squeezed in a rail still too narrow for them.
                .clipToBounds()
                .layout { measurable, constraints ->
                    val innerWidth = if (shown) (namesWidth - 32.mpx).roundToPx().coerceAtLeast(0) else null
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = innerWidth ?: constraints.minWidth, maxWidth = innerWidth ?: constraints.maxWidth),
                    )
                    layout(constraints.maxWidth, placeable.height) { placeable.place(0, 0) }
                },
            horizontalAlignment = if (shown) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.mpx),
        ) {
            if (updateVersion != null) {
                RailUpdateBeacon(
                    open = shown,
                    onClick = onUpdateClick,
                    onFocus = { beaconFocused = it },
                    onPlace = { beaconBounds = it },
                )
            }
            RailBrand(shown, namesAlpha)
            if (nowPlaying != null) {
                RailItem(
                    icon = if (nowPlaying.audioMode) OwnTVIcon.EQ else OwnTVIcon.PLAY,
                    label = stringResource(R.string.shell_now_playing),
                    trailing = if (nowPlaying.audioMode && counts) stringResource(R.string.shell_now_playing_audio) else null,
                    detail = null,
                    open = shown,
                    namesAlpha = namesAlpha,
                    active = false,
                    accentIcon = true,
                    onClick = onNowPlaying,
                )
                RailSeparator(shown)
            }
            items.forEach { section ->
                RailItem(
                    icon = section.stageIcon,
                    label = stringResource(section.labelRes),
                    trailing = if (counts) count(section)?.let { NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(it) } else null,
                    detail = if (details) detail(section) else null,
                    open = shown,
                    namesAlpha = namesAlpha,
                    active = section == selected ||
                        (section == MainSection.MORE && selected == MainSection.SETTINGS),
                    onClick = { onSelect(section) },
                    onFocused = { onSectionFocused(section) },
                    modifier = if (section == focusSection) Modifier.focusRequester(selectedItemFocusRequester) else Modifier,
                )
            }
            // Full height: the profile sits at the bottom, after the last separator.
            if (full) Spacer(Modifier.weight(1f))
            RailSeparator(shown)
            RailProfile(shown, namesAlpha, profileName, profileLine.takeIf { counts }, avatarId, avatarPath, onSwitchProfile, onPickAvatar)
        }

        // Buds out of the beacon while it holds focus: the version that release carries, drawn to the
        // rail's right, where the rail itself draws nothing. Not focusable — it is a label, not a button.
        if (updateVersion != null && beaconFocused && state != RailState.HIDDEN) {
            RailUpdateBubble(
                version = updateVersion,
                x = with(density) { (railRight - rootOrigin.left).toDp() } + 16.mpx,
                y = with(density) { (beaconBounds.center.y - rootOrigin.top).toDp() } - 23.mpx,
            )
        }
    }
}

private val MainSection.stageIcon: OwnTVIcon
    get() = when (this) {
        MainSection.SEARCH -> OwnTVIcon.SEARCH
        MainSection.HOME -> OwnTVIcon.HOME
        MainSection.LIVE_TV -> OwnTVIcon.LIVE_TV
        MainSection.CINEMA -> OwnTVIcon.MOVIES
        MainSection.EPG -> OwnTVIcon.EPG
        MainSection.SPORTS -> OwnTVIcon.SPORTS
        MainSection.MOVIES -> OwnTVIcon.MOVIES
        MainSection.SERIES -> OwnTVIcon.SERIES
        MainSection.DOWNLOADS -> OwnTVIcon.DOWNLOADS
        MainSection.FILES -> OwnTVIcon.FOLDER
        MainSection.MORE, MainSection.SETTINGS -> OwnTVIcon.TILES
    }

/** `.edge`: 7 × 150 at the screen edge, accent, glowing 22 px at 80% and 60 px at 35%, 90% opaque. */
@Composable
private fun RailEdgeGlow(modifier: Modifier) {
    val accent = stageAccent.accent
    Box(
        modifier
            .size(7.mpx, 150.mpx)
            .alpha(0.9f)
            .drawBehind {
                val r = 7.mpx.toPx()
                drawBoxShadow(accent.copy(alpha = 0.35f), 60.mpx.toPx(), r)
                drawBoxShadow(accent.copy(alpha = 0.8f), 22.mpx.toPx(), r)
                // border-radius: 0 7 7 0 — square against the screen edge, round on the inside.
                drawRoundRect(accent, cornerRadius = CornerRadius(r))
                drawRect(accent, size = size.copy(width = size.width / 2f))
            },
    )
}

/**
 * `.beacon`: the update beacon above the brand — a 30 px accent disc with a breathing halo, drawn only
 * while a release newer than this build exists, so nothing is on screen when there is nothing to
 * install. It occupies a rail row's height (58) in either state, so the rail does not resize when the
 * beacon appears or when the rail opens; OK opens the update dialog.
 */
@Composable
private fun RailUpdateBeacon(
    open: Boolean,
    onClick: () -> Unit,
    onFocus: (Boolean) -> Unit,
    onPlace: (Rect) -> Unit,
) {
    StageSurface(
        onClick = onClick,
        radius = 15.mpx,
        modifier = Modifier
            .padding(start = if (open) 18.mpx else 0.mpx, top = 14.mpx, bottom = 14.mpx)
            .size(30.mpx)
            .onFocusChanged { onFocus(it.isFocused) }
            .onGloballyPositioned { onPlace(it.boundsInWindow()) },
        // A ring outside the disc rather than a fill: the beacon keeps its own breathing glow, and a
        // filled accent circle at this size reads as a button that is already pressed.
        focusStyle = StageFocus.POSTER,
        contentAlignment = Alignment.Center,
    ) { _ ->
        val a = stageAccent
        // One 1.6 s breathing cycle. With Animations Off the halo is drawn still instead of running a
        // transition: `infiniteRepeatable` must never be handed the 0 ms tween that ownTvTween returns.
        val scale: Float
        val halo: Float
        if (animationsOn) {
            val breath = rememberInfiniteTransition(label = "updateBeacon")
            scale = breath.animateFloat(
                initialValue = 1.05f,
                targetValue = 1.75f,
                animationSpec = infiniteRepeatable(tween(1_600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "beaconScale",
            ).value
            halo = breath.animateFloat(
                initialValue = 0.30f,
                targetValue = 0.04f,
                animationSpec = infiniteRepeatable(tween(1_600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "beaconHalo",
            ).value
        } else {
            scale = 1.4f
            halo = 0.16f
        }
        Box(
            modifier = Modifier
                .size(30.mpx)
                .drawBehind {
                    val r = size.minDimension / 2f
                    // The halo reaches well past the disc, so the pulse reads from the sofa: a ring that
                    // only hugged the disc looked like a static border, not a breathing light.
                    drawCircle(a.accent.copy(alpha = halo), radius = r * scale, center = center)
                    drawCircle(a.accent, radius = r, center = center)
                },
            contentAlignment = Alignment.Center,
        ) {
            OwnTVIcon(OwnTVIcon.DOWNLOADS, a.onAccent, Modifier.size(16.mpx))
        }
    }
}

/**
 * The pill that buds out of the beacon while it holds focus: the release's version, so the sofa learns
 * what is waiting without opening anything. Measured at its final size and revealed by a window that
 * grows from the beacon side, which is what makes it read as splitting off the beacon rather than as a
 * card fading in. Never focusable — it is a label.
 */
@Composable
private fun RailUpdateBubble(version: String, x: Dp, y: Dp) {
    val grow = remember { Animatable(0f) }
    // Read here, not inside the effect: ownTvTween is composable and the effect body is not.
    val spec: androidx.compose.animation.core.AnimationSpec<Float> = ownTvTween(240)
    LaunchedEffect(Unit) { grow.animateTo(1f, spec) }
    val palette = LocalStagePalette.current
    val accent = stageAccent.accent
    Row(
        modifier = Modifier
            .offset(x = x, y = y)
            .layout { measurable, constraints ->
                val full = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
                val width = (full.width * grow.value).roundToInt().coerceAtLeast(1)
                layout(width, full.height) { full.place(0, 0) }
            }
            .clipToBounds()
            // Opaque, not glass: the bubble opens over a page of titles and posters, and the rail's own
            // glass let that text read straight through the version number.
            .drawBehind {
                val r = 23.mpx.toPx()
                drawBoxShadow(palette.shadowTint.copy(alpha = 0.3f), 26.mpx.toPx(), r, dy = 8.mpx.toPx())
                drawRoundRect(palette.page, cornerRadius = CornerRadius(r))
                drawRoundRect(accent.copy(alpha = 0.22f), cornerRadius = CornerRadius(r), style = Stroke(1.mpx.toPx()))
            }
            .padding(horizontal = 24.mpx)
            .height(46.mpx),
        horizontalArrangement = Arrangement.spacedBy(12.mpx),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.update_beacon_version, version),
            style = stageText(17, 700),
            color = StageColors.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The mark (50), with the wordmark beside it when the rail is open (`.brandrow`, 0 10 18 padding). */@Composable
private fun ColumnScope.RailBrand(open: Boolean, namesAlpha: () -> Float) {
    val icon = rememberAppliedIcon()
    if (!open) {
        BrandMark(icon, 50.mpx, Modifier.padding(bottom = 12.mpx))
        return
    }
    Row(
        Modifier.padding(start = 10.mpx, end = 10.mpx, bottom = 12.mpx),
        horizontalArrangement = Arrangement.spacedBy(14.mpx),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(icon, 50.mpx)
        // The wordmark beside the 50 mark: 1.60 × the mark, as the lockup sizes it.
        Box(Modifier.graphicsLayer { alpha = namesAlpha() }) { Wordmark(80.mpx) }
    }
}

@Composable
private fun RailSeparator(open: Boolean) {
    Box(
        Modifier
            .then(if (open) Modifier.fillMaxWidth().padding(horizontal = 14.mpx, vertical = 8.mpx) else Modifier.padding(vertical = 8.mpx).width(34.mpx))
            .height(1.mpx)
            .background(StageColors.Ink.copy(alpha = 0.12f)),
    )
}

/**
 * `.frail .it`: a 58 × 58 icon tile in the capsule, a 60 high row with its label, [detail] line under it
 * and count when open.
 * Active = accent icon on accent 14%, plus the glowing dot outside the capsule; focused = FILLED.
 */
@Composable
private fun RailItem(
    icon: OwnTVIcon,
    label: String,
    trailing: String?,
    detail: String?,
    open: Boolean,
    namesAlpha: () -> Float,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentIcon: Boolean = false,
    /** Fires when the cursor lands on this row: the section opens without waiting for OK. */
    onFocused: () -> Unit = {},
) {
    val a = stageAccent
    val r = 20.mpx
    StageSurface(
        onClick = onClick,
        radius = r,
        // At least 60, not exactly: with a large font size the name and its detail line need more, and a
        // fixed height cut the detail line off (#7.2).
        modifier = modifier
            .then(if (open) Modifier.fillMaxWidth().heightIn(min = 58.mpx) else Modifier.size(58.mpx))
            .onFocusChanged { if (it.isFocused) onFocused() },
        idle = if (active) Modifier.background(a.accent.copy(alpha = 0.14f), RoundedCornerShape(r)) else Modifier,
        contentAlignment = if (open) Alignment.CenterStart else Alignment.Center,
    ) { focused ->
        val iconTint = when {
            focused -> a.onAccent
            active || accentIcon -> a.accent
            else -> StageColors.NavText
        }
        if (!open) {
            OwnTVIcon(icon, iconTint, Modifier.size(27.mpx))
            if (active && !focused) RailActiveDot(Modifier.align(Alignment.CenterEnd).offset(x = 9.mpx))
            return@StageSurface
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.mpx, vertical = 6.mpx),
            horizontalArrangement = Arrangement.spacedBy(18.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OwnTVIcon(icon, iconTint, Modifier.size(26.mpx))
            Column(Modifier.weight(1f).graphicsLayer { alpha = namesAlpha() }) {
                Text(
                    label,
                    style = stageText(21, 600),
                    color = if (focused) a.onAccent else if (active) a.accent else StageColors.Text,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (detail != null) {
                    // `.dt`: 14/500 dim, 2 px under the name; on the focused (filled) row on-accent at 80%.
                    Text(
                        detail,
                        style = stageText(14, 500),
                        color = if (focused) a.onAccent.copy(alpha = 0.8f) else StageColors.Dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.mpx),
                    )
                }
            }
            if (trailing != null) {
                Text(trailing, style = stageText(16, 600), color = if (focused) a.onAccent else StageColors.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { alpha = namesAlpha() })
            }
        }
    }
}

/** `.it.on::after`: 6 px, 9 px outside the capsule's item, glowing 10 px. */
@Composable
private fun RailActiveDot(modifier: Modifier) {
    val accent = stageAccent.accent
    Box(
        modifier
            .size(6.mpx)
            .drawBehind {
                drawBoxShadow(accent, 10.mpx.toPx(), size.minDimension / 2f)
                drawCircle(accent)
            },
    )
}

/**
 * The profile: the 46 px avatar alone in the capsule, avatar + name when open, with "All playlists ·
 * switch ›" under it from Size Wide up ([line]). OK switches profile; a long press changes the avatar.
 */
@Composable
private fun RailProfile(open: Boolean, namesAlpha: () -> Float, name: String, line: String?, avatarId: Int, avatarPath: String, onSwitchProfile: () -> Unit, onPickAvatar: () -> Unit) {
    val a = stageAccent
    val initial = name.trim().take(1).uppercase().ifEmpty { "?" }
    StageSurface(
        onClick = onSwitchProfile,
        onLongClick = onPickAvatar,
        radius = if (open) 20.mpx else 23.mpx,
        modifier = if (open) Modifier.padding(top = 4.mpx).fillMaxWidth().heightIn(min = 46.mpx) else Modifier.padding(top = 4.mpx).size(46.mpx),
        // Alone in the capsule the avatar covers a fill, so it takes the ring instead.
        focusStyle = if (open) StageFocus.FILLED else StageFocus.POSTER,
        contentAlignment = if (open) Alignment.CenterStart else Alignment.Center,
    ) { focused ->
        if (!open) {
            RailAvatar(initial, avatarId = avatarId, imagePath = avatarPath)
            return@StageSurface
        }
        Row(
            Modifier.padding(horizontal = 12.mpx),
            horizontalArrangement = Arrangement.spacedBy(14.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RailAvatar(initial, avatarId = avatarId, imagePath = avatarPath)
            Column(Modifier.graphicsLayer { alpha = namesAlpha() }) {
                Text(name, style = stageText(19, 700), color = if (focused) a.onAccent else StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (line != null) {
                    Text("$line ›", style = stageText(15, 400), color = if (focused) a.onAccent else StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * `.frail .av`: the profile's avatar or own picture in a circle; with neither, its initial on the orange
 * gradient, 20/800 in #2A0D12. More's profile row draws it 58 / 24.
 */
@Composable
internal fun RailAvatar(initial: String, size: Int = 46, textSize: Int = 20, avatarId: Int = -1, imagePath: String = "") {
    if (avatarId != -1 || imagePath.isNotBlank()) {
        tv.own.owntv.ui.components.OwnTVAvatar(avatarId = avatarId, imagePath = imagePath, modifier = Modifier.size(size.mpx).clip(CircleShape))
        return
    }
    Box(
        Modifier
            .size(size.mpx)
            .background(Brush.linearGradient(listOf(Color(0xFFFFB35C), Color(0xFFFF5F7A))), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = stageText(textSize, 800), color = Color(0xFF2A0D12), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
