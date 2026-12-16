import com.android.build.api.variant.BuildConfigField

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.android.libraries.mapsplatform.secrets-gradle-plugin")
    id("com.google.gms.google-services")

}

// Commit the build comes from, shown in Settings > About. GitHub Actions sets GITHUB_SHA by itself in
// every job; local builds ask git instead.
val gitCommit: Provider<String> = providers.environmentVariable("GITHUB_SHA")
    .orElse(
        providers.exec {
            commandLine("git", "rev-parse", "HEAD")
            isIgnoreExitValue = true
        }.standardOutput.asText
    )
    .map { sha -> sha.trim().take(7).ifEmpty { "unknown" } }

android {
    namespace = "app.reportamelo.communityIssues"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "app.reportamelo.communityIssues"
        minSdk = 24
        targetSdk = 37
        versionCode = System.getenv("VERSION_CODE")?.toInt() ?: 1
        versionName = System.getenv("VERSION_NAME") ?: "1.0.0"
        buildConfigField("String", "GIT_COMMIT", "\"${gitCommit.get()}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = file("release.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    // AdMob IDs per build type (Android counterpart of iOS Development/Production.xcconfig).
    // Debug uses Google's official sample IDs so local runs never serve or click real ads:
    // https://developers.google.com/admob/android/test-ads
    buildTypes {
        debug {
            manifestPlaceholders["ADMOB_APP_ID"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "ADMOB_SIGN_PETITION_AD_UNIT", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "ADMOB_VIEW_AD_TO_REPORT_A_PROBLEM", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "ADMOB_REPORT_VALIDATION_AD_UNIT", "\"ca-app-pub-3940256099942544/5224354917\"")
            buildConfigField("String", "ADMOB_NATIVE_AD_UNIT", "\"ca-app-pub-3940256099942544/2247696110\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            manifestPlaceholders["ADMOB_APP_ID"] = "ca-app-pub-5599493986064395~1529333265"
            buildConfigField("String", "ADMOB_SIGN_PETITION_AD_UNIT", "\"ca-app-pub-5599493986064395/8181712386\"")
            buildConfigField("String", "ADMOB_VIEW_AD_TO_REPORT_A_PROBLEM", "\"ca-app-pub-5599493986064395/5443868400\"")
            buildConfigField("String", "ADMOB_REPORT_VALIDATION_AD_UNIT", "\"ca-app-pub-5599493986064395/7686888365\"")
            buildConfigField("String", "ADMOB_NATIVE_AD_UNIT", "\"ca-app-pub-5599493986064395/7067620462\"")
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
            ndk {
                debugSymbolLevel = "FULL"
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

// Keys missing from local.properties (gitignored) fall back to the committed defaults file,
// so builds without a given secret (local, closed testing) still resolve the manifest placeholders.
secrets {
    defaultPropertiesFileName = "local.defaults.properties"
}

/**
 * secrets-gradle-plugin 2.0.1 writes an empty value unquoted, as `String REVENUECAT_API_KEY = ;`,
 * which breaks compileJava for every build without the key (local debug builds, close-testing CI).
 * The key is optional by design (empty => SubscriptionManager skips RevenueCat), so the BuildConfig
 * field is rebuilt from the same value the plugin puts in the manifest, quoted: empty => `""`.
 * Runs after the plugin's own onVariants (it is applied first), so this put wins.
 */
val optionalSecretKeys = listOf("REVENUECAT_API_KEY")

androidComponents {
    onVariants { variant ->
        optionalSecretKeys.forEach { key ->
            variant.buildConfigFields?.put(
                key,
                variant.manifestPlaceholders.getting(key).map { value ->
                    BuildConfigField("String", "\"$value\"", null)
                }
            )
        }
    }
}

/**
 * Copies the third-party license texts kept in `<root>/licenses` into the APK as
 * `assets/licenses/…`, read by the Licenses screen. The files stay in a single place at the repo
 * root; a missing folder fails the build instead of shipping the app without its notices.
 */
abstract class SyncLicenseAssetsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val licensesDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fileSystem: FileSystemOperations

    @TaskAction
    fun sync() {
        fileSystem.sync {
            from(licensesDir)
            into(outputDir.dir("licenses"))
        }
    }
}

androidComponents {
    onVariants { variant ->
        val syncLicenses = tasks.register<SyncLicenseAssetsTask>(
            "sync${variant.name.replaceFirstChar { it.uppercase() }}LicenseAssets"
        ) {
            licensesDir.set(rootProject.layout.projectDirectory.dir("licenses"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(syncLicenses, SyncLicenseAssetsTask::outputDir)
    }
}

dependencies {
    // Import the firebase BOM
    implementation(platform("com.google.firebase:firebase-bom:35.0.0"))

    //
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-messaging")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation(libs.coil.compose)
    implementation("androidx.compose.material:material-icons-extended")

    implementation(libs.maps.compose)
    implementation(libs.maps.compose.utils)
    implementation(libs.play.services.maps)
    implementation(libs.places)


    implementation("com.revenuecat.purchases:purchases:10.15.1")
    implementation("com.revenuecat.purchases:purchases-ui:10.15.1")
    implementation(project(":Network"))
    implementation(project(":Models"))
    implementation(project(":Commons"))
    implementation(project(":Repository"))
    implementation(project(":Locator"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("io.github.grizzi91:bouquet:1.1.2")
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
