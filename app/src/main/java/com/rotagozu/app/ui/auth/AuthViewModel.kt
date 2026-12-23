package com.rotagozu.app.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthException
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.auth.AuthValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isRegister: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val message: String? = null,
    val isLoading: Boolean = false,
    val isSignedIn: Boolean = false,
)

class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {

    val isLocalDemo = authRepository.isLocalDemo

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, nameError = null) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, emailError = null) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value, passwordError = null) }

    fun toggleRegister() = _uiState.update {
        it.copy(
            isRegister = !it.isRegister,
            nameError = null, emailError = null, passwordError = null, message = null,
        )
    }

    fun submit() {
        val state = _uiState.value
        val validated = state.copy(
            nameError = if (state.isRegister) AuthValidator.nameError(state.name) else null,
            emailError = AuthValidator.emailError(state.email),
            passwordError = AuthValidator.passwordError(state.password),
        )
        _uiState.value = validated
        val hasError = listOf(validated.nameError, validated.emailError, validated.passwordError).any { it != null }
        if (hasError) return

        runAuth {
            if (state.isRegister) authRepository.register(state.name, state.email, state.password)
            else authRepository.signIn(state.email, state.password)
        }
    }

    fun signInWithGoogle(activityContext: Context) = runAuth {
        authRepository.signInWithGoogle(activityContext)
    }

    private fun runAuth(action: suspend () -> Unit) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, message = null) }
        viewModelScope.launch {
            try {
                action()
                _uiState.update { it.copy(isLoading = false, isSignedIn = true) }
            } catch (e: AuthException) {
                _uiState.update { it.copy(isLoading = false, message = e.message) }
            }
        }
    }
}
