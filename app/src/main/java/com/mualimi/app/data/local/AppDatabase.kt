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
        const val VERSION = 1
        /** Add one entry per schema change. Destructive migration is deliberately not enabled. */
        val MIGRATIONS: Array<Migration> = emptyArray()
    }
}
