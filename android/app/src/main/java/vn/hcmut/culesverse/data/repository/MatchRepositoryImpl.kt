package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.local.CacheDao
import vn.hcmut.culesverse.data.local.toEntity
import vn.hcmut.culesverse.data.local.toModel
import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.HeadToHead
import vn.hcmut.culesverse.domain.model.Highlight
import vn.hcmut.culesverse.domain.model.MatchEvents
import vn.hcmut.culesverse.domain.model.MatchLineups
import vn.hcmut.culesverse.domain.model.MatchStatistics
import vn.hcmut.culesverse.domain.model.MatchSummary
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.Standings
import vn.hcmut.culesverse.domain.repository.MatchRepository
import vn.hcmut.culesverse.domain.repository.MatchRepository.Companion.PAGE_SIZE

class MatchRepositoryImpl(private val client: ApiClient, private val cache: CacheDao) : MatchRepository {

    override suspend fun matches(status: String, cursor: String?, limit: Int): Result<Page<MatchSummary>> {
        val result = apiCall { client.api.matches(status, cursor, limit) }
        // Only the first page of each Matches tab is kept (other callers ask for 1 or 50 matches).
        if (cursor == null && limit == PAGE_SIZE) {
            cache.record(CacheDao.matchesKey(status), result) { page, now ->
                cache.replaceMatches(status, page.items.mapIndexed { i, m -> m.toEntity(status, i) }, now)
            }
        }
        return result
    }

    override suspend fun savedMatches(status: String): Cached<List<MatchSummary>>? =
        cache.saved(CacheDao.matchesKey(status)) { cache.matches(status).map { it.toModel() } }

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

    override suspend fun headToHead(matchId: String): Result<HeadToHead> =
        apiCall { client.api.headToHead(matchId) }
}
