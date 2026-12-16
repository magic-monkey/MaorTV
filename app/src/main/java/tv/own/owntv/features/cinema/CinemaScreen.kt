package tv.own.owntv.features.cinema

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import tv.own.owntv.R
import tv.own.owntv.core.cinema.CinemaArt
import tv.own.owntv.core.cinema.CinemaCard
import tv.own.owntv.core.cinema.CinemaFile
import tv.own.owntv.core.cinema.CinemaKind
import tv.own.owntv.core.cinema.CinemaSeason
import tv.own.owntv.core.cinema.CinemaSeasons
import tv.own.owntv.core.cinema.CinemaState
import tv.own.owntv.core.cinema.CinemaWall
import tv.own.owntv.core.cinema.CinemaWallItem
import tv.own.owntv.core.cinema.CinemaWallKind
import tv.own.owntv.core.files.LocalFile
import tv.own.owntv.core.files.LocalFileKind
import tv.own.owntv.core.files.LocalFileProgress
import tv.own.owntv.core.files.LocalFileProgressStore
import tv.own.owntv.core.metadata.MetadataImages
import tv.own.owntv.core.settings.SettingsRepository
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.ResumeDialog
import tv.own.owntv.ui.components.formatTimestamp
import tv.own.owntv.ui.components.trapAllFocusExit
import tv.own.owntv.ui.stage.StageButton
import tv.own.owntv.ui.stage.StagePopup
import tv.own.owntv.ui.stage.StagePopupOption
import tv.own.owntv.ui.stage.StagePopupIcon
import tv.own.owntv.ui.stage.StagePoster
import tv.own.owntv.ui.stage.StageSegmented
import tv.own.owntv.ui.theme.LocalStagePalette
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.StageRadii
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * 影视 — the films and shows on the saved WebDAV servers, as a poster wall.
 *
 * Films and shows are two libraries side by side: the header's switch picks which one the wall
 * shows, each with its own count. One card per film, one per show. OK on a card opens its title page —
 * the artwork at a readable size, what the scraper found, and the button that plays or carries on —
 * and the page's "Edit metadata" holds the ways to fix a wrong card: a name typed by hand, a fresh
 * scrape, or dropping the typed name again. Starting a film lives on that page alone, so no key has
 * to mean both "play" and "menu" any more.
 *
 * The wall is ordered by when a title landed on the server, newest first — that is what a library
 * grows into, so what was just added is the first thing seen. The header's sort button switches to
 * name order, for the times a library is being browsed rather than watched.
 *
 * A film is picked up where it was left: its position is saved while it plays (player-core's local
 * progress, keyed by the server's own address for the file), the poster carries the same bar the
 * other walls draw, and opening it again asks whether to carry on or start over — the setting in
 * Video player → When a film has a saved position decides which of the three it does.
 */
@Composable
fun CinemaScreen(
    contentStart: Dp,
    onChildFocused: () -> Unit,
    onEntryHook: ((() -> Boolean)?) -> Unit,
    /** [startPositionMs] is where the film carries on from — 0 for the beginning. */
    onPlay: (CinemaCard, CinemaFile, Long) -> Unit,
    onAddServer: () -> Unit,
    modifier: Modifier = Modifier,
    /** Arrived here by Back from the player: take focus into the wall (a rail visit does not). */
    restoreFocus: Boolean = false,
    onRestored: () -> Unit = {},
    settings: SettingsRepository = koinInject(),
    vm: CinemaViewModel = koinViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val servers by vm.servers.collectAsStateWithLifecycle()
    val progressStore = koinInject<LocalFileProgressStore>()
    val downloadServer = koinInject<tv.own.owntv.core.download.DownloadServer>()
    // The resume positions of this profile, by the address each film plays from.
    val profileId by settings.activeProfileId.collectAsStateWithLifecycle(null)
    val resumeMode by settings.resumeMode.collectAsStateWithLifecycle(SettingsRepository.ResumeMode.ASK)
    val progressFlow = remember(profileId) { profileId?.let(progressStore::observe) ?: flowOf(emptyMap()) }
    val progress by progressFlow.collectAsStateWithLifecycle(emptyMap())
    var episodesOf by remember { mutableStateOf<EpisodePick?>(null) }
    // A merged card (a film series, or a show with more than one season) opens its second-level
    // poster wall instead of a single title page.
    var shelfOf by remember { mutableStateOf<CinemaWallItem?>(null) }
    // Films and shows are two libraries of their own: the wall shows one of them at a time.
    var series by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(CinemaSort.ADDED) }
    var sortOpen by remember { mutableStateOf(false) }
    // A poster opens its own title page: the artwork, what the scraper found, and the way in to play
    // it, name it or ask the sources again. The card being named by hand is a step above that page.
    var detailOf by remember { mutableStateOf<CinemaCard?>(null) }
    var editOf by remember { mutableStateOf<CinemaCard?>(null) }
    var matchOf by remember { mutableStateOf<CinemaCard?>(null) }
    var renameOf by remember { mutableStateOf<CinemaCard?>(null) }
    // The film a press asked to carry on with, held until the prompt is answered. Nothing is playing
    // while it is set, so it can never be a second start behind the first.
    var resumeOf by remember { mutableStateOf<Triple<CinemaCard, CinemaFile, Long>?>(null) }
    // One requester per card: closing a menu puts the cursor back on the poster it came from, and a
    // single requester can only ever point at the first.
    val cardFocus = remember { HashMap<String, FocusRequester>() }
    val collator = remember { java.text.Collator.getInstance().apply { strength = java.text.Collator.PRIMARY } }
    // The wall folds films sharing a TMDB collection into one series card. Shows are already
    // single cards (CinemaLibrary merges a show's split season folders); a multi-season show is
    // still one wall card and opens its season wall from its title page.
    val wall = remember(state.cards, state.art) { CinemaWall.build(state.cards, state.art) }
    val movies = remember(wall) { wall.filter { it.kind != CinemaWallKind.SERIES } }
    val shows = remember(wall) { wall.filter { it.kind == CinemaWallKind.SERIES } }
    val cards = remember(series, movies, shows, sort, collator) {
        (if (series) shows else movies).sortedWith(
            when (sort) {
                CinemaSort.ADDED -> compareByDescending<CinemaWallItem> { it.addedAt }
                    .thenComparator { a, b -> collator.compare(a.title, b.title) }
                CinemaSort.NAME -> Comparator { a, b -> collator.compare(a.title, b.title) }
            },
        )
    }
    val firstCard = remember { FocusRequester() }
    val addServer = remember { FocusRequester() }
    val sortButton = remember { FocusRequester() }
    // The title page's own controls: where a poster's press lands, and where a dialog it opened
    // hands the cursor back to.
    val detailPlay = remember { FocusRequester() }
    val detailEdit = remember { FocusRequester() }
    val shelfEditFocus = remember { FocusRequester() }
    val shelfChildFocus = remember { HashMap<String, FocusRequester>() }
    fun shelfRequester(key: String): FocusRequester = shelfChildFocus.getOrPut(key) { FocusRequester() }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // The other library starts at its top, not wherever the one just left was scrolled to. A new
    // order is the same thing: the first card of the new order is where reading starts.
    LaunchedEffect(series, sort) { runCatching { gridState.scrollToItem(0) } }

    // The servers are read on every visit: the wall is already there from the last one, and a film
    // added to the share in between shows up without the user having to find a refresh button.
    LaunchedEffect(servers.size) { vm.refresh() }

    // The wall is drawn from whatever the store had last time; "nothing yet" is only true once
    // that cache has actually been read and the server answered with no cards.
    val empty = state.loaded && state.cards.isEmpty() && !state.scanning
    DisposableEffect(onEntryHook, empty) {
        onEntryHook {
            runCatching { if (empty) addServer.requestFocus() else firstCard.requestFocus() }.getOrDefault(false)
        }
        onDispose { onEntryHook(null) }
    }
    // Back from the player lands on the wall. A rail visit does not: the cursor stays in the rail
    // to keep picking, and ▶ goes into the wall through [onEntryHook].
    LaunchedEffect(restoreFocus, empty) {
        if (!restoreFocus) return@LaunchedEffect
        // A title page or second-level wall is still open over the wall: its own controls hold
        // the cursor, and pulling focus down to the grid would put it behind the page. A shelf has
        // no single play control to hold it, so put the cursor back on its first poster.
        if (detailOf != null) { onRestored(); return@LaunchedEffect }
        shelfOf?.let { shelf ->
            val key = if (shelf.kind == CinemaWallKind.SERIES) {
                val card = shelf.primary
                CinemaSeasons.seasons(card, state.art[card.id]).firstOrNull()?.let { cinemaSeasonKey(it) }
            } else {
                shelf.cards.firstOrNull()?.id
            }
            if (key != null) {
                val requester = shelfRequester(key)
                repeat(FOCUS_RETRY_FRAMES) {
                    withFrameNanos { }
                    if (runCatching { requester.requestFocus() }.getOrDefault(false)) {
                        onRestored()
                        return@LaunchedEffect
                    }
                }
            }
            onRestored()
            return@LaunchedEffect
        }
        withFrameNanos { }
        runCatching { if (empty) addServer.requestFocus() else firstCard.requestFocus() }
        onRestored()
    }

    // A menu is one level down from the wall; closing it must not throw the cursor to the top of it.
    // A single request made in the same event that tears the overlay down is dropped while the
    // overlay still holds focus, which left the wall with no focused poster at all; keep asking
    // over the next frames until the cursor lands.
    fun focusCard(id: String) {
        val target = if (id == cards.firstOrNull()?.id) firstCard else cardFocus[id]
        scope.launch {
            // The title page is torn down by the recomposition of the frame after detailOf clears,
            // and its focused control leaving composition drops focus stage by stage; asking before
            // that teardown has landed is accepted and then overridden. Let the teardown frame pass
            // before the first request, then keep asking until the poster holds focus.
            repeat(2) { withFrameNanos { } }
            repeat(FOCUS_RETRY_FRAMES) {
                if (runCatching { target?.requestFocus() == true }.getOrDefault(false)) return@launch
                withFrameNanos { }
            }
        }
    }

    // Closing an overlay on the title page hands the cursor back to its own control, frame by frame
    // until the overlay has let the focus go (a single request is dropped while it still holds it).
    fun focusLater(target: FocusRequester) {
        scope.launch {
            repeat(FOCUS_RETRY_FRAMES) {
                withFrameNanos { }
                if (runCatching { target.requestFocus() }.getOrDefault(false)) return@launch
            }
        }
    }

    // Where a popup opened from "Edit metadata" hands the cursor back to: the title page (the film
    // or the single-season show), the second-level wall (a show's own edit button), or the wall card.
    fun restoreEditFocus() {
        when {
            detailOf != null -> focusLater(detailEdit)
            shelfOf != null -> focusLater(shelfEditFocus)
            else -> detailOf?.let { focusCard(it.id) }
        }
    }

    fun openWallItem(item: CinemaWallItem) {
        val card = item.primary
        when {
            item.kind == CinemaWallKind.COLLECTION -> shelfOf = item
            item.kind == CinemaWallKind.SERIES &&
                CinemaSeasons.seasons(card, state.art[card.id]).size > 1 -> shelfOf = item
            else -> detailOf = card
        }
    }

    // The address the player will open — the same string player-core keys a saved position by, so it
    // has to be built exactly as Files builds it, from the server's root and the folder inside it.
    fun locationOf(card: CinemaCard, file: CinemaFile): String? =
        servers.firstOrNull { it.id == card.serverId }
            ?.let { server -> runCatching { downloadServer.fileUrl(server, file.folder, file.name) }.getOrNull() }

    fun savedRow(card: CinemaCard, file: CinemaFile): LocalFileProgress? =
        locationOf(card, file)?.let { progressStore.progressFor(progress, it, file.sizeBytes) }

    // A poster that was opened before carries the bar the other walls draw. A show has one bar per
    // episode, not one for the card, so only a film's own file can say how far it got.
    fun watchedFraction(card: CinemaCard): Float? = if (card.kind != CinemaKind.MOVIE) null else {
        savedRow(card, card.primary)
            ?.takeIf { it.durationMs > 0 }
            ?.let { (it.positionMs.toFloat() / it.durationMs).coerceIn(0f, 1f) }
    }

    // Picking a film: carry on, ask, or start from the top — the same three answers as the film wall.
    // A position under ten seconds is left unstored by the player anyway, so it never asks.
    fun play(card: CinemaCard, file: CinemaFile) {
        val position = savedRow(card, file)?.positionMs?.takeIf { it >= 10_000 } ?: 0L
        when {
            position <= 0L || resumeMode == SettingsRepository.ResumeMode.NEVER -> onPlay(card, file, 0)
            resumeMode == SettingsRepository.ResumeMode.AUTO -> onPlay(card, file, position)
            else -> resumeOf = Triple(card, file, position)
        }
    }

    // The wall and the title page it opens share one box: the page is a layer over the wall, not a
    // dialog window, because the player swaps the shell's content area out from under both.
    Box(modifier) {
    Column(
        modifier
            .fillMaxSize()
            .onFocusChanged { if (it.hasFocus) onChildFocused() }
            .focusGroup(),
    ) {
        // The cache is still being read: an empty prompt here would flash the "add a server" page
        // over a library that is about to appear a frame later.
        if (!state.loaded) return@Column
        if (empty) {
            CinemaEmpty(
                hasServers = servers.isNotEmpty(),
                onAddServer = onAddServer,
                addFocus = addServer,
                modifier = Modifier.padding(start = contentStart + 20.mpx, end = 44.mpx, top = 52.mpx),
            )
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(POSTER_WIDTH),
            state = gridState,
            contentPadding = PaddingValues(start = contentStart + 20.mpx, end = 44.mpx, top = 52.mpx, bottom = 48.mpx),
            horizontalArrangement = Arrangement.spacedBy(24.mpx),
            verticalArrangement = Arrangement.spacedBy(30.mpx),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                CinemaHeader(
                    state = state,
                    movies = movies.size,
                    shows = shows.size,
                    series = series,
                    onSeries = { series = it },
                    sort = sort,
                    onSort = { sortOpen = true },
                    sortFocus = sortButton,
                    onRefresh = { vm.refreshMetadata() },
                    onAddServer = onAddServer,
                )
            }
            if (cards.isEmpty() && !state.scanning) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.cinema_empty_kind), style = stageText(20, 500), color = StageColors.Dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            items(cards, key = { it.id }) { item ->
                val requester = remember(item.id) { FocusRequester() }
                androidx.compose.runtime.SideEffect { cardFocus[item.id] = requester }
                CinemaWallPosterCard(
                    item = item,
                    onOpen = { openWallItem(item) },
                    progress = if (item.kind == CinemaWallKind.MOVIE) watchedFraction(item.primary) else null,
                    modifier = Modifier.focusRequester(if (item.id == cards.firstOrNull()?.id) firstCard else requester),
                )
            }
        }
    }

    // The second-level wall, laid over the first one: a film series lists its films, a show with
    // several seasons lists its seasons. A film it opens puts its title page above it.
    shelfOf?.let { shelf ->
        CinemaShelfDetail(
            shelf = shelf,
            art = state.art,
            contentStart = contentStart,
            requesterFor = { key -> shelfRequester(key) },
            editFocus = shelfEditFocus,
            progressOf = { movie -> watchedFraction(movie) },
            onOpenMovie = { movie -> detailOf = movie },
            onOpenSeason = { seriesCard, season ->
                episodesOf = EpisodePick(seriesCard, season.files, season)
            },
            onEditShow = { editOf = shelf.primary },
            onBack = { shelfOf = null; focusCard(shelf.id) },
        )
    }

    // The title page, laid over the wall. A long press is no longer the way in: OK opens this page,
    // and everything the old menu did lives here, one step from the film it belongs to.
    detailOf?.let { card ->
        val fromShelf = shelfOf != null
        CinemaDetail(
            card = card,
            art = state.art[card.id],
            saved = savedRow(card, card.primary),
            contentStart = contentStart,
            playFocus = detailPlay,
            editFocus = detailEdit,
            onNeedDetails = { vm.loadDetails(card.id) },
            onPlay = { play(card, card.primary) },
            onEpisodes = { episodesOf = EpisodePick(card, card.files, null) },
            onEdit = { editOf = card },
            onBack = {
                detailOf = null
                if (fromShelf) focusLater(shelfRequester(card.id)) else focusCard(card.id)
            },
        )
    }
    }

    if (sortOpen) {
        val firstOption = remember { FocusRequester() }
        LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { firstOption.requestFocus() } }
        StagePopup(
            onDismiss = { sortOpen = false; runCatching { sortButton.requestFocus() } },
            title = stringResource(if (series) R.string.content_sort_series_title else R.string.content_sort_movies_title),
            width = 620.mpx,
        ) {
            CinemaSort.entries.forEachIndexed { index, option ->
                StagePopupOption(
                    title = stringResource(option.labelRes),
                    onClick = {
                        sort = option
                        sortOpen = false
                        runCatching { sortButton.requestFocus() }
                    },
                    modifier = if (index == 0) Modifier.focusRequester(firstOption) else Modifier,
                    chosen = option == sort,
                    leading = {
                        OwnTVIcon(
                            if (option == sort) OwnTVIcon.CHECK else OwnTVIcon.SORT,
                            if (option == sort) stageAccent.accent else StageColors.Dim,
                            Modifier.size(20.mpx),
                        )
                    },
                )
            }
        }
    }

    // The title page's "Edit metadata": the three things that fix a wrong card, one level down from
    // the page itself so the page's main action stays "play".
    editOf?.let { card ->
        CinemaEditMenu(
            card = card,
            art = state.art[card.id],
            onRename = { editOf = null; renameOf = card },
            onRefreshMetadata = { editOf = null; vm.rescrape(card.id); restoreEditFocus() },
            onMatchTitle = {
                editOf = null
                matchOf = card
                vm.searchMatches(card.id)
            },
            onRestoreName = { editOf = null; vm.rename(card.id, null); restoreEditFocus() },
            onDismiss = { editOf = null; restoreEditFocus() },
        )
    }

    // "Match another title": the TMDB hits the card's own names and year could mean, so the user
    // can pick the right one when two films share a name or a year in the file name is wrong.
    matchOf?.let { card ->
        val matches = state.matches[card.id]
        val art = state.art[card.id]
        val items = matches?.items.orEmpty()
        val failed = matches?.failed == true
        val first = remember(card.id) { FocusRequester() }
        // The results replace the "searching" text a moment later: land on the first row (or the
        // retry row) as soon as there is something to focus.
        LaunchedEffect(items.size, failed, matches?.loading) {
            if (items.isNotEmpty() || failed) {
                kotlinx.coroutines.delay(60)
                runCatching { first.requestFocus() }
            }
        }
        fun closeMatch() {
            matchOf = null
            vm.clearMatches(card.id)
            restoreEditFocus()
        }
        StagePopup(
            onDismiss = { closeMatch() },
            title = stringResource(R.string.cinema_match_title),
            eyebrow = art?.displayTitle ?: card.title,
            body = when {
                matches?.loading == true -> stringResource(R.string.cinema_match_searching)
                failed -> stringResource(R.string.cinema_match_failed)
                items.isEmpty() -> stringResource(R.string.cinema_match_empty)
                else -> null
            },
            width = 820.mpx,
        ) {
            if (failed) {
                StagePopupOption(
                    title = stringResource(R.string.cinema_refresh),
                    subtitle = stringResource(R.string.cinema_match_failed),
                    onClick = { vm.searchMatches(card.id) },
                    modifier = Modifier.focusRequester(first),
                    leading = { StagePopupIcon(OwnTVIcon.REFRESH) },
                )
            }
            items.forEachIndexed { index, hit ->
                val yearText = hit.year?.toString()
                val original = hit.originalTitle?.takeIf { it.isNotBlank() && !it.equals(hit.title, ignoreCase = true) }
                val overview = hit.overview?.takeIf { it.isNotBlank() }
                val head = when {
                    yearText != null && original != null -> stringResource(R.string.cinema_card_line, yearText, original)
                    else -> yearText ?: original
                }
                val subtitle = when {
                    head != null && overview != null -> stringResource(R.string.cinema_card_line, head, overview)
                    else -> head ?: overview
                }
                StagePopupOption(
                    title = hit.title,
                    subtitle = subtitle,
                    chosen = art?.tmdbId == hit.tmdbId,
                    onClick = {
                        matchOf = null
                        vm.clearMatches(card.id)
                        vm.pickMatch(card.id, hit)
                        if (detailOf != null) focusLater(detailPlay) else restoreEditFocus()
                    },
                    modifier = if (index == 0) Modifier.focusRequester(first) else Modifier,
                    leading = { MatchPoster(hit.posterPath) },
                )
            }
        }
    }

    renameOf?.let { card ->
        val art = state.art[card.id]
        tv.own.owntv.ui.components.TextInputDialog(
            title = stringResource(R.string.cinema_menu_rename),
            initial = art?.displayTitle ?: card.title,
            label = stringResource(R.string.cinema_rename_label),
            hint = stringResource(R.string.cinema_rename_hint),
            confirmLabel = stringResource(R.string.common_save),
            onConfirm = { vm.rename(card.id, it); renameOf = null; restoreEditFocus() },
            onDismiss = { renameOf = null; restoreEditFocus() },
        )
    }

    episodesOf?.let { pick ->
        val card = pick.card
        val season = pick.season
        val seasonName = season?.let { cinemaSeasonTitle(it) }
        val firstEpisode = remember(card.id, season?.key) { FocusRequester() }
        StagePopup(
            onDismiss = {
                episodesOf = null
                when {
                    shelfOf != null && season != null -> focusLater(shelfRequester(cinemaSeasonKey(season)))
                    detailOf != null -> focusLater(detailPlay)
                    else -> focusCard(card.id)
                }
            },
            title = seasonName ?: card.title,
            eyebrow = if (season != null) card.title else stringResource(R.string.cinema_episodes),
        ) {
            pick.files.forEachIndexed { index, file ->
                // How far an episode got, right where it is picked — the list has the room, and a
                // show's own card cannot carry a bar per episode.
                val position = savedRow(card, file)?.positionMs?.takeIf { it >= 10_000 }
                StagePopupOption(
                    title = file.name.substringBeforeLast('.'),
                    subtitle = position?.let { stringResource(R.string.cinema_episode_resume, formatTimestamp(it)) }
                        ?: file.sizeBytes?.let { android.text.format.Formatter.formatShortFileSize(context, it) },
                    onClick = { episodesOf = null; play(card, file) },
                    modifier = if (index == 0) Modifier.focusRequester(firstEpisode) else Modifier,
                    leading = { tv.own.owntv.ui.stage.StagePopupIcon(OwnTVIcon.PLAY) },
                )
            }
        }
    }

    resumeOf?.let { (card, file, position) ->
        ResumeDialog(
            positionMs = position,
            onResume = { resumeOf = null; onPlay(card, file, position) },
            onStartOver = { resumeOf = null; onPlay(card, file, 0) },
            onDismiss = { resumeOf = null; if (detailOf != null) runCatching { detailPlay.requestFocus() } else focusCard(card.id) },
        )
    }
}

