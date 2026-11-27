plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ktlint)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.konsist)
    testImplementation(libs.archunit)
    testImplementation(libs.archunit.junit4)
    testImplementation(project(":core:domain"))
    testImplementation(project(":core:contract"))
    testImplementation(project(":core:application"))
    testImplementation(project(":observability:api"))
    testImplementation(project(":observability:impl-noop"))
    testImplementation(project(":feature:chat:api"))
    testImplementation(project(":feature:tools:api"))
    testImplementation(project(":adapter:llm-fake"))
    testImplementation(project(":adapter:storage-memory"))
}

tasks.test {
    useJUnit()
}
