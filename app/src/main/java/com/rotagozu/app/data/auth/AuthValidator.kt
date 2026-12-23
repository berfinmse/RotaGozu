package com.rotagozu.app.data.auth

/** Giriş/kayıt formunun kuralları. Fonksiyonlar hata mesajı, sorun yoksa null döndürür. */
object AuthValidator {

    /** Firebase'in de kabul ettiği en kısa şifre uzunluğu. */
    const val MIN_PASSWORD_LENGTH = 6

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")

    fun nameError(name: String): String? =
        if (name.isBlank()) "Adını yaz" else null

    fun emailError(email: String): String? =
        if (EMAIL.matches(email.trim())) null else "Geçerli bir e-posta adresi yaz"

    fun passwordError(password: String): String? =
        if (password.length < MIN_PASSWORD_LENGTH) "Şifre en az $MIN_PASSWORD_LENGTH karakter olmalı" else null
}
