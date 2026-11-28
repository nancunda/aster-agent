# Third-Party Notices

Aster Agent is distributed under the Apache License 2.0 (see `LICENSE`). This
file summarizes the third-party components used by the project and their
licenses. It is not a complete dependency lock file and does not replace the
license text shipped with each artifact.

> **Authoritative source:** dependency versions are declared in
> `gradle/libs.versions.toml` and resolved by Gradle. The license declared in
> each dependency's published POM, module metadata, or upstream repository is
> authoritative. If this summary conflicts with a POM, the POM wins. Review
> this file when dependencies are added, removed, or upgraded.

## Runtime and Android platform libraries

| Component | Typical artifacts / modules | License |
|---|---|---|
| AndroidX / Jetpack | `androidx.activity`, `androidx.lifecycle`, `androidx.test`, `androidx.collection`, `androidx.sqlite` | Apache-2.0 |
| Jetpack Compose | `androidx.compose.ui`, `androidx.compose.foundation`, `androidx.compose.material3`, `androidx.compose.runtime`, Compose BOM | Apache-2.0 |
| Room | `androidx.room:room-runtime`, `room-common`, `room-compiler`, `room-testing` | Apache-2.0 |
| Kotlin standard library | `org.jetbrains.kotlin:kotlin-stdlib` and Kotlin compiler/runtime artifacts | Apache-2.0 |
| kotlinx.coroutines | `org.jetbrains.kotlinx:kotlinx-coroutines-core`, `kotlinx-coroutines-android`, `kotlinx-coroutines-test` | Apache-2.0 |
| kotlinx.serialization | `org.jetbrains.kotlinx:kotlinx-serialization-core`, `kotlinx-serialization-json` | Apache-2.0 |
| OkHttp / Okio | `com.squareup.okhttp3:okhttp`, `okhttp-sse`, `mockwebserver3`, `com.squareup.okio:okio` | Apache-2.0 |
| JUnit 4 | `junit:junit` | EPL-1.0 |

## Build, static analysis, and architecture tooling

| Component | Typical artifacts / plugins | License |
|---|---|---|
| Gradle | Gradle Wrapper and Gradle distribution | Apache-2.0 |
| Android Gradle Plugin | `com.android.application`, `com.android.library` | Apache-2.0 |
| Kotlin Gradle plugins | `org.jetbrains.kotlin.*` | Apache-2.0 |
| KSP | `com.google.devtools.ksp` | Apache-2.0 |
| Konsist | `com.lemonappdev:konsist` | Apache-2.0 |
| ArchUnit | `com.tngtech.archunit:archunit`, `archunit-junit4` | Apache-2.0 |
| detekt | `io.gitlab.arturbosch.detekt` | Apache-2.0 |
| ktlint | `org.jlleitschuh.gradle.ktlint` and `com.pinterest.ktlint:*` | MIT (see note) |
| dependency-analysis | `com.autonomousapps.dependency-analysis` | Apache-2.0 |
| modules-graph-assert | `com.jraska.module.graph.assertion` | Apache-2.0 |
| Binary Compatibility Validator | `org.jetbrains.kotlinx.binary-compatibility-validator` | Apache-2.0 |
| JUnit Platform / test engines | transitive test runtime | EPL-2.0 or Apache-2.0, per artifact |

> **ktlint note:** ktlint is licensed under the MIT License, not Apache-2.0.
> Some older ktlint artifacts and transitive tooling may carry different
> notices. Consult the license file in each resolved artifact. The Gradle
> plugin wrapper is distributed by its respective maintainers.

## Transitive dependencies

The dependency graph also contains transitive libraries (for example Kotlin
compiler internals, annotation libraries, and AndroidX internals) whose
licenses are declared in their POMs. They are typically Apache-2.0, but this
project does not represent that every transitive artifact uses the same
license. Run the following command to inspect the resolved graph and review
the POMs for any artifact you redistribute:

```bash
./gradlew :app:dependencies --configuration releaseRuntimeClasspath
```

For a release audit, also review the licenses of any new dependency in the
pull request and update this file when the set of licenses changes.

## Source and attribution

Copyright notices and license texts for third-party components remain with
their respective authors. Nothing in this file grants additional rights to
use third-party trademarks. See `NOTICE` for trademark attribution.
