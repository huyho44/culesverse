package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.MatchEvents
import vn.hcmut.culesverse.domain.model.MatchLineups
import vn.hcmut.culesverse.domain.model.MatchStatistics
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.Standings

/** FR-04..09: fixtures, match details, statistics, timeline, lineups, highlights, standings. */
interface MatchRepository {
    /** [status]: upcoming | live | completed (contract C-02). */
    suspend fun matches(status: String, cursor: String? = null, limit: Int = 20): Result<Page<MatchSummary>>

    suspend fun match(id: String): Result<MatchSummary>

    suspend fun statistics(matchId: String): Result<MatchStatistics>

    suspend fun events(matchId: String): Result<MatchEvents>

    suspend fun lineups(matchId: String): Result<MatchLineups>

    suspend fun highlights(matchId: String): Result<List<Highlight>>

    suspend fun standings(competitionId: String): Result<Standings>
}
