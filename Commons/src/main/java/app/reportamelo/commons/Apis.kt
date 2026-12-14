package app.reportamelo.commons

import app.reportamelo.commons.BuildConfig

object Apis {
    const val USER_AGENT = "Reportamelo/1.0"
    const val CLIENT_TYPE_HEADER = "Client-Type"
    const val CLIENT_TYPE_ANDROID = "Mobile-App"
    const val CLIENT_TYPE_APP = "Mobile-App-Android"

    /** Tells the Google sign-in lambda which build type sent the token (informational; the audience is always [GOOGLE_WEB_CLIENT_ID]). */
    const val BUILD_TYPE_HEADER = "Build-Type"

    /** "debug" for local builds, "release" for Play Store builds. */
    val buildType: String
        get() = BuildConfig.BUILD_TYPE

    /** Google Sign-In server client ID (Web application OAuth client); defined in Commons/build.gradle.kts. */
    val GOOGLE_WEB_CLIENT_ID: String
        get() = BuildConfig.GOOGLE_WEB_CLIENT_ID

    val baseURL: String
        get() = "https://${BuildConfig.API_URL}"

    val apiV1: String
        get() = "$baseURL/v1"

    val shareableURL: String
        get() = "https://${BuildConfig.SHARE_URL}"
}
