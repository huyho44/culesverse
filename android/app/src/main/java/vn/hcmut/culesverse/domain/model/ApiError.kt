package vn.hcmut.culesverse.domain.model

/**
 * A failure the UI can show. [code] is the backend error code (VALIDATION_FAILED, ALREADY_VOTED...),
 * or NETWORK when the server could not be reached. Screens switch on the code, never on the message.
 * Every repository returns its failures as this type (see data/repository/ApiCall.kt).
 */
class ApiError(val code: String, override val message: String, val httpStatus: Int? = null) : Exception(message)
