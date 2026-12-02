package app.reportamelo.communityIssues.controllers

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.localized
import app.reportamelo.communityIssues.services.EmailOtpService
import app.reportamelo.communityIssues.services.OtpLoginResult
import app.reportamelo.communityIssues.services.OtpResponseCode
import app.reportamelo.communityIssues.services.OtpResponseException
import app.reportamelo.communityIssues.services.OtpStatus
import app.reportamelo.communityIssues.services.RemoteEmailOtpService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

const val OTP_LENGTH = 6

/** Wrong guesses the backend accepts per code before invalidating it. */
const val OTP_MAX_TRIES = 5

/** Backend cooldown between two sends to the same email. */
const val OTP_RESEND_SECONDS = 60

private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$")

/** Keeps only letters and digits (the dash is just decoration), uppercased and capped to [OTP_LENGTH]. */
fun sanitizeOtp(input: String): String =
    input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(OTP_LENGTH)

class EmailOtpViewModel(
    private val service: EmailOtpService = RemoteEmailOtpService()
) : ViewModel() {

    companion object {
        val shared = EmailOtpViewModel()
    }

    private val _showOtp = MutableStateFlow(false)
    val showOtp: StateFlow<Boolean> = _showOtp.asStateFlow()

    private val _status = MutableStateFlow(OtpStatus.IDLE)
    val status: StateFlow<OtpStatus> = _status.asStateFlow()

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _otp = MutableStateFlow("")
    val otp: StateFlow<String> = _otp.asStateFlow()

    /** Attempts left for the current code; a new code restores them. */
    private val _triesLeft = MutableStateFlow(OTP_MAX_TRIES)
    val triesLeft: StateFlow<Int> = _triesLeft.asStateFlow()

    /** The backend refused another send for this email (cooldown or daily quota). */
    private val _sendLimitReached = MutableStateFlow(false)
    val sendLimitReached: StateFlow<Boolean> = _sendLimitReached.asStateFlow()

    private val _isEmailValid = MutableStateFlow(false)
    val isEmailValid: StateFlow<Boolean> = _isEmailValid.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _resendSecondsLeft = MutableStateFlow(0)
    val resendSecondsLeft: StateFlow<Int> = _resendSecondsLeft.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Session obtained when the code is accepted; set together with [OtpStatus.SUCCESS]. */
    private val _loginResult = MutableStateFlow<OtpLoginResult?>(null)
    val loginResult: StateFlow<OtpLoginResult?> = _loginResult.asStateFlow()

    private var resendJob: Job? = null

    fun onEmailChange(value: String) {
        val email = value.trim()
        if (!email.equals(_email.value, ignoreCase = true)) {
            // Limits are per email on the backend
            _sendLimitReached.value = false
        }
        _email.value = email
        _isEmailValid.value = EMAIL_REGEX.matches(email)
        _message.value = null
    }

    fun onOtpChange(value: String) {
        if (_status.value == OtpStatus.VERIFYING || _status.value == OtpStatus.SUCCESS || _triesLeft.value == 0) return
        val sanitized = sanitizeOtp(value)
        if (sanitized == _otp.value) return

        _otp.value = sanitized
        _status.value = OtpStatus.IDLE
        _message.value = null

        if (sanitized.length == OTP_LENGTH) {
            verifyOtp(sanitized)
        }
    }

    fun sendOtp() {
        if (_isSending.value || !_isEmailValid.value || _sendLimitReached.value) return

        viewModelScope.launch {
            _isSending.value = true
            _message.value = null
            try {
                service.sendOtpToEmail(_email.value)
                _showOtp.value = true
                _status.value = OtpStatus.IDLE
                _otp.value = ""
                _triesLeft.value = OTP_MAX_TRIES
                startResendCountdown()
            } catch (e: Exception) {
                _status.value = OtpStatus.ERROR
                Log.e("EmailOtpViewModel", "Error sending OTP", e)
                handle(e, whileSending = true)
            } finally {
                _isSending.value = false
            }
        }
    }

    fun resendOtp() {
        if (_resendSecondsLeft.value > 0 || _status.value == OtpStatus.VERIFYING) return
        sendOtp()
    }

    fun verifyOtp(codeToVerify: String? = null) {
        if (_status.value == OtpStatus.VERIFYING) return
        val otpToVerify = codeToVerify?.takeIf { it.isNotEmpty() } ?: _otp.value
        if (otpToVerify.isEmpty()) return

        _otp.value = otpToVerify
        _status.value = OtpStatus.VERIFYING
        _message.value = null

        viewModelScope.launch {
            try {
                _loginResult.value = service.verifyOtp(_email.value, otpToVerify)
                _status.value = OtpStatus.SUCCESS
                resendJob?.cancel()
            } catch (e: Exception) {
                _status.value = OtpStatus.ERROR
                Log.e("EmailOtpViewModel", "Error verifying OTP", e)
                handle(e, whileSending = false)
                // Boxes stay in error state, but empty so the user can type the code again
                _otp.value = ""
            }
        }
    }

    /** Returns to the email step keeping the typed email. */
    fun changeEmail() {
        resendJob?.cancel()
        _resendSecondsLeft.value = 0
        _showOtp.value = false
        _status.value = OtpStatus.IDLE
        _otp.value = ""
        _message.value = null
    }

    fun reset() {
        changeEmail()
        _email.value = ""
        _isEmailValid.value = false
        _isSending.value = false
        _triesLeft.value = OTP_MAX_TRIES
        _sendLimitReached.value = false
        _loginResult.value = null
    }

    private fun handle(error: Exception, whileSending: Boolean) {
        _message.value = when (error) {
            is OtpResponseException -> when (error.code) {
                OtpResponseCode.LIMIT_EXCEEDED -> if (whileSending) {
                    _sendLimitReached.value = true
                    localized(R.string.otp_limit_exceeded, "You have exceeded the limit of code requests. Please try again later.")
                } else {
                    // The backend invalidated the code after too many wrong guesses
                    _triesLeft.value = 0
                    localized(R.string.otp_too_many_attempts, "Too many incorrect attempts. Request a new code.")
                }
                OtpResponseCode.OTP_EXPIRED -> {
                    _triesLeft.value = 0
                    localized(R.string.otp_expired, "The code has expired. Request a new code.")
                }
                OtpResponseCode.INVALID_OTP -> {
                    if (_triesLeft.value > 0) _triesLeft.value -= 1
                    if (_triesLeft.value > 0) {
                        localized(R.string.otp_invalid, "Incorrect code. Attempts left: %1\$d", _triesLeft.value)
                    } else {
                        localized(R.string.otp_no_tries_left, "Incorrect code. You have no attempts left.")
                    }
                }
                OtpResponseCode.INVALID_EMAIL -> localized(R.string.your_email_is_invalid, "Your email is invalid")
                OtpResponseCode.DISPOSABLE_EMAIL -> localized(R.string.otp_disposable_email, "Temporary email addresses are not allowed. Use your personal email.")
                OtpResponseCode.USER_DISABLED -> localized(R.string.otp_user_disabled, "This account has been disabled.")
                OtpResponseCode.SERVICE_UNAVAILABLE -> localized(R.string.otp_service_unavailable, "Email sign-in is temporarily unavailable. Please try again later.")
                else -> unknownError()
            }
            is IOException, is CommonIntercommunicationErrors.NetworkError ->
                localized(R.string.it_looks_like_that_your_network_is_experiencing_some_delays_please_try, "It looks like that your network is experiencing some delays, please try again.")
            else -> unknownError()
        }
    }

    private fun unknownError() =
        localized(R.string.an_unexpected_error_has_occurred_please_try_again_text, "An unexpected error has occurred, please try again.")

    private fun startResendCountdown() {
        resendJob?.cancel()
        _resendSecondsLeft.value = OTP_RESEND_SECONDS
        resendJob = viewModelScope.launch {
            while (_resendSecondsLeft.value > 0) {
                delay(1000)
                _resendSecondsLeft.value -= 1
            }
        }
    }
}
