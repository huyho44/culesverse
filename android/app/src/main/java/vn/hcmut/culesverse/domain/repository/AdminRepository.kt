package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.NewsDraft
import vn.hcmut.culesverse.domain.model.NewsItem

/** FR-25: administrators create news as drafts, then publish or withdraw them. */
interface AdminRepository {
    /** [status]: DRAFT | PUBLISHED | WITHDRAWN. */
    suspend fun news(status: String): Result<List<NewsItem>>

    suspend fun createNews(draft: NewsDraft): Result<NewsItem>

    suspend fun setNewsStatus(id: String, status: String): Result<NewsItem>
}
