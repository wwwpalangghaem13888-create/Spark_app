# Spark 5.0 — Golden Checklist (Stages 0–7)

> **Status and provenance:** This is the operational source of truth for work on `spark-5.0-v2`. It consolidates every requirement recoverable from the current project state, the user's explicit instructions in this conversation, the repository's existing feature inventory, and the known amendments. The original verbatim stage-by-stage prompt text was not fully recoverable from the accessible conversation archive during this audit. This file therefore preserves all recoverable requirements without claiming to be a verbatim transcript. The user has explicitly confirmed the canonical numbering: stages 0–7 only, with Gym at Stage 4. No Stage 8 exists. If the original prompt text is recovered later, reconcile every clause verbatim without weakening any requirement.

## Global rules (apply to every stage)

### Branch and Git safety
- [ ] All work happens only on `spark-5.0-v2`.
- [ ] Never modify `main`, `spark-5.0`, or `spark-5.0-backup`.
- [ ] Keep the original branches and backup branch intact.
- [ ] Never merge a Pull Request. The final PR target is `main`; create/update it only after the work is ready, and leave it open/unmerged.
- [ ] Use separate commits for logically independent upgrades and changes. Important decisions must be recorded in `docs/DECISIONS.md`.
- [ ] Before any Git tree/commit operation, fetch the current branch head and tree. Never use a stale base tree.
- [ ] Do not overwrite or discard unrelated work.

### Data and feature safety
- [ ] Never delete, disable, skip, or annotate any existing test with `@Ignore` to obtain a green build.
- [ ] Never use `fallbackToDestructiveMigration`, destructive database fallback, database clearing, or any mechanism that can erase user data during upgrades/restores.
- [ ] Never remove an existing app capability as a shortcut.
- [ ] Preserve backward compatibility and user data. Database changes require a safe migration and migration test in the same commit.
- [ ] Backup restore must remain validated and merge-only; validate format/version/dates/references before writes and use a transaction. Never clear existing records.
- [ ] Do not embed API keys, passwords, signing secrets, or service credentials in source control.
- [ ] Keep core functionality offline-capable and local-first unless a feature explicitly and safely requires otherwise.

### Build, tests, and evidence
- [ ] Use stable releases only; no alpha, beta, or release-candidate dependencies.
- [ ] Upgrade Gradle, Android Gradle Plugin, Kotlin, KSP, Room, Compose, or other libraries when required for a working build or a checklist feature. Make each upgrade its own commit and document compatibility rationale.
- [ ] Raise `minSdk` only when genuinely required and never above API 26 (Android 8).
- [ ] GitHub Actions is the authoritative test/build evidence. Local Gradle output is not accepted as proof of completion.
- [ ] Every stage is complete only after the relevant GitHub Actions run is green, including unit tests, debug/release APK builds, and emulator instrumentation tests as configured.
- [ ] On CI failure, inspect the actual failing logs, fix the root cause on `spark-5.0-v2`, and rerun. Do not guess or claim success without a completed green run.
- [ ] If an emulator test appears flaky, rerun it no more than twice before diagnosing and fixing the underlying cause.
- [ ] Report test counts before/after. Do not reduce coverage or alter tests merely to pass.
- [ ] Report compiler warnings, deprecations, and Room warnings. Do not make unrelated behavior changes just to silence warnings.
- [ ] Provide the debug APK artifact from the exact fully green CI run. The unsigned release APK must be labelled unsigned and not presented as production-installable.
- [ ] If the user reports a problem found during manual APK testing, fix that issue before continuing to the next stage.
- [ ] At the end of every stage, provide a concise report with a checklist table (✅ / ⚠️ / ❌ and evidence), green CI run link, APK artifact link from that run, and a short decision summary. If any user-only dependency exists, mark it ⚠️, ask all such questions together in the stage report, and continue all independent work.

### Autonomous execution
- [ ] Continue stage-by-stage without asking for permission at each step.
- [ ] Ask only for information that only the user can supply (for example API key/password, paid-account access, or an unavoidable choice that would otherwise destroy data/remove a capability).
- [ ] Do not stop unrelated work while waiting for such information. Record blockers in `docs/PROGRESS.md`.
- [ ] For ambiguous implementation details, choose the simplest option that preserves existing capabilities and data.
- [ ] Choose colors, layouts, animations, and icons consistently with Spark's existing design system and usability; document significant decisions.
- [ ] When Android platform restrictions prevent an exact behavior, implement the closest safe supported behavior and document the limitation.

## Stage 0 — Baseline, branch isolation, toolchain, database safety, and CI

