plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.bcv)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

kotlin {
    jvmToolchain(17)
    explicitApi()
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt-pure.yml"))
}
