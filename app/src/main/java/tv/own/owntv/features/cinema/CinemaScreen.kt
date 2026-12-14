package tv.own.owntv.features.cinema

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.flow.flowOf
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import tv.own.owntv.R
import tv.own.owntv.core.cinema.CinemaArt
import tv.own.owntv.core.cinema.CinemaCard
import tv.own.owntv.core.cinema.CinemaFile
import tv.own.owntv.core.cinema.CinemaKind
import tv.own.owntv.core.cinema.CinemaState
import tv.own.owntv.core.files.LocalFile
import tv.own.owntv.core.files.LocalFileKind
import tv.own.owntv.core.files.LocalFileProgress
import tv.own.owntv.core.files.LocalFileProgressStore
import tv.own.owntv.core.settings.SettingsRepository
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.ResumeDialog
import tv.own.owntv.ui.components.formatTimestamp
import tv.own.owntv.ui.stage.StageButton
import tv.own.owntv.ui.stage.StagePopup
import tv.own.owntv.ui.stage.StagePopupOption
import tv.own.owntv.ui.stage.StagePopupIcon
import tv.own.owntv.ui.stage.StagePoster
import tv.own.owntv.ui.stage.StageSegmented
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageAccent
import tv.own.owntv.ui.theme.stageText

/**
 * 影视 — the films and shows on the saved WebDAV servers, as a poster wall.
 *
 * Films and shows are two libraries side by side: the header's switch picks which one the wall
 * shows, each with its own count. One card per film, one per show. A film plays on OK; a show opens
 * its episodes. A long press opens that card's menu — play, rename it, ask the sources for its
 * metadata and poster again — which is the only way to fix a wrong match or a name taken from a
 * file with release tags in it, without waiting for the cache to expire.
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
    var episodesOf by remember { mutableStateOf<CinemaCard?>(null) }
    // Films and shows are two libraries of their own: the wall shows one of them at a time.
    var series by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(CinemaSort.ADDED) }
    var sortOpen by remember { mutableStateOf(false) }
    // The card whose long-press menu is open, and the card being named by hand. They are two steps
    // of the same gesture, so they never hold the same card at once.
    var menuOf by remember { mutableStateOf<CinemaCard?>(null) }
    var renameOf by remember { mutableStateOf<CinemaCard?>(null) }
    // The film a press asked to carry on with, held until the prompt is answered. Nothing is playing
    // while it is set, so it can never be a second start behind the first.
    var resumeOf by remember { mutableStateOf<Triple<CinemaCard, CinemaFile, Long>?>(null) }
    // One requester per card: closing a menu puts the cursor back on the poster it came from, and a
    // single requester can only ever point at the first.
    val cardFocus = remember { HashMap<String, FocusRequester>() }
    val collator = remember { java.text.Collator.getInstance().apply { strength = java.text.Collator.PRIMARY } }
    val movies = remember(state.cards) { state.cards.filter { it.kind == CinemaKind.MOVIE } }
    val shows = remember(state.cards) { state.cards.filter { it.kind == CinemaKind.SERIES } }
    val cards = remember(series, movies, shows, sort, collator) {
        (if (series) shows else movies).sortedWith(
            when (sort) {
                CinemaSort.ADDED -> compareByDescending<CinemaCard> { it.addedAt }
                    .thenComparator { a, b -> collator.compare(a.title, b.title) }
                CinemaSort.NAME -> Comparator { a, b -> collator.compare(a.title, b.title) }
            },
        )
    }
    val firstCard = remember { FocusRequester() }
    val addServer = remember { FocusRequester() }
    val sortButton = remember { FocusRequester() }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val context = LocalContext.current

    // The other library starts at its top, not wherever the one just left was scrolled to. A new
    // order is the same thing: the first card of the new order is where reading starts.
    LaunchedEffect(series, sort) { runCatching { gridState.scrollToItem(0) } }

    // The servers are read on every visit: the wall is already there from the last one, and a film
    // added to the share in between shows up without the user having to find a refresh button.
    LaunchedEffect(servers.size) { vm.refresh() }

    val empty = state.cards.isEmpty() && !state.scanning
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
        withFrameNanos { }
        runCatching { if (empty) addServer.requestFocus() else firstCard.requestFocus() }
        onRestored()
    }

    // A menu is one level down from the wall; closing it must not throw the cursor to the top of it.
    fun focusCard(id: String) {
        val target = if (id == cards.firstOrNull()?.id) firstCard else cardFocus[id]
        runCatching { target?.requestFocus() }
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

    Column(
        modifier
            .fillMaxSize()
            .onFocusChanged { if (it.hasFocus) onChildFocused() }
            .focusGroup(),
    ) {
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
                    onRefresh = { vm.refresh(force = true) },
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
            items(cards, key = { it.id }) { card ->
                val requester = remember(card.id) { FocusRequester() }
                androidx.compose.runtime.SideEffect { cardFocus[card.id] = requester }
                CinemaPosterCard(
                    card = card,
                    art = state.art[card.id],
                    onOpen = { if (card.kind == CinemaKind.MOVIE) play(card, card.primary) else episodesOf = card },
                    onActions = { menuOf = card },
                    progress = watchedFraction(card),
                    modifier = Modifier.focusRequester(if (card.id == cards.firstOrNull()?.id) firstCard else requester),
                )
            }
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

    menuOf?.let { card ->
        CinemaCardMenu(
            card = card,
            art = state.art[card.id],
            onPlay = {
                menuOf = null
                if (card.kind == CinemaKind.MOVIE) play(card, card.primary) else episodesOf = card
            },
            onRename = { menuOf = null; renameOf = card },
            onRefreshMetadata = { menuOf = null; vm.rescrape(card.id); focusCard(card.id) },
            onRestoreName = { menuOf = null; vm.rename(card.id, null); focusCard(card.id) },
            onDismiss = { menuOf = null; focusCard(card.id) },
        )
    }

    renameOf?.let { card ->
        val art = state.art[card.id]
        tv.own.owntv.ui.components.TextInputDialog(
            title = stringResource(R.string.cinema_menu_rename),
            initial = art?.displayTitle ?: card.title,
            label = stringResource(R.string.cinema_rename_label),
            hint = stringResource(R.string.cinema_rename_hint),
            confirmLabel = stringResource(R.string.common_save),
            onConfirm = { vm.rename(card.id, it); renameOf = null; focusCard(card.id) },
            onDismiss = { renameOf = null; focusCard(card.id) },
        )
    }

    episodesOf?.let { card ->
        val firstEpisode = remember(card.id) { FocusRequester() }
        StagePopup(
            onDismiss = { episodesOf = null },
            title = card.title,
            eyebrow = stringResource(R.string.cinema_episodes),
        ) {
            card.files.forEachIndexed { index, file ->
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
            onDismiss = { resumeOf = null; focusCard(card.id) },
        )
    }
}

private val POSTER_WIDTH = 200.mpx
private val POSTER_HEIGHT = 300.mpx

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
            // Refresh is the user asking for it, so it also re-asks every card that has no poster
            // instead of waiting out core's retry hour; the automatic scan on entry still respects it.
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
private fun CinemaPosterCard(
    card: CinemaCard,
    art: CinemaArt?,
    onOpen: () -> Unit,
    onActions: () -> Unit,
    /** How far the film got, for the bar along its artwork — null when nothing is saved. */
    progress: Float? = null,
    modifier: Modifier = Modifier,
) {
    // The name the user typed wins over the source's, which wins over the file's own.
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
        onLongClick = onActions,
        progress = progress,
    ) {
        CinemaPosterArt(card, art)
    }
}

