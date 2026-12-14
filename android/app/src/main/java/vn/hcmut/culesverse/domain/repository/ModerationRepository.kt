package vn.hcmut.culesverse.domain.repository

import vn.hcmut.culesverse.domain.model.AuditEntry
import vn.hcmut.culesverse.domain.model.DecisionResult
import vn.hcmut.culesverse.domain.model.Page
import vn.hcmut.culesverse.domain.model.QueuedReport
import vn.hcmut.culesverse.domain.model.ReportCreated

/** FR-23 reporting (any member) and FR-24 the moderator queue. */
interface ModerationRepository {
    /** [targetType]: COMMENT | REVIEW (contract C-08). */
    suspend fun report(targetType: String, targetId: String, reason: String, note: String?): Result<ReportCreated>

    /** [status]: PENDING | ACTIONED | DISMISSED. Moderators only. */
    suspend fun reportQueue(status: String, cursor: String? = null): Result<Page<QueuedReport>>

    /** [action]: HIDE | DISMISS (contract C-09). */
    suspend fun decide(reportId: String, action: String): Result<DecisionResult>

    /** Removes the profile picture of a user. Moderators only (A-18). */
    suspend fun removeAvatar(userId: String): Result<Unit>

    /** The moderation part of the audit log (A-21), newest first: who hid or dismissed what. */
    suspend fun moderationLog(cursor: String? = null): Result<Page<AuditEntry>>
}
