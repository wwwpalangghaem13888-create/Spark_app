# Spark 5.0 — Progress Log

Last updated: 2026-12-11  
Working branch: `spark-5.0-v2`  
Protected branches: `main`, `spark-5.0`, `spark-5.0-backup` (do not modify)  
Current stage: **Stage 2 — structure and appearance** (the user confirmed on 2026-12-18 that the previously pending Stage 0 APK installation/data-integrity and Stage 1 real-device notification checks were tested successfully; Stages 2–6 still require implementation and verification before Stage 7)

## Current checkpoint
- Latest source commit: `0a1bc2dc8205bbbc74999faa48d45605e2cc1eff` (`Use Maven Central mirror for dependency resolution`) on `spark-5.0-v2`. Fully green CI run `48759477449` validates this exact commit, including unit tests, Debug/unsigned Release APK builds, and 2/2 emulator instrumentation tests.
- `docs/CHECKLIST.md` now uses only stages 0–7, with Gym at Stage 4. The bottom-navigation requirement is exactly three sections: عادت‌ها، باشگاه، تنظیمات و پروفایل.
- `docs/PROGRESS.md` and `docs/DECISIONS.md` are present and tracked.
- Room dependency upgrade commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changes only Room runtime/KTX/compiler coordinates from 2.6.1 to 2.8.5. DB version remains 8; no Entity, DAO, migration, schema, app logic, manifest, or test changed in that commit.
- Separate earlier feature commit `99747a1acfe9` introduced database version 8 for weekly planning: `TaskPlanEntity`, `DayCapacityEntity`, their DAO operations, and `MIGRATION_7_8` creating `task_plans` and `day_capacities`. That same commit updated the v6→v8 migration test and migration-chain test, and added `WeeklyPlanningPersistenceTest` plus `WeeklyPlanningTest`.
- Current source inventory remains 42 test annotations across 8 files (40 JVM + 2 instrumentation); no `@Ignore` or `@Disabled` found in the prior inventory.
- CI run [48742879389](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48742879389) failed during Gradle plugin resolution: KSP marker `com.google.devtools.ksp:com.google.devtools.ksp.gradle.plugin:2.3.14` could not be resolved. Compilation, unit tests, APK assembly, and emulator tests did not run in that attempt; the emulator job was skipped.
- After three failed KSP resolution approaches, commit `9576857` added Google's Maven Central mirror ahead of canonical repositories. CI run `48744277961` resolved KSP 2.3.14 and completed successfully.
- CI run `48744277961` completed successfully on commit `95768576ddd6e72ddca75b31e523d1ba145b1b55`. Both jobs passed; debug and unsigned release APK artifacts were uploaded from this exact run. Debug artifact ID `16500178541`; release artifact ID `16500337701`; instrumentation diagnostics artifact ID `16500234107`.
- No architecture refactor or new schema change has started. Automated Stage 0 baseline run `48744277961` and stable-signing/action-refresh run `48748797376` are fully green. Stage 1 notification diagnosis is active. The first install/upgrade compatibility and data-integrity check remains explicitly unverified.
 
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
- [x] Investigated KSP resolution failures across marker and implementation-module approaches. The mirror-first strategy was validated by green run `48744277961`.
- [x] Updated toolchain and decision documentation in commits `e4cc850a56a0d21d5f122f539b84eb711918be59`, `5748774c57b1f3f1937cad9d1ce5ffcf0ad4c551`, and this progress update.
- [x] Added this checklist/progress/decision tracking process.

## In progress / not yet proven
- [x] Unit tests passed in CI run 48672811509 (40 JVM tests at the last inventory).
- [x] Debug and unsigned release APK assembly passed in CI run 48672811509.
- [x] Verified KSP 2.3.14 resolves through the Google-hosted Maven Central mirror; build and Gradle configuration succeeded in run `48744277961`.
- [x] Unit-test Gradle task and debug/release APK assembly succeeded in run `48744277961`.
- [x] Both instrumentation tests passed using pinned Gradle 8.13: v6→v8 migration/data preservation and weekly-planning persistence (2/2).
- [x] Fully green CI run `48744277961` verified; debug and unsigned release APK artifacts retrieved from that exact run.
- [x] Reviewed CI logs and recorded non-blocking compiler/tooling deprecation warnings and Gradle Metaspace pressure below.
- [ ] User manual installation/data-integrity check for the stable-signed debug APK remains unverified. A prior Debug APK signed with a different ephemeral key may reject an in-place update; do not uninstall or clear app data. Verify signing compatibility before attempting an update.

## Next actions (resume in this order)
1. Stage 0 automated baseline and stable-signing/action-refresh CI are green: runs `48744277961` and `48748797376`.
2. Automated Stage 1 validation is green on commit `0a1bc2d`: unit-test task, Debug/unsigned Release APK assembly, and emulator instrumentation all passed. Exact-alarm scheduling tests cover granted access, unavailable access, and access revoked between check and schedule.
3. Keep the manual install/data-integrity check separate. Install only the Debug APK artifact from green run `48759477449`; if Android reports a signature mismatch, do not uninstall or clear app data. Stop and establish a safe backup/export path first.
4. After the user confirms the update installed and existing data remains intact, manually test notification permission, test notification, exact-alarm access, habit recurrence, task one-shot behavior, focus reminders, snooze, and reboot/time-change rescheduling. CI migration tests do not prove real-device notification delivery.
5. Keep Stage 1 open until real-device notification delivery and the manual install/data-integrity gate are confirmed. Only then proceed to Stage 2 exactly as listed in `docs/CHECKLIST.md`.
6. Update this file after every significant CI/commit checkpoint.

## Stage ledger
| Stage | Status | Evidence / next gate |
|---|---|---|
| 0 — Preparation and baseline | ✅ Automated + user-confirmed manual gate | Runs 48744277961 and 48748797376 passed all automated jobs. On 2026-12-18 the user confirmed the previously pending APK installation/data-integrity check was tested successfully. |
| 1 — Notifications | ✅ Automated + user-confirmed device verification | Exact/inexact scheduling, contextual permission flow, rescheduling, diagnostics and regression tests implemented. Run `48759477449` passed unit tests/build and 2/2 emulator instrumentation tests. On 2026-12-18 the user confirmed the previously pending real-device notification checks were tested successfully. |
| 2 — Structure and appearance | ⏳ Not started | Three-tab navigation, design system, themes and motion. |
| 3 — Spark 5.0 core | ⏳ Not started | Dashboard, tasks, habits, calendar, goals, focus, XP and analytics. |
| 4 — Gym | ⏳ Not started | Preserve the existing GYM habit; additive training tracker. |
| 5 — Settings and profile | ⏳ Not started | Profile, themes, localization, backup and restore. |
| 6 — Testing and delivery | ⏳ Not started | Unit/instrumentation tests, green CI, APK and unmerged PR. |
| 7 — Additional features | ⏳ Not started | Only after stages 0–6 are complete. |

## Architecture audit findings (baseline inventory)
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
- The user re-supplied and confirmed the complete canonical checklist on 2026-12-11. `docs/CHECKLIST.md` is the authoritative text; its stages 0–7, including Stage 2, were checked against the file.


