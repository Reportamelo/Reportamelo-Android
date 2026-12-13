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
            // Google Sign-In web client (server client ID) for local/debug builds signed with the debug keystore.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"214707515100-p8u4l62dlv7120v4dmfogp7hjn74f2c8.apps.googleusercontent.com\"")
        }
        release {
            buildConfigField("String", "API_URL", "\"api.reportamelo.app\"")
            buildConfigField("String", "SHARE_URL", "\"share.reportamelo.app\"")
            // Google Sign-In web client tied to the Play Console app signing key fingerprint.
            buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"214707515100-51ic1k5ludqt37kacus1jv96ckgcba5r.apps.googleusercontent.com\"")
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