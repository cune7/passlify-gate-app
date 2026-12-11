plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

// Pure Kotlin/JVM, like :domain. The wire types live here rather than in :app so the
// contract test can run on the JVM in milliseconds — no Android SDK, no emulator. That is
// what makes the drift check cheap enough to run on every build.
kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":domain"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    // The HTTP client lives here, not in :app — OkHttp is plain JVM, so the client, its error
    // mapping and its wire handling are tested on the JVM against MockWebServer in milliseconds.
    api(libs.okhttp)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