private val POSTER_WIDTH = 200.mpx
private val POSTER_HEIGHT = 300.mpx

/** An open episode picker: a show's whole list, or one season's episodes from the second-level wall. */
private data class EpisodePick(val card: CinemaCard, val files: List<CinemaFile>, val season: CinemaSeason?)

/** The wall's order. Recently added first is the default — see [CinemaScreen]. */
private enum class CinemaSort(val labelRes: Int) {
    ADDED(R.string.settings_sort_date_added),
    NAME(R.string.settings_sort_alpha),
}

/**
 * When the newest file behind a card was written on the server — a film's own file, or a show's
 * newest episode. WebDAV reports each entry's `getlastmodified`, which is the one timestamp a share
 * always has (a real creation time is an optional property many servers never send), and on a media
 * share it is the moment the file was copied in. 0 when the server sent none, so those cards fall
 * to the name tie-break rather than jumping to the top.
 */
private val CinemaCard.addedAt: Long
    get() = files.maxOfOrNull { it.modifiedAt ?: 0L } ?: 0L

@Composable
private fun CinemaHeader(
    state: CinemaState,
    movies: Int,
    shows: Int,
    series: Boolean,
    onSeries: (Boolean) -> Unit,
    sort: CinemaSort,
    onSort: () -> Unit,
    sortFocus: FocusRequester,
    onRefresh: () -> Unit,
    onAddServer: () -> Unit,
) {
    // The header is two lines, not one. The shell draws its status cluster (last channel, playlist,
    // clock) over the top-right corner, so a single row of title + segmented + three buttons ran
    // underneath it as soon as Stage was drawn at its true size. Title and filters first, actions
    // under them: nothing here reaches the corner whatever the language or the screen.
    Column(Modifier.fillMaxWidth().padding(bottom = 26.mpx)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.mpx)) {
            Text(
                stringResource(R.string.cinema_title), style = stageText(36, 800), color = StageColors.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            StageSegmented(
                options = listOf(
                    stringResource(R.string.cinema_tab_movies, movies),
                    stringResource(R.string.cinema_tab_series, shows),
                ),
                selected = if (series) 1 else 0,
                onSelect = { onSeries(it == 1) },
            )
            StageButton(
                stringResource(R.string.content_epg_sort_button, stringResource(sort.labelRes)),
                onSort, icon = OwnTVIcon.SORT, height = 56.mpx, textSize = 20,
                modifier = Modifier.focusRequester(sortFocus),
            )
        }
        // The scan's own progress, on the actions line: on the title line it ran under the shell's
        // status cluster, which is exactly the corner this header is laid out to stay out of.
        val status = when {
            state.scanning -> stringResource(R.string.cinema_scanning)
            state.pending > 0 -> stringResource(R.string.cinema_scraping, state.pending)
            else -> null
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.mpx),
            modifier = Modifier.padding(top = 12.mpx),
        ) {
            // Refreshes metadata only; servers are re-read in the background on entry and on a timer.
            StageButton(stringResource(R.string.cinema_refresh), onRefresh, icon = OwnTVIcon.REFRESH, height = 56.mpx, textSize = 20)
            StageButton(stringResource(R.string.cinema_add_server), onAddServer, icon = OwnTVIcon.ADD, height = 56.mpx, textSize = 20)
            if (status != null) {
                Text(status, style = stageText(17, 500), color = StageColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        state.failure?.let { failure ->
            Text(
                stringResource(R.string.cinema_failed, failure), style = stageText(16, 500), color = StageColors.Muted,
                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.mpx).fillMaxWidth(0.6f),
            )
        }
    }
}

