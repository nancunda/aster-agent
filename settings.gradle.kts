pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "android-agent"

include(":app")
include(":core:contract")
include(":core:domain")
include(":core:application")
include(":feature:chat:api")
include(":feature:chat:fake")
include(":feature:chat:impl")
include(":feature:tools:api")
include(":feature:tools:impl")
include(":adapter:llm-fake")
include(":adapter:llm-http")
include(":adapter:storage-memory")
include(":adapter:storage-room")
include(":observability:api")
include(":observability:impl-noop")
include(":feature:chat:ui")
include(":architecture-tests")
