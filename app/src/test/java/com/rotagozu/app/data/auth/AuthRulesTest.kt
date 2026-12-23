package com.rotagozu.app.data.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRulesTest {

    @Test
    fun `form kurallari`() {
        assertNull(AuthValidator.emailError(" ayse@ornek.com "))
        assertNotNull(AuthValidator.emailError("ayse@ornek"))
        assertNull(AuthValidator.passwordError("123456"))
        assertNotNull(AuthValidator.passwordError("12345"))
        assertNotNull(AuthValidator.nameError("  "))
    }

    @Test
    fun `yalnizca dogru sifre dogrulanir`() {
        val stored = PasswordHasher.hash("dogru-sifre")
        assertTrue(PasswordHasher.verify("dogru-sifre", stored))
        assertFalse(PasswordHasher.verify("yanlis-sifre", stored))
    }

    @Test
    fun `ayni sifre her seferinde farkli ozet uretir`() {
        assertNotEquals(PasswordHasher.hash("sifre123"), PasswordHasher.hash("sifre123"))
    }
}
