package com.rotagozu.app.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.route.ScoredRoute
import com.rotagozu.app.ui.components.ScreenHeader
import com.rotagozu.app.ui.components.formatDistance
import com.rotagozu.app.ui.components.formatTravelTime
import com.rotagozu.app.ui.map.MapCamera
import com.rotagozu.app.ui.map.ObstacleMap
import com.rotagozu.app.ui.map.RouteLines

/** Seçili rota haritada, alternatifler altta kart olarak. */
@Composable
fun RouteResults(
    form: RouteForm,
    state: RouteSuggestions,
    selected: ScoredRoute,
    viewModel: RouteViewModel,
    onProfileClick: () -> Unit,
) {
    val start = selected.route.points.first()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Önerilen rotalar", viewModel::clearRoutes)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileChip(state.profile, onProfileClick)
            if (viewModel.isDemo) {
                TextButton(onClick = { viewModel.addDemoObstacle(selected.route, state.profile) }) {
                    Text("Örnek engel ekle")
                }
            }
        }
        if (form.isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        (form.message ?: DEMO_ROUTE_WARNING.takeIf { selected.route.isDemo })?.let {
            Text(
                it,
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.error,
            )
        }
        ObstacleMap(
            obstacles = selected.obstacles,
            initialCamera = MapCamera(start.latitude, start.longitude, zoom = 15.0),
            routeLines = RouteLines(
                selected = selected.route.points,
                others = state.routes.filter { it != selected }.map { it.route.points },
            ),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.routes.forEachIndexed { index, scored ->
                RouteCard(
                    title = if (index == 0) "En uygun rota" else "Alternatif $index",
                    scored = scored,
                    isSelected = scored == selected,
                    onClick = { viewModel.select(scored.route) },
                )
            }
        }
    }
}

/** Ör. "3 engel: Merdiven, Çukur". */
private fun obstacleSummary(obstacles: List<Obstacle>): String =
    if (obstacles.isEmpty()) "Bilinen engel yok"
    else "${obstacles.size} engel: " + obstacles.map { it.category.label }.distinct().joinToString()

private const val DEMO_ROUTE_WARNING =
    "Rota servisine ulaşılamadı. Bunlar sokakları izlemeyen örnek yollardır; yol tarifi olarak kullanma."

@Composable
private fun RouteCard(title: String, scored: ScoredRoute, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.width(220.dp).semantics { selected = isSelected },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) colors.primaryContainer else colors.surfaceContainerHighest,
            contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
        ),
        border = if (isSelected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                "${formatTravelTime(scored.route.durationSeconds)} · ${formatDistance(scored.route.distanceMeters)}",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(obstacleSummary(scored.obstacles))
            Text("Erişilebilirlik: ${scored.accessibilityScore} / 100")
        }
    }
}
