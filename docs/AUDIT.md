# Spark 5.0 — Baseline audit

Audit target: `spark-5.0-v2` at commit `b831c623cd9f82c9df494d5309a0d442006ef993` (before the documentation/concurrency update in this commit).
Audit method: source-file and manifest inspection through the GitHub repository. This is a source inventory, not a claim that the app has passed runtime QA. Items are classified as **ثابت‌شده** only where directly visible in source or test code; otherwise they remain **فرضیه** or **نیازمند اجرای تست**.

## 1. Application structure

- **ثابت‌شده:** Single Android application module `:app`, package `com.spark.habittracker`; Kotlin, Jetpack Compose, Room, coroutines/Flow.
- **ثابت‌شده:** Application composition is in `MainActivity.kt` and `SparkAppContainer.kt`; Room database factory is in `SparkDatabaseFactory.kt`.
- **ثابت‌شده:** Typed destination identifiers exist in `SparkNavigation.kt`, but the file itself describes incremental migration and is not a full Navigation Compose back stack.
- **ثابت‌شده:** Task list has a ViewModel slice in `SparkViewModel.kt`; the rest of the feature state is not uniformly ViewModel-owned.
- **ثابت‌شده:** Main feature files are large, vertical-slice boundaries are incomplete, and several screens still coordinate persistence directly.
- **ثابت‌شده:** Existing modules/files include tasks (`TaskManagement.kt`, `TaskScreens.kt`), habits and app root (`MainActivity.kt`), calendar (`CalendarScreen.kt`), productivity systems (`ProductivitySystems.kt`, `GoalsFocusScreens.kt`), weekly planning (`WeeklyPlanning.kt`, `WeeklyPlanningScreen.kt`), reminders (`ReminderServices.kt`), backup (`SparkBackupManager.kt`, `BackupScreen.kt`), widgets (`SparkWidget.kt`), and repositories (`SparkRepositories.kt`).

## 2. Current feature inventory

| Area | Source-backed current state | Gaps / evidence still required |
|---|---|---|
| Habits | Habit and completion-log entities/DAO; scheduled days, reminder time, enabled state; habit repository and reminder calculation exist. | Verify all schedule, archive/restore, calendar, streak, heatmap, and accessibility behaviors in UI/tests. |
| Tasks | Task entity/DAO, task management logic and screens; completion history and subtasks are represented in Room. | Verify complete CRUD, recurrence, filters/search, archive/restore, due-time behavior, and UI navigation. |
| Calendar | Calendar screen source exists. | Verify all requested month/week/day views, Persian calendar, Saturday-first layout, and combined agenda. |
| Goals | Goal and task/habit link entities exist in productivity systems. | Verify editing, milestones, persistence-derived progress, and screen behavior. |
| Focus | Focus session entity and focus screen/system code exist. | Verify lifecycle/process recovery, foreground service, lock-screen behavior, and notification completion. |
| Weekly planning | `TaskPlanEntity`, `DayCapacityEntity`, DAO and screen exist. | Verify UI edge cases and migration instrumentation on emulator. |
| Reminders | AlarmManager scheduling, NotificationChannel creation, reminder receiver, and reboot/time/timezone receiver exist. | Current source uses `setAndAllowWhileIdle`, not `setExactAndAllowWhileIdle`; exact-alarm permission flow and diagnostic screen are not evidenced. Receiver filter currently lists BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, DATE_CHANGED; MY_PACKAGE_REPLACED is not listed. Verify next-occurrence behavior and OEM delivery. |
| Widgets | AppWidgetProvider and quick-action receiver exist; legacy RemoteViews widget is present. | Requested Glance widgets are not yet evidenced; verify refresh cadence and quick completion. |
| Backup | Versioned JSON format (format version 1), import validation, Room transaction and merge-only strategy are documented in source. | Verify complete coverage of every newer feature, corrupted-file handling, and round-trip tests. |
| Localization / themes | RTL support is enabled in manifest; settings entity stores theme/accent/reduced-motion fields. | Full English LTR, design-system centralization, both themes, reduced motion and accessibility require UI audit. |
| Gym | No dedicated Gym module/session/set entities found in current source inventory. | Stage 4 implementation not started. Existing habit named GYM must be preserved. |

