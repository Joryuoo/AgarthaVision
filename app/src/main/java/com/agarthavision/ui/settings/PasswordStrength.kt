package com.agarthavision.ui.settings

/** How strong a typed password looks. [segments] is how many of the meter's four bars fill. */
enum class PasswordStrengthLevel(val segments: Int) { NONE(0), WEAK(1), FAIR(2), GOOD(3), STRONG(4) }

/**
 * Live, on-device advice for the new-password field. Advisory only: it never blocks a submit,
 * the server's own rules still decide.
 */
data class PasswordStrength(
    val level: PasswordStrengthLevel,
    val hasMinLength: Boolean,
    val hasLettersAndDigits: Boolean,
    val differsFromCurrent: Boolean,
)

private const val MIN_LENGTH = 8
private const val LONG_LENGTH = 12

fun passwordStrength(newPassword: String, currentPassword: String): PasswordStrength {
    val hasMinLength = newPassword.length >= MIN_LENGTH
    val hasLettersAndDigits = newPassword.any { it.isLetter() } && newPassword.any { it.isDigit() }
    val hasExtra = newPassword.length >= LONG_LENGTH || newPassword.any { !it.isLetterOrDigit() }
    val score = if (newPassword.isEmpty()) {
        0
    } else {
        1 + listOf(hasMinLength, hasLettersAndDigits, hasExtra).count { it }
    }
    val level = PasswordStrengthLevel.entries.first { it.segments == score }
    return PasswordStrength(
        level = level,
        hasMinLength = hasMinLength,
        hasLettersAndDigits = hasLettersAndDigits,
        differsFromCurrent = newPassword.isNotEmpty() && newPassword != currentPassword,
    )
}
