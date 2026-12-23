package com.rotagozu.app.domain.model

/** Oturum açmış kullanıcı. */
data class AppUser(
    val uid: String,
    val displayName: String,
    val email: String,
)
