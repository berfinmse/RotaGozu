package com.rotagozu.app.data.auth

import android.content.Context
import com.rotagozu.app.domain.model.AppUser
import kotlinx.coroutines.flow.Flow

/**
 * Oturum işlemlerinin arayüzü. Firebase yapılandırılmışsa [FirebaseAuthRepository],
 * değilse [LocalAuthRepository] kullanılır; ekranlar aradaki farkı bilmez.
 *
 * İşlemler başarısız olursa kullanıcıya gösterilebilir mesajlı [AuthException] fırlatır.
 */
interface AuthRepository {

    /** Hesapların yalnızca bu cihazda tutulduğu demo modu. */
    val isLocalDemo: Boolean

    /** Oturum açmış kullanıcı; oturum yoksa null. */
    val currentUser: Flow<AppUser?>

    suspend fun signIn(email: String, password: String)

    suspend fun register(name: String, email: String, password: String)

    /** @param activityContext Google hesap seçicisini göstermek için Activity bağlamı. */
    suspend fun signInWithGoogle(activityContext: Context)

    /** Oturum sahibinin görünen adını değiştirir. */
    suspend fun updateDisplayName(name: String)

    suspend fun signOut()
}

class AuthException(message: String, cause: Throwable? = null) : Exception(message, cause)