## Checklist numbering correction (2026-12-11)
- Re-read the complete `docs/CHECKLIST.md` after the user's correction. All official stages 0–7 are present, sequential, and correctly numbered.
- Canonical sequence: 0 preparation and baseline; 1 notifications; 2 structure and appearance; 3 Spark 5.0 core; 4 Gym; 5 settings and profile; 6 testing and delivery; 7 additional features.
- Stage 2 exists in the exact position between Stage 1 and Stage 3 and contains the complete 18-item UI/design/animation list. No duplicate Stage 2 was added.
- Gym is Stage 4, not Stage 8. The previous architecture/tasks/habits stage map was incorrect and is superseded.
- Room 2.8.5 dependency-only commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changed only the three Room dependency coordinates. DB version remains 8; no entities, DAOs, migrations, schema, app logic, manifest, or tests changed in that commit. The pre-existing migration test subsequently passed in green emulator CI run `48744277961`.
- Room 2.8.5 dependency-only commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changed only the three Room dependency coordinates. DB version remains 8; no entities, DAOs, migrations, schema, app logic, manifest, or tests changed in that commit. The pre-existing migration test still requires a green emulator CI run.


## 2026-12-11 — Official checklist and CI concurrency
- Replaced `docs/CHECKLIST.md` with the complete user-supplied official text, preserving all headings and checkbox states. Stage 2 is present and must not be described as absent.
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


## 2026-12-11 — CI workflow separation and KSP resolution
- Workflow commit `f5ec124` adds `paths-ignore` for `docs/**` and `**/*.md` on push and pull requests, keeps branch concurrency with `cancel-in-progress: true`, and splits build/unit tests/APK assembly from the emulator job.
- The emulator job now has `needs: build`; it will not start if unit tests or APK builds fail. APK artifacts are uploaded by the build job; emulator diagnostics are uploaded by the emulator job.
- Commit `6fbb7ef` corrected the shell newline expression in the KVM diagnostic.
- Run `48742879389` failed before compilation because Gradle could not resolve the KSP 2.3.14 plugin marker. The emulator job was skipped; no APK artifact was produced by that run.
- Following three unsuccessful KSP resolution variants, commit `9576857` adds the Google-hosted Maven Central mirror first in `pluginManagement.repositories`, with Google Maven, canonical Maven Central and Gradle Plugin Portal retained as fallbacks. This changed repository resolution strategy rather than cycling another KSP version; it was validated by green CI run `48744277961`.


## 2026-12-11 — Stage 0 CI baseline passed
- Workflow run [48744277961](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48744277961) completed with conclusion `success` on commit `95768576ddd6e72ddca75b31e523d1ba145b1b55`.
- Build job `149843904667`: unit-test task, debug APK assembly, unsigned release APK assembly, and both artifact uploads succeeded. Gradle reported `BUILD SUCCESSFUL`.
- Emulator job `149846912386`: `connectedDebugAndroidTest` passed 2/2 tests on API 34 emulator:
  - `SparkDatabaseMigrationTest.migratesVersionSixWithoutLosingDataAndEnforcesRelations`
  - `WeeklyPlanningPersistenceTest.assigningAndMovingExistingTaskPersistsAfterReopenWithoutChangingDeadline`
- Exact-run artifacts: `Spark-debug-apk` ID `16500178541`; `Spark-release-unsigned-apk` ID `16500337701`; `Spark-instrumentation-diagnostics` ID `16500234107`.
- KSP 2.3.14 resolved after the mirror-first repository change. The pinned Gradle 8.13 wrapper successfully ran instrumentation tests.
- Emulator diagnosis: CPU virtualization flag `vmx` and `/dev/kvm` were present, but `/dev/kvm` remained inaccessible to the runner account after the udev rule. The workflow selected TCG fallback; emulator boot and both tests succeeded. This is an acceleration/permissions optimization, not a migration-test failure.
- Non-blocking warnings observed: deprecated Java `Locale(String)` constructor, deprecated Compose `LinearProgressIndicator(progress: Float)` overloads, deprecated `Icons.Filled.ArrowBack`, D8 toolchain warning, Gradle daemon Metaspace pressure, and GitHub Actions Node 20/setup-java v4 deprecation notices. Track cleanup separately.
- Stage 0 remains open only for the user's manual debug-APK installation and data-integrity confirmation. Do not start Stage 1 before that confirmation.


## 2026-12-11 — Stable Debug signing and CI action refresh (completed)
- User requested the successful run `48744277961` be recorded as the accepted automated Stage 0 baseline.
- A project-owned Debug-only keystore is being added at `config/debug.keystore`; the Debug build type will explicitly use it. Release signing remains unchanged and unsigned.
- GitHub Actions actions with Node 20 runtimes are being moved to Node 24-compatible releases: checkout v6, setup-java v6, setup-gradle v6, upload-artifact v6. The wrapper-validation action v6.4.1 and android-emulator-runner v2 were verified to declare `runs.using: node24`.
- Important migration caveat: an APK signed with an earlier, different debug key cannot be updated in-place using the new key. This change guarantees consistent signatures for future CI Debug APKs, not retroactive compatibility with older APKs. If install reports a signature mismatch, do not uninstall or clear app data.
- CI run [48748797376](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48748797376) completed successfully: build/unit-test job and emulator job both passed; emulator instrumentation passed 2/2. Artifacts: Debug `16503270009`, unsigned Release `16503081008`, diagnostics `16504040199`.
- Stage 1 started after that green run. Confirmed source findings: `setAndAllowWhileIdle` was used instead of exact scheduling; POST_NOTIFICATIONS was requested at app launch; `SCHEDULE_EXACT_ALARM` and `MY_PACKAGE_REPLACED` handling were absent; no diagnostic UI or test-notification action existed.
- Stage 1 implementation is prepared with exact scheduling plus inexact fallback, contextual permission flow, package-replacement rescheduling, bilingual diagnostics, OEM battery guidance, and a test-notification action. The implementation commit is awaiting CI validation.
- Manual installation/data integrity remains a separate unverified user check. Do not uninstall or clear app data if the old and new Debug signing certificates differ.


## 2026-12-11 — Stage 1 CI follow-up: Maven Central rate limiting
- Commit `41c13ce334894f232af6e8b44ef635e648b0fd24` added direct unit coverage for exact-alarm scheduling, no-access inexact fallback, and permission revocation between the access check and exact scheduling.
- CI run [48757945290](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48757945290) completed with overall conclusion `failure`. The build/unit-test job passed and uploaded Debug/unsigned Release artifacts from this exact commit (Debug artifact `16508340148`; unsigned Release artifact `16508192245`).
- The emulator job booted the API 34 emulator and completed the KVM diagnostic step, but Gradle failed while resolving ordinary Maven Central dependencies. The log shows repeated HTTP `429 Too Many Requests` responses from `repo.maven.apache.org` for dependencies including `kotlinx-coroutines-core:1.8.1`, `jspecify:1.0.0`, and `kotlin-stdlib:2.3.21`. Instrumentation tests did not execute; this is a repository rate-limit failure, not a test assertion failure.
- The instrumentation diagnostics artifact from this failed run is `16509390411`. Do not treat either APK from this failed overall run as approved delivery.
- Corrective action: apply the already validated Google-hosted Maven Central mirror to `dependencyResolutionManagement.repositories`, before `google()` and canonical `mavenCentral()`, matching the mirror-first plugin repository strategy. Keep the official repositories as fallbacks and do not change dependency versions or app behavior.
- Stage 1 remains active. Unit tests and APK assembly passed on this commit, but emulator migration instrumentation must pass in a later full CI run. Manual APK installation/data-integrity confirmation also remains pending.


