package com.agarthavision.ui.settings

/** How strong a typed password looks. [segments] is how many of the meter's four bars fill. */
enum class PasswordStrengthLevel(val segments: Int) { NONE(0), WEAK(1), FAIR(2), GOOD(3), STRONG(4) }

/**
 * Live, on-device advice for the new-password field. Advisory only: it never blocks a submit,
 * the server's own rules still decide.
 *
 * The character rules mirror the provider's own message ("at least one character of each":
 * lowercase, uppercase, digits and symbols), so a password the meter calls strong meets them.
 */
data class PasswordStrength(
    val level: PasswordStrengthLevel,
    val hasMinLength: Boolean,
    val hasLowerAndUpper: Boolean,
    val hasNumber: Boolean,
    val hasSymbol: Boolean,
    val differsFromCurrent: Boolean,
)

private const val MIN_LENGTH = 8

/** The symbols the provider accepts toward its "one of each" rule. */
private const val SYMBOLS = "!@#$%^&*()_+-=[]{};':\"\\|<>?,./`~"

fun passwordStrength(newPassword: String, currentPassword: String): PasswordStrength {
    val hasMinLength = newPassword.length >= MIN_LENGTH
    val hasLower = newPassword.any { it in 'a'..'z' }
    val hasUpper = newPassword.any { it in 'A'..'Z' }
    val hasNumber = newPassword.any { it in '0'..'9' }
    val hasSymbol = newPassword.any { it in SYMBOLS }
    val classes = listOf(hasLower, hasUpper, hasNumber, hasSymbol).count { it }
    // One bar per kind of character used, but never more than one until the length is enough.
    val segments = when {
        newPassword.isEmpty() -> 0
        !hasMinLength -> 1
        else -> classes.coerceAtLeast(1)
    }
    val level = PasswordStrengthLevel.entries.first { it.segments == segments }
    return PasswordStrength(
        level = level,
        hasMinLength = hasMinLength,
        hasLowerAndUpper = hasLower && hasUpper,
        hasNumber = hasNumber,
        hasSymbol = hasSymbol,
        differsFromCurrent = newPassword.isNotEmpty() && newPassword != currentPassword,
    )
}
