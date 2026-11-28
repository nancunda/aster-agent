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

/**
 * Configuration precedence for values that may come from CI:
 * Gradle property (-Pkey=...) > environment variable > local.properties > fallback.
 */
fun configValue(
    key: String,
    environmentKey: String,
    fallback: String,
): String =
    providers.gradleProperty(key).orNull
        ?: System.getenv(environmentKey)?.takeIf(String::isNotBlank)
        ?: localProperties.getProperty(key)
        ?: fallback

fun quoted(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val defaultModel = "XingChenAGI/Xing4.1-Preview"

val appVersionCode =
    providers.gradleProperty("versionCode").orNull?.let { value ->
        value.toIntOrNull()?.takeIf { it > 0 }
            ?: throw GradleException("versionCode must be a positive integer, got '$value'")
    } ?: 1

val appVersionName =
    providers
        .gradleProperty("versionName")
        .orNull
        ?.takeIf(String::isNotBlank)
        ?: "0.1.0"

// ---------------------------------------------------------------------------
// Release signing is opt-in. keystore.properties stays outside version control;
// CI can provide the same values through AGENT_KEYSTORE_* environment variables.
// ---------------------------------------------------------------------------
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystorePropertiesFile.exists()) {
            keystorePropertiesFile.inputStream().use { load(it) }
        }
    }

fun signingValue(
    propertyKey: String,
    environmentKey: String,
): String? =
    System.getenv(environmentKey)?.takeIf(String::isNotBlank)
        ?: keystoreProperties.getProperty(propertyKey)?.takeIf(String::isNotBlank)

val releaseStoreFileValue = signingValue("storeFile", "AGENT_KEYSTORE_STORE_FILE")
val releaseStorePassword = signingValue("storePassword", "AGENT_KEYSTORE_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "AGENT_KEYSTORE_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "AGENT_KEYSTORE_KEY_PASSWORD")

val keystoreEnvironmentKeys =
    listOf(
        "AGENT_KEYSTORE_STORE_FILE",
        "AGENT_KEYSTORE_STORE_PASSWORD",
        "AGENT_KEYSTORE_KEY_ALIAS",
        "AGENT_KEYSTORE_KEY_PASSWORD",
    )

val releaseSigningRequested =
    keystorePropertiesFile.exists() ||
        keystoreEnvironmentKeys.any { key -> !System.getenv(key).isNullOrBlank() }

val releaseSigningConfigured =
    releaseSigningRequested &&
        listOf(releaseStoreFileValue, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
            .all { !it.isNullOrBlank() }

if (releaseSigningRequested && !releaseSigningConfigured) {
    throw GradleException(
        "Release signing was requested but is incomplete. Provide storeFile, storePassword, " +
            "keyAlias and keyPassword in keystore.properties or all AGENT_KEYSTORE_* environment variables.",
    )
}

val releaseStoreFile = releaseStoreFileValue?.let { rootProject.file(it) }

if (releaseSigningConfigured && (releaseStoreFile == null || !releaseStoreFile.exists())) {
    throw GradleException(
        "Release keystore not found at '${releaseStoreFile?.absolutePath}'. " +
            "Check storeFile in keystore.properties or AGENT_KEYSTORE_STORE_FILE.",
    )
}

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
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // The manifest placeholder points the application at the strict network policy.
        // The debug build type swaps in a localhost-only cleartext policy.
        manifestPlaceholders["networkSecurityConfigRes"] = "@xml/network_security_config"
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // Local-development credentials only. Never reused for release.
            buildConfigField("String", "LLM_BASE_URL", quoted(localValue("llm.baseUrl", "")))
            buildConfigField("String", "LLM_API_KEY", quoted(localValue("llm.apiKey", "")))
            buildConfigField("String", "LLM_MODEL", quoted(localValue("llm.model", defaultModel)))
            manifestPlaceholders["networkSecurityConfigRes"] = "@xml/network_security_config_debug"
        }

        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Release talks to a backend proxy and never ships a provider key.
            buildConfigField(
                "String",
                "LLM_BASE_URL",
                quoted(
                    configValue(
                        key = "llm.releaseBaseUrl",
                        environmentKey = "LLM_RELEASE_BASE_URL",
                        fallback = "https://llm.invalid/v1",
                    ),
                ),
            )
            buildConfigField("String", "LLM_API_KEY", quoted(""))
            buildConfigField("String", "LLM_MODEL", quoted(localValue("llm.model", defaultModel)))
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // Keep release lint runnable in CI without hiding errors behind a baseline.
        checkReleaseBuilds = true
        abortOnError = true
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
    implementation(libs.androidx.compose.runtime.saveable)
    implementation(libs.androidx.compose.foundation.layout)
    // Versionless: constrained by the Compose BOM.
    implementation("androidx.compose.animation:animation")
    implementation(libs.androidx.compose.animation.core)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.common)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.core)
    runtimeOnly(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.monitor)
    androidTestImplementation(project(":feature:chat:fake"))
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
            ":app -> :feature:.*:fake",
            ":app -> :feature:.*:ui",
            ":app -> :adapter:.*",
            ":app -> :observability:.*",
            ":app -> :core:.*",
            ":feature:.*:fake -> :feature:.*:api",
            ":feature:.*:fake -> :core:.*",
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
