package com.mualimi.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        TeacherEntity::class, StudentEntity::class, PaymentEntity::class, LectureEntity::class,
        LectureStudentEntity::class, BusySlotEntity::class, MeetingLinkEntity::class, SettingsEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun teachers(): TeacherDao
    abstract fun students(): StudentDao
    abstract fun payments(): PaymentDao
    abstract fun lectures(): LectureDao
    abstract fun busySlots(): BusySlotDao
    abstract fun meetingLinks(): MeetingLinkDao
    abstract fun settings(): SettingsDao

    companion object {
        const val VERSION = 2
        /** Add one entry per schema change. Destructive migration is deliberately not enabled. */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
    }
}

/** v2: student details + calculation method, lecture location / cancellation, lesson-based payments. Keeps all existing rows. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE students ADD COLUMN qualification TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE students ADD COLUMN address TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE students ADD COLUMN calcMethod TEXT NOT NULL DEFAULT 'MONTHLY'")
        db.execSQL("ALTER TABLE students ADD COLUMN anchorKind TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE students ADD COLUMN anchorEpochDay INTEGER")
        db.execSQL("ALTER TABLE students ADD COLUMN lessonsPerCycle INTEGER NOT NULL DEFAULT 8")
        db.execSQL("ALTER TABLE students ADD COLUMN lessonCounter INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE students ADD COLUMN cyclePaid INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE payments ADD COLUMN lessonsPaid INTEGER")
        db.execSQL("DROP INDEX IF EXISTS index_payments_studentId_year_month")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_payments_studentId_year_month ON payments (studentId, year, month)")
        db.execSQL("ALTER TABLE lectures ADD COLUMN location TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE lectures ADD COLUMN status TEXT NOT NULL DEFAULT 'SCHEDULED'")
        db.execSQL("ALTER TABLE lectures ADD COLUMN counted INTEGER NOT NULL DEFAULT 0")
    }
}
