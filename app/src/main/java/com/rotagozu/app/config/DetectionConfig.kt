package com.rotagozu.app.config

/**
 * Bir kayıt modunun (yürüyüş/sürüş) algılama eşikleri. İvme birimi m/s²'dir.
 *
 * @property minPeak Bir sarsıntının anomali sayılması için gereken en düşük tepe değeri.
 *   Küçültmek hassasiyeti (ve yanlış alarmı) artırır.
 * @property stdMultiplier Uyarlanır eşik katsayısı: eşik = ortalama + katsayı × standart sapma.
 *   Adım atma veya motor titreşimi gibi sürekli hareketlerin anomali sayılmasını önler.
 * @property windowMillis Ortalama ve sapmanın hesaplandığı kayan pencerenin süresi.
 * @property cooldownMillis Aynı engelin art arda sayılmaması için tespitten sonraki bekleme.
 * @property severePeak Şiddetin 1.0 (en yüksek) kabul edildiği tepe değeri.
 */
data class ModeThresholds(
    val minPeak: Float,
    val stdMultiplier: Float,
    val windowMillis: Long,
    val cooldownMillis: Long,
    val severePeak: Float,
)

/** Algılama algoritmasının ayarlanabilir bütün sabitleri. */
object DetectionConfig {

    /** Yürürken her adım 3-5 m/s² tepe üretir; bu yüzden taban eşik yüksektir. */
    val WALKING = ModeThresholds(
        minPeak = 7.0f,
        stdMultiplier = 3.5f,
        windowMillis = 2_000,
        cooldownMillis = 1_500,
        severePeak = 20.0f,
    )

    /** Araçta süspansiyon sarsıntıyı yumuşatır; daha küçük tepeler de anlamlıdır. */
    val DRIVING = ModeThresholds(
        minPeak = 4.0f,
        stdMultiplier = 3.0f,
        windowMillis = 1_500,
        cooldownMillis = 1_000,
        severePeak = 15.0f,
    )

    /** Yerçekimini ayıran alçak geçiren filtrenin zaman sabiti (sn). Büyüdükçe daha yavaş uyum sağlar. */
    const val GRAVITY_TIME_CONSTANT_S = 1.0f

    /** Sensör gürültüsünü yumuşatan alçak geçiren filtrenin zaman sabiti (sn). */
    const val NOISE_TIME_CONSTANT_S = 0.015f

    /** Eşik aşıldıktan sonra gerçek tepe değerinin arandığı süre. */
    const val PEAK_SEARCH_MILLIS = 250L

    /**
     * Sarsıntı sırasında dönüş hızı bunu (rad/s) aşarsa telefonun elde çevrildiği
     * veya cepten çıkarıldığı varsayılır ve olay yok sayılır.
     */
    const val MAX_ROTATION_RAD_S = 6.0f

    // --- Otomatik mod seçimi (GPS hızı, m/s) ---

    /** Bu hızın üstü sürüş kabul edilir (≈ 16 km/sa). */
    const val DRIVING_MIN_SPEED = 4.5f

    /** Bu hızın altı yürüyüşe dönüş adayıdır (≈ 9 km/sa). */
    const val WALKING_MAX_SPEED = 2.5f

    /** Kırmızı ışıkta yürüyüşe geçmemek için düşük hızın sürmesi gereken süre. */
    const val WALKING_HOLD_MILLIS = 60_000L

    /** Yavaşken bu kadar adım atılırsa araçtan inildiği anlaşılır, süre beklenmez. */
    const val WALKING_CONFIRM_STEPS = 10

    // --- Mesafe ölçümü ---

    /** Doğruluğu bundan (m) kötü olan konumlar mesafe ve tespit konumu için kullanılmaz. */
    const val MAX_LOCATION_ACCURACY_M = 25f

    /** Dururken GPS oynamasının mesafeye eklenmemesi için gereken en az yer değiştirme (m). */
    const val MIN_DISPLACEMENT_M = 4.0

    /** Bundan (m/s) hızlı görünen sıçramalar GPS hatası sayılır. */
    const val MAX_PLAUSIBLE_SPEED = 70.0

    /** Bir tespite eklenecek son konumun en fazla yaşı. */
    const val MAX_LOCATION_AGE_MILLIS = 10_000L

    /** Canlı grafikte tutulan örnek sayısı (50 Hz'de yaklaşık 5 saniye). */
    const val GRAPH_SAMPLE_COUNT = 250
}
