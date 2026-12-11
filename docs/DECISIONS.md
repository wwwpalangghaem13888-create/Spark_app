# Spark 5.0 — Engineering Decisions

All decisions below apply only to `spark-5.0-v2`. Protected branches `main`, `spark-5.0`, and `spark-5.0-backup` remain untouched.

| Date | Decision | Rationale / evidence |
|---|---|---|
| 2026-12-10 | Use `spark-5.0-v2` as the sole working branch; keep protected branches unchanged and never merge the final PR. | User explicitly authorized option B and restricted all work to this branch. |
| 2026-12-10 | Upgrade to Gradle 8.13, AGP 8.12.1, Kotlin 2.3.0, Kotlin Compose plugin 2.3.0, KSP 2.3.15, JDK 17. | Stable compatible toolchain required to build the project; rationale recorded in `docs/BUILD_TOOLCHAIN.md`. |
| 2026-12-10 | Use official Gradle wrapper with distribution checksum validation. | Reproducible CI builds and protection against an unverified Gradle distribution. |
| 2026-12-10 | Upgrade Room runtime, KTX, and compiler together to stable 2.8.5 in a dedicated commit. | Room 2.6.1 triggered a KSP processor crash with Kotlin 2.3.0/KSP 2.3.15; all Room artifacts must remain version-aligned. |
| 2026-12-10 | Keep minSdk at 26; do not raise it for Room 2.8.5. | Room 2.8.x requires API 23, while the app already requires API 26. |
| 2026-12-10 | Keep database version 8 and do not change Entities, DAOs, migrations, schema, app logic, manifest, or tests in the Room dependency-only commit. | Explicit Room-upgrade constraint; isolate dependency compatibility changes from data/model changes. |
| 2026-12-11 | Treat GitHub Actions as the only accepted build/test evidence; do not claim a green build from local Gradle output. | User's explicit CI-evidence requirement. |
| 2026-12-11 | Do not provide an APK link until the artifact is verified to belong to the exact green workflow run and commit. | Prevent installing an artifact from a failed, stale, or different build. |
| 2026-12-11 | Continue autonomously stage-by-stage; user approval is not required for routine technical/design choices. | User explicitly changed the working method; ask only for user-owned secrets/accounts or unavoidable destructive trade-offs. |
| 2026-12-11 | When Android cannot guarantee exact alarm/notification timing, implement the closest supported behavior and document OS/battery/permission limits. | Android controls background scheduling; false guarantees would be misleading. |
| 2026-12-11 | Keep backup restore merge-only and transactional; never clear the current database as a fallback. | User data preservation is a non-negotiable constraint. |
| 2026-12-11 | Keep final PR open and unmerged, targeting `main`. | Explicit prohibition on merging. |

| 2026-12-11 | Upgrade AGP from 8.12.1 to 8.13.2. | CI showed R8 Kotlin metadata parsing warnings; official Android compatibility guidance states AGP 8.13.2 bundles R8 8.13.19 with Kotlin 2.3 support. Gradle 8.13 and JDK 17 already satisfy AGP 8.13 requirements. |
| 2026-12-11 | Set CI concurrency to `cancel-in-progress: false`. | A documentation or follow-up push must not cancel an active test/build run; serialize same-ref runs rather than aborting evidence collection. |

| 2026-12-11 | Upgrade Kotlin Gradle Plugin and Compose compiler plugin together from 2.3.0 to stable 2.3.21. | CI could not resolve the declared KSP 2.3.15 plugin; current Kotlin compatibility guidance lists KGP 2.3.20–2.4.x for KSP 2.3.15. KGP 2.3.21 is the latest stable patch in the compatible 2.3 line and is within AGP 8.13.2 / Gradle 8.13 support ranges. |

| 2026-12-11 | Resolve the KSP plugin ID directly to `com.google.devtools.ksp:symbol-processing-gradle-plugin` through Gradle plugin resolution strategy. | Two CI runs failed before compilation because the plugin marker `com.google.devtools.ksp.gradle.plugin:2.3.15` could not be resolved from configured plugin repositories; the implementation module is published on Maven Central. Direct module mapping bypasses marker lookup while retaining the official KSP artifact and version. |

