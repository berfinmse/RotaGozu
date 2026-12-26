package com.rotagozu.app.config

/** Katkı puanı kuralları. Puanlar kullanıcının güncel katkılarından hesaplanır. */
object RewardConfig {
    const val PHOTO_REPORT_POINTS = 10
    const val PLAIN_REPORT_POINTS = 5
    const val VERIFICATION_POINTS = 3
    const val WALKED_KM_POINTS = 5

    /** Bir seviyeyi geçmek için gereken puan. */
    const val POINTS_PER_LEVEL = 50
}