- [x] Establish isolated work branch `spark-5.0-v2` from the approved baseline; do not modify protected branches.
- [x] Preserve `main`, `spark-5.0`, and `spark-5.0-backup`.
- [x] Add/validate Gradle wrapper and pin its distribution checksum.
- [ ] Align Gradle, AGP, Kotlin, Compose compiler plugin, KSP, and JDK to compatible stable versions and prove the combination with a green CI run.
- [x] Replace deprecated Kotlin JVM target configuration with `compilerOptions`.
- [x] Upgrade Room runtime, KTX, and compiler together to Room 2.8.5 in a dedicated commit.
- [x] Verify Room 2.8.5 minimum API compatibility: Room requires API 23; project minSdk 26 is compatible.
- [x] Keep minSdk at 26 and target/compile SDK at the existing intended API 36 unless evidence requires a safe adjustment.
- [x] Keep database version at 8 for the Room-only compatibility upgrade.
- [x] Do not change Entities, DAOs, migrations, database schema, app logic, manifest, or tests as part of the Room-only upgrade.
- [x] Preserve all existing migration steps, including 6→7 and 7→8.
- [ ] Run and pass the real on-device/emulator v6→v8 migration instrumentation test. Report this test separately as proof of data preservation.
- [ ] Run and pass all unit tests, all instrumentation tests, debug APK build, and unsigned release APK build in GitHub Actions.
- [ ] Record the exact test counts before/after and confirm no tests were removed, disabled, or ignored.
- [ ] Record Room/KSP/compiler warnings and deprecations after the build completes.
- [ ] Deliver debug APK from the green CI run for manual installation/data-integrity verification.
- [ ] Do not proceed to the audit completion gate until the APK has been manually checked by the user; meanwhile continue independent work only where it cannot invalidate that gate.
- [ ] Verify CI artifacts belong to the exact head commit and same successful run.

## Stage 1 — Architecture and engineering foundations

- [ ] Analyze the complete project structure and all source/configuration files before changing architecture.
- [x] Document current architecture, module boundaries, data flow, dependencies, and known technical debt in `docs/ARCHITECTURE.md` (initial source inventory and debt map recorded; deeper extraction remains pending).
- [ ] Gradually separate presentation, domain, and data responsibilities without breaking current screens or stored data.
- [ ] Complete ViewModel-based state ownership where appropriate; avoid moving business logic into composables.
- [ ] Establish clear repository/use-case boundaries where they materially improve testability and maintainability.
- [ ] Use dependency injection or the existing app-container approach consistently; do not add a heavy framework without a demonstrated need.
- [ ] Complete a dedicated Navigation Compose graph if compatible with the current app structure, preserving back-stack and deep navigation behavior.
- [ ] Keep UI state lifecycle-aware and handle process recreation/backgrounding correctly.
- [ ] Preserve Persian-first RTL behavior and existing accessibility semantics.
- [ ] Add/maintain architecture tests and unit tests for business rules; retain all existing tests.
- [ ] Avoid broad rewrites: make small, reviewable, independently green commits.

## Stage 2 — Task management

- [ ] Preserve task create, edit, duplicate, complete, archive, restore, and permanent-delete flows.
- [ ] Preserve task descriptions, categories, tags, four priority levels, due dates, start/end times, search, and filters.
- [ ] Preserve daily, weekly, weekdays-only, and monthly recurrence based on local calendar dates.
- [ ] Improve recurrence correctness, occurrence de-duplication, and edge cases around date/time changes.
- [ ] Implement/complete recurrence exception editing and recurring reminder policies without breaking existing recurrence records.
- [ ] Preserve subtasks/checklists and persisted completion state.
- [ ] Preserve task completion history and transactional state changes.
- [ ] Provide a dedicated, detailed task-history experience, including useful filtering/detail views.
- [ ] Preserve one-off task reminders and ensure reminders are disabled when tasks are completed or archived.
- [ ] Validate task operations against persistence, duplicate actions, date boundaries, and process recreation.
- [ ] Keep all task operations responsive and usable on small screens and with Persian RTL text.

## Stage 3 — Habits and calendar

