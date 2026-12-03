package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.CreateNewsRequest
import vn.hcmut.culesverse.data.remote.StatusRequest
import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsItem
import vn.hcmut.culesverse.domain.repository.AdminRepository

class AdminRepositoryImpl(private val client: ApiClient) : AdminRepository {

    override suspend fun news(status: String): Result<List<NewsItem>> =
        apiCall { client.api.adminNews(status).items }

    override suspend fun createNews(draft: NewsDraft): Result<NewsItem> {
        val body = CreateNewsRequest(draft.title, draft.publisher, draft.summary, draft.body, draft.sourceUrl, draft.isOfficial)
        return apiCall { client.api.createNews(body) }
    }

    override suspend fun setNewsStatus(id: String, status: String): Result<NewsItem> =
        apiCall { client.api.setNewsStatus(id, StatusRequest(status)) }
}
