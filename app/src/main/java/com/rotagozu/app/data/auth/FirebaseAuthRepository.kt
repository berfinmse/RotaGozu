package com.rotagozu.app.data.auth

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.rotagozu.app.domain.model.AppUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await

/** Firebase Auth ile e-posta/şifre ve Google girişi. Oturumu Firebase SDK'sı kalıcı tutar. */
class FirebaseAuthRepository(private val context: Context) : AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val credentialManager = CredentialManager.create(context)

    /** Ad değişikliği AuthStateListener'ı tetiklemez; bu sayaç akışı elle yeniler. */
    private val profileRevision = MutableStateFlow(0)

    override val isLocalDemo = false

    override val currentUser: Flow<AppUser?> = combine(authState(), profileRevision) { user, _ ->
        user?.let {
            AppUser(
                uid = it.uid,
                displayName = it.displayName.orEmpty().ifBlank { it.email.orEmpty().substringBefore('@') },
                email = it.email.orEmpty(),
            )
        }
    }

    private fun authState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signIn(email: String, password: String) = translatingErrors {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun register(name: String, email: String, password: String) = translatingErrors {
        val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user
        user?.updateProfile(userProfileChangeRequest { displayName = name.trim() })?.await()
        profileRevision.value++
    }

    override suspend fun signInWithGoogle(activityContext: Context) = translatingErrors {
        val option = GetSignInWithGoogleOption.Builder(webClientId()).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = credentialManager.getCredential(activityContext, request).credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw AuthException("Beklenmeyen Google yanıtı")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    override suspend fun updateDisplayName(name: String) = translatingErrors {
        auth.currentUser?.updateProfile(userProfileChangeRequest { displayName = name.trim() })?.await()
        profileRevision.value++
    }

    override suspend fun signOut() {
        auth.signOut()
        // Bir sonraki Google girişinde hesap seçicinin yeniden çıkmasını sağlar.
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: ClearCredentialException) {
            // Firebase oturumu zaten kapandı; kullanıcıya hata göstermeye gerek yok.
        }
    }

    /**
     * Bu kaynağı google-services eklentisi yalnızca Firebase'de Google girişi açıksa üretir.
     * R.string ile erişmek, dosya yokken derlemeyi bozacağından isimle aranır.
     */
    @SuppressLint("DiscouragedApi")
    private fun webClientId(): String {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (id == 0) throw AuthException("Firebase projesinde Google ile giriş etkin değil")
        return context.getString(id)
    }

    private suspend fun translatingErrors(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: FirebaseException) {
            throw AuthException(messageFor(e), e)
        } catch (e: GetCredentialException) {
            throw AuthException(messageFor(e), e)
        }
    }

    private fun messageFor(e: Exception): String = when (e) {
        // Zayıf şifre hatası InvalidCredentials'ın alt sınıfıdır; önce kontrol edilmelidir.
        is FirebaseAuthWeakPasswordException -> "Daha güçlü bir şifre seç"
        is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException ->
            "E-posta veya şifre hatalı"
        is FirebaseAuthUserCollisionException -> "Bu e-posta ile zaten bir hesap var"
        is FirebaseNetworkException -> "İnternet bağlantını kontrol et"
        is FirebaseTooManyRequestsException -> "Çok fazla deneme yapıldı, biraz sonra tekrar dene"
        is GetCredentialCancellationException -> "Google ile giriş iptal edildi"
        is NoCredentialException -> "Cihazda kullanılabilir Google hesabı yok"
        else -> "İşlem tamamlanamadı, tekrar dene"
    }
}