@Composable
private fun CinemaEmpty(hasServers: Boolean, onAddServer: () -> Unit, addFocus: FocusRequester, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(18.mpx)) {
        Text(
            stringResource(if (hasServers) R.string.cinema_title else R.string.cinema_empty_title),
            style = stageText(34, 800), color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(R.string.cinema_empty_body), style = stageText(20, 500), color = StageColors.Dim,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.7f),
        )
        StageButton(
            stringResource(R.string.cinema_add_server), onAddServer, icon = OwnTVIcon.ADD,
            height = 60.mpx, textSize = 21, modifier = Modifier.focusRequester(addFocus),
        )
    }
}

@Composable
private fun CinemaWallPosterCard(
    item: CinemaWallItem,
    onOpen: () -> Unit,
    /** How far the film got, for the bar along its artwork — null when nothing is saved. */
    progress: Float? = null,
    modifier: Modifier = Modifier,
) {
    // The name the user typed wins over the source's, which wins over the file's own.
    val art = item.art
    val title = art?.displayTitle ?: item.title
    val year = (art?.year ?: item.year)?.toString()
    val source = art?.source?.let { sourceLabel(it) }
    val count = if (item.kind == CinemaWallKind.COLLECTION) item.cards.size else null
    val line = when {
        count != null && year != null -> stringResource(
            R.string.cinema_card_line, year, stringResource(R.string.cinema_collection_count, count),
        )
        count != null -> stringResource(R.string.cinema_collection_count, count)
        year != null && source != null -> stringResource(R.string.cinema_card_line, year, source)
        else -> year ?: source
    }
    StagePoster(
        title = title,
        onClick = onOpen,
        width = POSTER_WIDTH,
        height = POSTER_HEIGHT,
        modifier = modifier,
        rating = art?.rating,
        line = line?.takeIf { it.isNotBlank() },
        progress = progress,
    ) {
        CinemaPosterArt(title, art)
    }
}

