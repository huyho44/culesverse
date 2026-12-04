package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.HeadToHead
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.MatchEvents
import vn.hcmut.culesverse.domain.model.MatchLineups
import vn.hcmut.culesverse.domain.model.MatchStatistics
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.Standings

/** FR-04..09 (+ D-05 H2H): fixtures, match details, statistics, timeline, lineups, highlights, standings. */
interface MatchRepository {
    /**
     * [status]: upcoming | live | completed (contract C-02).
     * A successful first page of [PAGE_SIZE] also replaces the copy saved on the device.
     */
    suspend fun matches(status: String, cursor: String? = null, limit: Int = PAGE_SIZE): Result<Page<MatchSummary>>

    /** The first page of [status] saved by the last successful refresh (NFR-02); null if there is none. */
    suspend fun savedMatches(status: String): Cached<List<MatchSummary>>?

    suspend fun match(id: String): Result<MatchSummary>

    suspend fun statistics(matchId: String): Result<MatchStatistics>

    suspend fun events(matchId: String): Result<MatchEvents>

    suspend fun lineups(matchId: String): Result<MatchLineups>

    suspend fun highlights(matchId: String): Result<List<Highlight>>

    suspend fun standings(competitionId: String): Result<Standings>

    /** Earlier meetings of the two clubs (change log D-05). */
    suspend fun headToHead(matchId: String): Result<HeadToHead>

    companion object {
        const val PAGE_SIZE = 20
    }
}
