package app.reportamelo.communityIssues.services

import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.models.PublicUserData
import app.reportamelo.repository.UserOAuthResultState
import app.reportamelo.repository.UserRepository

/** Codes answered by `POST /v1/auth/otp/send` and `POST /v1/auth/otp/verify`. */
enum class OtpResponseCode {
    OTP_SENT,
    INVALID_REQUEST,
    INVALID_CLIENT_TYPE,
    INVALID_EMAIL,
    DISPOSABLE_EMAIL,
    LIMIT_EXCEEDED,
    INVALID_OTP,
    OTP_EXPIRED,
    USER_DISABLED,
    SERVICE_UNAVAILABLE,
    INTERNAL_ERROR;

    companion object {
        fun from(code: String?): OtpResponseCode? = entries.firstOrNull { it.name == code }
    }
}

enum class OtpStatus {
    IDLE,
    VERIFYING,
    ERROR,
    SUCCESS
}

data class OtpResponse(
    val id: String,
    val message: String,
    val code: OtpResponseCode
)

/** Session obtained by exchanging a valid code; same shape as the Google / Apple login result. */
data class OtpLoginResult(
    val state: UserOAuthResultState,
    val sessionId: String,
    val publicUserData: PublicUserData
)

/** Thrown by [EmailOtpService] when the backend answers with a known non successful [OtpResponseCode]. */
class OtpResponseException(val code: OtpResponseCode, message: String? = null) : Exception(message ?: code.name)

interface EmailOtpService {
    suspend fun sendOtpToEmail(email: String): OtpResponse
    suspend fun verifyOtp(email: String, otp: String): OtpLoginResult
}

/**
 * Passwordless login against the auth Lambda. Known backend codes become [OtpResponseException];
 * network and unknown errors are rethrown as [CommonIntercommunicationErrors].
 */
class RemoteEmailOtpService(
    private val repository: UserRepository = UserRepository.shared
) : EmailOtpService {

    override suspend fun sendOtpToEmail(email: String): OtpResponse = mapErrors {
        val response = repository.sendLoginOtp(email)
        OtpResponse(id = response.id, message = response.message, code = OtpResponseCode.OTP_SENT)
    }

    override suspend fun verifyOtp(email: String, otp: String): OtpLoginResult = mapErrors {
        val (state, sessionId, data) = repository.verifyLoginOtp(email, otp)
        OtpLoginResult(state = state, sessionId = sessionId, publicUserData = data)
    }

    private inline fun <T> mapErrors(block: () -> T): T = try {
        block()
    } catch (e: CommonIntercommunicationErrors) {
        val code = when (e) {
            is CommonIntercommunicationErrors.InvalidPetition,
            is CommonIntercommunicationErrors.Forbidden,
            is CommonIntercommunicationErrors.ServerError -> OtpResponseCode.from(e.message)
            else -> null
        }
        throw code?.let { OtpResponseException(it) } ?: e
    }
}
