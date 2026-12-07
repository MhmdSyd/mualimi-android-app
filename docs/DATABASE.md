# Database architecture

Room over SQLite, **one database file per teacher** (`mualimi_<hash of uid>.db`). Every table also
carries or inherits `teacherId`, and repositories check ownership on each write.

```mermaid
erDiagram
    teachers ||--o{ students : has
    teachers ||--o{ lectures : has
    teachers ||--o{ busy_slots : has
    teachers ||--o{ meeting_links : has
    teachers ||--o| teacher_settings : has
    students ||--o{ payments : "(studentId, teacherId)"
    lectures ||--o{ lecture_students : ""
    students ||--o{ lecture_students : ""
    meeting_links |o--o{ lectures : "optional"
```

## Contracts
Interfaces: `domain/repository/DataRepositories.kt`, `domain/backup/BackupRepository.kt`,
existing `TeacherRepository` (now Room-backed). Models: `domain/model/DataModels.kt`.
Inject the interfaces; do not use DAOs from features, or changes will not be backed up.

| Convention | Value |
|---|---|
| ids | UUID strings made by the caller |
| money | `Long` piasters (`monthlyFeeMinor`, `amountMinor`) |
| date / time | epoch day / minutes after midnight (local) |

**Students and payments (Agent 4):** one payment per student per month. A student with payments
cannot be deleted; deactivate instead. The stored `status` is only authoritative for PAID. What the teacher sees (due / overdue / not due) is derived from the
date by `domain/payment/PaymentCalculator`, see [PAYMENTS.md](PAYMENTS.md). `PaymentRepository.observeAll(teacherId)`
returns every month's records (used to find unpaid earlier months). No schema change: `AppDatabase.VERSION` stays 1.

**Calendar (Agent 5):** `LectureRepository.save(lecture, studentIds)` replaces the student list.
Overlap detection between lectures and busy slots belongs to the calendar feature. Deleting a meeting
link clears it from lectures.

## Migration strategy
1. Bump `AppDatabase.VERSION` and add a `Migration` to `AppDatabase.MIGRATIONS`.
2. Commit the schema JSON that the build writes to `app/schemas/`.
3. Add a migration test (`room-testing`, `MigrationTestHelper`) from each released version.
4. Destructive fallback stays disabled. Older backups migrate when opened after restore;
   backups from a newer schema are refused.

The profile stored by the earlier DataStore version is imported on first read.
