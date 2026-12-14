package vn.hcmut.culesverse.data.repository

import vn.hcmut.culesverse.data.ApiClient
import vn.hcmut.culesverse.data.remote.CreateReportRequest
import vn.hcmut.culesverse.data.remote.DecisionRequest
import vn.hcmut.culesverse.domain.model.AuditEntry
import vn.hcmut.culesverse.domain.model.DecisionResult
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.QueuedReport
import vn.hcmut.culesverse.domain.model.ReportCreated
import vn.hcmut.culesverse.domain.repository.ModerationRepository

class ModerationRepositoryImpl(private val client: ApiClient) : ModerationRepository {

    override suspend fun report(targetType: String, targetId: String, reason: String, note: String?): Result<ReportCreated> =
        apiCall { client.api.report(CreateReportRequest(targetType, targetId, reason, note)) }

    override suspend fun reportQueue(status: String, cursor: String?): Result<Page<QueuedReport>> =
        apiCall { client.api.reportQueue(status, cursor) }

    override suspend fun decide(reportId: String, action: String): Result<DecisionResult> =
        apiCall { client.api.decide(reportId, DecisionRequest(action)) }

    override suspend fun removeAvatar(userId: String): Result<Unit> =
        apiCall { client.api.removeUserAvatar(userId).orThrow() }

    override suspend fun moderationLog(cursor: String?): Result<Page<AuditEntry>> =
        apiCall { client.api.moderationAuditLog(cursor) }
}