- [ ] Preserve habit creation, selected weekdays, local reminder time, and recurring reminders.
- [ ] Preserve schedule-aware streak calculations and saved completion history.
- [ ] Add explicit skip states where appropriate, distinct from completed and missed days.
- [ ] Add longest-streak records and reliable streak history.
- [ ] Preserve monthly, weekly, and daily calendar views; Saturday-first weeks and Persian-calendar labels.
- [ ] Preserve calendar agenda aggregation of scheduled habits, stored habit logs, and tasks due on the selected date.
- [ ] Preserve quick task creation prefilled with the selected calendar date.
- [ ] Keep future habit check-offs disabled.
- [ ] Add full weekly/monthly habit heatmaps and useful habit-performance comparisons.
- [ ] Handle timezone, daylight-saving, local-date, selected-weekday, and month-boundary cases consistently.
- [ ] Ensure habit reminders reschedule for the next selected local weekday and do not duplicate.
- [ ] Test persistence and migration compatibility for every new habit state/field; any DB change must include its migration and migration test in the same commit.



## Stage 4 — Gym training tracker

> This is a new, user-confirmed feature scope. It supplements the existing habit named GYM; it does not replace or delete that habit. The initial exercise plan and training data previously supplied by the user should be used as seed content only where the exact values are available and verified. Never invent missing reps, sets, or loads.

- [ ] Set the bottom navigation to exactly three sections: «عادت‌ها»، «باشگاه»، and «تنظیمات و پروفایل». Keep the existing habit features in «عادت‌ها» and add the independent Gym module in «باشگاه».
- [ ] Keep tasks, calendar, focus, goals, analytics, backup, and other existing capabilities accessible within the appropriate sections; changing the bottom navigation must not remove or disable them.
- [ ] Provide editable training plans with training days, exercise ordering, exercise name, target sets/reps, optional notes, and muscle-group grouping.
- [ ] Seed the initial four-day split from the user's previously supplied plan when recoverable; preserve confirmed exercise/load information and leave unknown values unset rather than guessing.
- [ ] Provide an in-session workout flow that records each set independently: load, repetitions, completion state, and optional RIR (reps in reserve); support bodyweight/external-load notation where appropriate.
- [ ] Persist workout sessions and set records locally in Room; preserve history across app restarts and upgrades.
- [ ] Add rest timer with start/pause/resume/skip and configurable duration; timer state must not corrupt or duplicate workout records.
- [ ] Provide exercise history, per-exercise load/repetition trends, personal records, and session summaries derived from persisted sets.
- [ ] Support editing exercise catalog entries and training plans without rewriting or deleting historical workout records.
- [ ] Add safe forward-only Room migration(s) and migration tests in the same commit as any schema change. Preserve all existing habit/task/goal/focus/planning data; no destructive fallback.
- [ ] Add unit tests for set validation, volume/record calculations, progression logic, and date/session boundaries; add Room DAO and migration instrumentation tests.
- [ ] Ensure Persian RTL, current theme/accent system, accessible controls, large touch targets, and usable small-screen layouts.
- [ ] Keep Gym data local-first and include it in versioned backup/restore only with validated backward-compatible format changes and merge-only transactional restore.
- [ ] Verify on emulator and the user's Android device; report Android background timer limitations honestly.
- [ ] Do not mark this stage complete until CI is green and the Gym workflows are manually verified.

## Stage 4 completion definition
The Gym stage is complete only when all Stage 4 code, Room migration, tests, backup compatibility, CI evidence, and manual verification requirements above are satisfied. Existing GYM habit remains intact.
## Stage 5 — Focus, goals, and weekly planning

- [ ] Preserve countdown focus sessions with 25/50/90-minute presets, custom durations, and 5/15-minute breaks.
- [ ] Preserve stopwatch mode, pause/resume, timestamp-based recovery after backgrounding, and process recreation.
- [ ] Preserve focus completion reminders and session history.
- [ ] Add configurable long-break cycles, session targets, and useful advanced focus reports where they fit the existing model.
- [ ] Preserve measurable goals, target dates, linked tasks, linked habits, and date-bounded progress derived from saved completions.
- [ ] Complete goal editing, milestone workflows, and goal-history UI.
- [ ] Preserve weekly planning for existing tasks, independent planned dates, optional time estimates, daily capacity, and explicit task moves.
- [ ] Preserve persistence of planned dates/capacities and their optional inclusion in version-1 backups.
- [ ] Add daily execution/timer recovery, missed-work rescheduling, goal milestone integration, and review-to-next-week workflow.
- [ ] Prevent double-counting, invalid links, and progress inflation; calculate progress from authoritative persisted records.
- [ ] Test background/foreground transitions, process death, date rollover, and transactional consistency.

## Stage 6 — Reminders, notifications, and widgets

