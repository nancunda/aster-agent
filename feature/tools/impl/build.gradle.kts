plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.example.agent.feature.tools.impl"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

detekt {
    buildUponDefaultConfig = true
    // Network tools are implemented here, so allow okhttp3 while keeping the
    // pure-JVM rules (no Android/Room/Retrofit imports).
    config.setFrom(file("config/detekt.yml"))
}

dependencies {
    api(project(":core:application"))
    api(project(":core:domain"))
    api(libs.kotlinx.coroutines.core)
    api(libs.okhttp)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okio)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
