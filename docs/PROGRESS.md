# Spark 5.0 — Progress Log

Last updated: 2026-12-11  
Working branch: `spark-5.0-v2`  
Protected branches: `main`, `spark-5.0`, `spark-5.0-backup` (do not modify)  
Current stage: **Stage 0 — CI/toolchain/database safety** (official checklist restored verbatim; Gym is Stage 4)

## Current checkpoint
- Latest committed documentation correction before this update: `367bc22e7eab2429bcd51714350a76685e1ea49b`. This update is being committed on top of that exact head.
- `docs/CHECKLIST.md` now uses only stages 0–7, with Gym at Stage 4. The bottom-navigation requirement is exactly three sections: عادت‌ها، باشگاه، تنظیمات و پروفایل.
- `docs/PROGRESS.md` and `docs/DECISIONS.md` are present and tracked.
- Room dependency upgrade commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changes only Room runtime/KTX/compiler coordinates from 2.6.1 to 2.8.5. DB version remains 8; no Entity, DAO, migration, schema, app logic, manifest, or test changed in that commit.
- Separate earlier feature commit `99747a1acfe9` introduced database version 8 for weekly planning: `TaskPlanEntity`, `DayCapacityEntity`, their DAO operations, and `MIGRATION_7_8` creating `task_plans` and `day_capacities`. That same commit updated the v6→v8 migration test and migration-chain test, and added `WeeklyPlanningPersistenceTest` plus `WeeklyPlanningTest`.
- Current source inventory remains 42 test annotations across 8 files (40 JVM + 2 instrumentation); no `@Ignore` or `@Disabled` found in the prior inventory.
- CI run [48739770331](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48739770331) is still running against the obsolete KSP 2.3.15 direct-module override. Unit tests and debug/release assembly passed; emulator migration instrumentation remains in progress. This run cannot validate the current KSP 2.3.14 standard marker setup.
- CI run [48741241796](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48741241796) was queued against commit `367bc22`. This documentation update will trigger the latest run for the new head; fetch the exact run after the push and use only that run for current toolchain evidence.
- No APK is accepted for distribution until a fully green run and artifacts from that exact run are verified.
- No architecture refactor or new schema change has started; implementation remains gated on a green Stage 0 baseline.
 
