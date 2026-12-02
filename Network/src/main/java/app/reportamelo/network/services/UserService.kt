package app.reportamelo.network.services

import app.reportamelo.commons.Apis
import app.reportamelo.models.*
import app.reportamelo.network.ServiceClient
import app.reportamelo.network.MultipartFormFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

open class UserService(private val client: ServiceClient = ServiceClient(Apis.apiV1)) {

    open suspend fun login(payload: OAuthSignInPayload, headers: Map<String, String>): LoginWithOAuthProviderResponse {
        return client.post("auth/Google/tokenSignInOrLogin", payload, headers)
    }

    open suspend fun loginAsGuest(headers: Map<String, String>): LoginWithOAuthProviderResponse {
        return client.post("auth/guest/generate/session", emptyMap<String, String>(), headers)
    }

    open suspend fun signInOrLoginWithApple(payload: AuthPayload, headers: Map<String, String>): LoginWithOAuthProviderResponse {
        return client.post("auth/Apple/tokenSignInOrLogin", payload, headers, withOAuth = true)
    }

    /** Sends a one-time login code to the email. Answers `OTP_SENT` on success. */
    open suspend fun sendLoginOtp(payload: OtpSendPayload, headers: Map<String, String>): GenericResponse {
        return client.post("auth/otp/send", payload, headers)
    }

    /** Exchanges a valid code for a citizen session (`USER_CREATED_WITH_OTP` / `USER_LOGGED_IN_WITH_OTP`). */
    open suspend fun verifyLoginOtp(payload: OtpVerifyPayload, headers: Map<String, String>): LoginWithOAuthProviderResponse {
        return client.post("auth/otp/verify", payload, headers)
    }

    open suspend fun refresh(headers: Map<String, String>) {
        client.get<EmptyResponse>("auth/refresh/token", headers, withOAuth = true)
    }

    open suspend fun checkAvailability(userName: String, headers: Map<String, String>): GenericResponse {
        return client.post("user/check/availability", mapOf("userName" to userName), headers, withOAuth = true)
    }

    open suspend fun modify(notifications: Notifications, headers: Map<String, String>): GenericResponse {
        return client.patch("user/notifications", notifications, headers, withOAuth = true)
    }

    open suspend fun change(userName: String, headers: Map<String, String>): GenericResponse {
        return client.patch("user/userName", mapOf("userName" to userName), headers, withOAuth = true)
    }

    open suspend fun completeLandingPage(): GenericResponse {
        return client.patch(
            "user/landing/completed",
            emptyMap<String, String>(),
            mapOf(Apis.CLIENT_TYPE_HEADER to Apis.CLIENT_TYPE_ANDROID),
            withOAuth = true
        )
    }

    open suspend fun send(deviceToken: DeviceTokenRequest, headers: Map<String, String>): GenericResponse {
        return client.patch("user/device/token", deviceToken, headers, withOAuth = true)
    }

    suspend fun privacy(settings: PrivacySettings, headers: Map<String, String>): GenericResponse {
        return client.patch("user/privacy", settings, headers, withOAuth = true)
    }

    suspend fun defaultReportingCity(payload: DefaultReportingCity, headers: Map<String, String>): GenericResponse {
        return client.patch("user/default/city", payload, headers, withOAuth = true)
    }

    suspend fun changeAvatar(avatar: ByteArray, from: app.reportamelo.commons.AvatarCreatedFrom): CustomizedResponse<AvatarResponse> {
        val files = listOf(
            MultipartFormFile(
                name = "avatar",
                filename = "avatar.jpg",
                mimeType = "image/jpeg",
                data = avatar
            )
        )
        
        val body = mapOf(
            "avatarCreatedFrom" to from.rawValue
        )

        return client.postMultipart(
            path = "user/change/avatar",
            body = body,
            files = files,
            headers = mapOf(Apis.CLIENT_TYPE_HEADER to Apis.CLIENT_TYPE_ANDROID),
            withOAuth = true
        )
    }

    suspend fun reportUser(reason: BlockUserReason, headers: Map<String, String>): GenericResponse {
        return client.post("user/report/reason", reason, headers, withOAuth = true)
    }

    suspend fun deleteMyAccount(headers: Map<String, String>): GenericResponse {
        return client.delete("user/my-account", emptyMap<String, String>(), headers, withOAuth = true)
    }

    suspend fun logout(headers: Map<String, String>) {
        client.delete<EmptyResponse, Map<String, String>>("auth/logout", emptyMap(), headers, withOAuth = true)
    }

    suspend fun citizenProfile(id: String, headers: Map<String, String>): User {
        return client.get("user/citizen/$id", headers, withOAuth = true)
    }

    suspend fun block(reason: BlockUserReason, headers: Map<String, String>): GenericResponse {
        return client.post("user/blocked-users/", reason, headers, withOAuth = true)
    }

    suspend fun listBlockedUsers(headers: Map<String, String>): List<User> {
        return client.get("user/blocked-users/", headers, withOAuth = true)
    }

    suspend fun unblock(profileId: String, headers: Map<String, String>): GenericResponse {
        return client.delete("user/blocked-users/$profileId", emptyMap<String, String>(), headers, withOAuth = true)
    }
}
