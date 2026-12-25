package com.rotagozu.app.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.GuestUser
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.obstacle.ObstacleFilter
import com.rotagozu.app.domain.obstacle.matches
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MapCamera(val latitude: Double, val longitude: Double, val zoom: Double)

/** Kullanıcının haritadaki seçimleri. */
data class MapOptions(
    val filter: ObstacleFilter = ObstacleFilter.ALL,
    val showHeatmap: Boolean = false,
    val showList: Boolean = false,
    val selectedId: String? = null,
    val message: String? = null,
)

data class MapUiState(
    val obstacles: List<Obstacle>,
    val selected: Obstacle?,
    /** Oturum açılmamışsa null. */
    val user: AppUser?,
    val options: MapOptions,
)

class MapViewModel(
    private val obstacleRepository: ObstacleRepository,
    private val authRepository: AuthRepository,
    private val locationSource: LocationSource,
) : ViewModel() {

    private val options = MutableStateFlow(MapOptions())

    /** Veriler yüklenene kadar null. */
    val uiState: StateFlow<MapUiState?> =
        combine(obstacleRepository.obstacles, authRepository.currentUser, options) { all, user, options ->
            val userId = (user ?: GuestUser).uid
            MapUiState(
                obstacles = all.filter { it.matches(options.filter, userId) },
                selected = all.find { it.id == options.selectedId },
                user = user,
                options = options,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Haritanın gideceği yer; harita oraya gidince [onCameraMoved] ile temizlenir. */
    private val _cameraTarget = MutableStateFlow<MapCamera?>(null)
    val cameraTarget: StateFlow<MapCamera?> = _cameraTarget.asStateFlow()

    /** Sekme değişince kaldığı yerden devam etmek için haritanın son görünümü. */
    var lastCamera: MapCamera = TURKEY
        private set

    private var centeredOnUser = false

    fun setFilter(filter: ObstacleFilter) = options.update { it.copy(filter = filter) }
    fun toggleHeatmap() = options.update { it.copy(showHeatmap = !it.showHeatmap) }
    fun toggleList() = options.update { it.copy(showList = !it.showList) }
    fun select(id: String?) = options.update { it.copy(selectedId = id) }
    fun messageShown() = options.update { it.copy(message = null) }

    fun onCameraMoved(camera: MapCamera) {
        lastCamera = camera
    }

    fun onTargetReached() {
        _cameraTarget.value = null
    }

    /** İlk açılışta haritayı bir kez kullanıcının konumuna götürür. */
    fun centerOnUserOnce() {
        if (centeredOnUser) return
        centeredOnUser = true
        viewModelScope.launch {
            val sample = locationSource.current() ?: return@launch
            // Kullanıcı bu sırada yakınlaştırdıysa ya da bir noktaya gidildiyse karışılmaz.
            if (lastCamera.zoom == TURKEY.zoom) _cameraTarget.value = MapCamera(sample.latitude, sample.longitude, STREET_ZOOM)
        }
    }

    fun centerOnUser() {
        centeredOnUser = true
        viewModelScope.launch {
            val sample = locationSource.current()
            if (sample == null) options.update { it.copy(message = "Konumun bulunamadı") }
            else _cameraTarget.value = MapCamera(sample.latitude, sample.longitude, STREET_ZOOM)
        }
    }

    /** "Haritada göster": filtreyi kaldırır, noktaya gider ve ayrıntısını açar. */
    fun focus(pointId: String) {
        centeredOnUser = true
        viewModelScope.launch {
            val point = obstacleRepository.obstacles.first().find { it.id == pointId } ?: return@launch
            options.update { it.copy(filter = ObstacleFilter.ALL, showList = false, selectedId = pointId) }
            val camera = MapCamera(point.latitude, point.longitude, STREET_ZOOM)
            lastCamera = camera
            _cameraTarget.value = camera
        }
    }

    fun verify(pointId: String, stillThere: Boolean) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            obstacleRepository.verify(pointId, stillThere, user.uid)
        }
    }

    private companion object {
        val TURKEY = MapCamera(39.0, 35.0, 6.0)
        const val STREET_ZOOM = 18.0
    }
}
