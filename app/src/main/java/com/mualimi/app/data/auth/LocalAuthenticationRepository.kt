package com.mualimi.app.data.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.AuthUser
import com.mualimi.app.domain.repository.AuthenticationRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Local-only session (no Firebase, no server). Signing in with Google tells the app which account is using
 * this device; the account id (JWT "sub") becomes the teacher id that owns the local database.
 * Only name / email / photo URL are kept (DataStore); the ID token itself is discarded immediately.
 */
@Singleton
class LocalAuthenticationRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : AuthenticationRepository {

    override val currentUser: Flow<AuthUser?> = dataStore.data
        .catch { if (it is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw it }
        .map { p ->
            p[UID]?.takeIf { it.isNotBlank() }?.let { AuthUser(it, p[NAME].orEmpty(), p[EMAIL].orEmpty(), p[PHOTO]?.ifBlank { null }) }
        }
        .distinctUntilChanged()

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<AuthUser> {
        val claims = GoogleIdTokenClaims.parse(idToken) ?: return AppResult.Failure(AppError.InvalidCredential)
        val user = AuthUser(claims.subject, claims.name, claims.email, claims.picture)
        return try {
            dataStore.edit { p ->
                p[UID] = user.uid; p[NAME] = user.displayName; p[EMAIL] = user.email; p[PHOTO] = user.photoUrl.orEmpty()
            }
            AppResult.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Failure(AppError.Unknown(e))
        }
    }

    override suspend fun signOut() {
        dataStore.edit { p -> p.remove(UID); p.remove(NAME); p.remove(EMAIL); p.remove(PHOTO) }
    }

    private companion object {
        val UID = stringPreferencesKey("auth.uid")
        val NAME = stringPreferencesKey("auth.name")
        val EMAIL = stringPreferencesKey("auth.email")
        val PHOTO = stringPreferencesKey("auth.photo")
    }
}
