package com.rotagozu.app.ui.components

import androidx.compose.ui.graphics.Color
import com.rotagozu.app.domain.model.ObstacleCategory

/** Haritada pin rengi. Kırmızı-turuncu-sarı, düşme ya da hasar riski taşıyan zeminler içindir. */
val ObstacleCategory.color: Color
    get() = when (this) {
        ObstacleCategory.POTHOLE -> Color(0xFFC62828)
        ObstacleCategory.BROKEN_SIDEWALK -> Color(0xFFE65100)
        ObstacleCategory.SPEED_BUMP -> Color(0xFFF9A825)
        ObstacleCategory.STAIRS -> Color(0xFF6A1B9A)
        ObstacleCategory.NO_RAMP -> Color(0xFF1565C0)
        ObstacleCategory.OTHER -> Color(0xFF00695C)
        ObstacleCategory.UNCLASSIFIED -> Color(0xFF546E7A)
    }
