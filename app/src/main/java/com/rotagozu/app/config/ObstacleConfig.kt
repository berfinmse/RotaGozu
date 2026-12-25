package com.rotagozu.app.config

/** Engel birleştirme ve güven skorunun ayarlanabilir sabitleri. */
object ObstacleConfig {

    /** Bu mesafeden (m) yakın kayıtlar aynı engel noktasında birleşir. */
    const val MERGE_RADIUS_M = 15.0

    // --- Güven skoru ağırlıkları (0-1) ---
    // Her kanıt, noktanın gerçek olma olasılığını kendi ağırlığı kadar destekler.
    // Bir kullanıcının yaptıkları tek başına VERIFIED_THRESHOLD'u aşamayacak şekilde seçildi.

    /** Sensör tespiti; telefon düşürme gibi yanlış alarmlar olabildiği için en düşüktür. */
    const val SENSOR_WEIGHT = 0.20

    /** Fotoğrafsız elle bildirim. */
    const val MANUAL_WEIGHT = 0.30

    /** Fotoğraflı bildirim, en güçlü kanıttır. */
    const val PHOTO_WEIGHT = 0.45

    /** Başka bir kullanıcının "Hâlâ var" yanıtı. */
    const val CONFIRMATION_WEIGHT = 0.30

    /** Her "Artık yok" yanıtı skoru bu oranla çarpar. */
    const val DENIAL_FACTOR = 0.60

    /** Bu skora ulaşan nokta "Doğrulanmış" sayılır. */
    const val VERIFIED_THRESHOLD = 0.60

    // --- Bildirim ekleme ---

    /** Elle bildirimde kabul edilen en kötü konum doğruluğu (m). */
    const val MAX_REPORT_ACCURACY_M = 50f

    const val MAX_NOTE_LENGTH = 280

    /** Bir yürüyüşten sonra en fazla kaç nokta için "Burada ne vardı?" diye sorulur. */
    const val MAX_FOLLOW_UP_QUESTIONS = 3
}
