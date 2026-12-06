package com.mualimi.app.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.mualimi.app.data.auth.CredentialManagerTokenProvider
import com.mualimi.app.data.auth.FirebaseAuthenticationRepository
import com.mualimi.app.data.backup.AndroidBackupKeyStore
import com.mualimi.app.data.backup.BackupChangeTracker
import com.mualimi.app.data.backup.BackupKeyStore
import com.mualimi.app.data.backup.DefaultBackupRepository
import com.mualimi.app.data.backup.UrlConnectionTransport
import com.mualimi.app.data.backup.core.HttpTransport
import com.mualimi.app.data.repository.ChangeTracker
import com.mualimi.app.data.repository.RoomBusySlotRepository
import com.mualimi.app.data.repository.RoomLectureRepository
import com.mualimi.app.data.repository.RoomMeetingLinkRepository
import com.mualimi.app.data.repository.RoomPaymentRepository
import com.mualimi.app.data.repository.RoomSettingsRepository
import com.mualimi.app.data.repository.RoomStudentRepository
import com.mualimi.app.data.repository.RoomTeacherRepository
import com.mualimi.app.domain.backup.BackupRepository
import com.mualimi.app.domain.payment.DateProvider
import com.mualimi.app.domain.payment.SystemDateProvider
import com.mualimi.app.domain.repository.BusySlotRepository
import com.mualimi.app.domain.repository.LectureRepository
import com.mualimi.app.domain.repository.MeetingLinkRepository
import com.mualimi.app.domain.repository.PaymentRepository
import com.mualimi.app.domain.repository.SettingsRepository
import com.mualimi.app.domain.repository.StudentRepository
import com.mualimi.app.domain.auth.GoogleIdTokenProvider
import com.mualimi.app.domain.repository.AuthenticationRepository
import com.mualimi.app.domain.repository.TeacherRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.teacherDataStore: DataStore<Preferences> by preferencesDataStore(name = "teacher_profiles")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> = context.teacherDataStore
}

/** Swap bindings here to change implementations (e.g. a cloud TeacherRepository later). */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindAuth(impl: FirebaseAuthenticationRepository): AuthenticationRepository
    @Binds abstract fun bindTeacher(impl: RoomTeacherRepository): TeacherRepository
    @Binds abstract fun bindStudents(impl: RoomStudentRepository): StudentRepository
    @Binds abstract fun bindPayments(impl: RoomPaymentRepository): PaymentRepository
    @Binds abstract fun bindLectures(impl: RoomLectureRepository): LectureRepository
    @Binds abstract fun bindBusySlots(impl: RoomBusySlotRepository): BusySlotRepository
    @Binds abstract fun bindMeetingLinks(impl: RoomMeetingLinkRepository): MeetingLinkRepository
    @Binds abstract fun bindSettings(impl: RoomSettingsRepository): SettingsRepository
    @Binds abstract fun bindDateProvider(impl: SystemDateProvider): DateProvider
    @Binds abstract fun bindBackup(impl: DefaultBackupRepository): BackupRepository
    @Binds abstract fun bindChangeTracker(impl: BackupChangeTracker): ChangeTracker
    @Binds abstract fun bindBackupKeys(impl: AndroidBackupKeyStore): BackupKeyStore
    @Binds abstract fun bindTransport(impl: UrlConnectionTransport): HttpTransport
    @Binds abstract fun bindTokenProvider(impl: CredentialManagerTokenProvider): GoogleIdTokenProvider
}
