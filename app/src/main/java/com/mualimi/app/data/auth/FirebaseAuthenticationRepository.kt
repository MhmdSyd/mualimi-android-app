package com.mualimi.app.data.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.AuthUser
import com.mualimi.app.domain.repository.AuthenticationRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await

/**
 * Firebase Authentication (Google provider). Firebase persists and refreshes the session
 * token itself in its own protected storage; this app never stores tokens or passwords.
 */
@Singleton
class FirebaseAuthenticationRepository @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
) : AuthenticationRepository {

    override val currentUser: Flow<AuthUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.toAuthUser()) }
        firebaseAuth.addAuthStateListener(listener) // fires immediately with the current state
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<AuthUser> = try {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val user = firebaseAuth.signInWithCredential(credential).await().user
        if (user == null) AppResult.Failure(AppError.Unknown()) else AppResult.Success(user.toAuthUser())
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseNetworkException) {
        AppResult.Failure(AppError.Network)
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        AppResult.Failure(AppError.InvalidCredential)
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e))
    }

    override suspend fun signOut() = firebaseAuth.signOut()

    private fun FirebaseUser.toAuthUser() = AuthUser(
        uid = uid,
        displayName = displayName.orEmpty(),
        email = email.orEmpty(),
        photoUrl = photoUrl?.toString(),
    )
}
