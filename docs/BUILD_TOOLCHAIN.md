# Build Toolchain Compatibility

This document records the toolchain decisions for `spark-5.0-v2`.

## Gradle Wrapper

- Gradle distribution: 8.11.1
- Distribution: `bin`
- SHA-256: `f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6`
- Wrapper validation: `gradle/actions/wrapper-validation` is run in CI.

AGP 8.10.x requires Gradle 8.11.1 or newer. Therefore, lowering the wrapper to the Gradle range supported by Kotlin Gradle Plugin 1.9.22 would make the Android Gradle Plugin unsupported.

## Kotlin and KSP

The original combination was:

- AGP 8.10.1
- Kotlin Gradle Plugin 1.9.22
- KSP 1.9.22-1.0.17
- Gradle 8.11.1

The Kotlin compatibility table lists Kotlin 1.9.20–1.9.25 as fully supporting Gradle only through 8.1.1 and AGP only through 8.1.0. This does not overlap with AGP 8.10.1 / Gradle 8.11.1.

To keep the AGP-required Gradle version and use a fully supported Kotlin toolchain, the Kotlin and KSP plugins were upgraded in a separate commit:

- Kotlin Gradle Plugin: 2.2.20
- Compose compiler Gradle plugin: 2.2.20
- KSP: 2.2.20-2.0.4

The Kotlin 2.2.20 compatibility range includes Gradle 8.11.1 and AGP 8.10.1. AGP itself remains at 8.10.1. The selected KSP release is paired with Kotlin 2.2.20; the CI build remains the acceptance test for the full combination.

## CI requirements

- Validate the checked-in Gradle Wrapper.
- Verify the pinned Gradle distribution checksum.
- Run unit tests and assemble debug and release APKs.
- Run database migration instrumentation tests on the emulator.
- Apply a 45-minute job timeout. A timed-out or failed emulator test is a failed CI run.
