package com.mualimi.app.core.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.mualimi.app.data.academy.DataStoreAcademyRepository
import com.mualimi.app.data.auth.CredentialManagerTokenProvider
import com.mualimi.app.data.meet.GoogleCalendarMeetService
import com.mualimi.app.domain.academy.AcademyRepository
import com.mualimi.app.domain.meet.MeetLinkService
import com.mualimi.app.data.auth.FirebaseAuthenticationRepository
import com.mualimi.app.data.teacher.DataStoreTeacherRepository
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
    @Binds abstract fun bindTeacher(impl: DataStoreTeacherRepository): TeacherRepository
    @Binds abstract fun bindAcademy(impl: DataStoreAcademyRepository): AcademyRepository
    @Binds abstract fun bindMeet(impl: GoogleCalendarMeetService): MeetLinkService
    @Binds abstract fun bindTokenProvider(impl: CredentialManagerTokenProvider): GoogleIdTokenProvider
}