## 3. Database inventory

- **ثابت‌شده:** `SparkDatabase` declares database version **8** and `VERSION = 8`.
- **ثابت‌شده:** `exportSchema = false` at this audit baseline. The official checklist requires the first database-related change to be only `exportSchema = true` while keeping version 8, then committing the generated v8 schema.
- **ثابت‌شده:** Registered forward migration chain includes 1→2, 2→3, 3→4, 4→5, 5→6, 6→7, and 7→8.
- **ثابت‌شده:** Current entities include habits, habit logs, user settings, tasks, subtasks, task completion history, goals, goal-task links, goal-habit links, focus sessions, reminders, task plans, and day capacities.
- **ثابت‌شده:** Weekly planning introduced `TaskPlanEntity`, `DayCapacityEntity`, their DAO operations and `MIGRATION_7_8` in commit `99747a1acfe9`; that commit also updated the v6→v8 migration test and added weekly-planning tests.
- **ثابت‌شده:** Room 2.8.5 dependency upgrade commit `abec89f40d2cc2fb2995b4855dfb0b9bdc1ad4f2` changed only the runtime/KTX/compiler dependency versions. It did not change database version, entities, DAOs, migrations, schema, app logic, manifest or tests.
- **ثابت‌شده:** `SparkDatabaseMigrationTest` builds an on-disk v6 database and exercises the production migration path to v8, checking preserved data/relations. A green emulator CI run is still required as execution evidence.
- **ثابت‌شده:** No destructive migration fallback was found in the prior source scan. Continue checking every database-related diff.

## 4. Tests and CI inventory

- Source inventory previously recorded **42 `@Test` annotations across 8 test files**: 40 JVM tests and 2 instrumentation tests. This is a source count, not a pass result.
- No `@Ignore` or `@Disabled` annotations were found in that inventory.
- Unit-test and debug/release APK assembly passed in an earlier CI attempt, but that attempt failed before migration instrumentation could complete. It is not a green run.
- The instrumentation script now invokes `./gradlew`, ensuring the repository-pinned wrapper is used rather than the runner's system Gradle.
- Current emulator workflow uses Ubuntu 24.04, API 34 Google APIs, x86_64, Pixel 6 profile, headless mode, SwiftShader, no snapshots/audio/boot animation, and `disable-animations: true`. The emulator job has a 900-second boot timeout and the overall job has a 45-minute timeout.
- **ثابت‌شده:** The previous workflow did not explicitly grant the runner user access to `/dev/kvm` before invoking the emulator runner. The emulator-runner project's Linux guidance documents a udev rule to make KVM accessible. Source: https://github.com/ReactiveCircus/android-emulator-runner#running-hardware-accelerated-emulators-on-linux-runners.
- **اصلاح اعمال‌شده:** A pre-emulator step now reports CPU virtualization flags and `/dev/kvm` permissions, applies the documented udev rule when the device exists, and selects the TCG compatibility environment only if KVM remains unavailable. This prevents silently running a slow software fallback when KVM could have been enabled.
- **فرضیه:** KVM permission/acceleration is a plausible contributor to the earlier long emulator startup, but the prior run was cancelled before its emulator step produced accessible completed logs. Therefore it is not yet a proven root cause. Verify the new step's output and the emulator boot/test result in the new CI run.

## 5. Confirmed defects / hypotheses

| Classification | Finding | Evidence / next verification |
|---|---|---|
| ثابت‌شده | Reminder scheduling does not currently request exact delivery in the inspected scheduling method. | `ReminderScheduler.schedule` calls `AlarmManager.setAndAllowWhileIdle`; checklist requires `setExactAndAllowWhileIdle` plus exact-alarm permission handling. |
| ثابت‌شده | Manifest lacks `SCHEDULE_EXACT_ALARM` permission declaration and `MY_PACKAGE_REPLACED` receiver action. | Inspected `AndroidManifest.xml`; add only with tested behavior in Stage 1. |
| ثابت‌شده | Reminder troubleshooting UI is not evidenced in current inspected source inventory. | Search all settings/screens during Stage 1 before implementation. |
| ثابت‌شده | Gym-specific training session/set persistence and screen are not evidenced. | Stage 4 scope; add without replacing the existing GYM habit. |
| ثابت‌شده | Database schema export is disabled at the audit baseline. | `@Database(... version = 8, exportSchema = false)`; next DB change must only enable schema export at v8. |
| فرضیه | Delayed/missing notifications may be caused by inexact alarms, Android 13+ notification permission, exact-alarm access, Doze, or OEM battery management. | No single cause should be called fixed until permission/AlarmManager state is logged and a repeatable test demonstrates delivery. |
| فرضیه | Emulator stall may be KVM, boot/adb readiness, or test-process related. | Capture current CI step output and artifacts; do not randomly change API images or flags. |

