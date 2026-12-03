package vn.hcmut.culesverse.domain.model

/**
 * A copy of a list saved on the device by the last successful refresh (NFR-02).
 * [savedAt] is that refresh time (epoch milliseconds), shown as "last updated".
 */
data class Cached<T>(val data: T, val savedAt: Long)

/** The saved venue list remembers its city, so the Venues screen can reopen on that city offline. */
data class CityVenues(val city: String, val venues: List<VenueSummary>)
