plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.passlify.gate"
    // AndroidX (core 1.19, Compose 1.12, lifecycle 2.11) requires API 37+. 37.2 is the
    // current stable platform; AGP 9 spells minor API levels with this block.
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.passlify.gate"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 4
        versionName = "0.4.0"

        // The backend. Release: the production API (a placeholder until production is deployed).
        // Debug overrides it below and lets the hidden Server settings change it at runtime.
        buildConfigField("String", "DEFAULT_SERVER_URL", "\"https://api.passlify.com\"")

        // SEC-G-07: hosts whose https://<host>/gate/<code> QR the code screen accepts, besides
        // passlify.com / www.passlify.com. Comma-separated; -PgateCodeHosts=staging.passlify.com,…
        val codeHosts = providers.gradleProperty("gateCodeHosts").getOrElse("")
        buildConfigField("String", "GATE_CODE_HOSTS", "\"$codeHosts\"")

        // SEC-G-05: certificate pins for the API host (root-CA SPKI hashes, comma-separated) and the
        // date they stop being enforced. Empty = ApiPinning.DEFAULT_PINS in release, none in debug.
        // Move the expiry forward with every release — see ApiPinning for why it exists.
        buildConfigField("String", "API_PINS", "\"${providers.gradleProperty("gateApiPins").getOrElse("")}\"")
        buildConfigField("String", "API_PINS_EXPIRE", "\"${providers.gradleProperty("gateApiPinsExpire").getOrElse("2027-12-31")}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets {
        // The exported Room schemas, so MigrationTestHelper can build v1 databases on the device.
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }

    // Release signing (SEC-G-06 / GATE-T7). Nothing secret is in this repo: the keystore path, its
    // passwords and the alias come from Gradle properties (~/.gradle/gradle.properties) or the
    // environment — GATE_KEYSTORE_FILE, GATE_KEYSTORE_PASSWORD, GATE_KEY_ALIAS, GATE_KEY_PASSWORD.
    // Unset → assembleRelease still builds, unsigned (app-release-unsigned.apk). How to create and
    // keep the keystore: README.md, "Release signing".
    fun secret(name: String) = providers.gradleProperty(name).orElse(providers.environmentVariable(name)).orNull
    val keystorePath = secret("GATE_KEYSTORE_FILE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = checkNotNull(secret("GATE_KEYSTORE_PASSWORD")) { "GATE_KEYSTORE_PASSWORD is not set" }
                keyAlias = checkNotNull(secret("GATE_KEY_ALIAS")) { "GATE_KEY_ALIAS is not set" }
                keyPassword = secret("GATE_KEY_PASSWORD") ?: storePassword
                enableV1Signing = false // minSdk 26: v2+ only
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // Coverage for the JVM unit tests (TST-46): ./gradlew :app:createDebugUnitTestCoverageReport
            // → build/reports/coverage/test/debug/. Instruments unit tests only, not the APK.
            enableUnitTestCoverage = true
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // The host machine as the Android emulator sees it. A real phone uses the laptop's LAN
            // address instead (Server settings → long-press the logo on the code screen), or build
            // with it preset: ./gradlew :app:assembleDebug -PgateServerUrl=http://192.168.1.23:8081
            val debugServer = providers.gradleProperty("gateServerUrl").getOrElse("http://10.0.2.2:8081")
            buildConfigField("String", "DEFAULT_SERVER_URL", "\"$debugServer\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    buildFeatures {
        compose = true
        // Off by default since AGP 8; MainActivity reads BuildConfig.DEBUG to gate the
        // GATE-T1 demo controls.
        buildConfig = true
    }

    testOptions {
        // JVM unit tests run against android.jar stubs: let android.util.Log & co. return defaults
        // instead of throwing, so the live classes' logging doesn't need mocking in every test.
        unitTests.isReturnDefaultValues = true
    }

    testCoverage {
        jacocoVersion = libs.versions.jacoco.get()
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

kotlin {
    jvmToolchain(17)
}

// Room schema history (GateDatabase.exportSchema): what the migration test opens old versions from.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":api"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.mlkit.barcode)

    implementation(libs.hilt.android)
    implementation(libs.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    implementation(libs.accompanist.permissions)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.room.testing)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
