plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.reportamelo.commons"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24

        // Google Sign-In server client ID: must be the *Web application* OAuth client. It is the same for
        // debug and release; which signed builds may request tokens is decided by the Android OAuth clients
        // (package + SHA-1: debug keystore and Play app signing keys) registered in the same project.
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"214707515100-p8u4l62dlv7120v4dmfogp7hjn74f2c8.apps.googleusercontent.com\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    
    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_URL", "\"development-api.reportamelo.app\"")
            buildConfigField("String", "SHARE_URL", "\"development-share.reportamelo.app\"")
        }
        release {
            buildConfigField("String", "API_URL", "\"api.reportamelo.app\"")
            buildConfigField("String", "SHARE_URL", "\"share.reportamelo.app\"")
        }
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}