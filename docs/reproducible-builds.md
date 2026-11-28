# Reproducible builds and pinned dependencies

Aster Agent pins the toolchain, Gradle plugins, libraries, Compose BOM, Gradle
wrapper and CI actions. A fresh checkout resolves the same declared dependency
versions without editing local files.

## Toolchain

| Component | Version |
|---|---|
| JDK | Temurin 17.0.21+9 |
| Gradle | 8.13, wrapper SHA-256 pinned |
| Android Gradle Plugin | 8.13.2 |
| Kotlin | 2.3.21 |
| Compose BOM | 2026.06.01 |
| compileSdk / targetSdk | 36 |
| minSdk | 26 |
| Android build-tools | 36.0.0 |
| CI runner | ubuntu-24.04 |

All library, plugin and test versions live in
[`gradle/libs.versions.toml`](../gradle/libs.versions.toml). The version catalog
contains no `+`, `latest.release` or version ranges. Versionless Compose entries
are intentionally controlled by the pinned Compose BOM.

The Gradle wrapper distribution checksum is in
[`gradle/wrapper/gradle-wrapper.properties`](../gradle/wrapper/gradle-wrapper.properties).
GitHub Actions are pinned to full commit SHAs with the major version in a
comment; the CI runner is pinned to `ubuntu-24.04`.

## Build

Prerequisites:

- JDK 17
- Android SDK platform 36 and build-tools 36.0.0
- An Android `local.properties` containing `sdk.dir` (never commit it)

```bash
./gradlew --version
./gradlew check buildHealth :core:contract:apiCheck \
  :app:assertModuleGraph :app:assembleDebug \
  :app:lintRelease :app:assembleRelease :app:bundleRelease
```

Unsigned release artifacts are sufficient for verification. A signed local
release additionally requires `keystore.properties` and a keystore outside the
repository; see [signing.md](release/signing.md).

## What is and is not guaranteed

- **Pinned**: declared library/plugin versions, Compose BOM, Gradle distribution,
  JDK major version, Android SDK/build-tools, CI runner and action commits.
- **Not byte-for-byte reproducible**: APK/AAB signatures, ZIP timestamps and
  build metadata can differ. Compare dependency graphs and test results rather
  than raw archive hashes.
- Transitive versions are fixed by the published POMs of the pinned direct
  dependencies. Renovate/Dependabot updates must change the version catalog (or
  the pinned action SHA) explicitly.

## Updating dependencies

1. Change the version in `gradle/libs.versions.toml`.
2. Run the full quality gates above.
3. Rebuild and smoke-test the release APK.
4. Update this document if the toolchain changed.
