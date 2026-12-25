package com.rotagozu.app.ui.map

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.obstacle.ObstacleFilter
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.EmptyState
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.formatPercent
import com.rotagozu.app.ui.hasAnyLocationPermission
import com.rotagozu.app.ui.locationPermissions

/** @param focusPointId Doluysa harita bu noktaya gider; işlenince [onFocusHandled] çağrılır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    focusPointId: String?,
    onFocusHandled: () -> Unit,
    onAddReport: () -> Unit,
    onSignInClick: () -> Unit,
    viewModel: MapViewModel = appViewModel {
        MapViewModel(it.obstacleRepository, it.authRepository, it.locationSource)
    },
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val cameraTarget by viewModel.cameraTarget.collectAsStateWithLifecycle()
    var hasLocation by remember { mutableStateOf(context.hasAnyLocationPermission()) }
    val snackbar = remember { SnackbarHostState() }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasLocation = context.hasAnyLocationPermission()
        if (hasLocation) viewModel.centerOnUser()
    }

    LaunchedEffect(focusPointId) {
        if (focusPointId != null) {
            viewModel.focus(focusPointId)
            onFocusHandled()
        } else if (hasLocation) {
            viewModel.centerOnUserOnce()
        }
    }

    val state = uiState ?: return LoadingScreen()
    val options = state.options

    LaunchedEffect(options.message) {
        options.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Column(Modifier.fillMaxSize()) {
        MapToolbar(options, viewModel)
        Box(Modifier.weight(1f)) {
            if (options.showList) {
                ObstacleList(state.obstacles, viewModel::select)
            } else {
                ObstacleMap(
                    obstacles = state.obstacles,
                    showHeatmap = options.showHeatmap,
                    showUserLocation = hasLocation,
                    initialCamera = viewModel.lastCamera,
                    cameraTarget = cameraTarget,
                    onTargetReached = viewModel::onTargetReached,
                    onCameraMoved = viewModel::onCameraMoved,
                    onSelect = viewModel::select,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                Modifier.align(Alignment.BottomEnd).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!options.showList) {
                    SmallFloatingActionButton(onClick = {
                        if (hasLocation) viewModel.centerOnUser() else locationLauncher.launch(locationPermissions)
                    }) { Icon(painterResource(R.drawable.ic_my_location), "Konumuma git") }
                }
                FloatingActionButton(onAddReport) { Icon(painterResource(R.drawable.ic_add), "Engel bildir") }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }

    state.selected?.let { obstacle ->
        ModalBottomSheet(onDismissRequest = { viewModel.select(null) }) {
            ObstacleDetails(
                obstacle = obstacle,
                user = state.user,
                onVerify = { viewModel.verify(obstacle.id, it) },
                onSignInClick = onSignInClick,
            )
        }
    }
}

@Composable
private fun MapToolbar(options: MapOptions, viewModel: MapViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ObstacleFilter.entries.forEach { filter ->
                FilterChip(
                    selected = filter == options.filter,
                    onClick = { viewModel.setFilter(filter) },
                    label = { Text(filter.label) },
                )
            }
            if (!options.showList) {
                FilterChip(
                    selected = options.showHeatmap,
                    onClick = viewModel::toggleHeatmap,
                    label = { Text("Isı haritası") },
                )
            }
        }
        IconButton(viewModel::toggleList) {
            Icon(
                painterResource(if (options.showList) R.drawable.ic_map else R.drawable.ic_list),
                contentDescription = if (options.showList) "Harita görünümü" else "Liste görünümü",
            )
        }
    }
}

/** Haritadaki pinlerin TalkBack ile okunabilen karşılığı. */
@Composable
private fun ObstacleList(obstacles: List<Obstacle>, onSelect: (String) -> Unit) {
    if (obstacles.isEmpty()) {
        EmptyState(
            icon = R.drawable.ic_location,
            title = "Burada engel yok",
            message = "Bu filtreye uyan bir kayıt bulunamadı. İlk bildirimi sen ekleyebilirsin.",
        )
        return
    }
    LazyColumn(
        // Alttaki boşluk son öğenin "+" düğmesinin arkasında kalmasını önler.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(obstacles.sortedByDescending { it.confidence }, key = { it.id }) { obstacle ->
            Card(onClick = { onSelect(obstacle.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(obstacle.category.label, style = MaterialTheme.typography.titleMedium)
                    Text("Güven skoru ${formatPercent(obstacle.confidence)} · ${obstacle.reports.size} kayıt")
                }
            }
        }
    }
}
