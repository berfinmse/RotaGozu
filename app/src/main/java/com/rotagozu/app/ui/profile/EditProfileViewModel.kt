package com.rotagozu.app.ui.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthException
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.auth.AuthValidator
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.domain.model.AppUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class EditProfileUiState(
    /** Oturum bilgisi yüklenene kadar null. */
    val user: AppUser? = null,
    val name: String = "",
    val avatarName: String? = null,
    val avatarUrl: String? = null,
    val message: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
)

class EditProfileViewModel(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val photoStore: PhotoStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    /** Seçilen ama henüz kaydedilmemiş fotoğraf. */
    private var newAvatar: String? = null

    init {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            val summary = profileRepository.observe(user).first()
            _uiState.update {
                it.copy(
                    user = user,
                    name = user.displayName,
                    avatarName = summary.avatarName,
                    avatarUrl = summary.avatarUrl,
                )
            }
        }
    }

    fun onNameChange(name: String) = _uiState.update { it.copy(name = name.take(MAX_NAME_LENGTH), message = null) }

    fun newPhotoName(): String = photoStore.newName()

    fun photoFile(name: String): File = photoStore.file(name)

    fun onPhotoFailed() = _uiState.update { it.copy(message = "Fotoğraf alınamadı, tekrar dene") }

    fun onPhotoTaken(name: String) {
        viewModelScope.launch {
            onAvatarReady(photoStore.importAvatar(Uri.fromFile(photoStore.file(name))))
            photoStore.delete(name)
        }
    }

    fun onPhotoPicked(uri: Uri) {
        viewModelScope.launch { onAvatarReady(photoStore.importAvatar(uri)) }
    }

    private fun onAvatarReady(name: String?) {
        if (name == null) return onPhotoFailed()
        newAvatar?.let(photoStore::delete)
        newAvatar = name
        _uiState.update { it.copy(avatarName = name, avatarUrl = null, message = null) }
    }

    fun save() {
        val state = _uiState.value
        val user = state.user ?: return
        if (state.isSaving) return
        AuthValidator.nameError(state.name)?.let { error -> return _uiState.update { it.copy(message = error) } }

        _uiState.update { it.copy(isSaving = true, message = null) }
        viewModelScope.launch {
            try {
                val name = state.name.trim()
                if (name != user.displayName) profileRepository.rename(user, name)
                newAvatar?.let { profileRepository.setAvatar(user.uid, it) }
                newAvatar = null
                _uiState.update { it.copy(isSaved = true) }
            } catch (e: AuthException) {
                _uiState.update { it.copy(isSaving = false, message = e.message) }
            }
        }
    }

    /** Kaydetmeden çıkılırsa seçilen fotoğraf cihazda bırakılmaz. */
    override fun onCleared() {
        if (!_uiState.value.isSaving) newAvatar?.let(photoStore::delete)
    }

    private companion object {
        const val MAX_NAME_LENGTH = 40
    }
}