## Completed work
- [x] Created/used isolated branch `spark-5.0-v2`; no edits to protected branches.
- [x] Added official Gradle 8.13 wrapper and checksum validation.
- [x] Aligned stable toolchain: AGP 8.13.2, Kotlin 2.3.21, Kotlin Compose plugin 2.3.21, KSP 2.3.14, JDK 17.
- [x] Replaced deprecated `kotlinOptions.jvmTarget` configuration with `compilerOptions` / JVM 17.
- [x] Added `docs/BUILD_TOOLCHAIN.md`.
- [x] Upgraded `room-runtime`, `room-ktx`, and `room-compiler` together to stable Room 2.8.5 in commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2`.
- [x] Verified Room 2.8.5 minSdk API 23 is compatible with app minSdk 26.
- [x] Kept database version 8; Room-only commit did not alter Entities, DAOs, migrations, DB schema, app logic, manifest, or tests.
- [x] Preserved the existing v6→v8 instrumentation migration test.
- [x] Test annotation inventory before/after Room-only commit: 42 total across 8 test files (40 JVM unit tests + 2 instrumentation tests); Room commit touched no test files.
- [x] No tests deleted, disabled, or newly ignored in the Room-only commit.
- [x] Added `docs/CHECKLIST.md`, `docs/PROGRESS.md`, and `docs/DECISIONS.md` in commits `9b63733ffaa3c440424b7973139d01b046348823`, `20843da987d3625c2db4a51e4fd5520ef74c963e`, and `b34f5d008f2ee4d6f4abf484c4ffce9b26e29afb`.
- [x] Aligned KGP and Compose compiler plugin to stable 2.3.21 in commit `00e266054f612cfa960afb1339b2cbeb62588c94`.
- [x] Tested direct KSP implementation-module resolution in `settings.gradle.kts`; CI run 48739721643 showed that coordinate also could not be resolved, so the override was removed and KSP was pinned to 2.3.14 with standard marker resolution.
- [x] Updated toolchain and decision documentation in commits `e4cc850a56a0d21d5f122f539b84eb711918be59`, `5748774c57b1f3f1937cad9d1ce5ffcf0ad4c551`, and this progress update.
- [x] Added this checklist/progress/decision tracking process.

## In progress / not yet proven
- [x] Unit tests passed in CI run 48672811509 (40 JVM tests at the last inventory).
- [x] Debug and unsigned release APK assembly passed in CI run 48672811509.
- [ ] Verify standard KSP 2.3.14 plugin marker resolves and the project configures successfully.
- [ ] Verify instrumentation tests pass using pinned Gradle 8.13.
- [ ] Verify the real v6→v8 Room migration test and data preservation on emulator.
- [ ] Obtain a fully green CI run and retrieve APK artifacts from that exact run.
- [ ] Review compiler/Room/KSP warnings from the successful run.
- [ ] User manual APK installation and data-integrity check remains a required gate before final audit documentation.

## Next actions (resume in this order)
1. Check CI run triggered by the KSP 2.3.14 / standard plugin-resolution commits.
2. If the instrumentation step fails, inspect the exact log and repair the actual cause on `spark-5.0-v2`; do not change protected branches.
3. If green, confirm both instrumentation tests including v6→v8 migration, all JVM tests, debug/release builds, and exact-run artifacts.
4. Only then distribute the verified debug APK and unsigned release APK, clearly labelled.
5. Continue Stage 1 onward after Stage 0 evidence; Gym database implementation stays queued until baseline is reliable.
6. Update this file after every significant CI/commit checkpoint.

## Stage ledger
| Stage | Status | Evidence / next gate |
|---|---|---|
| 0 — Baseline/toolchain/DB/CI | ⚠️ In progress | Room 2.8.5 commit `abec89f...`; KGP/KSP alignment commit `00e2660...`; latest CI run pending verification. Emulator migration and APK artifacts pending. |
| 1 — Architecture foundations | ⚠️ In progress | Source map and architecture/debt document updated; ViewModel/repository/navigation refactors remain gated on a green Stage 0 baseline. |
| 2 — Task management | ⏳ Not started | Preserve all existing task capabilities and data. |
| 3 — Habits and calendar | ⏳ Not started | Preserve local date semantics and streak history. |
| 4 — Gym training tracker | ⏳ Not started | Preserve the existing GYM habit; additive training module. |
| 5 — Focus, goals, weekly planning | ⏳ Not started | Preserve process recovery and planning data. |
| 6 — Reminders, notifications, widgets | ⏳ Not started | Prioritize delayed/missing notification diagnosis. |
| 7 — Analytics, backup, localization, QA, delivery | ⏳ Not started | Deterministic calculations, no reward inflation. |
 Non-destructive restore, device QA, final unmerged PR. |

## Stage 1 architecture audit findings
- [x] Source tree and current tests inventoried.
- [x] One-module architecture, current dependency boundaries, Activity/composable DAO leaks, navigation state, and feature-file responsibilities documented in `docs/ARCHITECTURE.md`.
- [ ] Move subtasks, backup/export, reminder operations, and remaining feature state behind repositories/ViewModels.
- [ ] Add lifecycle/repository tests before each architecture extraction.
- [ ] Migrate navigation only with back-stack and tab-state tests.

## Newly approved scope — Gym
- [x] User confirmed adding a dedicated Gym training tracker as a new independent module; existing GYM habit must remain unchanged.
- [ ] Implement Stage 4 only after Stages 0–3 and required foundations permit safe schema changes; do not claim implementation has begun merely because scope is documented.
- [ ] Recover exact initial training plan/load details from accessible prior context before seeding; unknown repetitions/sets remain blank until confirmed.

## Blockers / user-dependent items
- No API key, paid account, or user secret is required for current Stage 0.
- Manual APK installation/data-integrity confirmation is user-performed; keep it marked pending until the user reports the result.
- Signing a production release would require user-owned signing credentials. Do not block unsigned CI builds or other work on this.
- Historical original wording for the previously supplied Stage 0–7 checklist was not available in the retrieved conversation context when this file was authored. This checklist consolidates all recoverable project requirements and must be reconciled with the original text if it becomes available; do not misrepresent this as a verbatim transcript.


## Checklist numbering correction (2026-12-11)
- The user explicitly confirmed the canonical checklist contains stages 0–7 and Gym is Stage 4. The prior appended Stage 8 was an incorrect renumbering and has been removed.
- Current sequence: 0 baseline; 1 architecture; 2 tasks; 3 habits/calendar; 4 Gym; 5 focus/goals/weekly planning; 6 reminders/notifications/widgets; 7 analytics plus backup/export/localization/QA/delivery.
- The full verbatim original prompts were not available in the retrieved conversation context. This corrected file retains all recoverable requirements and does not falsely label them a verbatim transcript.
- Room 2.8.5 dependency-only commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changed only the three Room dependency coordinates. DB version remains 8; no entities, DAOs, migrations, schema, app logic, manifest, or tests changed in that commit. The pre-existing migration test still requires a green emulator CI run.


## 2026-12-11 — Official checklist and CI concurrency
- Replaced `docs/CHECKLIST.md` with the user's supplied official text exactly, preserving its headings, stage numbers (including the absence of Stage 2), wording, and checkbox states. No summaries or merged stages were inserted.
- Updated workflow concurrency to group by `github.head_ref || github.ref` and `cancel-in-progress: true`. A push to the active branch should cancel an older run in the same branch group and free the runner for the newest commit.
- The available GitHub connection exposes run/job reads and reruns but no cancel-workflow-run action. Existing runs cannot be manually cancelled through this connection; the new concurrency setting will cancel superseded runs when the new workflow run is queued.
- Emulator baseline configuration was inspected: Ubuntu 24.04, API 34 Google APIs, x86_64, headless, SwiftShader, no snapshots/audio/boot animation, disabled animations, 900-second boot timeout, 45-minute job timeout. No confirmed KVM root cause is available yet; do not label it fixed without logs.
- Added `docs/AUDIT.md` with source-backed inventory and explicit confirmed-vs-hypothesis labels. This is a static source audit, not a manual QA claim.
- Next: wait for the workflow run created by this commit; inspect whether the emulator step starts and collect its logs/diagnostics if it stalls. Do not start architecture/schema refactors until the Stage 0 workflow is green.


## 2026-12-11 — Emulator acceleration diagnosis
- Prior emulator run `48739770331` remained in the instrumentation step for an extended period and was later cancelled by the branch concurrency policy. Its completed job logs were unavailable after cancellation, so no exact runtime root cause can be asserted.
- Source review of the workflow found no explicit KVM device permission setup. Added a pre-emulator step that prints CPU virtualization flags, checks `/dev/kvm`, applies the emulator-runner documented udev permission rule, and enables TCG fallback only if KVM is still unavailable.
- The previous workflow set `ANDROID_I_WANT_MY_TCG=yes` unconditionally. This is now applied conditionally only when KVM cannot be used, avoiding accidental preference for software emulation.
- This is a targeted configuration correction based on the emulator-runner's documented Linux setup. It is not marked fixed until the new run demonstrates KVM access or a successful fallback, emulator boot, and passing migration instrumentation.
