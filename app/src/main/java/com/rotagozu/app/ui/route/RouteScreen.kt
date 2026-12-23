package com.rotagozu.app.ui.route

import androidx.compose.runtime.Composable
import com.rotagozu.app.R
import com.rotagozu.app.ui.components.EmptyState

/** Profil tabanlı rota 3. aşamada eklenecek; şimdilik boş durum gösterilir. */
@Composable
fun RouteScreen() = EmptyState(
    icon = R.drawable.ic_route,
    title = "Rota önerileri yakında",
    message = "Profiline en uygun, engeli en az olan yollar burada listelenecek.",
)
