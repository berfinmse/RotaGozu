package com.rotagozu.app.ui.route

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.data.route.Place
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.PrimaryButton
import com.rotagozu.app.ui.components.ProfilePicker
import com.rotagozu.app.ui.hasAnyLocationPermission
import com.rotagozu.app.ui.locationPermissions

/** Önce arama formu, rota bulununca harita ve alternatif rota kartları gösterilir. */
@Composable
fun RouteScreen(
    viewModel: RouteViewModel = appViewModel {
        RouteViewModel(
            it.placeSearch, it.routeProvider, it.locationSource, it.settingsRepository,
            it.profileRepository, it.authRepository, it.demoData, it.obstacleRepository,
        )
    },
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    var choosingProfile by rememberSaveable { mutableStateOf(false) }
    val state = suggestions ?: return LoadingScreen()

    BackHandler(enabled = state.routes.isNotEmpty(), onBack = viewModel::clearRoutes)

    if (state.selected != null) {
        RouteResults(form, state, state.selected, viewModel, onProfileClick = { choosingProfile = true })
    } else {
        RouteSearchForm(form, state.profile, viewModel, onProfileClick = { choosingProfile = true })
    }

    if (choosingProfile) {
        AlertDialog(
            onDismissRequest = { choosingProfile = false },
            title = { Text("Rota profili") },
            text = {
                ProfilePicker(
                    selected = state.profile,
                    onSelect = {
                        viewModel.setProfile(it)
                        choosingProfile = false
                    },
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { choosingProfile = false }) { Text("Kapat") } },
        )
    }
}

@Composable
private fun RouteSearchForm(
    form: RouteForm,
    profile: AccessibilityProfile,
    viewModel: RouteViewModel,
    onProfileClick: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    // İzin verilmezse de denenir; o zaman başlangıcı elle yazması istenir.
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.findRoutes() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Rota bul", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        ProfileChip(profile, onProfileClick)
        EndpointField(Endpoint.FROM, form.from, "Boş bırakırsan konumun kullanılır", viewModel)
        EndpointField(Endpoint.TO, form.to, "Yer adı ya da adres yazıp ara", viewModel)
        form.message?.let {
            Text(
                it,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (form.isLoading) {
            CircularProgressIndicator(
                Modifier.align(Alignment.CenterHorizontally).semantics { contentDescription = "Aranıyor" },
            )
        }
        PrimaryButton(
            text = "Rotaları göster",
            onClick = {
                focusManager.clearFocus()
                val needsLocation = form.to.place != null && form.from.text.isBlank()
                if (needsLocation && !context.hasAnyLocationPermission()) launcher.launch(locationPermissions)
                else viewModel.findRoutes()
            },
            enabled = !form.isLoading,
        )
        Text(
            "Yazdığın yer ve rotanın uçları, arama ve rota hesabı için OpenStreetMap servislerine gönderilir.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ProfileChip(profile: AccessibilityProfile, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text("Profil: ${profile.label}") },
        modifier = Modifier.heightIn(min = 48.dp),
        leadingIcon = { Icon(painterResource(R.drawable.ic_person), contentDescription = null) },
    )
}

@Composable
private fun EndpointField(endpoint: Endpoint, input: EndpointInput, hint: String, viewModel: RouteViewModel) {
    val focusManager = LocalFocusManager.current
    fun search() {
        focusManager.clearFocus()
        viewModel.search(endpoint)
    }

    Column {
        OutlinedTextField(
            value = input.text,
            onValueChange = { viewModel.onTextChange(endpoint, it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(endpoint.label) },
            supportingText = { Text(if (input.place != null) "Seçildi" else hint) },
            trailingIcon = {
                IconButton(::search) { Icon(painterResource(R.drawable.ic_search), "${endpoint.label}: ara") }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
        )
        input.results.forEach { place -> SearchResult(place) { viewModel.choose(endpoint, place) } }
    }
}

@Composable
private fun SearchResult(place: Place, onClick: () -> Unit) {
    Card(onClick, Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_location), null, tint = MaterialTheme.colorScheme.primary)
            Text(place.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
