package com.rotagozu.app.ui.map

import androidx.compose.runtime.Composable
import com.rotagozu.app.R
import com.rotagozu.app.ui.components.EmptyState

/** Harita 2. aşamada eklenecek; şimdilik boş durum gösterilir. */
@Composable
fun MapScreen() = EmptyState(
    icon = R.drawable.ic_map,
    title = "Harita hazırlanıyor",
    message = "Topluluğun bulduğu engeller yakında burada görünecek. " +
        "Şimdilik Kayıt sekmesinden yolunu ölçebilirsin.",
)