/**
 * ☰ what a long press on a card offers: play it, name it by hand, or ask the sources about it again.
 *
 * A centred panel rather than a floating menu beside the poster: the wall is a grid of 200×300
 * cards, and a panel the size of four rows has nowhere to hang without covering the card it belongs
 * to. The server the card came from is the eyebrow, the year and the poster's source its line.
 */
@Composable
private fun CinemaCardMenu(
    card: CinemaCard,
    art: CinemaArt?,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onRefreshMetadata: () -> Unit,
    onRestoreName: () -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(60); runCatching { first.requestFocus() } }
    StagePopup(
        onDismiss = onDismiss,
        title = art?.displayTitle ?: card.title,
        eyebrow = card.serverTitle,
        body = listOfNotNull(
            (art?.year ?: card.year)?.toString(),
            art?.source?.let { sourceLabel(it) },
        ).joinToString(" · ").ifBlank { null },
        width = 760.mpx,
    ) {
        StagePopupOption(
            title = stringResource(if (card.kind == CinemaKind.MOVIE) R.string.cinema_play else R.string.cinema_episodes),
            onClick = onPlay,
            modifier = Modifier.focusRequester(first),
            leading = { StagePopupIcon(OwnTVIcon.PLAY) },
        )
        StagePopupOption(
            title = stringResource(R.string.cinema_menu_rename),
            subtitle = stringResource(R.string.cinema_menu_rename_desc),
            onClick = onRename,
            leading = { StagePopupIcon(OwnTVIcon.PENCIL) },
        )
        StagePopupOption(
            title = stringResource(R.string.cinema_menu_metadata),
            subtitle = stringResource(R.string.cinema_menu_metadata_desc),
            onClick = onRefreshMetadata,
            leading = { StagePopupIcon(OwnTVIcon.REFRESH) },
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

@Composable
private fun CinemaPosterArt(card: CinemaCard, art: CinemaArt?) {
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
                card.title, style = stageText(20, 700), color = StageColors.Dim, textAlign = TextAlign.Center,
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
