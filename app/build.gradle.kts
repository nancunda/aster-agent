import java.util.Properties

val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
    }

fun localValue(
    key: String,
    fallback: String,
): String = localProperties.getProperty(key) ?: fallback

fun quoted(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.modules.graph.assert)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.example.agent.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.agent.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "LLM_BASE_URL", quoted(localValue("llm.baseUrl", "")))
        buildConfigField("String", "LLM_API_KEY", quoted(localValue("llm.apiKey", "")))
        buildConfigField("String", "LLM_MODEL", quoted(localValue("llm.model", "XingChenAGI/Xing4.1-Preview")))
    }

    buildFeatures {
        compose = true
        buildConfig = true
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

dependencies {
    implementation(project(":feature:chat:ui"))
    implementation(project(":feature:chat:impl"))
    implementation(project(":feature:chat:api"))
    implementation(project(":feature:tools:impl"))
    implementation(project(":adapter:llm-http"))
    implementation(project(":adapter:llm-fake"))
    implementation(project(":adapter:storage-room"))
    implementation(project(":observability:impl-noop"))
    implementation(project(":observability:api"))
    implementation(project(":core:application"))
    implementation(project(":core:domain"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.core)
    runtimeOnly(libs.kotlinx.coroutines.android)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.monitor)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestRuntimeOnly(libs.androidx.test.runner)
}

moduleGraphAssert {
    maxHeight = 6
    allowed =
        arrayOf(
            ":app -> :feature:.*:impl",
            ":app -> :feature:.*:api",
            ":app -> :feature:.*:ui",
            ":app -> :adapter:.*",
            ":app -> :observability:.*",
            ":app -> :core:.*",
            ":feature:.*:impl -> :feature:.*:api",
            ":feature:.*:impl -> :core:.*",
            ":feature:.*:impl -> :observability:.*",
            ":feature:.*:api -> :core:.*",
            ":feature:.*:ui -> :feature:.*:api",
            ":feature:.*:ui -> :core:.*",
            ":adapter:.* -> :core:.*",
            ":adapter:.* -> :observability:.*",
            ":observability:impl-noop -> :observability:api",
            ":core:application -> :core:domain",
            ":core:application -> :core:contract",
            ":core:application -> :observability:.*",
        )
    restricted =
        arrayOf(
            ":feature:.*:impl -X> :feature:.*:impl",
        )
}
