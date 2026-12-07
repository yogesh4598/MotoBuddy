package com.example.motobuddy.data.repository

/**
 * Pure-Kotlin email and password policy validator shared across auth viewmodels & unit tests.
 */
object AuthValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    private val BLOCKED_TLDS = setOf("local", "test", "invalid", "example", "localhost", "internal")

    private val BLOCKED_DOMAINS = setOf(
        "example.com", "example.org", "example.net", "test.com", "test.org", "test.net",
        "localhost", "motobuddy.com", "motobuddy.local", "fake.com", "fake.in", "fake.org",
        "asdf.com", "qwerty.com", "abc.com", "xyz.com",
        "mailinator.com", "yopmail.com", "tempmail.com", "temp-mail.org", "temp-mail.io",
        "10minutemail.com", "10minutemail.net", "guerrillamail.com", "guerrillamail.net",
        "sharklasers.com", "trashmail.com", "trashmail.net", "throwawaymail.com",
        "getnada.com", "maildrop.cc", "fakeinbox.com", "dispostable.com", "burnermail.io",
        "mohmal.com", "emailondeck.com", "tempail.com", "mintemail.com", "discard.email",
        "inboxbear.com", "spamgourmet.com", "mytemp.email", "tempmailo.com", "mailnesia.com"
    )

    fun validateEmail(rawEmail: String): String? {
        val email = rawEmail.trim().lowercase()
        if (email.isEmpty() || email.length > 100 || !EMAIL_REGEX.matches(email)) {
            return "Please enter a valid email address (e.g. yourname@gmail.com)."
        }
        val domain = email.substringAfter('@')
        val local = email.substringBefore('@')
        val tld = domain.substringAfterLast('.', "")
        if (tld in BLOCKED_TLDS) {
            return "Placeholder or local test email domains are not allowed."
        }
        if (domain in BLOCKED_DOMAINS) {
            return "Disposable or test email domains are not permitted. Use your real inbox."
        }
        if (domain == "gmail.com" || domain == "googlemail.com") {
            val canonical = local.substringBefore('+').replace(".", "")
            if (canonical.length < 6) {
                return "Invalid Gmail address. Real Gmail usernames require at least 6 characters."
            }
        }
        return null
    }

    fun validateRegistrationPassword(password: String): String? {
        if (password.length < 8) {
            return "Password must be at least 8 characters long."
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        if (!hasLetter || !hasDigit) {
            return "Password must include at least one letter and one number."
        }
        return null
    }
}
