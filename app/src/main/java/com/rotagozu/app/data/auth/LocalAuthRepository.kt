package com.rotagozu.app.data.auth

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rotagozu.app.domain.model.AppUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale

private val Context.localAuthDataStore by preferencesDataStore("local_auth")

/**
 * google-services.json olmadan demo yapılabilmesi için cihaz içi hesap sistemi.
 * Hesaplar ve oturum DataStore'da tutulur, cihaz dışına çıkmaz.
 */
class LocalAuthRepository(private val context: Context) : AuthRepository {

    override val isLocalDemo = true

    override val currentUser: Flow<AppUser?> = context.localAuthDataStore.data.map { prefs ->
        prefs[SESSION_EMAIL]?.let { email ->
            AppUser(uid = "local:$email", displayName = prefs[nameKey(email)].orEmpty(), email = email)
        }
    }

    override suspend fun signIn(email: String, password: String) {
        val key = normalize(email)
        val storedHash = context.localAuthDataStore.data.first()[passwordKey(key)]
        val valid = storedHash != null &&
            withContext(Dispatchers.Default) { PasswordHasher.verify(password, storedHash) }
        if (!valid) throw AuthException("E-posta veya şifre hatalı")
        context.localAuthDataStore.edit { it[SESSION_EMAIL] = key }
    }

    override suspend fun register(name: String, email: String, password: String) {
        val key = normalize(email)
        val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(password) }
        context.localAuthDataStore.edit { prefs ->
            if (nameKey(key) in prefs) throw AuthException("Bu e-posta ile zaten bir hesap var")
            prefs[nameKey(key)] = name.trim()
            prefs[passwordKey(key)] = hash
            prefs[SESSION_EMAIL] = key
        }
    }

    /** Gerçek Google hesabına bağlanmaz; sabit bir demo kullanıcısıyla oturum açar. */
    override suspend fun signInWithGoogle(activityContext: Context) {
        context.localAuthDataStore.edit { prefs ->
            // Kullanıcı adını değiştirdiyse sonraki girişte korunur.
            if (nameKey(DEMO_GOOGLE_EMAIL) !in prefs) prefs[nameKey(DEMO_GOOGLE_EMAIL)] = "Demo Google Kullanıcısı"
            prefs[SESSION_EMAIL] = DEMO_GOOGLE_EMAIL
        }
    }

    override suspend fun updateDisplayName(name: String) {
        context.localAuthDataStore.edit { prefs ->
            prefs[SESSION_EMAIL]?.let { prefs[nameKey(it)] = name.trim() }
        }
    }

    override suspend fun signOut() {
        context.localAuthDataStore.edit { it.remove(SESSION_EMAIL) }
    }

    private fun normalize(email: String) = email.trim().lowercase(Locale.ROOT)

    private companion object {
        const val DEMO_GOOGLE_EMAIL = "demo.google@rotagozu.local"
        val SESSION_EMAIL = stringPreferencesKey("session_email")
        fun nameKey(email: String): Preferences.Key<String> = stringPreferencesKey("name:$email")
        fun passwordKey(email: String): Preferences.Key<String> = stringPreferencesKey("password:$email")
    }
}
