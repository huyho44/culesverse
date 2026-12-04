package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.local.CacheDao
import vn.hcmut.culesverse.data.local.toEntity
import vn.hcmut.culesverse.data.local.toModel
import vn.hcmut.culesverse.data.remote.QuizAnswer
import vn.hcmut.culesverse.data.remote.QuizAttemptRequest
import vn.hcmut.culesverse.domain.model.Cached
import vn.hcmut.culesverse.domain.model.ClubProfile
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.PlayerDetail
import vn.hcmut.culesverse.domain.model.QuizAttemptResult
import vn.hcmut.culesverse.domain.model.Squad
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.model.Transfer
import vn.hcmut.culesverse.domain.repository.ContentRepository

class ContentRepositoryImpl(private val client: ApiClient, private val cache: CacheDao) : ContentRepository {

    override suspend fun news(cursor: String?): Result<Page<NewsItem>> {
        val result = apiCall { client.api.news(cursor) }
        if (cursor == null) { // only the first page is kept offline
            cache.record(CacheDao.KEY_NEWS, result) { page, now ->
                cache.replaceNews(page.items.mapIndexed { i, n -> n.toEntity(i) }, now)
            }
        }
        return result
    }

    override suspend fun savedNews(): Cached<List<NewsItem>>? =
        cache.saved(CacheDao.KEY_NEWS) { cache.news().map { it.toModel() } }

    override suspend fun newsItem(id: String): Result<NewsItem> =
        apiCall { client.api.newsItem(id) }

    override suspend fun history(): Result<List<HistoryEntry>> =
        apiCall { client.api.history().items }

    override suspend fun club(): Result<ClubProfile> =
        apiCall { client.api.club() }

    override suspend fun squad(): Result<Squad> =
        apiCall { client.api.squad() }

    override suspend fun player(id: String): Result<PlayerDetail> =
        apiCall { client.api.player(id) }

    override suspend fun transfers(direction: String?, cursor: String?): Result<Page<Transfer>> =
        apiCall { client.api.transfers(direction, cursor) }

    override suspend fun todayStory(): Result<Story> =
        apiCall { client.api.todayStory() }

    override suspend fun story(id: String): Result<Story> =
        apiCall { client.api.story(id) }

    override suspend fun submitQuiz(quizId: String, answers: Map<String, String>): Result<QuizAttemptResult> {
        val body = QuizAttemptRequest(answers.map { (questionId, optionId) -> QuizAnswer(questionId, optionId) })
        return apiCall { client.api.submitQuiz(quizId, body) }
    }
}
