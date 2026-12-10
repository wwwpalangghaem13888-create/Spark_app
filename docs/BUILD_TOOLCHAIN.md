# Build Toolchain Compatibility

This document records the build toolchain selected for `spark-5.0-v2`.

## Pinned versions

- Gradle Wrapper: 8.13
- Android Gradle Plugin: 8.12.1
- Kotlin Gradle Plugin: 2.3.0
- Kotlin Compose compiler plugin: 2.3.0
- KSP: 2.3.15
- JDK: 17

## Why the original combination changed

The previous combination used AGP 8.10.1, Kotlin Gradle Plugin 1.9.22, KSP 1.9.22-1.0.17, and Gradle 8.11.1.

The official Kotlin compatibility table lists Kotlin 1.9.20–1.9.25 as fully supporting Gradle only through 8.1.1 and AGP only through 8.1.0. This does not overlap with AGP 8.10.1, which requires Gradle 8.11.1.

The current combination was selected to satisfy all published minimum and maximum compatibility ranges:
- AGP 8.12.x requires Gradle 8.13.
- Kotlin 2.3.0 fully supports Gradle 7.6.3 through 9.0.0 and AGP 8.2.2 through 8.13.0.
- KSP 2.3.15 requires Gradle 8.13+, Kotlin Gradle Plugin 2.2.10+, and AGP 8.12.0+.
- The Compose compiler plugin version matches the Kotlin Gradle Plugin version.

AGP and Kotlin/KSP were upgraded in a dedicated toolchain commit. This does not change application runtime behavior by itself, but CI is the acceptance gate for the resulting build.

## Gradle Wrapper integrity

- Distribution URL: `https://services.gradle.org/distributions/gradle-8.13-bin.zip`
- Distribution SHA-256: `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`
- Wrapper JAR validation: `gradle/actions/wrapper-validation` runs in CI.
- Wrapper download network timeout: 120 seconds.

## CI acceptance requirements

- Wrapper validation must pass.
- Unit tests and debug/release APK builds must pass.
- Database migration instrumentation tests on the emulator must pass.
- The job has a 45-minute timeout. Any failure or timeout is a failed CI run.