@Composable
internal fun CinemaPosterCard(
    card: CinemaCard,
    art: CinemaArt?,
    onOpen: () -> Unit,
    /** How far the film got, for the bar along its artwork — null when nothing is saved. */
    progress: Float? = null,
    modifier: Modifier = Modifier,
) {
    val title = art?.displayTitle ?: card.title
    val year = (art?.year ?: card.year)?.toString()
    val source = art?.source?.let { sourceLabel(it) }
    val line = when {
        year != null && source != null -> stringResource(R.string.cinema_card_line, year, source)
        else -> year ?: source
    }
    StagePoster(
        title = title,
        onClick = onOpen,
        width = POSTER_WIDTH,
        height = POSTER_HEIGHT,
        modifier = modifier,
        rating = art?.rating,
        line = line?.takeIf { it.isNotBlank() },
        progress = progress,
    ) {
        CinemaPosterArt(card.title, art)
    }
}

/**
 * The title page a poster opens.
 *
 * The artwork is the page and fills it: a TMDB backdrop runs edge to edge across the whole first
 * screen, with only its lowest strip washed into the page colour behind the things that sit in the
 * lower-left corner — the title, and under it the play button, "Edit metadata" and, on the same
 * row to their right, a two-line dash of the synopsis whose last words fade out if there is more.
 * Without a backdrop (the details still arriving, or a card TMDB never matched) the poster itself
 * fills the first screen the same way, cropped to the page behind the same wash and words; only a
 * card with no artwork at all falls back to the words alone on the page colour.
 *
 * Everything else lives below the first screen, with nothing there to take focus, and is read by
 * walking the page down half a screen at a time: the synopsis in full, the facts (runtime, year,
 * rating, picture), the genre line, the cast and the file's own details.
 *
 * It is drawn as a layer over the wall, not a dialog window: the player swaps the shell's content
 * area out from under this screen, and a window would outlive the page it was opened from.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CinemaDetail(
    card: CinemaCard,
    art: CinemaArt?,
    saved: LocalFileProgress?,
    contentStart: Dp,
    playFocus: FocusRequester,
    editFocus: FocusRequester,
    onNeedDetails: () -> Unit,
    onPlay: () -> Unit,
    onEpisodes: () -> Unit,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val page = LocalStagePalette.current.page
    val accent = stageAccent
    val title = art?.displayTitle ?: card.title
    // Wide backdrop first; without one the large original-size poster fills the screen edge to edge
    // the same way — the wall's w500 poster would be blown up 2–3× there. A path whose file is
    // missing counts as absent, so a broken download can never leave a blank page.
    val backdrop = art?.backdropPath?.takeIf { it.isNotBlank() && File(it).isFile }
    val poster = art?.posterLargePath?.takeIf { it.isNotBlank() && File(it).isFile }
        ?: art?.posterPath?.takeIf { it.isNotBlank() && File(it).isFile }
    val position = saved?.positionMs?.takeIf { it >= 10_000 }
    val runtime = art?.runtimeMinutes?.takeIf { it > 0 }
    val year = art?.year ?: card.year
    val rating = art?.rating?.takeIf { it.isNotBlank() }
    val genres = art?.genres.orEmpty()
    val cast = art?.cast.orEmpty()
    val overview = art?.overview?.takeIf { it.isNotBlank() }
    // A show's page lists its episodes; a film with more than one file is a film with several cuts.
    val hasFiles = card.kind == CinemaKind.SERIES || card.files.size > 1
    val specs = fileSpecs(card.primary, art?.runtimeMinutes)
    val sizeText = card.primary.sizeBytes?.let { android.text.format.Formatter.formatShortFileSize(context, it) }
    val runtimeLine = runtime?.let { runtimeText(it) }
    val ratingLine = rating?.let { stringResource(R.string.cinema_detail_rating, it) }
    val metaLine = listOfNotNull(runtimeLine, year?.toString(), ratingLine, specs.video)
        .joinToString(" · ").ifBlank { null }
    val genreLine = genres.joinToString(" · ").ifBlank { null }
    val specLine = listOfNotNull(sizeText, specs.codec, specs.video, specs.audio, specs.bitrate, specs.fps)
        .joinToString(" · ").ifBlank { null }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    // Whether the viewer has moved the page themselves. Until they have, the page stays pinned to
    // the top: focusing Play makes Compose bring the focused control into view, and on this page
    // that call landed at the bottom of the synopsis instead of leaving the artwork on screen.
    var userScrolled by remember(card.id) { mutableStateOf(false) }
    // Android TV's default bring-into-view pivots: it scrolls the focused control to 30% of the
    // screen height even when it already sits on screen. Every focus change between the buttons
    // therefore moved the page and the pin above snapped it back, a flash on each press. The
    // plain edge rule only scrolls by the part of the control outside the viewport, which is
    // zero while the buttons (and their row) are visible.
    val edgeBringIntoView = remember {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
                val trailing = offset + size
                return when {
                    offset >= 0f && trailing <= containerSize -> 0f
                    offset < 0f && trailing > containerSize -> 0f
                    kotlin.math.abs(offset) < kotlin.math.abs(trailing - containerSize) -> offset
                    else -> trailing - containerSize
                }
            }
        }
    }
    LaunchedEffect(scroll) {
        androidx.compose.runtime.snapshotFlow { scroll.value }.collect { value ->
            if (!userScrolled && value != 0) runCatching { scroll.scrollTo(0) }
        }
    }
    // Keyed on the branch too: the backdrop arriving swaps the whole first-screen subtree (poster
    // layout to backdrop layout) and the Play button underneath the focus goes with it, which used
    // to leave the page with nothing focused and the wall behind it taking the next key press.
    LaunchedEffect(card.id, backdrop != null) {
        onNeedDetails()
        // Always open on the artwork: whatever had focus (even a control below the first screen)
        // must not leave the page scrolled past the picture when the title page appears. The first
        // focus requests can be dropped while the wall behind is still handing focus over, so keep
        // asking frame by frame until Play has it, and hold the offset at the top until then.
        repeat(FOCUS_RETRY_FRAMES) {
            withFrameNanos { }
            if (!userScrolled && scroll.value != 0) runCatching { scroll.scrollTo(0) }
            if (runCatching { playFocus.requestFocus() }.getOrDefault(false)) {
                withFrameNanos { }
                if (!userScrolled && scroll.value != 0) runCatching { scroll.scrollTo(0) }
                return@LaunchedEffect
            }
        }
    }
    BackHandler(onBack = onBack)

    CompositionLocalProvider(LocalBringIntoViewSpec provides edgeBringIntoView) {
    BoxWithConstraints(Modifier.fillMaxSize().background(page).trapAllFocusExit().focusGroup()) {
        val pageHeight = maxHeight
        val step = with(LocalDensity.current) { pageHeight.toPx() * 0.55f }
        Column(
            Modifier.fillMaxSize()
                // Down/up walk the page half a screen at a time until the end is reached; past
                // that the keys fall through to focus, which is how the episode picker below the
                // first screen is reached and how the cursor climbs back to Play.
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val direction = when (event.key) {
                        Key.DirectionDown -> 1
                        Key.DirectionUp -> -1
                        else -> 0
                    }
                    if (direction == 0) return@onPreviewKeyEvent false
                    val current = scroll.value
                    val target = if (direction > 0) {
                        minOf(current + step, scroll.maxValue.toFloat())
                    } else {
                        maxOf(current - step, 0f)
                    }
                    if (target == current.toFloat()) return@onPreviewKeyEvent false
                    userScrolled = true
                    scope.launch { runCatching { scroll.animateScrollTo(target.toInt(), tween(SCROLL_MS)) } }
                    true
                }
                .verticalScroll(scroll),
        ) {
            // The first screen: the artwork edge to edge and only three things on it, in the
            // lower-left corner. Keeping the block that short is what leaves the picture the page.
            Box(Modifier.fillMaxWidth().height(pageHeight)) {
                if (backdrop != null) {
                    AsyncImage(
                        model = File(backdrop), contentDescription = null,
                        contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                    )
                    // The wash only where the words are: the lowest strip, left to right, fading
                    // upwards, so everything above the title is the untouched backdrop.
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to page.copy(alpha = 0f),
                                0.68f to page.copy(alpha = 0f),
                                0.78f to page.copy(alpha = 0.50f),
                                0.86f to page.copy(alpha = 0.86f),
                                0.94f to page.copy(alpha = 0.97f),
                                0.99f to page,
                                1f to page,
                            ),
                        ),
                    )
                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .padding(start = contentStart + 24.mpx, end = 64.mpx, bottom = 18.mpx),
                        verticalArrangement = Arrangement.spacedBy(8.mpx),
                    ) {
                        Text(
                            title, style = stageText(30, 800), color = StageColors.Text,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 780.mpx),
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.mpx),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MainActions(position, hasFiles, onPlay, onEpisodes, onEdit, playFocus, editFocus)
                            if (overview != null) {
                                TeaserOverview(overview, Modifier.weight(1f))
                            }
                        }
                    }
                } else if (poster != null) {
                    // No backdrop yet: the poster fills the first screen edge to edge, cropped to
                    // the page, with the same wash behind the words in the lower-left corner.
                    AsyncImage(
                        model = File(poster), contentDescription = null,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to page.copy(alpha = 0f),
                                0.68f to page.copy(alpha = 0f),
                                0.78f to page.copy(alpha = 0.50f),
                                0.86f to page.copy(alpha = 0.86f),
                                0.94f to page.copy(alpha = 0.97f),
                                0.99f to page,
                                1f to page,
                            ),
                        ),
                    )
                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .padding(start = contentStart + 24.mpx, end = 64.mpx, bottom = 18.mpx),
                        verticalArrangement = Arrangement.spacedBy(8.mpx),
                    ) {
                        Text(
                            title, style = stageText(30, 800), color = StageColors.Text,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 780.mpx),
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.mpx),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MainActions(position, hasFiles, onPlay, onEpisodes, onEdit, playFocus, editFocus)
                            if (overview != null) {
                                TeaserOverview(overview, Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    // Nothing TMDB returned as artwork: the words alone on the page colour.
                    Column(
                        Modifier.fillMaxSize().padding(start = contentStart + 24.mpx, end = 64.mpx, bottom = 18.mpx),
                        verticalArrangement = Arrangement.spacedBy(8.mpx, Alignment.Bottom),
                    ) {
                        Text(
                            title, style = stageText(30, 800), color = StageColors.Text,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 780.mpx),
                        )
                        MainActions(position, hasFiles, onPlay, onEpisodes, onEdit, playFocus, editFocus)
                    }
                }
            }
            // Below the first screen: the synopsis in full, then the facts and genres, the cast,
            // and the file's own details. Nothing here is focusable, so the page can never open
            // scrolled to a control instead of to the artwork.
            Column(
                Modifier.fillMaxWidth()
                    .padding(start = contentStart + 24.mpx, end = 64.mpx, top = 20.mpx, bottom = 44.mpx),
                verticalArrangement = Arrangement.spacedBy(18.mpx),
            ) {
                if (overview != null) {
                    Text(overview, style = stageText(17, 500), color = StageColors.Body)
                } else {
                    Text(
                        stringResource(R.string.cinema_detail_no_overview),
                        style = stageText(17, 500), color = StageColors.Dim,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (metaLine != null || genreLine != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.mpx)) {
                        if (metaLine != null) {
                            Text(
                                metaLine, style = stageText(18, 600), color = StageColors.Muted,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (genreLine != null) {
                            Text(
                                genreLine, style = stageText(16, 500), color = StageColors.Dim,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (cast.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.mpx)) {
                        Text(
                            stringResource(R.string.cinema_detail_cast), style = stageText(22, 800),
                            color = StageColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(18.mpx),
                        ) {
                            cast.take(MAX_CAST_CARDS).forEach { member -> CastCard(member.name, member.profilePath) }
                        }
                    }
                }
                // Footnote: which server the file is on, then the file itself and what its name says
                // about picture and sound. A show has no single film file to describe, so only the
                // server line is shown for it.
                Column(verticalArrangement = Arrangement.spacedBy(4.mpx)) {
                    Text(
                        stringResource(R.string.cinema_detail_on_server, card.serverTitle),
                        style = stageText(15, 600), color = StageColors.Dim,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (card.kind == CinemaKind.MOVIE) {
                        Text(
                            card.primary.name, style = stageText(15, 500), color = StageColors.Dim,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (specLine != null) {
                            Text(
                                specLine, style = stageText(15, 500), color = StageColors.Dim,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * The only two buttons the first screen carries: play (or carry on from where the film stopped)
 * and "Edit metadata" — the way to rename, re-scrape or drop a hand-typed name.
 */