## 6. Safe implementation order

1. Obtain a green baseline CI run with unit tests, APK builds, and v6→v8 migration instrumentation.
2. Enable `exportSchema = true` as the only database change at version 8 and commit the generated schema. Do not change any Entity, DAO, migration, or version during this step.
3. Complete Stage 1 notification diagnosis and repair with permission-aware tests.
4. Implement the three-section bottom navigation and central UI theme system without removing existing destinations.
5. Implement Stage 3 existing Spark functionality and verify each area.
6. Implement Stage 4 Gym additively, with any new schema beginning at version 9 and migration/tests in the same commit.
7. Complete Stage 5 settings/profile/backup, Stage 6 QA/delivery, and only then Stage 7 optional additions.

## 7. Audit limitations

- This document records source-backed findings from the files inspected and prior test inventory. It is not a complete manual UI audit and does not claim that every existing screen or interaction has been exercised.
- All suspected causes remain hypotheses until reproduced with logs/tests.
- No release APK is approved until a fully green GitHub Actions run and artifacts from that exact run are verified, followed by user installation and data-integrity confirmation.


## 8. CI workflow updates (2026-12-11)

- **اصلاح اعمال‌شده:** Push و Pull Requestهایی که فقط `docs/**` یا فایل‌های Markdown را تغییر می‌دهند، با `paths-ignore` از اجرای CI مستثنا شده‌اند.
- **اصلاح اعمال‌شده:** تست‌های واحد و ساخت APK در job با نام `build` اجرا می‌شوند. تست مهاجرت Emulator در job جداگانه با `needs: build` قرار دارد؛ بنابراین در صورت شکست job ساخت، job شبیه‌ساز شروع نمی‌شود.
- **اصلاح اعمال‌شده:** concurrency همچنان بر اساس شاخه گروه‌بندی می‌شود و `cancel-in-progress: true` دارد.
- **ثابت‌شده:** Run `48742879389` قبل از کامپایل به‌علت resolve نشدن marker پلاگین KSP نسخه 2.3.14 شکست خورد؛ job ساخت، Unit Test، APK و Emulator در آن اجرا نشدند.
- **تغییر روش در انتظار اعتبارسنجی:** پس از سه تلاش ناموفق برای resolve کردن KSP، مخزن mirror میزبانی‌شده‌ی Maven Central در ابتدای `pluginManagement.repositories` اضافه شد و Maven Central اصلی و Gradle Plugin Portal به‌عنوان fallback حفظ شدند. تغییر در commit `9576857` است.
- **وضعیت زمان ثبت این یادداشت:** CI run `48744277961` در حال اجرای job ساخت بود. تا تکمیل همان run، موفقیت resolve شدن KSP، کامپایل، تست‌ها یا تولید APK تأییدشده محسوب نمی‌شود.


## 9. CI baseline and action-runtime refresh (2026-12-11)

- **ثابت‌شده:** Run [48744277961](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48744277961) completed successfully. The build job passed the Gradle unit-test task and assembled Debug plus unsigned Release APKs. The API 34 emulator job passed both instrumentation tests, including the v6→v8 migration/data-preservation test.
- **اصلاح در commit جاری:** Debug build signing is pinned to the repository-owned `config/debug.keystore`; Release signing is not changed.
- **اصلاح در commit جاری:** workflow actions are upgraded to Node 24-compatible versions: checkout v6, setup-java v6, setup-gradle v6, upload-artifact v6. Metadata for wrapper-validation v6.4.1 and android-emulator-runner v2 also declares Node 24.
- **محدودیت مهم:** this key stabilizes signatures only for APKs built after the change. It cannot match an older APK signed with a different local or ephemeral CI debug key. A signature mismatch must not be handled by uninstalling or clearing app data.
- **نیازمند تأیید:** the new commit's CI must be fully green before its APK is treated as current. User-side installation and data-integrity validation are not established by CI.


