plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

kotlin {
    jvmToolchain(17)
}

detekt {
    buildUponDefaultConfig = true
    // This adapter is the intended home for OkHttp, so keep the pure-JVM rules
    // but allow okhttp3 imports (see config/detekt.yml).
    config.setFrom(file("config/detekt.yml"))
}

dependencies {
    api(project(":core:application"))
    api(libs.kotlinx.coroutines.core)
    api(libs.okhttp)

    implementation(libs.okhttp.sse)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.serialization.core)

    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver3)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okio)
    testImplementation(project(":core:domain"))
}
