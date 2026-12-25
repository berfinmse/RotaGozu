package com.rotagozu.app.ui.components

import androidx.compose.ui.graphics.Color
import com.rotagozu.app.domain.model.ObstacleCategory
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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

fun formatPercent(ratio: Double): String = "%${(ratio * 100).roundToInt()}"

fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag("tr"))
        .format(Date(millis))