- [ ] Diagnose and fix delayed/missing notifications using reproducible evidence and Android platform behavior.
- [ ] Preserve Android notifications and the 10-minute snooze action.
- [ ] Preserve reboot recovery for enabled future reminders.
- [ ] Preserve one-off task and focus reminder disablement after firing.
- [ ] Preserve habit reminder rescheduling to the next selected local weekday.
- [ ] Preserve inexact alarm scheduling using supported Android APIs; do not promise exact delivery when Android does not guarantee it.
- [ ] Implement reminder preferences and quiet hours.
- [ ] Add notification history and clear user-facing status/diagnostics where useful.
- [ ] Add exact-alarm opt-in only if legally/platform-appropriate and genuinely needed; otherwise document why alarms remain inexact.
- [ ] Preserve the home-screen widget showing up to three open tasks and quick task completion.
- [ ] Add separate habit-completion, daily-progress, and focus-timer widgets if platform and UX constraints allow.
- [ ] Verify notification permission handling on modern Android versions, exact/inexact alarm behavior, battery optimization restrictions, reboot, timezone changes, and app update behavior.
- [ ] Never misrepresent Android background execution guarantees; document the closest supported behavior when restrictions apply.

## Stage 7 — Analytics, XP, challenges, insights, backup, and delivery

- [ ] Preserve interactive report periods of 7, 30, 90, and 365 days.
- [ ] Preserve habit opportunities, task completions, focus duration, daily activity, and task-category summaries based on local records.
- [ ] Add full habit heatmap and year-over-year comparisons where data volume supports them.
- [ ] Preserve XP for completed habit-days and unique task completions per task/day.
- [ ] Prevent reward inflation from repeated task completion toggles or duplicate events.
- [ ] Preserve levels, milestone achievements, and daily/weekly activity challenges.
- [ ] Add personal records and achievement-history experience.
- [ ] Preserve deterministic local weekly insights; do not claim remote AI analysis or send personal data to an external service without explicit user-dependent authorization.
- [ ] Ensure analytics are reproducible from stored records and correctly handle date ranges, timezone, empty data, and deleted/archived records.
- [ ] Test calculation logic independently from UI.

### Backup, export, localization, quality, and delivery

- [ ] Preserve versioned JSON backup of habits, habit logs, tasks, subtasks, task history, goals, goal links, focus sessions, reminders, appearance settings, and weekly-planning optional collections.
- [ ] Preserve validated merge-only restore, preflight validation, transactional writes, and non-destructive conflict behavior.
- [ ] Add conflict-resolution UI only if it can preserve all current data and IDs safely.
- [ ] Add CSV import with robust quoting, validation, and spreadsheet-formula injection protection; preserve existing CSV task export protections.
- [ ] Do not add cloud sync unless it can be implemented without compromising local-first behavior, privacy, or user data; any account/API dependency must be marked ⚠️ and reported without blocking independent work.
- [ ] Complete English localization and LTR layout while preserving Persian RTL and Persian-calendar behavior.
- [ ] Audit accessibility, touch targets, text scaling, contrast, keyboard behavior, screen-reader labels, and reduced-motion preference.
- [ ] Preserve existing themes (neon/dark, minimal, light), accents (violet, cyan, lime, pink), and reduced-motion preference; improve consistency rather than removing choices.
- [ ] Complete Room migration tests using archived/realistic database fixtures, including v6→v8 preservation; add tests for each new migration in the same commit.
- [ ] Complete Android UI/navigation tests, emulator tests, and physical-device QA.
- [ ] Profile performance, startup, recomposition, memory, database queries, and large local datasets; fix measured bottlenecks.
- [ ] Verify R8/release optimization and produce a signed production release only if signing credentials are provided through a secure user-controlled route. Never commit signing secrets.
- [ ] Clearly label unsigned release artifacts; do not call them production-ready.
- [ ] Create `docs/AUDIT.md` only after the required CI gates and the user's manual APK verification are complete.
- [ ] Create/update a comprehensive final Pull Request from `spark-5.0-v2` to `main`, with scope, decisions, test counts, migration evidence, CI links, artifact links, limitations, and known warnings.
- [ ] Leave the PR unmerged.

## Known Android/platform limitations to respect
- Android may defer inexact alarms and notifications because of Doze, battery optimization, permission state, and OEM policies. Implement the closest supported behavior and explain it; never claim guaranteed exact timing without the relevant permission and platform guarantee.
- Widgets and background work are subject to Android scheduling and update limits. Use supported APIs and document refresh constraints.
- Release signing requires user-owned signing credentials. Do not invent, request in source control, or expose secrets.

## Completion definition
A stage is **complete** only when its code/docs are committed to `spark-5.0-v2`, required tests pass in GitHub Actions, the run is green, evidence is linked, and `docs/PROGRESS.md` is updated. A stage with a user-dependent blocker is ⚠️, not complete. A PR is never merged by this workflow.
