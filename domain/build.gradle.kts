plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    jacoco
}

// Pure Kotlin/JVM on purpose. This module MUST NOT depend on anything Android —
// that is what keeps the verdict rules testable in milliseconds on the JVM
// instead of on an emulator (constitution, Principle VIII). Adding an Android
// dependency here is a review-stopper, not a judgement call.
kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

// Coverage (TST-46): `./gradlew :domain:jacocoTestReport` → build/reports/jacoco/test/{html,jacocoTestReport.xml,.csv}.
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