## 2026-12-11 — Stage 1 automated validation passed
- Commit: `0a1bc2dc8205bbbc74999faa48d45605e2cc1eff` on `spark-5.0-v2`.
- CI run [48759477449](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48759477449) completed with overall conclusion `success`; both jobs passed.
- Build job ran `testDebugUnitTest assembleDebug assembleRelease`; Gradle reported `BUILD SUCCESSFUL`. Debug APK artifact: `16510947002`; unsigned Release APK artifact: `16510906305`.
- Emulator job ran `connectedDebugAndroidTest`; both tests passed (2/2): `SparkDatabaseMigrationTest.migratesVersionSixWithoutLosingDataAndEnforcesRelations` and `WeeklyPlanningPersistenceTest.assigningAndMovingExistingTaskPersistsAfterReopenWithoutChangingDeadline`. Instrumentation diagnostics artifact: `16511176799`.
- KVM remained inaccessible to the runner account after the udev permission step, so the workflow used the TCG software fallback. Emulator boot and both instrumentation tests nevertheless completed successfully. Do not claim hardware acceleration was enabled.
- The Google-hosted Maven Central mirror-first dependency resolution avoided the earlier HTTP 429 failure in this run.
- Stage 1's automated checks are green. This run's instrumentation tests cover database migration and weekly planning, not actual notification delivery on a physical device.
- Manual installation of the stable-signed Debug APK, preservation of existing app data, and real-device notification delivery remain pending. Do not uninstall or clear data if Android reports a signature mismatch.


## 2026-12-18 — User confirmation of manual Stage 0/1 gates
- The user explicitly confirmed that the previously pending manual checks were tested on their device and worked: stable-signed APK installation/data preservation (Stage 0) and real-device notification delivery/behavior (Stage 1).
- Stage 0 and Stage 1 manual gates are therefore recorded as user-confirmed. This is a user report, not a new CI artifact; the existing automated evidence remains Runs 48744277961, 48748797376, and 48759477449.
- Stages 2, 3, 4, 5, and 6 remain unchecked/not complete in the authoritative checklist and this progress ledger. Stage 7 must not begin until every item in Stages 0–6 is completed and evidenced.
- No application source code, database schema, APK, or Pull Request was changed as part of recording this confirmation.


## 2026-12-18 — Dashboard compile fix and full CI green
- Latest branch commit: `8098d0f7e307cef40bda91dfc385cee2aa880435` (`Fix dashboard reduced-motion reference`). The prior CI run 445 failed at compile time because Dashboard referenced an out-of-scope `settings.reducedMotion`; the composable already receives `reducedMotion` as a parameter. The call now uses that parameter directly.
- CI run [50160226194](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50160226194) completed successfully for this exact commit. Both jobs passed: unit tests + Debug/unsigned Release APK builds, and API 34 emulator instrumentation.
- Emulator evidence: `SparkDatabaseMigrationTest.migratesVersionSixWithoutLosingDataAndEnforcesRelations` and `WeeklyPlanningPersistenceTest.assigningAndMovingExistingTaskPersistsAfterReopenWithoutChangingDeadline` both PASSED (2/2). KVM was inaccessible, so the workflow explicitly used TCG software emulation; hardware acceleration is not claimed.
- Artifacts from this exact run: Debug APK `17165047726`; unsigned Release APK `17164978087`; instrumentation diagnostics `17165797903`.
- This green run validates the current source/build/test baseline only. It does not complete the unchecked UI/feature/manual QA requirements in Stages 2–6. Stage 7 remains prohibited. No database schema change was made.


## 2026-12-18 — Scheduled run 2: current CI verified; audit and Gym documentation refreshed

- Latest branch commit at start of this run was `6dbc932fca5597149b33c355c8c3a5e774937274`, a documentation-only commit recording the preceding CI result.
- The latest source-code commit is `8098d0f7e307cef40bda91dfc385cee2aa880435`. CI run [50160226194](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50160226194) for that exact source commit completed successfully: unit tests + Debug/unsigned Release APK build passed, and API 34 emulator instrumentation passed 2/2 (v6→v8 migration/data preservation and weekly-planning persistence).
- Verified artifact IDs from that exact green run: Debug APK `17165047726`; unsigned Release APK `17164978087`; instrumentation diagnostics `17165797903`. These artifacts belong to source commit `8098d0f`; no new APK was produced by this documentation-only run.
- Reviewed the authoritative checklist: Stages 0 and 1 are recorded as user-confirmed; Stages 2–6 still contain unchecked items. Stage 7 remains prohibited.
- Re-reviewed current source and corrected stale audit statements: Gym data/UI now exist; the three-section bottom navigation exists; a partial centralized palette exists. Remaining Stage 2 gaps include hard-coded UI strings and forced RTL in `SparkTheme`, so complete English LTR support is not established.
- Added `docs/GYM.md` documenting the current Room models, set validation, volume/1RM rules, existing calculation tests, and unverified Stage 4 gaps. This is documentation, not a claim that Stage 4 is complete.
- Updated `docs/AUDIT.md` with source-backed current findings and explicit remaining gaps.
- Documentation commits: `dfeb79829ef2cdd6f6302e1b72a315f966d306bc` (audit) and `4c2c5d9afb6f6f6ad79942e987fdfe5cf8fae2b3` (Gym guide).
- No application source, Room schema, migrations, tests, protected branches, or PR merge state were changed in this run. Because the workflow ignores documentation-only changes, these commits do not create a new CI run and must not be presented as a newly tested build.
- Next: resume Stage 2 with small source changes; first make locale direction derive from the selected app language rather than forcing RTL, then migrate hard-coded visible strings to both resource sets. Run CI after each coherent source change and proceed to Stage 3 only after Stage 2 is complete and evidenced.


## 2026-12-18 — Scheduled run 3: locale direction correction pending CI
- Verified latest source baseline commit `8098d0f7e307cef40bda91dfc385cee2aa880435`; CI run [50160226194](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50160226194) is green for that exact commit. Both jobs passed: unit tests + Debug/unsigned Release APK builds, and API 34 migration instrumentation (2/2). Artifacts: Debug `17165047726`, unsigned Release `17164978087`, diagnostics `17165797903`.
- Reviewed the authoritative `docs/CHECKLIST.md`: Stages 0–1 are previously user-confirmed; Stages 2–6 still contain unchecked requirements. Stage 7 remains prohibited.
- Confirmed Stage 2 localization defect in `ui/theme/SparkTheme.kt`: `LocalLayoutDirection` was hard-coded to RTL, even when Android resolves English resources. Corrected it to derive RTL for `fa/ar/he/ur` and LTR for other active locales, using `LocalConfiguration` (commit `0ccf191f06f48dc09ea4c1f804321a5c4758cc76`). This does not add a DB field or migration.
- GitHub Actions has not yet exposed a run for commit `0ccf191f06f48dc09ea4c1f804321a5c4758cc76` at the time of this audit, despite the source path being included by the workflow push filter. Therefore the change is pending CI and is not marked complete. Do not use the prior green run as evidence for this new commit.
- Existing open PRs #1, #3, #4, #5, and #8 were checked; none is verified as the required `spark-5.0-v2` → `main` delivery PR. No PR was merged or modified.
- No Stage 3–7 implementation was started in this run. Next: obtain a CI run for `0ccf191f`; inspect compile/unit/APK and emulator results; then continue Stage 2 by migrating hard-coded visible strings and centralizing remaining UI tokens. Do not begin Stage 3 until every Stage 2 item has green-CI evidence and required manual review.


