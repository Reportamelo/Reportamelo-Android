package app.reportamelo.communityIssues.services

import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.models.GenericResponse
import app.reportamelo.models.LoginWithOAuthProviderResponse
import app.reportamelo.models.OtpSendPayload
import app.reportamelo.models.OtpVerifyPayload
import app.reportamelo.models.PublicUserData
import app.reportamelo.network.ServiceError
import app.reportamelo.network.services.UserService
import app.reportamelo.repository.UserOAuthResultState
import app.reportamelo.repository.UserRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteEmailOtpServiceTest {

    private fun serviceThatFails(error: Exception): RemoteEmailOtpService {
        val repo = UserRepository()
        repo.service = object : UserService() {
            override suspend fun sendLoginOtp(payload: OtpSendPayload, headers: Map<String, String>): GenericResponse = throw error
            override suspend fun verifyLoginOtp(payload: OtpVerifyPayload, headers: Map<String, String>): LoginWithOAuthProviderResponse = throw error
        }
        return RemoteEmailOtpService(repo)
    }

    private fun sendFailure(error: Exception): Throwable? =
        runCatching { runBlocking { serviceThatFails(error).sendOtpToEmail("ana@gmail.com") } }.exceptionOrNull()

    private fun verifyFailure(error: Exception): Throwable? =
        runCatching { runBlocking { serviceThatFails(error).verifyOtp("ana@gmail.com", "AB12CD") } }.exceptionOrNull()

    @Test
    fun `known backend codes become OtpResponseException`() {
        val cases = mapOf(
            ServiceError.BadRequest(GenericResponse(code = "DISPOSABLE_EMAIL")) to OtpResponseCode.DISPOSABLE_EMAIL,
            ServiceError.BadRequest(GenericResponse(code = "INVALID_EMAIL")) to OtpResponseCode.INVALID_EMAIL,
            ServiceError.TooManyRequests to OtpResponseCode.LIMIT_EXCEEDED,
            ServiceError.ServerError("SERVICE_UNAVAILABLE") to OtpResponseCode.SERVICE_UNAVAILABLE
        )
        for ((error, expected) in cases) {
            val thrown = sendFailure(error)
            assertTrue("$expected: $thrown", thrown is OtpResponseException && thrown.code == expected)
        }

        val verifyCases = mapOf(
            ServiceError.BadRequest(GenericResponse(code = "INVALID_OTP")) to OtpResponseCode.INVALID_OTP,
            ServiceError.BadRequest(GenericResponse(code = "OTP_EXPIRED")) to OtpResponseCode.OTP_EXPIRED,
            ServiceError.TooManyRequests to OtpResponseCode.LIMIT_EXCEEDED,
            ServiceError.Forbidden(GenericResponse(code = "USER_DISABLED")) to OtpResponseCode.USER_DISABLED
        )
        for ((error, expected) in verifyCases) {
            val thrown = verifyFailure(error)
            assertTrue("$expected: $thrown", thrown is OtpResponseException && thrown.code == expected)
        }
    }

    @Test
    fun `network and unknown errors are not turned into otp codes`() {
        val network = sendFailure(ServiceError.NetworkError(java.io.IOException("offline")))
        assertTrue(network is CommonIntercommunicationErrors.NetworkError)

        val unknown = verifyFailure(ServiceError.BadRequest(GenericResponse(code = "SOMETHING_NEW")))
        assertEquals(CommonIntercommunicationErrors.InvalidPetition("SOMETHING_NEW"), unknown)
    }

    @Test
    fun `verifyOtp returns the session`() = runBlocking {
        val repo = UserRepository()
        repo.service = object : UserService() {
            override suspend fun verifyLoginOtp(payload: OtpVerifyPayload, headers: Map<String, String>) =
                LoginWithOAuthProviderResponse(
                    code = "USER_CREATED_WITH_OTP",
                    authSessionId = "s-1",
                    authProvider = "OTP",
                    publicUserData = PublicUserData(userId = "u-1")
                )
        }
        val result = RemoteEmailOtpService(repo).verifyOtp("ana@gmail.com", "AB12CD")
        assertEquals(UserOAuthResultState.FIRST_LOGIN, result.state)
        assertEquals("s-1", result.sessionId)
        assertEquals("u-1", result.publicUserData.userId)
    }
}