## 10. Stage 1 notification source audit (2026-12-11)

- **ثابت‌شده:** Before the Stage 1 change, `ReminderScheduler.schedule` used `AlarmManager.setAndAllowWhileIdle`, which does not request exact delivery.
- **ثابت‌شده:** `MainActivity.onCreate` requested `POST_NOTIFICATIONS` immediately at launch without a contextual explanation or denial guidance.
- **ثابت‌شده:** The manifest declared `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`, but did not declare `SCHEDULE_EXACT_ALARM`; the boot/time receiver did not listen for `MY_PACKAGE_REPLACED`.
- **ثابت‌شده:** Existing receiver logic already calculated the next selected habit occurrence after delivery and re-scheduled active focus sessions. One-shot task reminders were disabled after delivery. These paths are preserved.
- **ثابت‌شده:** No dedicated notification troubleshooting screen or test-notification action was present in the inspected UI.
- **اصلاح در پیاده‌سازی Stage 1:** Add exact alarm permission detection and `setExactAndAllowWhileIdle`, retain an inexact fallback if access is absent/revoked, request POST_NOTIFICATIONS contextually, handle denied permission, add package-replacement rescheduling, and provide bilingual diagnostics/test notification plus Xiaomi/Redmi/POCO, Samsung, and Huawei/Honor battery guidance.
- **نیازمند تأیید:** Unit tests and the full CI run must pass before these changes are treated as fixed. OEM-specific battery controls vary by OS version and cannot be guaranteed from Android APIs alone.
- **CI baseline:** Run [48748797376](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48748797376) passed build/unit-test and emulator jobs; both instrumentation tests passed (2/2). Debug artifact `16503270009` and unsigned Release artifact `16503081008` belong to this exact run.

## 11. Stage 1 CI evidence update — dependency resolution failure (2026-12-11)

- **ثابت‌شده:** On commit `41c13ce334894f232af6e8b44ef635e648b0fd24`, the build/unit-test job passed and both Debug and unsigned Release APK artifacts were uploaded.
- **ثابت‌شده:** The API 34 emulator job reached the instrumentation Gradle task after the emulator/KVM setup. Gradle then failed during dependency resolution before test execution.
- **ثابت‌شده:** The job log contains HTTP `429 Too Many Requests` responses from canonical Maven Central (`repo.maven.apache.org`) for multiple transitive artifacts, including Kotlin coroutines, JSpecify, and Kotlin stdlib. This is an external repository rate-limit failure; it is not evidence of an application test failure.
- **اصلاح اعمال‌شده در تنظیمات Gradle:** Add the same Google-hosted Maven Central mirror already used successfully for plugin resolution as the first dependency repository, retaining Google Maven and canonical Maven Central as fallbacks. No dependency versions or application code are changed by this correction.
- **نیازمند اجرای مجدد:** A later fully green CI run must demonstrate successful dependency resolution and passing emulator migration instrumentation. Run `48757945290` is failed overall and its APK artifacts are not approved delivery artifacts.


## 12. Stage 1 automated CI validation — green (2026-12-11)

- **ثابت‌شده:** Run [48759477449](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/48759477449) completed successfully on commit `0a1bc2dc8205bbbc74999faa48d45605e2cc1eff`. The build job ran `testDebugUnitTest assembleDebug assembleRelease` and reported `BUILD SUCCESSFUL`.
- **ثابت‌شده:** The emulator job ran `connectedDebugAndroidTest`; both existing instrumentation tests passed (2/2): v6→v8 migration/data preservation and weekly-planning persistence. These tests do not exercise physical-device notification delivery.
- **ثابت‌شده:** Exact-alarm unit coverage now includes granted access, unavailable access, and SecurityException after the permission check, verifying fallback to inexact scheduling.
- **ثابت‌شده:** The dependency-resolution mirror-first correction passed in this run; the earlier HTTP 429 failure was not repeated.
- **محدودیت محیط CI:** `/dev/kvm` remained inaccessible to the runner account after the udev rule. The workflow explicitly selected TCG software emulation. Emulator boot and instrumentation completed; hardware acceleration is not claimed.
- **Artifacts from this exact green run:** Debug APK `16510947002`; unsigned Release APK `16510906305`; instrumentation diagnostics `16511176799`.
- **نیازمند تأیید کاربر:** in-place Debug APK installation and existing-data integrity, followed by physical-device notification tests. No CI result proves OEM background delivery behavior.