@Composable
private fun MainActions(
    position: Long?,
    hasFiles: Boolean,
    onPlay: () -> Unit,
    onEpisodes: () -> Unit,
    onEdit: () -> Unit,
    playFocus: FocusRequester,
    editFocus: FocusRequester,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.mpx),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StageButton(
            text = position
                ?.let { stringResource(R.string.cinema_detail_continue, formatTimestamp(it)) }
                ?: stringResource(R.string.cinema_play),
            onClick = onPlay,
            icon = OwnTVIcon.PLAY,
            iconFilled = true,
            tinted = true,
            height = 48.mpx,
            textSize = 19,
            liftOnFocus = false,
            modifier = Modifier.focusRequester(playFocus),
        )
        // The episode picker stays up here with the other actions: a control below the first
        // screen would be the first thing focus finds when the page opens, and the page would
        // open scrolled down past the artwork.
        if (hasFiles) {
            StageButton(
                stringResource(R.string.cinema_episodes), onEpisodes,
                icon = OwnTVIcon.LIST, height = 48.mpx, textSize = 19,
                liftOnFocus = false,
            )
        }
        StageButton(
            stringResource(R.string.cinema_detail_edit), onEdit,
            icon = OwnTVIcon.PENCIL, height = 48.mpx, textSize = 19,
            liftOnFocus = false,
            modifier = Modifier.focusRequester(editFocus),
        )
    }
}

