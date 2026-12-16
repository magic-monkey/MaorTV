package tv.own.owntv.features.cinema

import androidx.lifecycle.ViewModel
import tv.own.owntv.core.cinema.CinemaRepository
import tv.own.owntv.core.metadata.MetadataSearchResult

/**
 * The 影视 wall's state. Scanning and scraping live in core's [CinemaRepository], which outlives any
 * screen, so leaving the section and coming back does not throw the wall away or start it again.
 */
class CinemaViewModel(private val repository: CinemaRepository) : ViewModel() {

    val state = repository.state
    val servers = repository.servers

    /** Rescans the saved servers for new films; runs automatically on entry and on a timer. */
    fun refresh(force: Boolean = false) = repository.refresh(force)

    /** Re-fetches every card's metadata in the background; does not scan the servers. */
    fun refreshMetadata() = repository.refreshMetadata()

    fun rescrape(id: String) = repository.rescrape(id)

    /** Names a card by hand; an empty [title] goes back to the name the source gave it. */
    fun rename(id: String, title: String?) = repository.rename(id, title)

    /** Fetches full TMDB details (backdrop, genres, runtime, cast) once, when the title page opens. */
    fun loadDetails(id: String) = repository.loadDetails(id)

    /** Searches TMDB for every plausible match of [id] (raw names, scripts, with/without year). */
    fun searchMatches(id: String) = repository.searchMatches(id)

    /** Uses the [hit] the user picked in the match list as this card's TMDB record. */
    fun pickMatch(id: String, hit: MetadataSearchResult) = repository.pickMatch(id, hit)

    /** Drops the match list once its popup is closed. */
    fun clearMatches(id: String) = repository.clearMatches(id)
}