| 2026-12-11 | Add Stage 8: dedicated Gym training tracker; preserve existing GYM habit. | User explicitly confirmed a separate module for training plans, per-set load/reps/RIR logging, rest timer, history, progress charts, and personal records. This is additive scope; all Room changes require forward-only migration and tests, and existing records/features must remain intact. |

| 2026-12-11 | Run emulator instrumentation through the repository Gradle wrapper (`./gradlew`), not the system `gradle` executable. | CI run 48672811509 proved unit tests and APK assembly passed, but instrumentation used system Gradle 9.9.3 while the project pins Gradle 8.13. AGP 8.13.2 failed because Gradle 9.6 removed an internal API it uses. Updated `.github/scripts/run-instrumentation-tests.sh` in commit `99d7022777568e664349ba37c5af05d50f1b52ba`; rerun required to verify the fix. |

| 2026-12-11 | Remove the KSP 2.3.15 direct-module override and retry with standard plugin-marker resolution at KSP 2.3.14. | CI run 48739721643 confirmed the wrapper fix but failed before compilation because Gradle could not resolve `com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.15`. The custom mapping was removed; KSP 2.3.14 is a published stable fallback. This pin remains provisional until CI confirms resolution and compilation. |


| 2026-12-11 | Correct checklist numbering: Gym is Stage 4; the canonical checklist ends at Stage 7. | The previous documentation incorrectly appended Gym as Stage 8 and shifted the stage map. Corrected order is Stage 0 baseline, 1 architecture, 2 tasks, 3 habits/calendar, 4 Gym, 5 focus/goals/weekly planning, 6 reminders/widgets, and 7 analytics plus backup/localization/QA/delivery. The retrieved conversation archive did not expose the full original verbatim stage text, so the corrected checklist preserves all recoverable clauses and explicitly avoids claiming verbatim reproduction. |
| 2026-12-11 | Clarify Room 2.8.5 change as dependency-only, not a new database migration. | Commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changes only `room-runtime`, `room-ktx`, and `room-compiler` from 2.6.1 to 2.8.5. DB version remains 8; entities, DAOs, migrations, schema, app logic, manifest, and tests are unchanged. Existing migrations 6→7 and 7→8 predate this dependency upgrade. No schema-change migration test was required in that dependency-only commit; the existing v6→v8 instrumentation test must still pass in CI. |

| 2026-11-29 | Add database version 8 for persistent weekly planning in a dedicated feature commit. | Commit `99747a1acfe9` adds `TaskPlanEntity` and `DayCapacityEntity`, their DAO operations, and forward-only `MIGRATION_7_8` creating `task_plans` and `day_capacities`. The migration keeps task due dates independent from planned execution dates and adds per-day capacity. The same commit updates `SparkDatabaseMigrationTest` to exercise v6→v8 and assert version 8, updates `SparkDatabaseMigrationChainTest`, and adds `WeeklyPlanningPersistenceTest` plus `WeeklyPlanningTest`. This schema change predates and is separate from the Room 2.8.5 dependency-only upgrade `abec89f...`. |


| 2026-12-11 | Make CI concurrency supersede old runs per branch. | Use `group: spark-android-ci-${{ github.head_ref || github.ref }}` and `cancel-in-progress: true`. Push and PR runs for the same branch share a concurrency group; a newer run supersedes an older in-progress run. The available GitHub integration has no direct cancel-run action, so the workflow policy performs cancellation after a newer run is queued. |
| 2026-12-11 | Restore the user's exact official checklist. | `docs/CHECKLIST.md` was replaced byte-for-byte at the text level with the complete supplied Persian content. Its numbering, including the absent Stage 2, is intentionally preserved; do not renumber or normalize it. |
| 2026-12-11 | Add a source-backed baseline audit. | `docs/AUDIT.md` distinguishes confirmed source facts from hypotheses. The emulator configuration already uses API 34 Google APIs x86_64, headless SwiftShader, disabled animations, 900-second boot timeout and 45-minute job timeout. No KVM or emulator root cause is confirmed until the current failing run's logs are available. |
