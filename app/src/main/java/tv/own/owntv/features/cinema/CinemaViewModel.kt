package tv.own.owntv.features.cinema

import androidx.lifecycle.ViewModel
import tv.own.owntv.core.cinema.CinemaRepository

/**
 * The 影视 wall's state. Scanning and scraping live in core's [CinemaRepository], which outlives any
 * screen, so leaving the section and coming back does not throw the wall away or start it again.
 */
class CinemaViewModel(private val repository: CinemaRepository) : ViewModel() {

    val state = repository.state
    val servers = repository.servers

    fun refresh() = repository.refresh()

    fun rescrape(id: String) = repository.rescrape(id)
}
