package com.rotagozu.app.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.config.ObstacleConfig
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.obstacle.ReportDraft
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.ObstacleCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** Bildirimin ekleneceği yer. */
sealed interface ReportLocation {
    /** Konum izni bekleniyor ya da verilmedi. */
    data object PermissionNeeded : ReportLocation
    data object Searching : ReportLocation
    data object Unavailable : ReportLocation

    /** Konum bulundu ama bildirim için fazla belirsiz. */
    data class TooInaccurate(val accuracyMeters: Int) : ReportLocation
    data class Current(val latitude: Double, val longitude: Double, val accuracyMeters: Int) : ReportLocation

    /** Bildirim var olan bir noktaya ekleniyor ya da düzenleniyor. */
    data class ExistingPoint(val latitude: Double, val longitude: Double) : ReportLocation
}

data class ReportUiState(
    val isLoading: Boolean = true,
    val user: AppUser? = null,
    val isEditing: Boolean = false,
    /** İstenen nokta ya da kayıt silinmiş. */
    val isMissing: Boolean = false,
    val photoName: String? = null,
    /** Düzenlenen kaydın değişmemiş fotoğrafının buluttaki adresi. */
    val photoUrl: String? = null,
    val category: ObstacleCategory? = null,
    val note: String = "",
    val location: ReportLocation = ReportLocation.PermissionNeeded,
    val message: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
)

/**
 * Üç durumda kullanılır: yeni bildirim (iki kimlik de null), sensörün bulduğu noktaya
 * bildirim ([pointId]) ve kullanıcının kendi kaydını düzenlemesi ([reportId]).
 */
class ReportViewModel(
    private val pointId: String?,
    private val reportId: String?,
    private val obstacleRepository: ObstacleRepository,
    private val authRepository: AuthRepository,
    private val locationSource: LocationSource,
    private val photoStore: PhotoStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportUiState(isEditing = reportId != null))
    val uiState: StateFlow<ReportUiState> = _uiState.asStateFlow()

    /** Düzenlenen kaydın eski fotoğrafı; kaydedilene kadar silinmez. */
    private var originalPhoto: String? = null

    init {
        viewModelScope.launch {
            loadExisting()
            authRepository.currentUser.collect { user ->
                _uiState.update { it.copy(isLoading = false, user = user) }
            }
        }
    }

    private suspend fun loadExisting() {
        if (pointId == null && reportId == null) return
        val obstacles = obstacleRepository.obstacles.first()
        val report = obstacles.flatMap { it.reports }.find { it.id == reportId }
        val point = obstacles.find { it.id == (report?.pointId ?: pointId) }
        if (point == null || (reportId != null && report == null)) {
            _uiState.update { it.copy(isMissing = true) }
            return
        }
        originalPhoto = report?.photoName
        _uiState.update {
            it.copy(
                location = ReportLocation.ExistingPoint(point.latitude, point.longitude),
                photoName = report?.photoName,
                photoUrl = report?.photoUrl,
                category = report?.category?.takeIf { category -> category in ObstacleCategory.selectable },
                note = report?.note.orEmpty(),
            )
        }
    }

    fun onCategoryChange(category: ObstacleCategory) =
        _uiState.update { it.copy(category = category, message = null) }

    fun onNoteChange(note: String) =
        _uiState.update { it.copy(note = note.take(ObstacleConfig.MAX_NOTE_LENGTH)) }

    /** Konum izni varken çağrılır. Var olan noktanın konumu değişmez. */
    fun findLocation() {
        val current = _uiState.value.location
        if (current is ReportLocation.ExistingPoint || current == ReportLocation.Searching) return
        _uiState.update { it.copy(location = ReportLocation.Searching) }
        viewModelScope.launch {
            val sample = locationSource.current()
            val accuracy = sample?.accuracyMeters?.toInt() ?: 0
            val location = when {
                sample == null -> ReportLocation.Unavailable
                sample.accuracyMeters > ObstacleConfig.MAX_REPORT_ACCURACY_M -> ReportLocation.TooInaccurate(accuracy)
                else -> ReportLocation.Current(sample.latitude, sample.longitude, accuracy)
            }
            _uiState.update { it.copy(location = location) }
        }
    }

    fun newPhotoName(): String = photoStore.newName()

    fun photoFile(name: String): File = photoStore.file(name)

    fun onPhotoTaken(name: String) = _uiState.update { it.copy(photoName = name, photoUrl = null, message = null) }

    fun onPhotoFailed() = _uiState.update { it.copy(message = "Fotoğraf çekilemedi, tekrar dene") }

    fun removePhoto() {
        discardUnsavedPhoto()
        _uiState.update { it.copy(photoName = null, photoUrl = null) }
    }

    fun save() {
        val state = _uiState.value
        val user = state.user ?: return
        if (state.isSaving) return
        val category = state.category
            ?: return _uiState.update { it.copy(message = "Engelin türünü seç") }
        val (latitude, longitude) = when (val location = state.location) {
            is ReportLocation.Current -> location.latitude to location.longitude
            is ReportLocation.ExistingPoint -> location.latitude to location.longitude
            else -> return _uiState.update { it.copy(message = "Kaydetmek için konumun bulunması gerekiyor") }
        }

        _uiState.update { it.copy(isSaving = true, message = null) }
        viewModelScope.launch {
            val draft = ReportDraft(category, state.note, state.photoName, state.photoUrl)
            if (reportId != null) obstacleRepository.updateReport(reportId, draft, user.uid)
            else obstacleRepository.addReport(draft, latitude, longitude, user)
            _uiState.update { it.copy(isSaving = false, isSaved = true) }
        }
    }

    private fun discardUnsavedPhoto() {
        _uiState.value.photoName?.takeIf { it != originalPhoto }?.let(photoStore::delete)
    }

    /** Kaydetmeden çıkılırsa çekilen fotoğraf cihazda bırakılmaz. */
    override fun onCleared() {
        val state = _uiState.value
        if (!state.isSaved && !state.isSaving) discardUnsavedPhoto()
    }
}