## 13. بازبینی مجدد منبع پس از پیاده‌سازی باشگاه و اصلاح داشبورد (2026-12-18)

- **ثابت‌شده:** آخرین commit شاخه `spark-5.0-v2` در زمان بازبینی `6dbc932fca5597149b33c355c8c3a5e774937274` صرفاً مستندات پیشرفت را تغییر داده است؛ آخرین تغییر کد در `8098d0f7e307cef40bda91dfc385cee2aa880435` قرار دارد.
- **ثابت‌شده:** CI run [50160226194](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50160226194) برای commit کد `8098d0f` موفق است: job ساخت/تست واحد و job تست instrumentation هر دو موفق شدند. دو تست instrumentation مهاجرت ۶→۸ و پایداری برنامه‌ریزی هفتگی پاس شدند.
- **ثابت‌شده:** ماژول باشگاه اکنون وجود دارد و مدل‌های workout، exercise، session و set در `GymData.kt` تعریف شده‌اند. این موضوع متن قدیمی بخش ۲ و ۵ این سند را که نبود ماژول باشگاه را گزارش می‌کرد، منسوخ می‌کند.
- **ثابت‌شده:** `MainActivity.kt` اکنون نوار پایین سه‌بخشی عادت‌ها، باشگاه و تنظیمات/پروفایل دارد و مسیرهای موجود از منوی داخلی قابل دسترسی‌اند.
- **ثابت‌شده:** `ui/theme/SparkTheme.kt` و `LocalSparkPalette` وجود دارند و رنگ‌های اصلی صفحه از palette خوانده می‌شوند؛ با این حال انتقال همه رنگ‌ها، ابعاد، فونت‌ها و شکل‌ها به design tokens هنوز کامل نیست.
- **ثابت‌شده:** `SparkTheme` در وضعیت فعلی `LayoutDirection.Rtl` را بدون توجه به زبان تحمیل می‌کند. بنابراین پشتیبانی کامل LTR هنوز اثبات نشده است.
- **ثابت‌شده:** شمارش منبعی فعلی فایل‌های strings.xml فارسی و انگلیسی هر کدام ۸۸ رشته دارد؛ این شمارش به‌تنهایی اثبات نمی‌کند تمام متن‌های hard-coded منتقل شده‌اند. در `MainActivity.kt` هنوز متن‌های مستقیم فارسی دیده می‌شود.
- **نیازمند تکمیل:** موارد مرحله ۲ شامل حذف متن‌های hard-coded، کامل‌کردن LTR، assets حالت خالی، انیمیشن‌های فهرست/تب/XP و آزمون دو تم باید جداگانه بررسی شوند.
- **نیازمند تکمیل:** مراحل ۳ تا ۶ همچنان باز هستند. وجود یک کامپوننت یا مدل داده به‌تنهایی تکمیل قابلیت، QA، یا پوشش backup/restore را ثابت نمی‌کند.
- **قانون مرحله ۷:** هیچ پیاده‌سازی مرحله ۷ در این بازبینی انجام نشده است؛ gate مراحل ۰ تا ۶ همچنان برقرار است.


## 14. CI 462 verification and current database/schema state (2026-12-19)

