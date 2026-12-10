# Build Toolchain Compatibility

This document records the build toolchain selected for `spark-5.0-v2`.

## Pinned versions

- Gradle Wrapper: 8.13
- Android Gradle Plugin: 8.13.2
- Kotlin Gradle Plugin: 2.3.21
- Kotlin Compose compiler plugin: 2.3.21
- KSP: 2.3.15
- JDK: 17

## Why the original combination changed

The previous combination used AGP 8.10.1, Kotlin Gradle Plugin 1.9.22, KSP 1.9.22-1.0.17, and Gradle 8.11.1.

The official Kotlin compatibility table lists Kotlin 1.9.20–1.9.25 as fully supporting Gradle only through 8.1.1 and AGP only through 8.1.0. This does not overlap with AGP 8.10.1, which requires Gradle 8.11.1.

The current combination was selected to satisfy published compatibility ranges. Kotlin 2.3 requires R8 8.13.19; AGP 8.13.2 bundles that R8 version. This update addresses the metadata parsing warnings seen in the first Room-upgrade CI attempt.
- AGP 8.13.x requires Gradle 8.13.
- Kotlin 2.3.21 fully supports Gradle 7.6.3 through 9.3.0 and AGP 8.2.2 through 9.0.0.
- KSP 2.3.15's current Kotlin compatibility guidance requires Kotlin Gradle Plugin 2.3.20–2.4.x; KSP 2.3.15 also requires Gradle 8.13+ and AGP 8.13.0+. The previous KGP 2.3.0 pin was below the documented KGP range for this KSP release and was upgraded to 2.3.21. The Compose compiler plugin remains aligned with KGP.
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


## Room dependency compatibility update

- `androidx.room:room-runtime`, `androidx.room:room-ktx`, and `androidx.room:room-compiler` are aligned at **2.8.5** in one dedicated commit.
- Room 2.8.0 raised its Android minSdk requirement from API 21 to API 23; Room 2.8.5 retains that requirement. This project remains at `minSdk = 26`, so no minSdk increase is required.
- Room 2.8.5 is selected because the prior CI failure occurred inside Room 2.6.1's KSP processing under Kotlin 2.3.0/KSP 2.3.15. Room 2.7.0 added Kotlin 2.0 and KSP2 support; 2.8.5 is the current stable release and includes later processor fixes.
- This dependency-only commit does not change the Room database version (still 8), entities, DAOs, migration declarations, or migration implementation. It also does not change application business logic.
- CI must still prove compatibility: all unit tests, APK builds, and emulator instrumentation tests must pass. In particular, the existing migration test from database version 6 to 8 must run on the emulator and pass. No tests may be deleted, disabled, or ignored.

## KSP plugin resolution note

- CI run `48668685786` and retry `48669262804` both failed before compilation while resolving the KSP plugin marker artifact, even though the plugin repositories were configured.
- The build now maps the KSP plugin ID directly to its published implementation module, `com.google.devtools.ksp:symbol-processing-gradle-plugin`, using Gradle's `pluginManagement.resolutionStrategy`. This avoids reliance on the unresolved marker artifact; it does not replace KSP or change the processor used by Room.
- Kotlin and Compose compiler plugins are aligned at stable `2.3.21`, within the documented KSP 2.3.15 KGP compatibility range.