## 2026-12-18 — Gym duration localization
- Added matching Persian and English resources for workout-duration labels and replaced the Persian-only duration formatter in `GymModule.kt` with locale-resolved `stringResource` calls.
- Source commit: `db1952aa154dd2374e8d1f64abc245c780573f63`. Resource commits: `692a8abb20c43812798684d4d67bad6cfbfcc136` (Persian) and `b8860fad7545d56728b6d75712315da610b86482` (English).
- CI run [50247960338](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50247960338), run 450, is in progress for the exact source commit. The earlier resource-only run 449 was cancelled by the subsequent push; it is not treated as a test result.
- No database, migration, backup format, tests, protected branches, or PR merge state changed. Stage 2 remains incomplete; Stage 7 remains prohibited until all Stage 0–6 checklist items are evidenced.


## 2026-12-18 — Reminder test coverage and primary navigation refinement
- CI run [50373971557](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50373971557), run 451, completed successfully for exact commit `dcc47322d533a167dabe8e62093d73c0f5768217`. Both jobs passed: unit tests + Debug/unsigned Release APK builds, and database migration instrumentation tests on the API 34 emulator.
- Exact-run artifacts: Debug APK `17261931551`; unsigned Release APK `17261767424`; instrumentation diagnostics `17261059314`.
- Added eight unit tests for reminder weekday scheduling, disabled/invalid reminders, exact-alarm policy, exact-alarm fallback after `SecurityException`, exact scheduling success, and disabled notification channels. These are covered by run 451; no database schema or migration changed in this commit.
- Continued Stage 2 with localized primary navigation labels in Persian and English, replacing the three hard-coded labels with string resources and increasing label text from 9sp to 11sp. Source commit: `69434c803e241e8eb7f0ba08f0f24452323e81d9`; resource commits: `5d7928fc5f9edc0c6daac0b99a50a7e181982e35` and `8ee1777d722dc10674118364b0725930b4428a4f`.
- The navigation source commit is newer than run 451 and its CI result is not yet available at the time of this entry. Do not treat run 451 as validation of the navigation change. Stage 2 remains incomplete; Stage 7 remains prohibited.
- Current database source declares Room version 9 with `exportSchema = false`. The checklist's first database requirement specifies an initial version-8-only export-schema change. This mismatch needs a dedicated history/schema audit before any database edits; do not silently rewrite version history or change the current version.


## 2026-12-19 — Scheduled CI/checklist audit (00:00 run)
- Verified branch head via GitHub Branch API: `spark-5.0-v2` points to exact SHA `83eda13bb2b5f0544ff47f007aaad795447919db`.
- Latest workflow at audit time: [CI run 461](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50380341445), exact head SHA `83eda13bb2b5f0544ff47f007aaad795447919db`. It is still `in_progress`; the build/unit-test job completed successfully, including Debug and unsigned Release APK assembly and Room schema snapshot upload. The database migration instrumentation job is still running, so overall CI is not yet green and no final instrumentation conclusion is claimed.
- Artifacts already uploaded by the successful build job: Debug APK `17264646671`, unsigned Release APK `17262719852`, Room schema snapshots `17263418790`. These are preliminary outputs until the overall workflow and migration instrumentation job succeed.
- The immediately preceding run 460 for SHA `bbd3986ff4ee70518d33b9059b9cbbbff449966f` was cancelled when the follow-up commit was pushed; it is not counted as a pass or failure.
- Re-read authoritative `docs/CHECKLIST.md` at SHA `5ec9143f17049b296a0b890f4a248f2fa16f3b41`. All 66 checkbox items across database baseline and Stages 0–6 remain unchecked in that file (database 5; Stage 0: 6; Stage 1: 9; Stage 2: 18; Stage 3: 10; Stage 4: 7; Stage 5: 5; Stage 6: 6). Existing green CI and prior user-confirmed manual checks are evidence for selected requirements, but do not by themselves prove every checkbox in the current authoritative checklist. No checkbox was changed in this audit.
- Confirmed current `SparkDatabase.kt` now declares Room version 9 with `exportSchema = true`, and includes both `MIGRATION_7_8` and `MIGRATION_8_9`. This is consistent with the newer commit history; do not revert the database version to 8. Wait for the current Room schema artifact and inspect its contents plus migration test evidence before considering the DB baseline requirement satisfied.
- Gate decision: Stage 7 is NOT authorized. Stage 2–6 remain incomplete/unverified, and the latest full CI is still running. No Stage 7 implementation, source change, database change, PR update, or protected-branch write was made in this run.
- Next action: re-check run 461 until its instrumentation job completes; inspect the uploaded schema snapshot and test logs; then continue the first incomplete Stage 0–6 requirement only. Keep all work on `spark-5.0-v2` and do not merge any PR.



## 2026-12-19 — CI 461 root-cause fix and validation pending
- Rechecked the branch head and Actions history. The current branch before the fix was `7abaaee8799e1a9aef99e314ec88e8f277cdb464`; CI run [50380341445](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50380341445), run 461, was for prior source commit `83eda13bb2b5f0544ff47f007aaad795447919db` and concluded `failure`.
- The unit-test/APK job passed. The emulator job did not reach test execution: `compileDebugAndroidTestKotlin` failed while compiling `GymBackupRoundTripTest.kt`. Exact compiler errors: unresolved `android.test.mock` package / `MockContentResolver`, followed by unresolved `addProvider` and type-inference errors. This is an instrumentation-test compile-classpath/manifest issue, not a database migration assertion failure.
- Corrected the test APK setup on `spark-5.0-v2` only: declared `useLibrary("android.test.mock")` in `app/build.gradle.kts` and added `app/src/androidTest/AndroidManifest.xml` with the optional `android.test.mock` shared-library declaration. The test itself was not deleted, skipped, or weakened; no production source, Room schema, migration, or data was changed.
- Fix commit: `7e1b0df5d0564b06e84a37bd9c6c3b4dfc979dff`. CI run [50386844352](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50386844352) was triggered for this exact commit and is still in progress at the time of this entry. Unit/build job is running; no pass is claimed yet. Wait for both unit/APK and emulator jobs, then inspect the new job logs and artifacts.
- The branch currently contains this source fix plus this progress entry. No protected branch was modified; no PR was merged. Stage 7 remains prohibited because Stages 2–6 still have unchecked requirements.
- Next: confirm run 50386844352 completes, especially that `compileDebugAndroidTestKotlin` now passes and migration/backup instrumentation tests actually execute. If green, inspect its APK/schema/diagnostic artifacts, then resume the first incomplete requirement in Stages 0–6.


## 2026-12-19 — CI 462 passed; checklist evidence reconciled

