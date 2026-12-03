package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.MatchEvents
import vn.hcmut.culesverse.domain.model.MatchLineups
import vn.hcmut.culesverse.domain.model.MatchStatistics
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.Standings
import vn.hcmut.culesverse.domain.repository.MatchRepository

class MatchRepositoryImpl(private val client: ApiClient) : MatchRepository {

    override suspend fun matches(status: String, cursor: String?, limit: Int): Result<Page<MatchSummary>> =
        apiCall { client.api.matches(status, cursor, limit) }

    override suspend fun match(id: String): Result<MatchSummary> =
        apiCall { client.api.match(id) }

    override suspend fun statistics(matchId: String): Result<MatchStatistics> =
        apiCall { client.api.statistics(matchId) }

    override suspend fun events(matchId: String): Result<MatchEvents> =
        apiCall { client.api.events(matchId) }

    override suspend fun lineups(matchId: String): Result<MatchLineups> =
        apiCall { client.api.lineups(matchId) }

    override suspend fun highlights(matchId: String): Result<List<Highlight>> =
        apiCall { client.api.highlights(matchId).items }

    override suspend fun standings(competitionId: String): Result<Standings> =
        apiCall { client.api.standings(competitionId) }
}
