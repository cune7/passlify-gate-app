plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    jacoco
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
    // The drift check reads the contract directly. Declare it as an input, or Gradle calls the test
    // task up to date when only openapi.json changed — and the check silently never re-runs.
    val contract = System.getenv("PASSLIFY_OPENAPI")?.let(::file) ?: rootProject.file("../passlify-spec/openapi.json")
    inputs.file(contract).withPropertyName("openapiContract").optional()
    environment("PASSLIFY_OPENAPI", contract.absolutePath)
}

// Coverage (TST-46): `./gradlew :api:jacocoTestReport` → build/reports/jacoco/test/{html,jacocoTestReport.xml,.csv}.
jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.test {
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        csv.required = true
        html.required = true
    }
}
