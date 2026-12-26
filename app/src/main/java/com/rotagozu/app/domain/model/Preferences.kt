package com.rotagozu.app.domain.model

/** @property thresholdFactor Algılama taban eşiğinin çarpanı; küçüldükçe daha hafif sarsıntılar yakalanır. */
enum class Sensitivity(val label: String, val thresholdFactor: Float) {
    LOW("Düşük", 1.3f),
    NORMAL("Normal", 1f),
    HIGH("Yüksek", 0.75f),
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Açık"),
    DARK("Koyu"),
}