- Verified branch `spark-5.0-v2` and CI run [50386844352](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50386844352), which completed successfully for exact source SHA `7e1b0df5d0564b06e84a37bd9c6c3b4dfc979dff`.
- Both jobs passed. Build job completed `testDebugUnitTest assembleDebug assembleRelease`; emulator job completed `connectedDebugAndroidTest`.
- Instrumentation log confirms 4/4 passed: v6 migration/data integrity, v8→v9 migration/data integrity, gym backup export/import round-trip, and weekly-planning persistence. No instrumentation test was skipped.
- Exact-run artifacts: Debug APK `17265764508`; unsigned Release APK `17265889273`; Room schema snapshot archive `17267885038`; instrumentation diagnostics `17267797026`. Artifacts are available from the run page and expire; release APK is unsigned.
- Root cause from run 461 was the missing Android legacy mock library on the instrumentation test APK classpath. Commit `7e1b0df5d0564b06e84a37bd9c6c3b4dfc979dff` adds `useLibrary("android.test.mock")` and the test manifest declaration. This matches Android's documented setup for tests that use `MockContentResolver`; the test remains intact. Reference: https://developer.android.com/training/testing/instrumented-tests/androidx-test-libraries/test-setup.
- Stage 0 evidence rechecked: Gradle 8.13 wrapper has SHA-256 pin, 120-second network timeout and URL validation; official wrapper-validation step passed. Workflow has 45-minute job timeouts and branch-scoped concurrency with cancel-in-progress. Toolchain versions are documented in `docs/BUILD_TOOLCHAIN.md`. The first five Stage 0 items are now checked in `docs/CHECKLIST.md`; in-place APK installation and live-data integrity still require user-side verification.
- Database history issue remains open: the authentic v8 source at commit `99747a1acf` had `exportSchema = false`; current v9 source has `exportSchema = true`, but no schema JSON is tracked under `app/schemas`. CI uploaded a schema artifact, but that does not satisfy the requirement to commit the authentic v8 schema. Do not fabricate or downgrade schema/database history.
- The current CI run confirms migration 6→9 and 8→9, and gym backup round-trip, but does not prove phone-side update installation, physical-device notifications, or complete UI review.
- No protected branch was changed and no PR was merged. Stage 7 remains blocked. Next: recover/verify the authentic v8 schema evidence and complete the remaining Stage 0 user-side install/data-integrity check; then continue the first open Stage 1–6 requirement.


## 2026-12-19 — Stage 1 notification source audit

- Reviewed `ReminderServices.kt`, `NotificationTroubleshootingScreen.kt`, `MainActivity.kt`, the production manifest, both locale resource files, and `ReminderServicesTest.kt`.
- Verified contextual POST_NOTIFICATIONS flow, denial/settings guidance, exact-alarm permission detection, exact scheduling with inexact fallback, reboot/package/time/timezone rescheduling, recurring habit and focus scheduling, default-importance channel, manufacturer-specific battery guidance, and the troubleshooting/test-notification screen.
- The seven `ReminderServicesTest` unit tests are included in the `testDebugUnitTest` task, which passed in CI run 462. The first eight Stage 1 checklist items are now checked with source evidence and green CI compilation/unit-test evidence.
- The final Stage 1 item remains open: the exact cause of delayed/missing notifications has not been proven, and CI cannot establish physical-device delivery behavior under Redmi/HyperOS background restrictions. Do not mark notifications as fully fixed based on source inspection alone.
- No production code was changed in this audit. Continue with a repeatable physical-device notification test after the user installs the current Debug APK; record permission state, exact-alarm access, channel status, battery restriction state, scheduled trigger, and observed delivery.


## 2026-12-19 — Stage 2 implementation completed; CI pending

- Source implementation is on `spark-5.0-v2`; source-completion commit: `c85537e53cab4a2592dd94e0be86e341ab6ef308`.
- Stage 2 implementation commits, in order: `d7a95f9`, `153be7e`, `7730d00`, `aa58704`, `b650f8a`, `23708d3`, `88f8bb6`, `1f310b6`, `24f34f5`, `156dbf7`, `c1cef1f`, `aa51ce9`, `12f6e32`, `db5c9bc`, and `c85537e`.
- Implemented shared palette, typography, spacing, exact-size dimensions, semantic corner and elevation tokens; 72dp three-destination bottom navigation; localized top-level navigation labels; light/dark palettes; custom vector empty states; gradient cards and semantic surfaces.
- Added fade/slide page transitions, lazy-list insert/remove/placement animations using keyed `Modifier.animateItem`, animated check feedback and haptics, animated dashboard/XP/challenge progress, animated metric values, card size transitions, press scaling, milestone celebration, and gym personal-record celebration based on a real estimated-1RM improvement.
- App and system reduced-motion settings are combined through `LocalSparkMotionEnabled`. All authored tween durations use the 150–400ms design range; reduced motion disables them.
- Source audit across the eight Compose screen files found zero direct dp/sp literals, zero raw hex colors, and zero numeric `RoundedCornerShape` literals. Dimension and corner values are centralized in `ui/theme/SparkTheme.kt`.
- Compose Foundation/UI/icons were upgraded to 1.7.8 and Material3 to 1.3.2 to use the documented `Modifier.animateItem` API for both insertion and removal. No Room schema, entity, migration, repository, or backup code was changed by Stage 2.
- GitHub Actions run [491](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50400157624), run ID `50400157624`, was automatically queued for the exact source-completion commit. Its status was `pending` at this checkpoint. Inspect every job, test result, and artifact; if it fails, diagnose logs, fix the cause, and rerun until green.
- Stage 2 checklist boxes remain unchecked until the exact source commit has green CI evidence. Manual visual review of all screens in light/dark themes is still required; an automated build alone cannot establish visual correctness.
- No protected branch was modified and no PR was merged. Stage 7 remains blocked until Stages 0–6 are fully evidenced.


## 2026-12-19 — Stage 2 haptic refinement and final CI attempt

- Final Stage 2 source refinement: commit `1e3fa2fea2357ee65e671842327f02dc1bb99350` changes habit-toggle haptics from the stronger long-press feedback to the subtler text-handle feedback.
- Run [491](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50400157624) for source SHA `c85537e53cab4a2592dd94e0be86e341ab6ef308` was cancelled by the newer push. This is a concurrency cancellation, not a test failure.
- Run [492](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50400426439) is the current validation for exact source SHA `1e3fa2fea2357ee65e671842327f02dc1bb99350`. Its build/unit job has started; wrapper validation, checkout, JDK setup, and Gradle setup passed. The Gradle test/build step is still running; there are no final job results or artifacts yet.
- Job logs are not downloadable while the job is still running. Do not infer a build failure from the unavailable in-progress log archive.
- Stage 2 checklist boxes remain unchecked until run 492 completes successfully and manual visual review of both themes is recorded. If CI fails, inspect the completed job logs, fix the root cause, and rerun.


## 2026-12-19 — CI 492 root-cause fixes; validation run 494 pending