/**
 * The dash of synopsis on the title row: two lines in the size the lower synopsis uses, a couple
 * of steps under the buttons, and if the text runs past the second line its tail is wiped into the
 * page with a short fade instead of an ellipsis. The full text is still waiting one screen down.
 */
@Composable
private fun TeaserOverview(text: String, modifier: Modifier = Modifier) {
    val style = stageText(17, 500)
    val page = LocalStagePalette.current.page
    var clipped by remember(text) { mutableStateOf(false) }
    val lineHeight = with(LocalDensity.current) { style.fontSize.toDp() * 1.4f }
    Box(modifier) {
        Text(
            text, style = style, color = StageColors.Body,
            maxLines = TEASER_LINES, overflow = TextOverflow.Clip,
            onTextLayout = { clipped = it.hasVisualOverflow },
        )
        if (clipped) {
            Box(
                Modifier.align(Alignment.BottomEnd)
                    .width(TEASER_FADE)
                    .height(lineHeight)
                    .background(
                        Brush.horizontalGradient(
                            0f to page.copy(alpha = 0f),
                            1f to page,
                        ),
                    ),
            )
        }
    }
}

/** How many lines the first-screen synopsis shows before the page walk reveals the rest. */
private const val TEASER_LINES = 2

/** How many frames the title page asks for focus on Play before leaving the cursor where it is. */
private const val FOCUS_RETRY_FRAMES = 8

