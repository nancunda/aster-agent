plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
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
    implementation(project(":feature:chat:impl"))
    implementation(project(":feature:chat:api"))
    implementation(project(":feature:tools:impl"))
    implementation(project(":adapter:llm-fake"))
    implementation(project(":adapter:storage-memory"))
    implementation(project(":observability:impl-noop"))
    implementation(project(":observability:api"))
    implementation(project(":core:application"))
    implementation(project(":core:domain"))
    implementation(libs.kotlinx.coroutines.core)
    runtimeOnly(libs.kotlinx.coroutines.android)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.monitor)
    androidTestRuntimeOnly(libs.androidx.test.runner)
}

moduleGraphAssert {
    maxHeight = 5
    allowed =
        arrayOf(
            ":app -> :feature:.*:impl",
            ":app -> :feature:.*:api",
            ":app -> :adapter:.*",
            ":app -> :observability:.*",
            ":app -> :core:.*",
            ":feature:.*:impl -> :feature:.*:api",
            ":feature:.*:impl -> :core:.*",
            ":feature:.*:impl -> :observability:.*",
            ":feature:.*:api -> :core:.*",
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
