# Spark 5.0 — Progress Log

Last updated: 2026-12-11  
Working branch: `spark-5.0-v2`  
Protected branches: `main`, `spark-5.0`, `spark-5.0-backup` (do not modify)  
Current stage: **Stage 0 — CI/toolchain/database safety** (Gym is Stage 4; implementation is not started)

## Current checkpoint
- Current branch head before this architecture audit commit: `18b2fb96d8114a1a730d92e7b0ca4a5fdb6c4bbc`.
- CI run [48739770331](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48739770331) is still running against the older `4e730e54` head, which still contains the KSP 2.3.15 direct-module override; its result cannot validate the new 2.3.14 configuration.
- CI run [48740061316](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48740061316) is queued for the newer `18b2fb96` head using standard KSP 2.3.14 marker resolution. This is the first run relevant to the latest KSP change.
- Architecture audit completed at source-map level. `docs/ARCHITECTURE.md` now records the one-module structure, current data/presentation boundaries, direct DAO leaks, test inventory, and safe refactor order. Stage 1 remains in progress; no architecture code refactor has been started before Stage 0 is green.
- Current source test inventory rechecked: 42 `@Test` annotations across 8 files (40 JVM + 2 instrumentation); no `@Ignore` or `@Disabled` found.
- CI run [48739721643](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48739721643) completed with **failure** on commit `99d7022777568e664349ba37c5af05d50f1b52ba`.
- The instrumentation script fix worked: CI downloaded and used the repository-pinned Gradle 8.13 wrapper, so the prior Gradle 9.9.3 / AGP internal-API failure is resolved.
- The run then failed during root build configuration because Gradle could not resolve KSP 2.3.15's direct implementation module. Unit tests, APK builds, and emulator instrumentation were skipped in this run.
- Corrective change: removed the custom KSP `useModule` mapping and pinned KSP to published stable 2.3.14 using standard plugin marker resolution. Code commits: `dc91c3cf5c326d441931f5add61c41d4fbf5547c` and `d6403cb524df6019864aed1d4f06d093924878fc`; toolchain documentation commit: `aa7e44035f6a510a49c56bc162921d97601d0dba`.
- New KSP pin is provisional until CI confirms plugin resolution and compilation.
- No artifact from run 48739721643 exists. No APK is currently accepted for distribution.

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
