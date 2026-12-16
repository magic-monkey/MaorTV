package tv.own.owntv.features.cinema

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import java.io.File
import tv.own.owntv.R
import tv.own.owntv.core.cinema.CinemaArt
import tv.own.owntv.core.cinema.CinemaCard
import tv.own.owntv.core.cinema.CinemaSeason
import tv.own.owntv.core.cinema.CinemaSeasons
import tv.own.owntv.core.cinema.CinemaWallItem
import tv.own.owntv.core.cinema.CinemaWallKind
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.trapAllFocusExit
import tv.own.owntv.ui.stage.StageButton
import tv.own.owntv.ui.stage.StagePoster
import tv.own.owntv.ui.theme.LocalStagePalette
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageText

private val SHELF_POSTER_WIDTH = 200.mpx
private val SHELF_POSTER_HEIGHT = 300.mpx
private const val SHELF_FOCUS_RETRY_FRAMES = 8

/**
 * The second-level poster wall a merged card opens.
 *
 * A film series (a TMDB collection folded into one wall card) lists its films here; a show with
 * more than one season lists its seasons here. Both are a poster grid of their own, so pressing OK
 * on a member opens that film's title page or that season's episode picker, and Back returns to the
 * first-level wall with the cursor back on the card it came from. A show's own "Edit metadata"
 * stays reachable in the header; a film keeps its own edit menu on its title page.
 */
@Composable
internal fun CinemaShelfDetail(
    shelf: CinemaWallItem,
    art: Map<String, CinemaArt>,
    contentStart: Dp,
    requesterFor: (String) -> FocusRequester,
    editFocus: FocusRequester,
    progressOf: (CinemaCard) -> Float?,
    onOpenMovie: (CinemaCard) -> Unit,
    onOpenSeason: (CinemaCard, CinemaSeason) -> Unit,
    onEditShow: () -> Unit,
    onBack: () -> Unit,
) {
    val page = LocalStagePalette.current.page
    val card = shelf.primary
    val isSeries = shelf.kind == CinemaWallKind.SERIES
    val cardArt = art[card.id]
    val seasons = remember(card.id, card.files, cardArt?.seasons) {
        if (isSeries) CinemaSeasons.seasons(card, cardArt) else emptyList()
    }
    val headerArt = if (isSeries) cardArt else shelf.art
    val title = if (isSeries) (cardArt?.displayTitle ?: shelf.title) else shelf.title
    val countText = if (isSeries) {
        stringResource(R.string.cinema_seasons_count, seasons.size)
    } else {
        stringResource(R.string.cinema_collection_count, shelf.cards.size)
    }
    val meta = when {
        shelf.year != null -> stringResource(R.string.cinema_card_line, shelf.year.toString(), countText)
        else -> countText
    }
    val overview = headerArt?.overview?.takeIf { it.isNotBlank() }

    val firstKey = remember(shelf.id, isSeries, seasons.firstOrNull()?.key, shelf.cards.firstOrNull()?.id) {
        if (isSeries) seasons.firstOrNull()?.let { cinemaSeasonKey(it) } else shelf.cards.firstOrNull()?.id
    }
    LaunchedEffect(shelf.id, firstKey) {
        val key = firstKey ?: return@LaunchedEffect
        repeat(SHELF_FOCUS_RETRY_FRAMES) {
            withFrameNanos { }
            if (runCatching { requesterFor(key).requestFocus() }.getOrDefault(false)) return@LaunchedEffect
        }
    }
    BackHandler(onBack = onBack)

    Box(Modifier.fillMaxSize().background(page).trapAllFocusExit().focusGroup()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(SHELF_POSTER_WIDTH),
            contentPadding = PaddingValues(start = contentStart + 20.mpx, end = 44.mpx, top = 52.mpx, bottom = 48.mpx),
            horizontalArrangement = Arrangement.spacedBy(24.mpx),
            verticalArrangement = Arrangement.spacedBy(30.mpx),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.mpx),
                    verticalArrangement = Arrangement.spacedBy(10.mpx),
                ) {
                    Text(
                        title, style = stageText(34, 800), color = StageColors.Text,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 1020.mpx),
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            meta, style = stageText(18, 600), color = StageColors.Muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 1020.mpx),
                        )
                    }
                    if (overview != null) {
                        Text(
                            overview, style = stageText(17, 500), color = StageColors.Body,
                            maxLines = 4, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 1020.mpx),
                        )
                    }
                    if (isSeries) {
                        StageButton(
                            stringResource(R.string.cinema_detail_edit), onEditShow,
                            icon = OwnTVIcon.PENCIL, height = 48.mpx, textSize = 19,
                            liftOnFocus = false, modifier = Modifier.focusRequester(editFocus),
                        )
                    }
                }
            }
            if (isSeries) {
                items(seasons, key = { cinemaSeasonKey(it) }) { season ->
                    val name = cinemaSeasonTitle(season)
                    StagePoster(
                        title = name,
                        onClick = { onOpenSeason(card, season) },
                        width = SHELF_POSTER_WIDTH,
                        height = SHELF_POSTER_HEIGHT,
                        line = stringResource(R.string.cinema_season_episodes, season.episodeCount),
                        modifier = Modifier.focusRequester(requesterFor(cinemaSeasonKey(season))),
                    ) {
                        CinemaSeasonPoster(season, cardArt?.posterPath, name)
                    }
                }
            } else {
                items(shelf.cards, key = { it.id }) { movie ->
                    CinemaPosterCard(
                        card = movie,
                        art = art[movie.id],
                        onOpen = { onOpenMovie(movie) },
                        progress = progressOf(movie),
                        modifier = Modifier.focusRequester(requesterFor(movie.id)),
                    )
                }
            }
        }
    }
}

internal fun cinemaSeasonKey(season: CinemaSeason): String = "season:${season.key}"

@Composable
internal fun cinemaSeasonTitle(season: CinemaSeason): String {
    season.title?.takeIf { it.isNotBlank() }?.let { return it }
    season.seasonNumber?.let { return stringResource(R.string.cinema_season_number, it) }
    return stringResource(R.string.cinema_episodes)
}

@Composable
private fun CinemaSeasonPoster(season: CinemaSeason, fallback: String?, title: String) {
    Box(
        Modifier.fillMaxSize().background(StageColors.Ink.copy(alpha = 0.06f)),
        contentAlignment = Alignment.Center,
    ) {
        val path = season.posterPath?.takeIf { it.isNotBlank() } ?: fallback?.takeIf { it.isNotBlank() }
        if (path != null && File(path).isFile) {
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
