package com.example.motobuddy

import com.example.motobuddy.data.repository.AuthValidator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun rejectsFakeDisposableAndShortGmailAddresses() {
        assertNotNull(AuthValidator.validateEmail("a@gmail.com"))
        assertNotNull(AuthValidator.validateEmail("dsgf@gmail.com"))
        assertNotNull(AuthValidator.validateEmail("test@mailinator.com"))
        assertNotNull(AuthValidator.validateEmail("rider@yopmail.com"))
        assertNotNull(AuthValidator.validateEmail("demo@example.com"))
        assertNotNull(AuthValidator.validateEmail("user@motobuddy.invalid"))
        assertNotNull(AuthValidator.validateEmail("not-an-email"))
    }

    @Test
    fun acceptsValidRealEmails() {
        assertNull(AuthValidator.validateEmail("yogeshtemplab@gmail.com"))
        assertNull(AuthValidator.validateEmail("a.b.cdef@gmail.com"))
        assertNull(AuthValidator.validateEmail("rider.name@outlook.com"))
    }

    @Test
    fun enforcesPasswordLengthAndComplexity() {
        assertNotNull(AuthValidator.validateRegistrationPassword("123456"))
        assertNotNull(AuthValidator.validateRegistrationPassword("abcdefgh"))
        assertNotNull(AuthValidator.validateRegistrationPassword("12345678"))
        assertNull(AuthValidator.validateRegistrationPassword("Rider2026"))
    }
}