/** How wide the fade is that wipes the cut end of the second line into the page. */
private val TEASER_FADE = 170.mpx

/** How long one down/up press takes to walk half a screen of the title page. */
private const val SCROLL_MS = 220

/** How many actors the title page draws; TMDB bills dozens and the row is read left to right. */
private const val MAX_CAST_CARDS = 16

/** One actor: round portrait with the initial behind it, so a missing photo still shows a face slot. */
@Composable
private fun CastCard(name: String, profilePath: String?) {
    Column(
        Modifier.width(98.mpx),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.mpx),
    ) {
        Box(
            Modifier.size(78.mpx).clip(CircleShape).background(StageColors.Ink.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.take(1), style = stageText(26, 700), color = StageColors.Muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!profilePath.isNullOrBlank()) {
                AsyncImage(
                    model = MetadataImages.profile(profilePath, "w185"),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            name, style = stageText(14, 600), color = StageColors.Muted,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun runtimeText(minutes: Int): String =
    if (minutes >= 60) stringResource(R.string.cinema_detail_runtime_hm, minutes / 60, minutes % 60)
    else stringResource(R.string.cinema_detail_runtime_m, minutes)

/**
 * ☰ "Edit metadata" on a title page: name the card by hand, ask the sources about it again, or drop
 * the hand-typed name. These were the long press's whole menu; on a page of their own they no longer
 * compete with the one action a poster is for.
 */
@Composable
private fun CinemaEditMenu(
    card: CinemaCard,
    art: CinemaArt?,
    onRename: () -> Unit,
    onRefreshMetadata: () -> Unit,
    onMatchTitle: () -> Unit,
    onRestoreName: () -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { first.requestFocus() } }
    StagePopup(
        onDismiss = onDismiss,
        title = stringResource(R.string.cinema_detail_edit),
        eyebrow = art?.displayTitle ?: card.title,
        body = listOfNotNull(
            (art?.year ?: card.year)?.toString(),
            art?.source?.let { sourceLabel(it) },
        ).joinToString(" · ").ifBlank { null },
        width = 760.mpx,
    ) {
        StagePopupOption(
            title = stringResource(R.string.cinema_menu_rename),
            subtitle = stringResource(R.string.cinema_menu_rename_desc),
            onClick = onRename,
            modifier = Modifier.focusRequester(first),
            leading = { StagePopupIcon(OwnTVIcon.PENCIL) },
        )
        StagePopupOption(
            title = stringResource(R.string.cinema_menu_metadata),
            subtitle = stringResource(R.string.cinema_menu_metadata_desc),
            onClick = onRefreshMetadata,
            leading = { StagePopupIcon(OwnTVIcon.REFRESH) },
        )
        StagePopupOption(
            title = stringResource(R.string.cinema_menu_match),
            subtitle = stringResource(R.string.cinema_menu_match_desc),
            onClick = onMatchTitle,
            leading = { StagePopupIcon(OwnTVIcon.SEARCH) },
        )
        // Only while there is something to drop: an absent row says the name is the source's own.
        if (art?.customTitle != null) {
            StagePopupOption(
                title = stringResource(R.string.cinema_menu_restore),
                onClick = onRestoreName,
                leading = { StagePopupIcon(OwnTVIcon.CLOSE) },
            )
        }
    }
}

/** One candidate's poster in the match list: tiny, cropped, with a film icon when TMDB has none. */
@Composable
private fun MatchPoster(path: String?) {
    Box(
        Modifier.width(46.mpx).height(69.mpx).clip(RoundedCornerShape(7.mpx)).background(StageColors.Ink.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        val url = MetadataImages.poster(path, "w185")
        if (url != null) {
            AsyncImage(
                model = url, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            OwnTVIcon(OwnTVIcon.MOVIES, StageColors.Dim, Modifier.size(22.mpx))
        }
    }
}

@Composable
private fun CinemaPosterArt(title: String, art: CinemaArt?) {
    Box(
        Modifier.fillMaxSize().background(StageColors.Ink.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
    ) {
        val path = art?.posterPath
        if (!path.isNullOrBlank()) {
            // A poster is always a local file: the scraper copied it, so nothing here depends on a CDN.
            AsyncImage(
                model = File(path), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                title, style = stageText(20, 700), color = StageColors.Dim, textAlign = TextAlign.Center,
                maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(18.mpx),
            )
        }
    }
}

/** Where a poster came from, in the user's language; null for a source this build does not know. */
@Composable
private fun sourceLabel(source: String): String? = when (source) {
    "tmdb" -> stringResource(R.string.cinema_source_tmdb)
    "sidecar" -> stringResource(R.string.cinema_source_sidecar)
    else -> null
}
