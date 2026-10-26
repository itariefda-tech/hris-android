import java.util.Properties
import java.io.File
import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}
val debugBaseUrl = providers.gradleProperty("hrisDebugBaseUrl")
    .orElse(localProperties.getProperty("hrisDebugBaseUrl", ""))
    .get()
    .trim()
    .removeSuffix("/")
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

fun releaseValue(propertyName: String, environmentName: String): String =
    providers.gradleProperty(propertyName)
        .orElse(providers.environmentVariable(environmentName))
        .orElse(localProperties.getProperty(propertyName, ""))
        .get()
        .trim()

val releaseBaseUrlValue = releaseValue("hrisReleaseBaseUrl", "HRIS_RELEASE_BASE_URL")
    .removeSuffix("/")
val releaseBaseUrl = releaseBaseUrlValue
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val signingStorePath = releaseValue("hrisSigningStoreFile", "HRIS_SIGNING_STORE_FILE")
val signingStorePassword = releaseValue("hrisSigningStorePassword", "HRIS_SIGNING_STORE_PASSWORD")
val signingKeyAlias = releaseValue("hrisSigningKeyAlias", "HRIS_SIGNING_KEY_ALIAS")
val signingKeyPassword = releaseValue("hrisSigningKeyPassword", "HRIS_SIGNING_KEY_PASSWORD")
val signingValues = listOf(signingStorePath, signingStorePassword, signingKeyAlias, signingKeyPassword)
val signingReady = signingValues.all(String::isNotBlank)
val signingStoreResolvedPath = if (signingStorePath.isBlank()) "" else rootProject.file(signingStorePath).absolutePath

if (signingValues.any(String::isNotBlank) && !signingReady) {
    throw GradleException("Release signing configuration is partial. Provide all four protected signing values.")
}

android {
    namespace = "id.my.feira.app.hris.mobile"
    compileSdk = 36

    defaultConfig {
        applicationId = "id.my.feira.app.hris.mobile"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "1.0.0-rc1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingReady) {
            create("release") {
                storeFile = rootProject.file(signingStorePath)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            buildConfigField("String", "HRIS_BASE_URL", "\"$debugBaseUrl\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            buildConfigField("String", "HRIS_BASE_URL", "\"$releaseBaseUrl\"")
            if (signingReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

tasks.register("verifyReleaseReadiness") {
    group = "verification"
    description = "Fails unless the distributable release URL and protected signing inputs are complete."
    inputs.property("releaseBaseUrl", releaseBaseUrlValue)
    inputs.property("signingReady", signingReady)
    inputs.property("signingStorePath", signingStoreResolvedPath)
    doLast {
        val configuredUrl = inputs.properties["releaseBaseUrl"] as String
        val configuredSigning = inputs.properties["signingReady"] as Boolean
        val configuredStorePath = inputs.properties["signingStorePath"] as String
        val releaseUri = runCatching { URI(configuredUrl) }.getOrNull()
        require(releaseUri != null && releaseUri.scheme == "https" &&
            !releaseUri.host.isNullOrBlank() && releaseUri.rawUserInfo == null &&
            releaseUri.rawQuery == null && releaseUri.rawFragment == null) {
            "HRIS release base URL must be configured with HTTPS outside the repository."
        }
        require(configuredSigning) {
            "Release signing inputs are missing. Configure them outside the repository before distribution."
        }
        require(File(configuredStorePath).isFile) {
            "Configured release keystore file does not exist."
        }
    }
}

tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    dependsOn("verifyReleaseReadiness")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.zxing.android.embedded)
    implementation(libs.play.services.location)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    // Local JVM tests need a real JSON implementation instead of Android SDK stubs.
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.tooling)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
