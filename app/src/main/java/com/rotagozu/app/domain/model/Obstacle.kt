package com.rotagozu.app.domain.model

import com.rotagozu.app.domain.model.MovementMode.DRIVING
import com.rotagozu.app.domain.model.MovementMode.WALKING

/** @property modes Engelin hangi hareket türlerini ilgilendirdiği; harita filtresinde kullanılır. */
enum class ObstacleCategory(val label: String, val modes: Set<MovementMode>) {
    NO_RAMP("Rampa yok", setOf(WALKING)),
    BROKEN_SIDEWALK("Bozuk kaldırım", setOf(WALKING)),
    POTHOLE("Çukur", setOf(WALKING, DRIVING)),
    SPEED_BUMP("Kasis", setOf(DRIVING)),
    STAIRS("Merdiven", setOf(WALKING)),
    OTHER("Diğer", setOf(WALKING, DRIVING)),

    /** Sensörün bulduğu, türü henüz bir kullanıcı tarafından belirtilmemiş engel. */
    UNCLASSIFIED("Türü belirsiz sarsıntı", emptySet());

    companion object {
        /** Kullanıcının seçebileceği türler. */
        val selectable = entries - UNCLASSIFIED
    }
}

enum class ReportSource(val label: String) {
    SENSOR("Sensör tespiti"),
    MANUAL("Bildirim"),
}

/** Bir engel noktasını destekleyen tek kayıt: sensör tespiti ya da kullanıcı bildirimi. */
data class ObstacleReport(
    val id: String,
    val pointId: String,
    val userId: String,
    val userName: String,
    val source: ReportSource,
    val category: ObstacleCategory,
    val note: String,
    /** Bu cihazdaki fotoğraf dosyasının adı; yoksa null. */
    val photoName: String?,
    /** Başka cihazlardan da açılabilen fotoğraf adresi. */
    val photoUrl: String?,
    /** Yalnızca sensör tespitlerinde dolu olan alanlar. */
    val mode: MovementMode?,
    val severity: Float?,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
) {
    val hasPhoto: Boolean get() = photoName != null || photoUrl != null
}

/** Bir kullanıcının "Hâlâ var mı?" sorusuna yanıtı. */
data class Verification(val userId: String, val stillThere: Boolean)

/** Yakın kayıtların birleştiği engel noktası. Haritadaki her pin bir noktadır. */
data class Obstacle(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val category: ObstacleCategory,
    /** 0 ile 1 arasında güven skoru. */
    val confidence: Double,
    /** En yeniden en eskiye. */
    val reports: List<ObstacleReport>,
    val verifications: List<Verification>,
)
