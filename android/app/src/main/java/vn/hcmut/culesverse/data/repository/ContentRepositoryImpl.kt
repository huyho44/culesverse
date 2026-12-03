package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.QuizAnswer
import vn.hcmut.culesverse.data.remote.QuizAttemptRequest
import vn.hcmut.culesverse.domain.model.HistoryEntry
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.QuizAttemptResult
import vn.hcmut.culesverse.domain.model.Story
import vn.hcmut.culesverse.domain.repository.ContentRepository

class ContentRepositoryImpl(private val client: ApiClient) : ContentRepository {

    override suspend fun news(cursor: String?): Result<Page<NewsItem>> =
        apiCall { client.api.news(cursor) }

    override suspend fun newsItem(id: String): Result<NewsItem> =
        apiCall { client.api.newsItem(id) }

    override suspend fun history(): Result<List<HistoryEntry>> =
        apiCall { client.api.history().items }

    override suspend fun todayStory(): Result<Story> =
        apiCall { client.api.todayStory() }

    override suspend fun story(id: String): Result<Story> =
        apiCall { client.api.story(id) }

    override suspend fun submitQuiz(quizId: String, answers: Map<String, String>): Result<QuizAttemptResult> {
        val body = QuizAttemptRequest(answers.map { (questionId, optionId) -> QuizAnswer(questionId, optionId) })
        return apiCall { client.api.submitQuiz(quizId, body) }
    }
}
