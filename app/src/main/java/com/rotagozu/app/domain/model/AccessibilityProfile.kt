package com.rotagozu.app.domain.model

/** Rota önerilerinin göre uyarlanacağı kullanıcı profili. */
enum class AccessibilityProfile(val label: String, val description: String) {
    WHEELCHAIR("Tekerlekli sandalye", "Rampası olmayan ve merdivenli yollardan kaçınılır"),
    VISUALLY_IMPAIRED("Görme engelli", "Bozuk kaldırım ve çukurlardan kaçınılır"),
    PEDESTRIAN("Yaya", "Dengeli, kısa ve rahat yürüyüş rotaları"),
    DRIVER("Sürücü", "Çukur ve kasisi az olan yollar"),
}
