package com.rotagozu.app.ui.route

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rotagozu.app.config.RouteConfig
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.location.LocationSource
import com.rotagozu.app.data.obstacle.DemoData
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.data.route.Place
import com.rotagozu.app.data.route.PlaceSearch
import com.rotagozu.app.data.route.RouteProvider
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.route.Coordinate
import com.rotagozu.app.domain.route.Route
import com.rotagozu.app.domain.route.RouteScorer
import com.rotagozu.app.domain.route.ScoredRoute
import com.rotagozu.app.domain.route.lengthMeters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** Rotanın iki ucu. */
enum class Endpoint(val label: String) { FROM("Nereden"), TO("Nereye") }

/** Bir ucun arama kutusu. [place] null ve [text] boşsa "Nereden" için bulunulan konum kullanılır. */
data class EndpointInput(
    val text: String = "",
    val place: Place? = null,
    val results: List<Place> = emptyList(),
)

/** Kullanıcının girdileri ve servisten gelen, henüz puanlanmamış rotalar. */
data class RouteForm(
    val from: EndpointInput = EndpointInput(),
    val to: EndpointInput = EndpointInput(),
    val routes: List<Route> = emptyList(),
    val selectedRoute: Route? = null,
    val isLoading: Boolean = false,
    val message: String? = null,
)

/** Seçili profile göre puanlanmış rotalar. */
data class RouteSuggestions(
    val profile: AccessibilityProfile,
    /** En uygun rota ilk sıradadır. */
    val routes: List<ScoredRoute>,
    val selected: ScoredRoute?,
)

class RouteViewModel(
    private val placeSearch: PlaceSearch,
    private val routeProvider: RouteProvider,
    private val locationSource: LocationSource,
    private val settingsRepository: SettingsRepository,
    private val profileRepository: ProfileRepository,
    private val authRepository: AuthRepository,
    private val demoData: DemoData,
    obstacleRepository: ObstacleRepository,
) : ViewModel() {

    /** Rotaya örnek engel ekleme yalnızca Firebase'siz kurulumda gösterilir. */
    val isDemo: Boolean = authRepository.isLocalDemo

    /**
     * Önerilerden ayrı bir akıştır: arka plandaki hesabı beklerse hızlı yazarken harf kaybolur.
     */
    private val _form = MutableStateFlow(RouteForm())
    val form: StateFlow<RouteForm> = _form.asStateFlow()

    private var job: Job? = null

    /**
     * Rotalar her profil ya da engel değişikliğinde yeniden puanlanır; servise yeniden sorulmaz.
     * Ayarlar yüklenene kadar null.
     */
    val suggestions: StateFlow<RouteSuggestions?> =
        combine(_form, settingsRepository.settings, obstacleRepository.obstacles) { form, settings, obstacles ->
            val ranked = RouteScorer.rank(form.routes, obstacles, settings.profile)
            RouteSuggestions(
                profile = settings.profile,
                routes = ranked,
                selected = ranked.find { it.route == form.selectedRoute } ?: ranked.firstOrNull(),
            )
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onTextChange(endpoint: Endpoint, text: String) = updateInput(endpoint) { EndpointInput(text) }

    /** Nominatim yazarken otomatik aramaya izin vermediği için arama yalnızca kullanıcı isteyince yapılır. */
    fun search(endpoint: Endpoint) {
        val text = form.value.input(endpoint).text
        if (text.isBlank()) return
        launchLoading {
            val results = placeSearch.search(text)
            if (results.isEmpty()) _form.update { it.copy(message = "\"$text\" için sonuç bulunamadı") }
            else updateInput(endpoint) { it.copy(results = results) }
        }
    }

    fun choose(endpoint: Endpoint, place: Place) =
        updateInput(endpoint) { EndpointInput(text = place.name, place = place) }

    fun findRoutes() {
        val to = form.value.to.place
            ?: return _form.update { it.copy(message = "Gideceğin yeri arayıp sonuçlardan seç") }
        val from = form.value.from
        if (from.place == null && from.text.isNotBlank()) {
            return _form.update { it.copy(message = "Başlangıcı arayıp sonuçlardan seç ya da kutuyu boş bırak") }
        }
        launchLoading {
            val start = from.place?.coordinate
                ?: locationSource.current()?.let { Coordinate(it.latitude, it.longitude) }
            when {
                start == null ->
                    _form.update { it.copy(message = "Konumun bulunamadı. Başlangıç noktasını elle yaz.") }
                lengthMeters(listOf(start, to.coordinate)) < RouteConfig.MIN_ROUTE_M ->
                    _form.update { it.copy(message = "Başlangıç ve varış aynı yer") }
                else -> {
                    val mode = movementMode(settingsRepository.settings.first().profile)
                    val routes = routeProvider.findRoutes(start, to.coordinate, mode)
                    _form.update { it.copy(routes = routes, selectedRoute = null) }
                }
            }
        }
    }

    fun select(route: Route) = _form.update { it.copy(selectedRoute = route) }

    /** Arama formuna döner; girilen yerler korunur. */
    fun clearRoutes() {
        job?.cancel()
        _form.update { it.copy(routes = emptyList(), selectedRoute = null, isLoading = false, message = null) }
    }

    fun setProfile(profile: AccessibilityProfile) {
        viewModelScope.launch {
            val old = settingsRepository.settings.first().profile
            profileRepository.setAccessibilityProfile(authRepository.currentUser.first(), profile)
            // Yürüyüş ve araç yolları farklı olduğundan yalnızca bu durumda yeni rota istenir.
            if (form.value.routes.isNotEmpty() && movementMode(old) != movementMode(profile)) findRoutes()
        }
    }

    /** Sunumda önerinin nasıl değiştiğini göstermek için seçili rotanın ortasına engel koyar. */
    fun addDemoObstacle(route: Route, profile: AccessibilityProfile) {
        viewModelScope.launch {
            val middle = route.points[route.points.size / 2]
            val category =
                if (profile == AccessibilityProfile.DRIVER) ObstacleCategory.POTHOLE else ObstacleCategory.STAIRS
            demoData.add(middle.latitude, middle.longitude, category)
        }
    }

    private fun movementMode(profile: AccessibilityProfile) =
        if (profile == AccessibilityProfile.DRIVER) MovementMode.DRIVING else MovementMode.WALKING

    private fun RouteForm.input(endpoint: Endpoint) = if (endpoint == Endpoint.FROM) from else to

    private fun updateInput(endpoint: Endpoint, change: (EndpointInput) -> EndpointInput) = _form.update {
        when (endpoint) {
            Endpoint.FROM -> it.copy(from = change(it.from), message = null)
            Endpoint.TO -> it.copy(to = change(it.to), message = null)
        }
    }

    private fun launchLoading(block: suspend () -> Unit) {
        job?.cancel()
        _form.update { it.copy(isLoading = true, message = null) }
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: IOException) {
                _form.update { it.copy(message = "Servise ulaşılamadı. İnternetini kontrol edip tekrar dene.") }
            }
            _form.update { it.copy(isLoading = false) }
        }
    }
}
