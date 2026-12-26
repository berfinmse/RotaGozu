package com.rotagozu.app.config

/** Sert fren, sert viraj ve sürüş skoru sabitleri. İvmeler GPS hızından hesaplanır (m/s²). */
object DrivingConfig {
    /** Bu değerden güçlü yavaşlama sert fren sayılır (≈ 0,36 g). */
    const val HARSH_BRAKE = 3.5f

    /** Bu değerden büyük yanal ivme (hız × dönüş hızı) sert viraj sayılır (≈ 0,41 g). */
    const val HARSH_TURN = 4.0f

    /** Yavaşken GPS yönü güvenilir olmadığından bu hızın (m/s) altında viraj aranmaz. */
    const val MIN_TURN_SPEED = 5f

    /** Karşılaştırılan iki konum arasındaki en uzun süre; daha uzunsa hesap anlamsızlaşır. */
    const val MAX_SAMPLE_GAP_MILLIS = 3_000L

    /** Aynı fren ya da virajın birkaç kez sayılmasını önleyen bekleme. */
    const val COOLDOWN_MILLIS = 3_000L

    // --- Sürüş skoru: 100'den, 10 km başına düşen olay sayısına göre puan kırılır ---
    const val BRAKE_PENALTY = 5.0
    const val TURN_PENALTY = 4.0

    /** Çok kısa sürüşte tek bir olayın skoru sıfırlamaması için hesapta kullanılan en az mesafe (km). */
    const val MIN_SCORED_KM = 5.0
}
