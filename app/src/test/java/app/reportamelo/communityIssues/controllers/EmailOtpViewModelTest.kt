package app.reportamelo.communityIssues.controllers

import app.reportamelo.commons.AppPreferences
import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.communityIssues.services.EmailOtpService
import app.reportamelo.communityIssues.services.OtpLoginResult
import app.reportamelo.communityIssues.services.OtpResponse
import app.reportamelo.communityIssues.services.OtpResponseCode
import app.reportamelo.communityIssues.services.OtpResponseException
import app.reportamelo.communityIssues.services.OtpStatus
import app.reportamelo.models.PublicUserData
import app.reportamelo.repository.UserOAuthResultState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EmailOtpViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeEmailOtpService(
        var sendError: Exception? = null,
        var verifyError: Exception? = null
    ) : EmailOtpService {
        val verifiedCodes = mutableListOf<String>()
        val sentTo = mutableListOf<String>()
        val result = OtpLoginResult(
            state = UserOAuthResultState.FIRST_LOGIN,
            sessionId = "session-1",
            publicUserData = PublicUserData(userId = "u-1", email = "user@example.com")
        )

        override suspend fun sendOtpToEmail(email: String): OtpResponse {
            sentTo += email
            sendError?.let { throw it }
            return OtpResponse(id = "-1", message = "", code = OtpResponseCode.OTP_SENT)
        }

        override suspend fun verifyOtp(email: String, otp: String): OtpLoginResult {
            verifiedCodes += otp
            verifyError?.let { throw it }
            return result
        }
    }

    private fun readyViewModel(service: FakeEmailOtpService): EmailOtpViewModel {
        val viewModel = EmailOtpViewModel(service)
        viewModel.onEmailChange("user@example.com")
        viewModel.sendOtp()
        return viewModel
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        AppPreferences.clearAll()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `sanitizeOtp keeps letters and digits uppercased without the dash`() {
        assertEquals("AB1C2D", sanitizeOtp("ab1-c2d"))
        assertEquals("ABC123", sanitizeOtp(" abc 123 456"))
        assertEquals("", sanitizeOtp("-_ñ!"))
    }

    @Test
    fun `sendOtp is ignored while the email is invalid`() = runTest {
        val viewModel = EmailOtpViewModel(FakeEmailOtpService())
        viewModel.onEmailChange("not-an-email")
        viewModel.sendOtp()

        assertFalse(viewModel.isEmailValid.value)
        assertFalse(viewModel.showOtp.value)
    }

    @Test
    fun `sendOtp shows the otp step and starts the resend countdown`() = runTest {
        val viewModel = EmailOtpViewModel(FakeEmailOtpService())
        viewModel.onEmailChange("user@example.com")
        viewModel.sendOtp()

        assertTrue(viewModel.showOtp.value)
        assertEquals(OtpStatus.IDLE, viewModel.status.value)
        assertEquals(OTP_RESEND_SECONDS, viewModel.resendSecondsLeft.value)

        advanceTimeBy(OTP_RESEND_SECONDS * 1000L + 1)
        assertEquals(0, viewModel.resendSecondsLeft.value)
    }

    @Test
    fun `sendOtp with limit exceeded blocks further sends for that email`() = runTest {
        val service = FakeEmailOtpService(sendError = OtpResponseException(OtpResponseCode.LIMIT_EXCEEDED))
        val viewModel = readyViewModel(service)

        assertEquals(OtpStatus.ERROR, viewModel.status.value)
        assertTrue(viewModel.sendLimitReached.value)
        assertFalse(viewModel.showOtp.value)
        assertNotNull(viewModel.message.value)

        service.sendError = null
        viewModel.sendOtp()
        assertEquals(1, service.sentTo.size)

        // Limits are per email on the backend
        viewModel.onEmailChange("other@example.com")
        assertFalse(viewModel.sendLimitReached.value)
        viewModel.sendOtp()
        assertEquals(listOf("user@example.com", "other@example.com"), service.sentTo)
    }

    @Test
    fun `disposable and unavailable errors keep the email step with a message`() = runTest {
        for (code in listOf(OtpResponseCode.DISPOSABLE_EMAIL, OtpResponseCode.SERVICE_UNAVAILABLE, OtpResponseCode.INVALID_EMAIL)) {
            val viewModel = readyViewModel(FakeEmailOtpService(sendError = OtpResponseException(code)))
            assertFalse(code.name, viewModel.showOtp.value)
            assertFalse(code.name, viewModel.sendLimitReached.value)
            assertNotNull(code.name, viewModel.message.value)
        }
    }

    @Test
    fun `successful verification exposes the session`() = runTest {
        val service = FakeEmailOtpService()
        val viewModel = readyViewModel(service)
        assertNull(viewModel.loginResult.value)

        viewModel.onOtpChange("AB12CD")

        assertEquals(OtpStatus.SUCCESS, viewModel.status.value)
        assertEquals(service.result, viewModel.loginResult.value)

        viewModel.reset()
        assertNull(viewModel.loginResult.value)
        assertEquals(OtpStatus.IDLE, viewModel.status.value)
    }

    @Test
    fun `lockout after too many attempts allows requesting a new code`() = runTest {
        val service = FakeEmailOtpService(verifyError = OtpResponseException(OtpResponseCode.LIMIT_EXCEEDED))
        val viewModel = readyViewModel(service)
        viewModel.onOtpChange("ZZZZZZ")

        assertEquals(0, viewModel.triesLeft.value)
        assertFalse(viewModel.sendLimitReached.value)

        advanceTimeBy(OTP_RESEND_SECONDS * 1000L + 1)
        service.verifyError = null
        viewModel.resendOtp()

        assertEquals(2, service.sentTo.size)
        assertEquals(OTP_MAX_TRIES, viewModel.triesLeft.value)
    }

    @Test
    fun `expired code disables input until a new one is sent`() = runTest {
        val service = FakeEmailOtpService(verifyError = OtpResponseException(OtpResponseCode.OTP_EXPIRED))
        val viewModel = readyViewModel(service)
        viewModel.onOtpChange("AB12CD")

        assertEquals(0, viewModel.triesLeft.value)
        viewModel.onOtpChange("CD34EF")
        assertEquals(1, service.verifiedCodes.size)
    }

    @Test
    fun `network errors do not consume attempts`() = runTest {
        val service = FakeEmailOtpService(verifyError = CommonIntercommunicationErrors.NetworkError("offline"))
        val viewModel = readyViewModel(service)
        viewModel.onOtpChange("AB12CD")

        assertEquals(OtpStatus.ERROR, viewModel.status.value)
        assertEquals(OTP_MAX_TRIES, viewModel.triesLeft.value)
        assertNotNull(viewModel.message.value)
    }

    @Test
    fun `disabled account surfaces a message`() = runTest {
        val viewModel = readyViewModel(FakeEmailOtpService(verifyError = OtpResponseException(OtpResponseCode.USER_DISABLED)))
        viewModel.onOtpChange("AB12CD")

        assertEquals(OtpStatus.ERROR, viewModel.status.value)
        assertNull(viewModel.loginResult.value)
        assertNotNull(viewModel.message.value)
    }

    @Test
    fun `typing the sixth character verifies the otp`() = runTest {
        val service = FakeEmailOtpService()
        val viewModel = EmailOtpViewModel(service)
        viewModel.onEmailChange("user@example.com")
        viewModel.sendOtp()

        viewModel.onOtpChange("ab1")
        assertTrue(service.verifiedCodes.isEmpty())

        viewModel.onOtpChange("ab1-c2d")
        assertEquals(listOf("AB1C2D"), service.verifiedCodes)
        assertEquals(OtpStatus.SUCCESS, viewModel.status.value)
    }

    @Test
    fun `invalid otp sets error, clears the code and consumes a try`() = runTest {
        val service = FakeEmailOtpService(verifyError = OtpResponseException(OtpResponseCode.INVALID_OTP))
        val viewModel = EmailOtpViewModel(service)
        viewModel.onEmailChange("user@example.com")
        viewModel.sendOtp()
        viewModel.onOtpChange("ABC123")

        assertEquals(OtpStatus.ERROR, viewModel.status.value)
        assertEquals("", viewModel.otp.value)
        assertEquals(OTP_MAX_TRIES - 1, viewModel.triesLeft.value)
        assertNotNull(viewModel.message.value)

        viewModel.onOtpChange("A")
        assertEquals(OtpStatus.IDLE, viewModel.status.value)

        repeat(OTP_MAX_TRIES - 1) { viewModel.onOtpChange("ABC12$it") }
        assertEquals(0, viewModel.triesLeft.value)

        viewModel.onOtpChange("ZZZ999")
        assertEquals(OTP_MAX_TRIES, service.verifiedCodes.size)
    }
}