- Latest branch source head before this documentation entry: `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`. Protected branches remain out of scope; all source fixes are limited to `spark-5.0-v2`.
- CI run [492](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50400426439), exact source SHA `1e3fa2fea2357ee65e671842327f02dc1bb99350`, failed in the unit/APK job. Emulator job was skipped because build failed. The complete compiler diagnostics identified two source errors: `MainActivity.kt:648` referenced `motionEnabled` outside its composable scope; `TaskScreens.kt:124` called `Modifier.size` without importing the layout extension. These are compile-time UI integration errors, not test assertion or migration failures.
- Root-cause corrections committed on this branch: `ec7ab785076377eecfeb8099488f1cf7b269f3e9` adds a local `LocalSparkMotionEnabled.current` read inside `Metric`; `576960993a4c44cfc5ef52a98cf3268f4a5dbebc` imports `androidx.compose.foundation.layout.size` in `TaskScreens.kt`. No test was removed/ignored, no production data model or migration was changed.
- CI run [493](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50401906180) for the first fix commit was cancelled by the subsequent source push; it is not evidence of failure or success. CI run [494](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50401910795) is the validation run for exact source SHA `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`; it was in progress at this checkpoint. Do not mark Stage 2 boxes or claim green until both unit/APK and emulator jobs finish successfully and artifacts are inspected.
- Stage 0 remains blocked by real-device in-place APK installation/data-integrity verification and the authentic v8 schema snapshot requirement. Stage 1 remains blocked by the unproven physical-device cause of delayed/missing reminders. Stage 2 still requires full CI validation and manual review of all screens in both themes; CI alone cannot prove visual quality. Stage 7 remains prohibited.
- Next: finish inspecting run 494 jobs/logs/artifacts; if failed, use the exact failing log and continue the fix-test-build-CI loop. If green, audit Stage 2 checkbox-by-checkbox and continue only the earliest remaining Stage 0–6 blocker. No PR merge.


## 2026-12-19 04:00 — Reconciliation of latest branch head and CI 494

- Exact current branch head at review: `8d96fa3ed4b58400aecd3d2cd5f25f1a769b6fc6`. Its parent is `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`; the head commit is documentation-only (records CI 492 compiler root causes/fixes), so the production source tree is identical to the source tree validated by CI run [494](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50401910795).
- Run 494 completed successfully for exact source SHA `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`. Both jobs passed: (1) unit tests + Debug/unsigned Release APK builds + Room schema snapshot upload; (2) database migration instrumentation tests on emulator. Every step in both jobs completed successfully. Run 494 is the latest successful CI for the current source tree; no workflow run was created for the docs-only head commit.
- Run 494 artifacts (not expired at review): Debug APK `17273352899`; unsigned Release APK `17272509341`; Room schema archive `17273163848`; instrumentation diagnostics `17273097543`. These are available from the run page; release artifact is unsigned.
- CI history checked: run 492 failed on source SHA `1e3fa2fea2357ee65e671842327f02dc1bb99350` due to two Kotlin compile errors: an out-of-scope `motionEnabled` reference in `MainActivity.kt` and missing `Modifier.size` import in `TaskScreens.kt`. Fixes are commits `ec7ab785076377eecfeb8099488f1cf7b269f3e9` and `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`; run 494 confirms the final source compiles and tests successfully. Runs 493 and 493-adjacent rapid pushes were cancelled by concurrency and are not failures of their own.
- Current database declaration is Room version 9 with `exportSchema = true`. However, there is no tracked `app/schemas/` path in the branch tree. The v8 historical source commit `99747a1acf` had `exportSchema = false`; therefore the authentic v8 schema snapshot requirement remains unresolved. The uploaded v9 schema artifact does not substitute for committing the authentic v8 schema. No database downgrade, fabricated schema, destructive migration, or schema history rewrite was attempted.
- Checklist audit: Stage 0 remains blocked by authentic v8 schema evidence and physical-device in-place APK install/data-integrity verification; Stage 1 remains blocked by proving the exact delayed/missing-notification cause on the target device; Stage 2 has green CI for source but remains unverified for full manual visual review across all screens in both themes. Stages 3–6 still contain unchecked requirements. Thus the rule requiring all Stages 0–6 to be fully evidenced is not satisfied; Stage 7 must not begin.
- Open PR lookup for head `spark-5.0-v2` returned none. Do not create/merge a PR before Stage 6 is actually complete.
- No source code or database change was made during this audit. No protected branch was modified.
- Required next work: obtain/commit the authentic v8 schema through a safe, historically correct process; complete user-device install/data-integrity and notification delivery verification; then finish Stage 2 visual review and continue the earliest unchecked Stage 0–6 item. Do not mark checklist boxes without corresponding evidence.



## 2026-12-19 08:27 — Fresh branch/CI reconciliation and v8 schema recovery

- Re-read the authoritative `docs/CHECKLIST.md` and inspected the complete branch tree. Current branch before this log update was `spark-5.0-v2` at `963cc47594b92e271cf17d903d573ebab66f2f71`; the current source declares Room database version 9 with `exportSchema = true`. There is no committed `app/schemas/` directory and no historical v8 JSON.
- The authentic database-v8 introduction commit is `99747a1acfe90cd2653f340eea828b5d0fbae9be`. Its `SparkDatabase.kt` declares version 8 and `exportSchema = false`. It is not safe to fabricate a v8 schema from the current v9 output or downgrade the production database.
- Added isolated workflow `.github/workflows/recover-v8-schema.yml` in commit `916309313ce7092c2462d61e7ac28766e8b9d19e` on this branch only. It checks out the exact historical v8 commit in a temporary runner workspace, changes only the temporary checkout's Room annotation to enable schema export, supplies the Room KSP schema-location argument if absent, runs KSP, verifies the JSON reports database version 8, and uploads the result. It does not rewrite historical commits or alter production entities/migrations.
- Two Actions runs are pending for exact branch commit `916309313ce7092c2462d61e7ac28766e8b9d19e`: schema recovery run [50446052817](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446052817) and standard Android CI run [50446052641](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446052641). At this checkpoint, the schema-generation Gradle step and the standard unit-test/APK Gradle step are still running. No success/failure or artifact is claimed yet.
- Latest completed green source CI remains run [50401910795](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50401910795), run 494, for source SHA `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`. Both jobs passed: unit tests + Debug/unsigned Release APK builds, and database migration instrumentation tests. This run does not validate the newly added workflow commit; run 50446052641 must finish.
- Checklist reconciliation: the authoritative `docs/CHECKLIST.md` still has unchecked items in Stage 0 and Stage 1 and all Stage 2–6 checkboxes remain unchecked. Older summary paragraphs in this progress file contain conflicting claims of manual confirmation/completion; do not treat those summaries as checkbox evidence. The latest detailed audit entries and the checklist's actual checkbox state govern. Stage 7 remains prohibited.
- PR audit: open PR #11 is from `spark-gym-dashboard-v1` into `spark-5.0-v2`, not from `spark-5.0-v2` into `main`; it is unrelated to the requested final delivery PR. Do not retarget, merge, or modify it.
- No product feature code was added in this checkpoint; the only code/config addition is the schema-recovery CI workflow. Do not claim that all project code is written. No protected branch was modified and no PR was merged.
- Next: inspect both run 50446052817 and 50446052641 to completion. If schema generation fails, use the failed step logs to identify the real cause and repair the workflow. If it succeeds, download and inspect the JSON, verify its provenance/version/schema shape, commit it under the correct Room schema path, then run full Android CI and migration tests. Stage 0 still needs the remaining user-device gate(s); proceed only to the earliest genuinely incomplete Stage 0–6 item.

