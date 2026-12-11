# SPARK architecture

## Current direction

SPARK uses a deliberately incremental MVVM architecture. Existing screens and Room schema remain in place while persistence and state ownership move behind explicit boundaries.

- **Presentation:** Compose screens, typed SparkDestination identifiers, and SparkViewModel for task-list state and mutations. Goals and focus screens now depend on ProductivityRepository rather than receiving a Room DAO.
- **Domain-facing boundaries:** TaskRepository, HabitRepository, and ProductivityRepository. Goal creation validates input at the repository boundary and persists the goal plus its links in one Room transaction.
- **Data:** SparkDatabase, Room DAOs, and SparkDatabaseFactory. DAOs are injected into repositories and are not passed to goals/focus composables.
- **Dependency injection:** SparkAppContainer is the composition root, created once by SparkApplication. This manual DI approach avoids adding a runtime framework before the dependency graph justifies it.
- **Errors:** SparkError and SparkResult provide a stable error vocabulary; task ViewModel mutation failures are surfaced through a SharedFlow and displayed by the UI. Goal/focus error-state migration remains pending.

## Navigation

SparkDestination maps stable route names to the existing bottom-navigation destinations. This is a compatibility bridge, not a claim that a full Navigation Compose back stack has already replaced the current tab host.

## Database integrity and migration policy

- Room schema version is 8. Version 7 upgrades through additive `MIGRATION_7_8`, which creates task-day assignments and day-capacity records; older versions continue through the contiguous 1→2→3→4→5→6→7→8 chain.
- Never use destructive migration fallback. A migration failure must surface as an error and be fixed without dropping the user database.
- Focus sessions reference tasks with `ON DELETE SET NULL`; subtasks, task history, and goal links use cascading foreign keys. Reminder owner references are polymorphic, so SQLite triggers validate new owners and clean up reminders on owner deletion.
- Version 7 adds indexes for habit date lookup, task-history aggregation, active-goal ordering, focus-task lookup, and enabled-reminder scheduling.
- Version 8 adds `task_plans` (task ID + planned local date + optional estimate) and `day_capacities`; task due dates remain independent from planned execution dates.
- Backups retain format version 1. The exported `databaseVersion` is informational and optional on import, so older version-1 backups remain compatible.
- The Android instrumentation test creates a real version-6 SQLite file with representative linked rows, opens it through the production migration registry, verifies data preservation and `PRAGMA foreign_key_check`, then tests cascades, `SET NULL`, and reminder-owner validation.

## Migration strategy

1. Add forward-only Room migrations; never reset or destructively recreate a user database.
2. Move persistence declarations out of the Activity.
3. Route one vertical slice (tasks) through a ViewModel and repository.
4. Migrate habit, goals, focus, backup, and reminder flows one at a time.
5. Introduce Navigation Compose only when deep links/back-stack behavior is designed and tested.
6. Consider Hilt only if the manual container becomes difficult to maintain.

## Known remaining work

- Move remaining direct DAO access from MainActivity and Compose screens (settings, reminders, backup, analytics, and task side effects) into ViewModels/repositories.
- Weekly planning currently supports existing-task assignment, date moves, estimates and capacity; start/stop focus execution, recovery flows, goal milestones and review-to-next-week are follow-up vertical slices.
- Add dedicated GoalsViewModel and FocusViewModel with explicit UI state and error events.
- Complete transactional and lifecycle tests for repository operations.
- Split the large Compose screen file into feature presentation files.
- Convert all screens to typed navigation and add back-stack/deep-link tests.
- Add instrumentation tests for database and lifecycle behavior.
- Run both JVM unit tests and emulator-backed Room migration instrumentation tests in Android CI before considering the database work verified.


## Repository implementation map (audited 2026-12-11)

The repository is a single Android application module (`:app`) using Kotlin, Jetpack Compose, Room, coroutines/Flow, and a manual application container. There are no separate Gradle feature/domain/data modules.

| Concern | Current implementation | Observed boundary |
|---|---|---|
| Application composition | `MainActivity.kt`, `SparkAppContainer.kt` | `SparkApplication` creates one container and database for the process. |
| Persistence | `SparkDatabase.kt`, `TaskManagement.kt`, `ProductivitySystems.kt`, `WeeklyPlanning.kt` | Room entities and DAO contracts are colocated with feature/domain logic rather than isolated in a data package. |
| Repositories | `SparkRepositories.kt`, repository classes in feature files | Task, habit, productivity, and weekly-planning operations have repository facades, but the boundary is incomplete. |
| UI state | `SparkViewModel.kt` | Task list observation and several task mutations use a ViewModel. Most other feature state remains owned by composables or the Activity root. |
| Navigation | `SparkNavigation.kt`, `MainActivity.kt` | Typed destination identifiers exist, but the app still uses selected-tab state; a full Navigation Compose back stack is not in place. |
| Tasks | `TaskScreens.kt`, `TaskManagement.kt` | Task list state is ViewModel-backed; subtasks still receive a DAO and launch persistence work from the composable. |
| Habits/calendar | `MainActivity.kt`, `CalendarScreen.kt`, `SparkRepositories.kt` | Habit observation is repository-backed; Activity root coordinates reminder side effects and several cross-feature flows. |
| Goals/focus | `GoalsFocusScreens.kt`, `ProductivitySystems.kt` | Screens call repository operations from composable scopes; timer ticking and completion effects live in the focus composable. |
| Reminders | `ReminderServices.kt` | AlarmManager + BroadcastReceivers perform reminder and reboot rescheduling; receiver code opens Room through the shared factory. |
| Backup/export | `SparkBackupManager.kt`, `BackupScreen.kt` | Backup manager performs import/export; screen also reads task/reminder DAO data directly. |
| Widget | `SparkWidget.kt` | Widget and action receiver use the shared database factory and repository/DAO-level persistence. |
| Analytics | `ProductivitySystems.kt`, `MainActivity.kt` | Calculations and report data are mixed with persistence/domain declarations; UI aggregation remains at the root. |

## Confirmed architecture debt and safe implementation order

1. **Finish the CI baseline first.** Do not change schema or refactor data flows until the wrapper, KSP, unit tests, APK builds, and emulator migration tests have a green baseline.
2. **Remove DAO access from presentation.** Add repository methods for archived tasks, subtasks, backup/export reads, and reminder lifecycle operations; screens should not accept Room DAO interfaces.
3. **Move feature state out of composables.** Introduce dedicated Goals and Focus ViewModels with immutable UI state and one-shot events. Preserve the existing timestamp-based focus-session recovery and reminder semantics.
4. **Reduce Activity-root orchestration.** Move habit/task reminder scheduling and cross-feature mutations behind application/domain services, then reduce the Activity to collecting state and routing user events.
5. **Split files by vertical slice.** Extract persistence entities/DAOs, domain rules, and Compose presentation into packages/files in small commits; avoid a risky one-shot rewrite of the 55 KB Activity root.
6. **Upgrade navigation only with tests.** Typed destinations currently protect route identifiers, but replacing selected-tab state with Navigation Compose must preserve current tab selection, back behavior, and any deep-link expectations.
7. **Add focused tests before each extraction.** Existing architecture tests cover destination mapping and stable error messages only; add repository/ViewModel lifecycle tests as each boundary is introduced.

## Baseline inventory

- One Gradle Android application module.
- Eight test source files: six JVM test files and two Android instrumentation test files.
- Current test annotation inventory: **42 tests** (40 JVM unit tests + 2 instrumentation tests).
- No `@Ignore` or `@Disabled` annotations were found in those eight test files.
- This is a source inventory only; passing CI is still required before treating the tests or migration behavior as validated.
