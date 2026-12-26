package com.rotagozu.app.config

import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ObstacleCategory.BROKEN_SIDEWALK
import com.rotagozu.app.domain.model.ObstacleCategory.NO_RAMP
import com.rotagozu.app.domain.model.ObstacleCategory.OTHER
import com.rotagozu.app.domain.model.ObstacleCategory.POTHOLE
import com.rotagozu.app.domain.model.ObstacleCategory.SPEED_BUMP
import com.rotagozu.app.domain.model.ObstacleCategory.STAIRS
import com.rotagozu.app.domain.model.ObstacleCategory.UNCLASSIFIED

/**
 * Rota puanlamasının bütün ağırlıkları.
 *
 * Ağırlık birimi "eşdeğer ek saniye"dir: 300 değeri, kullanıcının o engelden kaçınmak
 * için 5 dakika daha uzun bir yolu tercih edeceği anlamına gelir.
 */
object RouteConfig {

    val PENALTY_SECONDS: Map<AccessibilityProfile, Map<ObstacleCategory, Int>> = mapOf(
        AccessibilityProfile.WHEELCHAIR to mapOf(
            STAIRS to 1800, NO_RAMP to 900, BROKEN_SIDEWALK to 300, POTHOLE to 240,
            SPEED_BUMP to 60, OTHER to 120, UNCLASSIFIED to 90,
        ),
        AccessibilityProfile.VISUALLY_IMPAIRED to mapOf(
            STAIRS to 240, NO_RAMP to 60, BROKEN_SIDEWALK to 360, POTHOLE to 480,
            SPEED_BUMP to 60, OTHER to 180, UNCLASSIFIED to 120,
        ),
        AccessibilityProfile.PEDESTRIAN to mapOf(
            STAIRS to 45, NO_RAMP to 5, BROKEN_SIDEWALK to 60, POTHOLE to 60,
            SPEED_BUMP to 0, OTHER to 30, UNCLASSIFIED to 20,
        ),
        AccessibilityProfile.DRIVER to mapOf(
            STAIRS to 0, NO_RAMP to 0, BROKEN_SIDEWALK to 0, POTHOLE to 90,
            SPEED_BUMP to 30, OTHER to 30, UNCLASSIFIED to 30,
        ),
    )

    /** Rotaya bu mesafeden (m) yakın engeller rotanın üzerinde sayılır. */
    const val ROUTE_BUFFER_M = 15.0

    /** Uçlar birbirine bu mesafeden (m) yakınsa rota aranmaz. */
    const val MIN_ROUTE_M = 25.0

    /** Rota servisi tek yol önerirse, düz çizginin yanlarından geçen ek yollar istenir. */
    const val MAX_ALTERNATIVES = 3

    /** Ara noktanın düz çizgiden sapması (toplam mesafeye oran). */
    const val DETOUR_RATIO = 0.18

    /** En kısa rotadan bu kattan uzun alternatifler gösterilmez. */
    const val MAX_LENGTH_RATIO = 2.0
}