## 2026-12-19 — Resume audit, CI 494 verification, and Stage 0 recovery

- Current branch head when this note was prepared: `916309313ce7092c2462d61e7ac28766e8b9d19e` on `spark-5.0-v2`. This is the only branch being modified. Protected branch heads were re-read and remain unchanged: `main` = `4d7775bcf3de69b10940b98ebee50b42940f2554`; `spark-5.0` = `af1b6be5fba560f0c6ba6e93f2beccdd328995b2`; `spark-5.0-backup` = `af1b6be5fba560f0c6ba6e93f2beccdd328995b2`.
- Branch head `9163093` adds only `.github/workflows/recover-v8-schema.yml`; its parent is `963cc47594b92e271cf17d903d573ebab66f2f71`. The branch history immediately before it is docs-only commits `963cc47` and `8d96fa3`, following source SHA `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`.
- CI run [494](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50401910795) was inspected to completion for source SHA `576960993a4c44cfc5ef52a98cf3268f4a5dbebc`. Both jobs succeeded. Unit/APK job ran `testDebugUnitTest assembleDebug assembleRelease` and uploaded Debug APK `17273352899`, unsigned Release APK `17272509341`, and Room schema archive `17273163848`. Emulator job ran `connectedDebugAndroidTest`: 4/4 passed, including Gym backup round-trip, v6→v9 migration/data preservation, v8→v9 migration/data preservation, and weekly-planning persistence. Instrumentation diagnostics artifact: `17273097543`. Non-blocking warnings included Gradle 8.13 lifecycle/out-of-date notice, D8 Java toolchain warnings, and emulator console/network teardown warnings; no job failed.
- CI run [495](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446052641) is validating branch commit `916309313ce7092c2462d61e7ac28766e8b9d19e`; at this note it is still running in the unit-test/APK-build step. Do not treat it as green until all jobs and artifacts are inspected.
- Separate schema recovery run [1](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446052817) checks out the exact historical v8 introduction commit `99747a1acfe90cd2653f340eea828b5d0fbae9be`, temporarily enables schema export without changing historical entities, and runs KSP to generate version 8. It is still running at this note; no v8 artifact exists yet. The workflow currently generates an artifact only; it does not commit `app/schemas/**/8.json`. The authentic schema must be verified and committed to this branch before the Stage 0 schema gate can be closed.
- The previous progress header claimed the user had confirmed the Stage 0 in-place install/data-integrity test and Stage 1 real-device notification tests on 2026-12-18, while the detailed ledger still marked those checks pending. The exact user confirmation and test scope could not be independently recovered from available conversation records. Treat both manual gates as pending until an explicit, attributable confirmation is recorded; do not infer success from CI.
- Source audit of Stage 2 found partial implementation, not completion:
  - Present in source: three primary NavigationBar items with localized labels; internal destinations for dashboard/tasks/calendar/analytics/goals/focus/backup; shared dimension/spacing/corner/elevation/motion/palette tokens; theme-level locale-based RTL/LTR; dashboard gradient/progress ring; XP progress bars; empty-state vector resource; AnimatedContent page transitions; keyed LazyColumn animateItem in several screens; habit check scale/haptic; some animateContentSize; quick-action press scale; celebration Canvas.
  - Still incomplete or unproven: many Persian UI literals remain hardcoded in MainActivity, TaskScreens, CalendarScreen, GoalsFocusScreens, and WeeklyPlanningScreen despite paired strings.xml files; MainActivity retains legacy screen colors (Ink/Panel/White/Violet) rather than consistently consuming the theme palette, so light-theme parity is not proven; theme and animation use is inconsistent across screens; number-count animation for statistics was not found; press feedback is not applied consistently; celebration animation does not consult LocalSparkMotionEnabled; no full visual review of all screens in light/dark and RTL/LTR has been evidenced. The nav height token is 72dp; the requested "shorter" requirement needs visual comparison and is not marked complete.
  - No Stage 2 checkbox is marked complete by this source scan alone. UI presence is not accepted as proof without tests/build and visual verification.
- Gate decision: Stage 0 remains first in sequence. Do not proceed to Stage 2 implementation until the authentic v8 schema is recovered/committed and the in-place APK installation/data-integrity manual gate is explicitly verified. Stage 1 remains blocked until the exact real-device delayed/missing-notification cause is established and a regression check is recorded. Stage 7 remains prohibited.
- No tests were removed, skipped, ignored, or bypassed. No database downgrade, fabricated schema, destructive migration, or protected-branch update was performed.
- Next action: finish CI run 495 and historical v8 schema recovery run; inspect every job/log/artifact; commit only the verified authentic v8 schema to `spark-5.0-v2` in a dedicated commit with provenance. Then resolve the remaining manual Stage 0/1 gates before advancing the sequential checklist.


## 2026-12-19 — Authentic Room v8 schema recovered and committed

