# XP, Levels, and Achievements

This document defines the scoring rules implemented by Spark 5.0. XP is derived from persisted completion history; it is not stored as a mutable balance.

## XP awards

- A completed habit log earns **10 XP**.
- A task earns **10 XP** for each unique task completion on a local calendar date.
- Reopening and completing the same task again on the same date does not award duplicate XP.
- Completing the same task on a different date can earn another 10 XP.
- Incomplete habit logs, future-dated habit logs, invalid dates, archived tasks without a completion event, and missing history earn no XP.
- Habit logs are unique per habit and date in the database. Task rewards are deduplicated by the pair `(taskId, activityDate)`.

## Levels

- Level numbering starts at 1.
- Each full 100 XP advances one level.
- Formula: `level = floor(max(xp, 0) / 100) + 1`.
- Progress within the current level is `xp mod 100`.

Examples:

| Total XP | Level | Progress to next level |
|---:|---:|---:|
| 0 | 1 | 0 / 100 |
| 90 | 1 | 90 / 100 |
| 100 | 2 | 0 / 100 |
| 250 | 3 | 50 / 100 |

## Milestones

Milestones are unlocked by the total number of valid completed activity records:

| Completed activities | Milestone |
|---:|---|
| 1 | اولین جرقه |
| 10 | ده قدم |
| 30 | پیوستگی |
| 100 | صد ثبت موفق |

Milestones do not award extra XP in the current rules. The celebration is shown only when the app observes a threshold crossing during the current app session; the unlocked state itself is derived from persisted history.

## Challenges

- Daily challenge target is up to 3 activities, based on the number of enabled habits plus tasks due today.
- Weekly challenge target is 10 unique completions in the trailing seven local calendar days.
- Challenge progress is capped visually at 100%; excess completions remain included in lifetime XP.
- Empty or insufficient data is displayed as unavailable/empty, not as evidence of poor performance.

## Date and data integrity

- Calendar-day boundaries use the device's current local date, not elapsed 24-hour windows.
- Historical task completion events remain eligible after a task is reopened or archived.
- The system never awards XP by assuming that missing data means a completion.
- Changes to these rules require matching unit tests and an update to this document in the same source change.