- **ثابت‌شده:** CI run [50386844352](https://github.com/wwwpalangghaem13888-create/Spark_app/actions/runs/50386844352) completed successfully for source commit `7e1b0df5d0564b06e84a37bd9c6c3b4dfc979dff` on `spark-5.0-v2`. Both jobs passed: unit tests + Debug/unsigned Release APK assembly, and API 34 emulator instrumentation.
- **ثابت‌شده:** The instrumentation log confirms all four tests passed (4/4): `GymBackupRoundTripTest.exportAndImportPreserveWorkoutExerciseSessionAndSetData`, `SparkDatabaseMigrationTest.migratesVersionSixWithoutLosingDataAndEnforcesRelations`, `SparkDatabaseMigrationTest.migratesVersionEightToNineAndPreservesExistingData`, and `WeeklyPlanningPersistenceTest.assigningAndMovingExistingTaskPersistsAfterReopenWithoutChangingDeadline`. The Gradle task `connectedDebugAndroidTest` ran; tests were not skipped.
- **ثابت‌شده:** The v6 migration test opens the production migration chain and asserts the resulting Room version is 9 while checking retained data and foreign-key integrity. The dedicated v8→v9 test also passed. The backup round-trip test verified workout, exercise, session, and set records.
- **ثابت‌شده:** Exact-run artifacts were uploaded: Debug APK ID `17265764508`; unsigned Release APK ID `17265889273`; Room schema artifact ID `17267885038`; instrumentation diagnostics ID `17267797026`. These artifacts are attached to run 462 and have finite retention periods. The release APK is unsigned.
- **ثابت‌شده:** Current `SparkDatabase.kt` declares Room version 9 and `exportSchema = true`. Gradle KSP schema output is configured at `app/schemas`.
- **مغایرت باز:** The historical v8 database source at commit `99747a1acf` declared version 8 with `exportSchema = false`. The current Git tree contains no tracked `app/schemas/**` files, and Git history has no commits for that path. The CI schema artifact is not a committed schema file. Therefore the checklist requirement to make the first DB change only enable schema export at v8 and commit the v8 schema is **not proven complete**. Do not fabricate a schema or downgrade the live database. Recover/verify the authentic v8 schema from historical build evidence before closing this requirement.
- **Correction to earlier inventory:** The older sections above are a dated baseline. Current source has Gym entities and UI, and Room is version 9; the current facts in this section supersede stale statements that the Gym module was absent or the database remained at version 8.
- **محدودیت QA:** CI proves emulator migration/backup behavior, not installation over the user's existing phone app, preservation of the user's live database, physical-device notification delivery, or visual QA across devices/locales/themes. Those remain separate acceptance checks.
- **تصمیم:** Keep Stage 7 blocked. Continue only with the earliest open requirement in Stages 0–6; do not modify protected branches or merge a PR.


## 15. Stage 1 notification implementation review (2026-12-19)

- **ثابت‌شده در منبع:** Android 13+ notification permission is requested only after the user creates/configures a reminder, not immediately at app launch. The flow provides rationale and a route to app notification settings after denial or when notifications are disabled.
- **ثابت‌شده در منبع:** Android 12+ exact-alarm access is checked with `canScheduleExactAlarms()`; reminders use `setExactAndAllowWhileIdle()` when allowed and fall back to `setAndAllowWhileIdle()` if access is unavailable or revoked (including `SecurityException`).
- **ثابت‌شده در منبع:** The manifest declares `SCHEDULE_EXACT_ALARM`, `POST_NOTIFICATIONS`, and `RECEIVE_BOOT_COMPLETED`. `SparkBootReceiver` handles BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED, and DATE_CHANGED, then re-schedules enabled reminders.
- **ثابت‌شده در منبع:** Habit reminders calculate and schedule the next selected weekday after delivery; active focus reminders are rescheduled to their remaining duration; one-shot task reminders are disabled after delivery.
- **ثابت‌شده در منبع:** Reminder channel uses `IMPORTANCE_DEFAULT`. The troubleshooting screen displays notification permission, channel, exact-alarm and battery status; offers settings shortcuts and a test notification; and selects Xiaomi/Redmi/POCO, Samsung, Huawei/Honor, or generic battery guidance.
- **ثابت‌شده با CI:** `ReminderServicesTest` contains seven unit tests for weekday calculation, disabled/invalid reminders, exact-alarm policy, SecurityException fallback, exact scheduling success, and disabled notification channels. CI run 462 passed the unit-test task and assembled the app.
- **نیازمند تأیید روی دستگاه واقعی:** CI does not prove physical delivery under Doze/OEM battery management. The exact reason for the user's earlier delayed/missing notifications is not yet established, and no repeatable Redmi/HyperOS delivery test has been recorded. Keep the final Stage 1 cause-and-fix item open until a physical-device test with recorded permission/channel/exact-alarm state and observed delivery timing is completed.