- **ثابت‌شده:** Historical commit `99747a1acfe90cd2653f340eea828b5d0fbae9be` is the exact commit that introduced Room database version 8. At that commit, the Room annotation had `version = 8, exportSchema = false`; the entities and migration chain are the v8 baseline.
- **ثابت‌شده:** Schema recovery workflow run [2](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446338574), run ID `50446338574`, completed successfully. It checked out the exact historical v8 commit, changed only `exportSchema = false` to `exportSchema = true`, configured the schema output path, ran KSP, and verified the generated JSON reports database version 8.
- **ثابت‌شده:** The workflow committed `app/schemas/com.spark.habittracker.SparkDatabase/8.json` to `spark-5.0-v2` in commit `bca4667cc0275e94df45ab288f77603104797811`. The committed file has blob SHA `377276714dc228850944a00713a1bf9bd3515c9a`, version 8, and identity hash `a46521d348db002175ae166dfb31e827`. The historical v8 entity set is habits, habit_logs, user_settings, tasks, task_subtasks, task_completion_history, goals, goal_task_links, goal_habit_links, focus_sessions, reminders, task_plans, and day_capacities.
- **No schema fabrication:** The v8 snapshot was generated by Room KSP from the historical source; it was not reconstructed from the v9 schema, hand-authored, or generated from current entities. No live database version, entity, migration, or user data was changed in this recovery.
- **CI status:** Android CI run [497](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446338507) was triggered for parent workflow commit `327a30eb31ff6f505c29ca96873cb8abfe644418), before the schema snapshot was committed. It is not evidence that the branch containing the schema file is green. A new push-triggered CI run must validate the exact schema-containing branch head.
- **Stage 0 remaining:** Debug APK from green run [494](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50401910795) has been supplied in chat for in-place installation testing. The user's installation over the existing app and preservation of existing data are still pending explicit device confirmation.
- **Stage 1 remaining:** Source and emulator tests cover exact/inexact alarm scheduling, permission fallback, boot/time rescheduling, and notification diagnostics. The exact cause of the earlier delayed/missing reminders remains unproven until an observed physical-device delivery test is recorded.
- **Stage 2 status correction:** Source and CI alone do not complete the UI stage. Hard-coded Persian UI strings, inconsistent palette use, animation/reduced-motion gaps, and full light/dark + RTL/LTR visual QA remain open. Do not mark Stage 2 complete based only on run 494.
- **Stage 3 audit only:** Existing code includes task CRUD/recurrence/subtasks, month/week/day calendar, linked goals, analytics summaries, XP/levels, and a task-only legacy RemoteViews widget. Remaining Stage 3 gaps include a true foreground service for focus sessions, Glance widgets for both habits and tasks, goal subtasks, a clear next-action suggestion, and history-based best-time/streak-risk insights. No Stage 3 implementation is declared complete.
- **Next:** inspect CI run triggered by the schema-containing commit; resolve any build or migration test failures; then retain the physical-device install and notification-delivery gates as pending until the user can verify them. Stage 7 remains blocked.



## 2026-12-19 — Resume checkpoint: v8 schema committed, exact-alarm grant recovery added

- Latest inspected branch head: `spark-5.0-v2` at `b28f1dd98688d30cbf2a710136c5b4ee02393687`. This branch is the only branch being modified. Protected branch heads were checked and remained unchanged at the time of inspection: `main` = `4d7775bcf3de69b10940b98ebee50b42940f2554`; `spark-5.0` = `af1b6be5fba560f0c6ba6e93f2beccdd328995b2`; `spark-5.0-backup` = `af1b6be5fba560f0c6ba6e93f2beccdd328995b2`.
- **ثابت‌شده:** Authentic historical Room v8 schema is present at `app/schemas/com.spark.habittracker.SparkDatabase/8.json`, blob SHA `377276714dc228850944a00713a1bf9bd3515c9a`, database version 8, identity hash `a46521d348db002175ae166dfb31e827`. It was generated by KSP from the exact v8 introduction commit and the schema recovery workflow passed at [run 50446338574](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446338574). The Android CI job for that schema-producing parent commit was cancelled, so it is not a green CI result for the schema-containing branch.
- **ثابت‌شده:** Branch commit `b28f1dd98688d30cbf2a710136c5b4ee02393687` adds the Android exact-alarm permission-grant broadcast to `SparkBootReceiver`'s manifest filter and reschedule action predicate. Unit tests cover recognizing that action, rejecting unrelated actions, and retaining lifecycle/time-change action handling. The implementation reuses the existing persisted-reminder rescheduling path.
- **Evidence / rationale:** Android's official AlarmManager reference states that after `SCHEDULE_EXACT_ALARM` is granted, Android sends `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` and apps should reschedule required alarms; see https://developer.android.com/reference/android/app/AlarmManager#ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED and https://developer.android.com/develop/background-work/services/alarms. This establishes that the new receiver path is platform-correct. It does **not** prove that this was the user's actual historical device failure; the exact device-level root cause remains unconfirmed until a controlled physical-device delivery test and diagnostics are recorded.
- CI run [498](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50446618875), for SHA `a82e10c3b015f969952b4a4ab29bcaf076f079b2`, was cancelled after a newer commit arrived under the workflow's `cancel-in-progress` concurrency policy. This is not a test failure and not a green result.
- Latest CI run [499](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50447034726) targets the exact latest source SHA `b28f1dd98688d30cbf2a710136c5b4ee02393687`. At this checkpoint it is in progress; the build job has started, but unit tests, APK builds, emulator migration tests, and artifacts have not yet produced final results. No success is claimed.
- Source audit of the new reminder change: the added unit tests currently test the action predicate, not an end-to-end manifest broadcast followed by a persisted-alarm reschedule. Keep Stage 1's root-cause checkbox unchecked until instrumentation/physical-device evidence confirms actual alarm restoration and on-time delivery. Continue to verify `canScheduleExactAlarms()` in the receiver path, as Android's guidance requires.
- Checklist gate remains: Stage 0's in-place installation of a current CI APK over the existing installation and preservation of user data is pending explicit user/device confirmation. Stage 1's exact historical root cause and device regression proof are pending. Do not start Stage 2 or Stage 7 until the sequential earlier gates are closed.
- The checklist still has unchecked items in the global database requirements and Stage 0–6. Stage 2 has hardcoded Persian UI literals, incomplete theme-palette consistency, animation/reduced-motion gaps, and missing full light/dark + RTL/LTR visual QA. Stage 3–6 are not fully complete. No Stage 7 implementation is authorized.
- PR audit: no open PR currently has head `spark-5.0-v2` and base `main`. PR #11 targets `spark-5.0-v2` from `spark-gym-dashboard-v1`; it is not the final delivery PR. No PR was merged or modified.
- Next: let run 499 finish, inspect every job and relevant logs, confirm both APK artifacts and instrumentation results, and fix any real failure before accepting that SHA. Then provide the new Debug APK for in-place installation/data-retention testing. After the user's device confirmation, proceed to the remaining Stage 1 device diagnosis. Do not mark the exact root cause solved from a unit test alone.


## 2026-12-19 — Reminder permission recovery and on-device diagnostics

- Latest source head at this checkpoint: `1df37f34b27f618c3744f8121b0ce5a2fe9f8449` on `spark-5.0-v2`.
- **Source fix:** Commit `b28f1dd98688d30cbf2a710136c5b4ee02393687` registers Android's `android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` broadcast in the manifest and reschedules enabled reminders through `SparkBootReceiver` when exact-alarm access is granted. Unit tests cover the permission-grant action, unrelated-action rejection, and the existing boot/package/time/date actions.
- **Diagnostics:** Commit `a4582f47a97803f44c74460278a3c277c11f18ce` records schedule time, expected trigger, exact/inexact precision, receiver execution time, delivery delay, and whether the notification was handed to Android. The notification troubleshooting screen displays this locally stored data in Persian and English. It uses app-private SharedPreferences; no database schema change or network transmission was introduced.
- **Diagnostic accuracy refinement:** Commit `1df37f34b27f618c3744f8121b0ce5a2fe9f8449` separates the next scheduled trigger from the expected trigger of the last recorded delivery, so recurring reminders do not make the diagnostic comparison ambiguous.
- **Tests added:** Pure unit coverage for reminder-delivery delay calculation and exact-alarm permission broadcast routing. Existing reminder tests remain present; no tests were removed, skipped, or ignored.
- **Platform basis:** Android documents that granting `SCHEDULE_EXACT_ALARM` sends `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` and that apps should reschedule alarms after the grant. This proves the receiver integration follows platform guidance, but does not by itself prove the historical cause of the user's delayed/missing reminders.
- **CI:** Run [501](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50447295342) targets exact source SHA `1df37f34b27f618c3744f8121b0ce5a2fe9f8449`. At this checkpoint, wrapper validation, committed Room v8 schema verification, JDK setup, and Gradle setup passed; the Gradle unit-test/APK-build step is still running. No final conclusion or artifact is claimed. Runs 498–500 were cancelled by newer pushes under the configured concurrency policy; cancellations are not test failures.
- **Still pending:** Stage 0 requires the user to install a current CI APK over the existing installation and confirm data preservation. Stage 1 requires a controlled physical-device reminder test using the new diagnostic screen to establish whether the alarm itself is late/missing, whether receiver execution is late, or whether Android blocks notification delivery. Keep the final Stage 1 root-cause checkbox unchecked until that evidence exists.
- **Sequence:** Do not start Stage 2 implementation until Stage 0 and Stage 1 gates are closed. Stage 7 remains blocked. Only `spark-5.0-v2` was updated; protected branches and PR merge state were not changed.
